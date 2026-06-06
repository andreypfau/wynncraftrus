package com.wynncraft.translator.translation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.render.NpcDialogueRenderer;
import com.wynncraft.translator.util.PlayerClassDetector;
import com.wynncraft.translator.wiki.DialogueEntry;
import com.wynncraft.translator.wiki.QuestStage;
import com.wynncraft.translator.wiki.WikiQuestData;
import com.wynncraft.translator.wiki.WikiTranslationService;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class TranslationManager {
   private static final Pattern COLOR_CODE_PATTERN = Pattern.compile("[§§][xX](?:[§§][0-9a-fA-F]){6}|[§§][0-9a-fk-orA-FK-OR]");
   private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("(&#|\\{#)([0-9A-Fa-f]{6})(\\})?");
   private static final Map<Character, Character> PUA_TO_ASCII = new HashMap<>();
   private final Path translationsPath;
   private final Gson gson;
   private final Map<String, String> allTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> dialogueTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> questTrackerTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> ruToEnQuestName = new ConcurrentHashMap<>();
   private final Map<String, Map<String, String>> npcMenuTitleTranslations = new ConcurrentHashMap<>();
   private final Map<String, Map<String, String>> npcMenuDescTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> npcMenuTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> itemTranslations = new ConcurrentHashMap<>();
   private final Set<String> uniqueAllKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final Set<String> uniqueDialogueKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final Set<String> uniqueQuestKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final Set<String> uniqueNpcMenuKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final Set<String> uniqueItemKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final Set<String> uniqueCharInfoKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private final ClassSkillTranslationManager classSkillManager = new ClassSkillTranslationManager();
   private final Map<String, String> characterInfoTranslations = new ConcurrentHashMap<>();
   private final Map<String, String> questTranslationCache = new ConcurrentHashMap<>();
   private final Map<Pattern, String> coordsPatternsCache = new ConcurrentHashMap<>();
   private volatile boolean hasCoordsPatterns = false;
   private static final Pattern COORD_EXTRACT_PATTERN;
   private static final Pattern COORDS_ONLY_PATTERN;
   private final WikiTranslationService wikiService;
   private String currentTrackedQuest = null;
   private String currentTrackedObjective = null;
   private int stageDialogueIndex = -1;
   private String lastIndexedStage = null;
   private String lastIndexedServerText = null;

   public TranslationManager() {
      this.translationsPath = FabricLoader.getInstance().getConfigDir().resolve("wynncraft_translator");
      this.gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
      this.wikiService = new WikiTranslationService();
   }

   public void loadTranslations() {
      try {
         Files.createDirectories(this.translationsPath);
         this.allTranslations.clear();
         this.dialogueTranslations.clear();
         this.questTrackerTranslations.clear();
         this.npcMenuTranslations.clear();
         this.npcMenuTitleTranslations.clear();
         this.npcMenuDescTranslations.clear();
         this.itemTranslations.clear();
         this.characterInfoTranslations.clear();
         this.uniqueAllKeys.clear();
         this.uniqueDialogueKeys.clear();
         this.uniqueQuestKeys.clear();
         this.uniqueNpcMenuKeys.clear();
         this.uniqueItemKeys.clear();
         this.uniqueCharInfoKeys.clear();
         this.questTranslationCache.clear();
         this.coordsPatternsCache.clear();
         this.hasCoordsPatterns = false;
         this.createExampleFiles();
         this.loadItemsFile();
         this.loadQuestsFile();
         this.loadPhrasesFile();
         this.loadNpcMenuFileWithResources();
         this.loadCharacterInfoFile();
         this.buildCoordsPatternCache();
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load translations", e);
      }
   }

   private void buildCoordsPatternCache() {
      this.coordsPatternsCache.clear();

      for (Entry<String, String> entry : this.questTrackerTranslations.entrySet()) {
         String key = entry.getKey();
         if (key.contains("{coords}")) {
            try {
               String[] parts = key.split("\\{coords\\}", -1);
               StringBuilder regexBuilder = new StringBuilder();

               for (int i = 0; i < parts.length; i++) {
                  regexBuilder.append(Pattern.quote(parts[i]));
                  if (i < parts.length - 1) {
                     regexBuilder.append("\\[-?\\d+,\\s*-?\\d+,\\s*-?\\d+\\]");
                  }
               }

               Pattern compiledPattern = Pattern.compile("(?i)" + regexBuilder.toString());
               this.coordsPatternsCache.put(compiledPattern, entry.getValue());
            } catch (Exception var7) {
            }
         }
      }

      this.hasCoordsPatterns = !this.coordsPatternsCache.isEmpty();
   }

   private void loadQuestsFile() {
      int count = 0;
      count += this.loadQuestsFromResource("/assets/wynncraft_translator/lang/ru/quests.json");
      Path filePath = this.translationsPath.resolve("quests.json");
      if (Files.exists(filePath)) {
         count += this.loadQuestsFromFile(filePath);
      }
   }

   private int loadQuestsFromResource(String resourcePath) {
      try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
         if (is == null) {
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parseQuestsJson(reader, "resource: " + resourcePath);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load quests from resource {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadQuestsFromFile(Path filePath) {
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parseQuestsJson(reader, "file: " + filePath);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load quests.json from {}: {}", filePath, e.getMessage());
         WynncraftTranslatorClient.LOGGER.error("Check JSON syntax - common issues: missing commas, unclosed braces, invalid quotes");
         return 0;
      }
   }

   private int parseQuestsJson(Reader reader, String source) {
      JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
      if (root == null) {
         return 0;
      }

      int count = 0;

      for (Entry questEntry : root.entrySet()) {
         String questName = (String)questEntry.getKey();
         if (!questName.equals("_comment")) {
            JsonElement value = (JsonElement)questEntry.getValue();
            if (value.isJsonPrimitive()) {
               String translation = value.getAsString();
               if (!questName.isEmpty() && !translation.isEmpty()) {
                  this.addQuestTranslation(questName, translation);
                  count++;
               }
            } else if (value.isJsonObject()) {
               JsonObject translations = value.getAsJsonObject();

               for (Entry entry : translations.entrySet()) {
                  String key = (String)entry.getKey();
                  if (!key.equals("_comment") && ((JsonElement)entry.getValue()).isJsonPrimitive()) {
                     String translation = ((JsonElement)entry.getValue()).getAsString();
                     if (!key.isEmpty() && !translation.isEmpty()) {
                        this.addQuestTranslation(key, translation);
                        if (key.equals(questName)) {
                           this.ruToEnQuestName.put(translation.toLowerCase().trim(), questName);
                        }

                        count++;
                     }
                  }
               }
            }
         }
      }

      return count;
   }

   private void addQuestTranslation(String key, String translation) {
      this.uniqueQuestKeys.add(key);
      this.questTrackerTranslations.put(key, translation);
      String normalizedKey = this.normalizeApostrophes(key);
      if (!normalizedKey.equals(key)) {
         this.questTrackerTranslations.put(normalizedKey, translation);
      }

      String lowerKey;
      if (!(lowerKey = key.toLowerCase()).equals(key)) {
         this.questTrackerTranslations.put(lowerKey, translation);
      }

      String normalizedLower;
      if (!(normalizedLower = normalizedKey.toLowerCase()).equals(normalizedKey) && !normalizedLower.equals(lowerKey)) {
         this.questTrackerTranslations.put(normalizedLower, translation);
      }
   }

   private void addDialogueTranslation(String key, String translation) {
      this.uniqueDialogueKeys.add(key);
      this.dialogueTranslations.put(key, translation);
      String normalizedKey = this.normalizeApostrophes(key);
      if (!normalizedKey.equals(key)) {
         this.dialogueTranslations.put(normalizedKey, translation);
      }

      String lowerKey;
      if (!(lowerKey = key.toLowerCase()).equals(key)) {
         this.dialogueTranslations.put(lowerKey, translation);
      }

      String normalizedLower;
      if (!(normalizedLower = normalizedKey.toLowerCase()).equals(normalizedKey) && !normalizedLower.equals(lowerKey)) {
         this.dialogueTranslations.put(normalizedLower, translation);
      }
   }

   private void addNpcMenuTranslation(String menuId, String key, String translation, boolean isTitle) {
      this.uniqueNpcMenuKeys.add(key);
      Map<String, Map<String, String>> targetMap = isTitle ? this.npcMenuTitleTranslations : this.npcMenuDescTranslations;
      Map<String, String> menuMap = targetMap.computeIfAbsent(menuId, k -> new ConcurrentHashMap<>());
      String normalizedKey = this.normalizeApostrophes(key);
      String lowerKey = key.toLowerCase().trim();
      String normalizedLower = normalizedKey.toLowerCase().trim();
      String fullyNormalized = this.normalizeForMatching(key);
      menuMap.put(key, translation);
      if (!normalizedKey.equals(key)) {
         menuMap.put(normalizedKey, translation);
      }

      menuMap.put(lowerKey, translation);
      if (!normalizedLower.equals(lowerKey)) {
         menuMap.put(normalizedLower, translation);
      }

      if (!fullyNormalized.equals(normalizedLower) && !fullyNormalized.equals(lowerKey)) {
         menuMap.put(fullyNormalized, translation);
      }

      if (!isTitle) {
         this.npcMenuTranslations.put(key, translation);
         if (!normalizedKey.equals(key)) {
            this.npcMenuTranslations.put(normalizedKey, translation);
         }

         this.npcMenuTranslations.put(lowerKey, translation);
         if (!normalizedLower.equals(lowerKey)) {
            this.npcMenuTranslations.put(normalizedLower, translation);
         }

         if (!fullyNormalized.equals(normalizedLower) && !fullyNormalized.equals(lowerKey)) {
            this.npcMenuTranslations.put(fullyNormalized, translation);
         }
      }
   }

   public void loadAbilityTranslations(PlayerClassDetector.WynnClass cls) {
      this.classSkillManager.forceLoadClass(cls);
   }

   private void loadStructuredFile(String filename) {
      this.loadStructuredFileFromPath(this.translationsPath.resolve(filename), filename.equals("items.json"));
   }

   private void loadItemsFile() {
      int count = 0;
      count += this.loadItemsFromResource("/assets/wynncraft_translator/lang/ru/items.json");
      Path filePath = this.translationsPath.resolve("items.json");
      if (Files.exists(filePath)) {
         count += this.loadItemsFromFile(filePath);
      }
   }

   private int loadItemsFromResource(String resourcePath) {
      try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
         if (is == null) {
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parseItemsJson(reader, "resource: " + resourcePath);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load items from resource {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadItemsFromFile(Path filePath) {
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parseItemsJson(reader, "file: " + filePath);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load items.json from {}: {}", filePath, e.getMessage());
         return 0;
      }
   }

   private int parseItemsJson(Reader reader, String source) {
      try {
         JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
         if (root == null) {
            return 0;
         }

         int count = 0;

         for (Entry entry : root.entrySet()) {
            String key = (String)entry.getKey();
            JsonElement value = (JsonElement)entry.getValue();
            if (!key.startsWith("_") && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
               String translation = value.getAsString();
               if (!key.isEmpty() && !translation.isEmpty()) {
                  this.addItemTranslation(key, translation);
                  count++;
               }
            }
         }

         return count;
      } catch (JsonSyntaxException e) {
         WynncraftTranslatorClient.LOGGER.error("JSON syntax error in {}: {}", source, e.getMessage());
         return 0;
      }
   }

   private void addItemTranslation(String key, String translation) {
      this.uniqueItemKeys.add(key);
      this.itemTranslations.put(key, translation);
      String normalizedApostrophes = this.normalizeApostrophes(key);
      if (!normalizedApostrophes.equals(key)) {
         this.itemTranslations.put(normalizedApostrophes, translation);
      }

      if (key.startsWith(" ")) {
         String trimmedKey = key.substring(1);
         String trimmedValue = translation.startsWith(" ") ? translation.substring(1) : translation;
         this.itemTranslations.put(trimmedKey, trimmedValue);
      }

      String lowerKey;
      if (!(lowerKey = key.toLowerCase().trim()).equals(key)) {
         this.itemTranslations.put(lowerKey, translation);
      }

      String normalizedLower;
      if (!(normalizedLower = normalizedApostrophes.toLowerCase().trim()).equals(lowerKey)) {
         this.itemTranslations.put(normalizedLower, translation);
      }

      String normalizedKey;
      if (!(normalizedKey = this.normalizeForMatching(key)).equals(key) && !normalizedKey.equals(lowerKey)) {
         this.itemTranslations.put(normalizedKey, translation);
      }
   }

   private void loadStructuredFileFromPath(Path filePath, boolean isItemsFile) {
      if (Files.exists(filePath)) {
         try {
            label183: {
               try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
                  JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
                  if (root != null) {
                     int count = 0;

                     for (Entry entry : root.entrySet()) {
                        String key = (String)entry.getKey();
                        JsonElement value = (JsonElement)entry.getValue();
                        if (!key.startsWith("_")) {
                           if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                              String translation2 = value.getAsString();
                              if (!key.isEmpty() && !translation2.isEmpty()) {
                                 if (isItemsFile) {
                                    this.uniqueItemKeys.add(key);
                                    this.itemTranslations.put(key, translation2);
                                    String normalizedApostrophes = this.normalizeApostrophes(key);
                                    if (!normalizedApostrophes.equals(key)) {
                                       this.itemTranslations.put(normalizedApostrophes, translation2);
                                    }

                                    if (key.startsWith(" ")) {
                                       String trimmedKey = key.substring(1);
                                       String trimmedValue = translation2.startsWith(" ") ? translation2.substring(1) : translation2;
                                       this.itemTranslations.put(trimmedKey, trimmedValue);
                                    }

                                    String lowerKey;
                                    if (!(lowerKey = key.toLowerCase().trim()).equals(key)) {
                                       this.itemTranslations.put(lowerKey, translation2);
                                    }

                                    String normalizedApostrophesLower;
                                    if (!(normalizedApostrophesLower = normalizedApostrophes.toLowerCase().trim()).equals(lowerKey)) {
                                       this.itemTranslations.put(normalizedApostrophesLower, translation2);
                                    }

                                    String normalizedKey;
                                    if (!(normalizedKey = this.normalizeForMatching(key)).equals(key) && !normalizedKey.equals(lowerKey)) {
                                       this.itemTranslations.put(normalizedKey, translation2);
                                    }

                                    String withoutPunctuation;
                                    if (!(withoutPunctuation = this.normalizeMultilineKey(key)).equals(normalizedKey) && !withoutPunctuation.equals(lowerKey)) {
                                       this.itemTranslations.put(withoutPunctuation, translation2);
                                    }
                                 } else {
                                    this.uniqueAllKeys.add(key);
                                    this.allTranslations.put(key, translation2);
                                 }

                                 count++;
                              }
                           } else if (value.isJsonObject()) {
                              JsonObject obj = value.getAsJsonObject();
                              if (obj.has("title") && obj.has("translation")) {
                                 String title = obj.get("title").getAsString();
                                 String translation = obj.get("translation").getAsString();
                                 if (!title.isEmpty() && !translation.isEmpty()) {
                                    if (isItemsFile) {
                                       this.uniqueItemKeys.add(title);
                                       this.itemTranslations.put(title, translation);
                                       this.itemTranslations.put(this.normalizeForMatching(title), translation);
                                    } else {
                                       this.uniqueAllKeys.add(title);
                                       this.allTranslations.put(title, translation);
                                    }

                                    count++;
                                 }
                              }

                              if (obj.has("description") && obj.has("description_translation")) {
                                 String desc = obj.get("description").getAsString();
                                 String descTranslation = obj.get("description_translation").getAsString();
                                 if (!desc.isEmpty() && !descTranslation.isEmpty()) {
                                    if (isItemsFile) {
                                       this.uniqueItemKeys.add(desc);
                                       this.itemTranslations.put(desc, descTranslation);
                                       this.itemTranslations.put(this.normalizeForMatching(desc), descTranslation);
                                       String descNormWynn = this.normalizeWynncraftString(desc);
                                       if (!descNormWynn.equals(desc)) {
                                          this.itemTranslations.put(descNormWynn, descTranslation);
                                          this.itemTranslations.put(this.normalizeForMatching(descNormWynn), descTranslation);
                                       }

                                       String descDecoded = this.decodePuaSymbols(descNormWynn);
                                       if (!descDecoded.equals(descNormWynn)) {
                                          this.itemTranslations.put(descDecoded, descTranslation);
                                          this.itemTranslations.put(this.normalizeForMatching(descDecoded), descTranslation);
                                       }

                                       String descSpaces = descDecoded.replaceAll("\\s+", " ").trim().toLowerCase();
                                       this.itemTranslations.put(descSpaces, descTranslation);
                                    } else {
                                       this.uniqueAllKeys.add(desc);
                                       this.allTranslations.put(desc, descTranslation);
                                    }

                                    count++;
                                 }
                              }

                              if (obj.has("name") && obj.has("translation") && !obj.has("title")) {
                                 String name = obj.get("name").getAsString();
                                 String translation = obj.get("translation").getAsString();
                                 if (!name.isEmpty() && !translation.isEmpty()) {
                                    if (isItemsFile) {
                                       this.uniqueItemKeys.add(name);
                                       this.itemTranslations.put(name, translation);
                                       this.itemTranslations.put(this.normalizeForMatching(name), translation);
                                    } else {
                                       this.uniqueAllKeys.add(name);
                                       this.allTranslations.put(name, translation);
                                    }

                                    count++;
                                 }
                              }
                           }
                        }
                     }
                     break label183;
                  }
               }

               return;
            }
         } catch (JsonSyntaxException e) {
            WynncraftTranslatorClient.LOGGER.error("JSON syntax error in {}: {}", filePath, e.getMessage());
            this.showErrorToPlayer("JSON error in " + filePath + ": " + e.getMessage());
         } catch (IOException e) {
            WynncraftTranslatorClient.LOGGER.error("Failed to load " + filePath, e);
         }
      }
   }

   private void loadNpcMenuFileWithResources() {
      int count = 0;
      count += this.loadNpcMenusFromResource("/assets/wynncraft_translator/lang/ru/npc_menus.json");
      Path filePath = this.translationsPath.resolve("npc_menus.json");
      if (Files.exists(filePath)) {
         count += this.loadNpcMenusFromFile(filePath);
      }
   }

   private int loadNpcMenusFromResource(String resourcePath) {
      try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
         if (is == null) {
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parseNpcMenusJson(reader, "resource: " + resourcePath);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load npc_menus from resource {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadNpcMenusFromFile(Path filePath) {
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parseNpcMenusJson(reader, "file: " + filePath);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load npc_menus.json from {}: {}", filePath, e.getMessage());
         return 0;
      }
   }

   private int parseNpcMenusJson(Reader reader, String source) {
      try {
         JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
         if (root == null) {
            return 0;
         }

         int count = 0;

         for (Entry<String, JsonElement> menuEntry : root.entrySet()) {
            String menuId = menuEntry.getKey();
            if (!menuId.startsWith("_") && menuEntry.getValue().isJsonObject()) {
               JsonObject menu = menuEntry.getValue().getAsJsonObject();

               for (Entry<String, JsonElement> textEntry : menu.entrySet()) {
                  String englishKey = textEntry.getKey();
                  if (!englishKey.startsWith("_")) {
                     JsonElement val = textEntry.getValue();
                     if (val.isJsonPrimitive()) {
                        String translation = val.getAsString();
                        if (!englishKey.isEmpty() && !translation.isEmpty()) {
                           this.addNpcMenuTranslation(menuId, englishKey, translation, true);
                           count++;
                        }
                     } else if (val.isJsonObject()) {
                        JsonObject entry = val.getAsJsonObject();
                        if (entry.has("title") && entry.get("title").isJsonPrimitive()) {
                           String titleTrans = entry.get("title").getAsString();
                           if (!englishKey.isEmpty() && !titleTrans.isEmpty()) {
                              this.addNpcMenuTranslation(menuId, englishKey, titleTrans, true);
                              count++;
                           }
                        }

                        if (entry.has("description") && entry.get("description").isJsonPrimitive()) {
                           String descTrans = entry.get("description").getAsString();
                           if (!englishKey.isEmpty() && !descTrans.isEmpty()) {
                              this.addNpcMenuTranslation(menuId, englishKey, descTrans, false);
                              count++;
                           }
                        }
                     }
                  }
               }
            }
         }

         return count;
      } catch (JsonSyntaxException e) {
         WynncraftTranslatorClient.LOGGER.error("JSON syntax error in {}: {}", source, e.getMessage());
         return 0;
      }
   }

   private void loadNpcMenuFile() {
      Path filePath = this.translationsPath.resolve("npc_menus.json");
      if (!Files.exists(filePath)) {
         this.createDefaultNpcMenusFile(filePath);
      }

      if (Files.exists(filePath)) {
         this.loadNpcMenusFromFile(filePath);
      }
   }

   private void loadCharacterInfoFile() {
      int count = 0;
      count += this.loadCharacterInfoFromResource("/assets/wynncraft_translator/lang/ru/character_info.json");
      Path filePath = this.translationsPath.resolve("character_info.json");
      if (Files.exists(filePath)) {
         count += this.loadCharacterInfoFromFile(filePath);
      }
   }

   private int loadCharacterInfoFromResource(String resourcePath) {
      try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
         if (is == null) {
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parseCharacterInfoJson(reader, "resource: " + resourcePath);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load character_info from resource {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadCharacterInfoFromFile(Path filePath) {
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parseCharacterInfoJson(reader, "file: " + filePath);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load character_info.json from {}: {}", filePath, e.getMessage());
         WynncraftTranslatorClient.LOGGER.error("Check JSON syntax - common issues: missing commas, unclosed braces, invalid quotes");
         return 0;
      }
   }

   private int parseCharacterInfoJson(Reader reader, String source) {
      JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
      if (root == null) {
         return 0;
      }

      int count = 0;

      for (Entry entry : root.entrySet()) {
         String key = (String)entry.getKey();
         JsonElement value = (JsonElement)entry.getValue();
         if (!key.startsWith("_")) {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
               String translation = value.getAsString();
               if (!key.isEmpty() && !translation.isEmpty()) {
                  this.uniqueCharInfoKeys.add(key);
                  this.characterInfoTranslations.put(key.toLowerCase().trim(), translation);
                  this.characterInfoTranslations.put(this.normalizeForMatching(key), translation);
                  count++;
               }
            } else if (value.isJsonObject()) {
               JsonObject section = value.getAsJsonObject();

               for (Entry sectionEntry : section.entrySet()) {
                  String sectionKey = (String)sectionEntry.getKey();
                  if (!sectionKey.startsWith("_") && ((JsonElement)sectionEntry.getValue()).isJsonPrimitive()) {
                     String translation = ((JsonElement)sectionEntry.getValue()).getAsString();
                     if (!sectionKey.isEmpty() && !translation.isEmpty()) {
                        this.uniqueCharInfoKeys.add(sectionKey);
                        this.characterInfoTranslations.put(sectionKey, translation);
                        this.characterInfoTranslations.put(sectionKey.toLowerCase().trim(), translation);
                        String normalizedApostrophes = this.normalizeApostrophes(sectionKey);
                        if (!normalizedApostrophes.equals(sectionKey)) {
                           this.characterInfoTranslations.put(normalizedApostrophes, translation);
                           this.characterInfoTranslations.put(normalizedApostrophes.toLowerCase().trim(), translation);
                        }

                        this.characterInfoTranslations.put(this.normalizeForMatching(sectionKey), translation);
                        count++;
                     }
                  }
               }
            }
         }
      }

      return count;
   }

   public String translateCharacterInfo(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = COLOR_CODE_PATTERN.matcher(text).replaceAll("");
         stripped = this.stripWynncraftSymbols(stripped);
         String normalizedApostrophes = this.normalizeApostrophes(stripped);
         String lowerKey = stripped.toLowerCase().trim();
         String translation = this.characterInfoTranslations.get(lowerKey);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         String normalizedLower = normalizedApostrophes.toLowerCase().trim();
         if (!normalizedLower.equals(lowerKey) && (translation = this.characterInfoTranslations.get(normalizedLower)) != null) {
            return processTranslationValue(translation);
         }

         String normalized = this.normalizeForMatching(stripped);
         translation = this.characterInfoTranslations.get(normalized);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         for (Entry<String, String> entry : this.characterInfoTranslations.entrySet()) {
            String key = entry.getKey();
            if (key.contains("{n}")) {
               String result = this.translateWithPattern(lowerKey, key, entry.getValue());
               if (result != null && !result.equals(lowerKey)) {
                  return processTranslationValue(result);
               }
            }
         }

         translation = this.itemTranslations.get(lowerKey);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         String normalizedItem = this.normalizeForMatching(stripped);
         translation = this.itemTranslations.get(normalizedItem);
         return translation != null ? processTranslationValue(translation) : null;
      } else {
         return null;
      }
   }

   public String translateCharacterInfoFull(String fullText) {
      if (fullText != null && !fullText.isEmpty()) {
         String cleanedText = COLOR_CODE_PATTERN.matcher(fullText).replaceAll("");
         cleanedText = this.stripWynncraftSymbols(cleanedText).trim();
         StringBuilder result = new StringBuilder();
         String remainingText = cleanedText;
         boolean hasAnyTranslation = false;
         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(this.characterInfoTranslations.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry entry : sortedEntries) {
            String key = (String)entry.getKey();
            String value = (String)entry.getValue();
            String lowerKey;
            String lowerRemaining;
            if (!key.startsWith("_") && !key.equals(value) && (lowerRemaining = remainingText.toLowerCase()).contains(lowerKey = key.toLowerCase())) {
               int index = lowerRemaining.indexOf(lowerKey);
               String before;
               if (index > 0 && !(before = remainingText.substring(0, index).trim()).isEmpty()) {
                  if (result.length() > 0) {
                     result.append("\n");
                  }

                  result.append(before);
               }

               if (result.length() > 0) {
                  result.append("\n");
               }

               result.append(value);
               hasAnyTranslation = true;
               remainingText = remainingText.substring(index + key.length()).trim();
               lowerRemaining = remainingText.toLowerCase();
            }
         }

         if (!remainingText.isEmpty()) {
            if (result.length() > 0) {
               result.append("\n");
            }

            result.append(remainingText);
         }

         return !hasAnyTranslation ? null : processTranslationValue(result.toString());
      } else {
         return null;
      }
   }

   public String translateCharacterInfoPartial(String text) {
      if (text != null && !text.isEmpty()) {
         String cleanedText = COLOR_CODE_PATTERN.matcher(text).replaceAll("");
         cleanedText = this.stripWynncraftSymbols(cleanedText);
         Object result = cleanedText;
         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(this.characterInfoTranslations.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry entry : sortedEntries) {
            String key = (String)entry.getKey();
            String value;
            if (!key.equals(value = (String)entry.getValue()) && !key.startsWith("_")) {
               String lowerResult = ((String)result).toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);

               while (index >= 0) {
                  boolean startOk = index == 0 || !Character.isLetterOrDigit(((String)result).charAt(index - 1));
                  int endIdx = index + key.length();
                  boolean endOk = endIdx >= ((String)result).length() || !Character.isLetterOrDigit(((String)result).charAt(endIdx));
                  if (startOk && endOk) {
                     result = ((String)result).substring(0, index) + value + ((String)result).substring(endIdx);
                     lowerResult = ((String)result).toLowerCase();
                     index = lowerResult.indexOf(lowerKey, index + value.length());
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         ArrayList<Entry<String, String>> itemEntries = new ArrayList<>(this.itemTranslations.entrySet());
         itemEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry<String, String> entry : itemEntries) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!key.equals(value) && !key.startsWith("_") && !key.isEmpty()) {
               String lowerResult = ((String)result).toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);

               while (index >= 0) {
                  boolean startOk = index == 0 || !Character.isLetterOrDigit(((String)result).charAt(index - 1));
                  int endIdx = index + key.length();
                  boolean endOk = endIdx >= ((String)result).length() || !Character.isLetterOrDigit(((String)result).charAt(endIdx));
                  if (startOk && endOk) {
                     result = ((String)result).substring(0, index) + value + ((String)result).substring(endIdx);
                     lowerResult = ((String)result).toLowerCase();
                     index = lowerResult.indexOf(lowerKey, index + value.length());
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         return processTranslationValue((String)result);
      } else {
         return text;
      }
   }

   public boolean hasCharacterInfoTranslation(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = COLOR_CODE_PATTERN.matcher(text).replaceAll("");
         String var3;
         return this.characterInfoTranslations.containsKey((var3 = this.stripWynncraftSymbols(stripped)).toLowerCase().trim())
            || this.characterInfoTranslations.containsKey(this.normalizeForMatching(var3));
      } else {
         return false;
      }
   }

   private String normalizeForMatching(String text) {
      if (text == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (Character.isHighSurrogate(c)) {
            if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
               i++;
            }
         } else if (!Character.isLowSurrogate(c) && (c < '\ue000' || c > '\uf8ff')) {
            sb.append(c);
         }
      }

      String cleaned = sb.toString();
      cleaned = cleaned.replaceAll("[✺✤❋✦❉✹❂✿★☆♦♣♠♥◆◇●○■□▲△▼▽◐◑◒◓✔✖✗✘]", "");
      cleaned = cleaned.replace('’', '\'');
      cleaned = cleaned.replace('‘', '\'');
      cleaned = cleaned.replace('ʼ', '\'');
      cleaned = cleaned.replace('′', '\'');
      cleaned = cleaned.replace('`', '\'');
      cleaned = cleaned.replace('“', '"');
      cleaned = cleaned.replace('”', '"');
      cleaned = cleaned.replace('—', '-');
      cleaned = cleaned.replace('–', '-');
      return cleaned.replaceAll("\\s+", " ").trim().toLowerCase();
   }

   private String normalizeApostrophes(String text) {
      return text == null
         ? ""
         : text.replace('’', '\'')
            .replace('‘', '\'')
            .replace('ʼ', '\'')
            .replace('′', '\'')
            .replace('`', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace('—', '-')
            .replace('–', '-');
   }

   private String normalizeMultilineKey(String text) {
      if (text == null) {
         return "";
      }

      String normalized = this.normalizeForMatching(text);
      return normalized.replaceAll("[.,!?;:]+$", "").trim();
   }

   public String translateDialogue(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = this.stripColorCodes(text).trim();
         String playerName = this.getPlayerName();
         String normalizedText = stripped;
         if (playerName != null && !playerName.isEmpty() && stripped.contains(playerName)) {
            normalizedText = stripped.replace(playerName, "{player}");
         }

         String exact;
         if ((exact = this.findDialogueTranslation(normalizedText)) != null) {
            String result = exact;
            if (playerName != null && result.contains("{player}")) {
               result = result.replace("{player}", playerName);
            }

            return processTranslationValue(result);
         } else {
            if (!normalizedText.equals(stripped) && (exact = this.findDialogueTranslation(stripped)) != null) {
               return processTranslationValue(exact);
            }

            for (Entry<String, String> entry : this.dialogueTranslations.entrySet()) {
               String origFull = entry.getKey();
               String transFull = entry.getValue();
               int index = origFull.indexOf(normalizedText);
               if (index < 0) {
                  index = origFull.indexOf(stripped);
               }

               if (index >= 0 && origFull.length() > stripped.length()) {
                  double startPercent = (double)index / origFull.length();
                  double endPercent = (double)(index + stripped.length()) / origFull.length();
                  int transStart = (int)Math.round(startPercent * transFull.length());
                  int transEnd = (int)Math.round(endPercent * transFull.length());
                  transEnd = Math.max(transStart, Math.min(transEnd, transFull.length()));
                  transStart = Math.max(0, Math.min(transStart, transFull.length() - 1));

                  while (transStart > 0 && transFull.charAt(transStart - 1) != ' ') {
                     transStart--;
                  }

                  while (transEnd < transFull.length() && transFull.charAt(transEnd) != ' ') {
                     transEnd++;
                  }

                  String result;
                  if ((transStart = Math.max(0, transStart)) < (transEnd = Math.min(transEnd, transFull.length()))
                     && !(result = transFull.substring(transStart, transEnd).trim()).isEmpty()) {
                     if (playerName != null && result.contains("{player}")) {
                        result = result.replace("{player}", playerName);
                     }

                     return processTranslationValue(result);
                  }
               }
            }

            return text;
         }
      } else {
         return text;
      }
   }

   private String tryWikiDialogueTranslation(String text, String questName) {
      return this.tryWikiDialogueTranslationInternal(text, questName, false);
   }

   public String tryWikiDialogueTranslationAndAdvance(String text, String questName) {
      return this.tryWikiDialogueTranslationInternal(text, questName, true);
   }

   public String tryWikiDialogueTranslationReadOnly(String text, String questName) {
      return this.tryWikiDialogueTranslationInternal(text, questName, false);
   }

   private String tryWikiDialogueTranslationInternal(String text, String questName, boolean advance) {
      WikiQuestData wikiData = this.wikiService.getCachedQuestData(questName);
      if (wikiData == null) {
         return null;
      }

      if (this.currentTrackedObjective != null && !this.currentTrackedObjective.isEmpty()) {
         QuestStage currentStage = wikiData.findStageByObjective(this.currentTrackedObjective);
         if (currentStage != null) {
            String stageKey = questName + "|" + currentStage.getStageNumber();
            if (!stageKey.equals(this.lastIndexedStage)) {
               this.lastIndexedStage = stageKey;
               this.stageDialogueIndex = -1;
               this.lastIndexedServerText = null;
            }

            if (advance) {
               this.advanceDialogueIndex(text);
            }

            List<DialogueEntry> rusDialogues = currentStage.getRussianDialogues();
            if (!rusDialogues.isEmpty() && this.stageDialogueIndex >= 0 && this.stageDialogueIndex < rusDialogues.size()) {
               String indexedTranslation = rusDialogues.get(this.stageDialogueIndex).text;
               if (indexedTranslation != null && !indexedTranslation.isEmpty()) {
                  return indexedTranslation;
               }
            }

            String stageTranslation = wikiData.findDialogueTranslationForStage(text, currentStage);
            if (stageTranslation != null) {
               return stageTranslation;
            }
         }
      }

      String translation = wikiData.findDialogueTranslation(text);
      return translation != null ? translation : null;
   }

   public void advanceDialogueIndex(String serverText) {
      if (serverText != null) {
         if (!serverText.equals(this.lastIndexedServerText)) {
            this.lastIndexedServerText = serverText;
            this.stageDialogueIndex++;
         }
      }
   }

   private String getPlayerName() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.player != null) {
            return mc.player.getName().getString();
         }
      } catch (Exception var2) {
      }

      return null;
   }

   public String translateItem(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = COLOR_CODE_PATTERN.matcher(text).replaceAll("");
         stripped = this.normalizeWynncraftString(stripped);
         stripped = this.decodePuaSymbols(stripped);
         String normalizedApostrophes = this.normalizeApostrophes(stripped);
         String translation = this.itemTranslations.get(stripped);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         if (!normalizedApostrophes.equals(stripped) && (translation = this.itemTranslations.get(normalizedApostrophes)) != null) {
            return processTranslationValue(translation);
         }

         String lowerKey = stripped.toLowerCase().trim();
         translation = this.itemTranslations.get(lowerKey);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         String normalizedLower = normalizedApostrophes.toLowerCase().trim();
         if (!normalizedLower.equals(lowerKey) && (translation = this.itemTranslations.get(normalizedLower)) != null) {
            return processTranslationValue(translation);
         }

         String normalized = this.normalizeForMatching(stripped);
         translation = this.itemTranslations.get(normalized);
         if (translation != null) {
            return processTranslationValue(translation);
         }

         String multilineKey = this.normalizeMultilineKey(stripped);
         if (!multilineKey.equals(normalized) && (translation = this.itemTranslations.get(multilineKey)) != null) {
            return processTranslationValue(translation);
         }

         String spacesNormalized = stripped.replaceAll("\\s+", " ").trim().toLowerCase();
         return !spacesNormalized.equals(lowerKey)
               && !spacesNormalized.equals(normalized)
               && (translation = this.itemTranslations.get(spacesNormalized)) != null
            ? processTranslationValue(translation)
            : null;
      } else {
         return null;
      }
   }

   public String translateItemPartial(String text) {
      if (text != null && !text.isEmpty()) {
         Object result = this.stripSurrogatePairs(text);
         result = this.normalizeWynncraftString((String)result);
         result = this.decodePuaSymbols((String)result);
         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(this.itemTranslations.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry entry : sortedEntries) {
            String key = (String)entry.getKey();
            String value = (String)entry.getValue();
            if (key.contains("{n}")) {
               String[] parts = key.split("\\{n\\}", -1);
               if (parts.length == 2) {
                  String before = this.escapeRegexWithFlexibleSpaces(parts[0]);
                  String after = this.escapeRegexWithFlexibleSpaces(parts[1]);
                  String regexKey = before + "\\s*([+-]?\\d+(?:/(?:\\d+s|\\*{3}))?%?\\*{0,2})" + after;

                  try {
                     Pattern pattern = Pattern.compile(regexKey, 2);
                     Matcher matcher = pattern.matcher((CharSequence)result);
                     StringBuffer sb = new StringBuffer();

                     while (matcher.find()) {
                        String number = matcher.group(1).trim();
                        String replacement = value.replace("{n}", number);
                        matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                     }

                     matcher.appendTail(sb);
                     result = sb.toString();
                  } catch (Exception var19) {
                  }
               }
            } else if (!key.equals(value) && !key.startsWith("_")) {
               boolean isExactMatchKey = key.startsWith(" ")
                  || key.startsWith("(")
                  || key.startsWith("[")
                  || key.endsWith(" ")
                  || key.endsWith(")")
                  || key.endsWith("]")
                  || key.contains("(")
                  || key.contains(")");
               String trimmedKey = key.startsWith(" ") ? key.substring(1) : null;
               String lowerResult = ((String)result).toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);
               if (index < 0 && trimmedKey != null && (index = lowerResult.indexOf(lowerKey = trimmedKey.toLowerCase())) >= 0 && value.startsWith(" ")) {
                  value = value.substring(1);
               }

               while (index >= 0) {
                  boolean shouldReplace;
                  if (isExactMatchKey) {
                     shouldReplace = true;
                  } else {
                     boolean startOk = index == 0 || !Character.isLetterOrDigit(((String)result).charAt(index - 1));
                     int endIdx = index + lowerKey.length();
                     boolean endOk = endIdx >= ((String)result).length() || !Character.isLetterOrDigit(((String)result).charAt(endIdx));
                     int colonIndex;
                     if (endOk
                        && key.endsWith(":")
                        && (colonIndex = index + lowerKey.length() - 1) < ((String)result).length()
                        && ((String)result).charAt(colonIndex) != ':') {
                        endOk = false;
                     }

                     shouldReplace = startOk && endOk;
                  }

                  int endIdx = index + lowerKey.length();
                  if (shouldReplace) {
                     result = ((String)result).substring(0, index) + value + ((String)result).substring(endIdx);
                     lowerResult = ((String)result).toLowerCase();
                     index = lowerResult.indexOf(lowerKey, index + value.length());
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         return processTranslationValue((String)result);
      } else {
         return text;
      }
   }

   public String translateItemTokenized(String text) {
      if (text != null && !text.isEmpty()) {
         Pattern TOKEN = Pattern.compile(
            "\\[\\d+\\.?\\d*%?\\]|[+\\-]?\\d+/\\d+|[+\\-]?\\d+\\.?\\d*%|[+\\-]?\\d+\\.?\\d*|[A-Za-z][A-Za-z'\\-]*:?|[^\\w\\s]+|\\s+"
         );
         Matcher m = TOKEN.matcher(text);
         List<String> tokens = new ArrayList<>();

         while (m.find()) {
            tokens.add(m.group());
         }

         Pattern NUMERIC = Pattern.compile("\\[\\d+\\.?\\d*%?\\]|[+\\-]?\\d+/\\d+|[+\\-]?\\d+\\.?\\d*%?|[+\\-]?\\d+");
         List<Entry<String, String>> sorted = new ArrayList<>(this.itemTranslations.entrySet());
         sorted.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
         boolean anyTranslated = false;
         StringBuilder result = new StringBuilder();
         int i = 0;

         while (i < tokens.size()) {
            String tok = tokens.get(i);
            if (!tok.isBlank() && !NUMERIC.matcher(tok).matches()) {
               boolean found = false;

               for (int len = tokens.size() - i; len >= 1; len--) {
                  StringBuilder phrase = new StringBuilder();

                  for (int j = i; j < i + len; j++) {
                     phrase.append(tokens.get(j));
                  }

                  String phraseStr = phrase.toString().trim();
                  if (phraseStr.isEmpty()) {
                     break;
                  }

                  String lower = phraseStr.toLowerCase();
                  String translation = null;

                  for (Entry<String, String> e : sorted) {
                     if (!e.getKey().startsWith("_") && !e.getKey().equals(e.getValue()) && e.getKey().toLowerCase().equals(lower)) {
                        translation = e.getValue();
                        break;
                     }
                  }

                  if (translation != null) {
                     result.append(translation);
                     anyTranslated = true;
                     i += len;
                     found = true;
                     break;
                  }
               }

               if (!found) {
                  result.append(tok);
                  i++;
               }
            } else {
               result.append(tok);
               i++;
            }
         }

         return anyTranslated ? result.toString() : null;
      } else {
         return null;
      }
   }

   public String translateSkill(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = COLOR_CODE_PATTERN.matcher(text).replaceAll("").replaceAll("\\s+", " ").trim();
         String classResult = this.classSkillManager.translate(stripped);
         return classResult != null ? classResult : null;
      } else {
         return null;
      }
   }

   public Map<String, String> findMultilineTranslations(String fullText) {
      HashMap<String, String> result = new HashMap<>();
      if (fullText != null && !fullText.isEmpty()) {
         String lowerFullText = fullText.toLowerCase();

         for (Entry<String, String> entry : this.itemTranslations.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("_") && key.length() >= 30 && !key.contains("{n}") && lowerFullText.contains(key.toLowerCase())) {
               result.put(key, processTranslationValue(entry.getValue()));
            }
         }

         for (Entry<String, String> entry : this.npcMenuTranslations.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("_")
               && key.length() >= 20
               && !key.contains("{n}")
               && lowerFullText.replaceAll("\\s+", " ").contains(key.toLowerCase().replaceAll("\\s+", " "))) {
               result.put(key, processTranslationValue(entry.getValue()));
            }
         }

         return result;
      } else {
         return result;
      }
   }

   public String translateSkillPartial(String text) {
      return text != null && !text.isEmpty() ? processTranslationValue(this.classSkillManager.translatePartial(text)) : text;
   }

   private String translateWithPattern(String text, String patternKey, String patternValue) {
      if (!patternKey.contains("{n}") && !patternKey.contains("{i}") && !patternKey.contains("{s}")) {
         return text;
      }

      String cleanText = text.replaceAll("§[0-9a-fklmnor]|§#[0-9a-fA-F]{6}", "");
      String cleanKey = patternKey.replaceAll("§[0-9a-fklmnor]|§#[0-9a-fA-F]{6}", "");
      String cleanValue = patternValue.replaceAll("§[0-9a-fklmnor]|§#[0-9a-fA-F]{6}", "");
      boolean consumeOpenBracket = !cleanKey.startsWith("(") && cleanValue.startsWith("(");
      boolean consumeCloseBracket = !cleanKey.endsWith(")") && cleanValue.endsWith(")");
      Object regexPattern = this.buildRegexFromPattern(cleanKey);
      if (consumeOpenBracket) {
         regexPattern = "\\( ?" + (String)regexPattern;
      }

      if (consumeCloseBracket) {
         regexPattern = (String)regexPattern + "\\)";
      }

      try {
         Pattern pattern = Pattern.compile((String)regexPattern, 2);
         Matcher cleanMatcher = pattern.matcher(cleanText);
         if (!cleanMatcher.find()) {
            return text;
         }

         int cleanStart = cleanMatcher.start();
         int cleanEnd = cleanMatcher.end();
         int origStart = this.convertCleanPosToOriginal(text, cleanStart);
         int origEnd = this.convertCleanPosToOriginal(text, cleanEnd);
         String prefix = text.substring(0, origStart);
         String iconPrefix = "";
         Pattern iconPattern = Pattern.compile("((?:§[0-9a-fklmnor])?[✔✖](?:§[0-9a-fklmnor])? ?)$");
         Matcher iconMatcher = iconPattern.matcher(prefix);
         if (iconMatcher.find()) {
            iconPrefix = iconMatcher.group(1);
            origStart -= iconPrefix.length();
         }

         String replacement = patternValue;
         List<String> placeholders = this.extractPlaceholders(patternKey);

         for (int i = 0; i < placeholders.size() && i < cleanMatcher.groupCount(); i++) {
            String placeholder = placeholders.get(i);
            String value = cleanMatcher.group(i + 1);
            if (value != null) {
               replacement = replacement.replaceFirst(Pattern.quote(placeholder), Matcher.quoteReplacement(value));
            }
         }

         return text.substring(0, origStart) + iconPrefix + replacement + text.substring(origEnd);
      } catch (Exception e) {
         return text;
      }
   }

   private List<String> extractPlaceholders(String pattern) {
      ArrayList<String> placeholders = new ArrayList<>();
      Matcher m = Pattern.compile("\\{[nis]\\}").matcher(pattern);

      while (m.find()) {
         placeholders.add(m.group());
      }

      return placeholders;
   }

   private String buildRegexFromPattern(String pattern) {
      StringBuilder result = new StringBuilder();
      String[] placeholders = new String[]{"{n}", "{i}", "{s}"};
      String[] groups = new String[]{"([+-]?\\d+(?:[.,]\\d+)?%?)", "([✔✖])", "(\\S+)"};
      int i = 0;

      while (i < pattern.length()) {
         boolean foundPlaceholder = false;

         for (int p = 0; p < placeholders.length; p++) {
            if (pattern.substring(i).startsWith(placeholders[p])) {
               result.append(groups[p]);
               i += placeholders[p].length();
               foundPlaceholder = true;
               break;
            }
         }

         if (!foundPlaceholder) {
            char c = pattern.charAt(i);
            if ("\\[](){}.*+?^$|".indexOf(c) >= 0) {
               result.append("\\");
            }

            result.append(c);
            i++;
         }
      }

      return result.toString();
   }

   private int convertCleanPosToOriginal(String original, int cleanPos) {
      int origPos = 0;
      int cleanCount = 0;

      while (origPos < original.length() && cleanCount < cleanPos) {
         if (original.charAt(origPos) == 167) {
            if (++origPos < original.length()) {
               char next = original.charAt(origPos);
               if (next == '#' && origPos + 6 < original.length()) {
                  origPos += 7;
               } else {
                  origPos++;
               }
            }
         } else {
            origPos++;
            cleanCount++;
         }
      }

      return origPos;
   }

   public String translateNpcMenuTitle(String menuId, String text) {
      if (menuId != null && text != null && !text.isEmpty()) {
         Map<String, String> menuMap = this.npcMenuTitleTranslations.get(menuId);
         return menuMap == null ? null : this.lookupInMap(menuMap, text);
      } else {
         return null;
      }
   }

   public String translateNpcMenuDesc(String menuId, String text) {
      if (menuId != null && text != null && !text.isEmpty()) {
         Map<String, String> menuMap = this.npcMenuDescTranslations.get(menuId);
         return menuMap == null ? null : this.lookupInMap(menuMap, text);
      } else {
         return null;
      }
   }

   public String translateNpcMenuDescPartial(String menuId, String text) {
      if (text != null && !text.isEmpty()) {
         Map<String, String> sourceMap;
         if (menuId != null) {
            Map<String, String> menuMap = this.npcMenuDescTranslations.get(menuId);
            sourceMap = menuMap != null && !menuMap.isEmpty() ? menuMap : this.npcMenuTranslations;
         } else {
            sourceMap = this.npcMenuTranslations;
         }

         if (sourceMap.isEmpty()) {
            return text;
         }

         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(sourceMap.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
         Object result = this.normalizeApostrophes(text);

         for (Entry<String, String> entry : sortedEntries) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!key.startsWith("_") && !key.equals(value) && key.contains("{n}")) {
               result = this.translateWithPattern((String)result, key, value);
            }
         }

         for (Entry<String, String> entry : sortedEntries) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!key.equals(value) && !key.startsWith("_") && !key.contains("{n}")) {
               boolean isExactMatchKey = key.startsWith(" ")
                  || key.startsWith("(")
                  || key.startsWith("[")
                  || key.endsWith(" ")
                  || key.endsWith(")")
                  || key.endsWith("]")
                  || key.contains("(")
                  || key.contains(")");
               String trimmedKey = key.startsWith(" ") ? key.substring(1) : null;
               String lowerResult = ((String)result).toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);
               if (index < 0 && trimmedKey != null) {
                  index = lowerResult.indexOf(lowerKey = trimmedKey.toLowerCase());
                  if (index >= 0 && value.startsWith(" ")) {
                     value = value.substring(1);
                  }
               }

               while (index >= 0) {
                  boolean shouldReplace;
                  if (isExactMatchKey) {
                     shouldReplace = true;
                  } else {
                     boolean startOk = index == 0 || !Character.isLetterOrDigit(((String)result).charAt(index - 1));
                     int endIdx = index + lowerKey.length();
                     boolean endOk = endIdx >= ((String)result).length() || !Character.isLetterOrDigit(((String)result).charAt(endIdx));
                     shouldReplace = startOk && endOk;
                  }

                  int endIdx = index + lowerKey.length();
                  if (shouldReplace) {
                     String replacementValue = value;
                     if (value.contains("{n}") && !key.contains("{n}")) {
                        String afterKey = ((String)result).substring(endIdx);
                        Pattern numPattern = Pattern.compile("^\\s*([+-]?[\\d,.']+[%]?(?:\\s*\\([^)]+\\))?)");
                        Matcher numMatcher = numPattern.matcher(afterKey);
                        if (numMatcher.find()) {
                           replacementValue = value.replace("{n}", numMatcher.group(1));
                           endIdx += numMatcher.end();
                        }
                     }

                     result = ((String)result).substring(0, index) + replacementValue + ((String)result).substring(endIdx);
                     lowerResult = ((String)result).toLowerCase();
                     index = lowerResult.indexOf(lowerKey, index + replacementValue.length());
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         return processTranslationValue((String)result);
      } else {
         return text;
      }
   }

   private String lookupInMap(Map<String, String> map, String text) {
      String stripped = this.stripColorCodes(text).trim();
      String normalized = this.normalizeApostrophes(stripped);
      String exact = map.get(stripped);
      if (exact != null) {
         return processTranslationValue(exact);
      }

      if (!normalized.equals(stripped)) {
         exact = map.get(normalized);
         if (exact != null) {
            return processTranslationValue(exact);
         }
      }

      String lower = stripped.toLowerCase();
      exact = map.get(lower);
      if (exact != null) {
         return processTranslationValue(exact);
      }

      String normalizedLower = normalized.toLowerCase();
      if (!normalizedLower.equals(lower)) {
         exact = map.get(normalizedLower);
         if (exact != null) {
            return processTranslationValue(exact);
         }
      }

      String fullyNorm = this.normalizeForMatching(stripped);
      if (!fullyNorm.equals(lower) && !fullyNorm.equals(normalizedLower)) {
         exact = map.get(fullyNorm);
         if (exact != null) {
            return processTranslationValue(exact);
         }
      }

      return null;
   }

   public String translateNpcMenu(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = this.stripColorCodes(text).trim();
         String normalizedStripped = this.normalizeApostrophes(stripped);
         String exact = this.npcMenuTranslations.get(stripped);
         if (exact != null) {
            return processTranslationValue(exact);
         }

         if (!normalizedStripped.equals(stripped) && (exact = this.npcMenuTranslations.get(normalizedStripped)) != null) {
            return processTranslationValue(exact);
         }

         String lowerStripped = stripped.toLowerCase();
         String lowerNormalizedStripped = normalizedStripped.toLowerCase();

         for (Entry<String, String> entry : this.npcMenuTranslations.entrySet()) {
            String lowerKey = entry.getKey().toLowerCase();
            if (lowerKey.equals(lowerStripped) || lowerKey.equals(lowerNormalizedStripped)) {
               return processTranslationValue(entry.getValue());
            }
         }

         String normalizedKey = this.normalizeForMatching(stripped);
         exact = this.npcMenuTranslations.get(normalizedKey);
         return exact != null ? processTranslationValue(exact) : null;
      } else {
         return null;
      }
   }

   public String translateNpcMenuPartial(String text) {
      if (text != null && !text.isEmpty()) {
         Object result = this.normalizeApostrophes(text);
         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(this.npcMenuTranslations.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry entry : sortedEntries) {
            String key = (String)entry.getKey();
            String value = (String)entry.getValue();
            if (!key.startsWith("_") && !key.equals(value) && key.contains("{n}")) {
               result = this.translateWithPattern((String)result, key, value);
            }
         }

         for (Entry entry : sortedEntries) {
            String key = (String)entry.getKey();
            String value;
            if (!key.equals(value = (String)entry.getValue()) && !key.startsWith("_") && !key.contains("{n}")) {
               boolean isExactMatchKey = key.startsWith(" ")
                  || key.startsWith("(")
                  || key.startsWith("[")
                  || key.endsWith(" ")
                  || key.endsWith(")")
                  || key.endsWith("]")
                  || key.contains("(")
                  || key.contains(")");
               String trimmedKey = key.startsWith(" ") ? key.substring(1) : null;
               String lowerResult = ((String)result).toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);
               if (index < 0 && trimmedKey != null && (index = lowerResult.indexOf(lowerKey = trimmedKey.toLowerCase())) >= 0 && value.startsWith(" ")) {
                  value = value.substring(1);
               }

               while (index >= 0) {
                  boolean shouldReplace;
                  if (isExactMatchKey) {
                     shouldReplace = true;
                  } else {
                     boolean startOk = index == 0 || !Character.isLetterOrDigit(((String)result).charAt(index - 1));
                     int endIdx = index + lowerKey.length();
                     boolean endOk = endIdx >= ((String)result).length() || !Character.isLetterOrDigit(((String)result).charAt(endIdx));
                     shouldReplace = startOk && endOk;
                  }

                  int endIdx = index + lowerKey.length();
                  if (shouldReplace) {
                     String replacementValue = value;
                     if (value.contains("{n}") && !key.contains("{n}")) {
                        String afterKey = ((String)result).substring(endIdx);
                        Pattern numPattern = Pattern.compile("^\\s*([+-]?[\\d,.']+[%]?(?:\\s*\\([^)]+\\))?)");
                        Matcher numMatcher = numPattern.matcher(afterKey);
                        if (numMatcher.find()) {
                           String capturedNumber = numMatcher.group(1);
                           replacementValue = value.replace("{n}", capturedNumber);
                           endIdx += numMatcher.end();
                        }
                     }

                     result = ((String)result).substring(0, index) + replacementValue + ((String)result).substring(endIdx);
                     lowerResult = ((String)result).toLowerCase();
                     index = lowerResult.indexOf(lowerKey, index + replacementValue.length());
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         return processTranslationValue((String)result);
      } else {
         return text;
      }
   }

   private void createExampleFiles() {
      Path itemsPath = this.translationsPath.resolve("items.json");
      if (!Files.exists(itemsPath)) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/items.json", itemsPath);
      }

      Path questsPath;
      if (!Files.exists(questsPath = this.translationsPath.resolve("quests.json"))) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/quests.json", questsPath);
      }

      Path dialoguesPath;
      if (!Files.exists(dialoguesPath = this.translationsPath.resolve("phrases.json"))) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/phrases.json", dialoguesPath);
      }

      Path npcMenusPath;
      if (!Files.exists(npcMenusPath = this.translationsPath.resolve("npc_menus.json"))) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/npc_menus.json", npcMenusPath);
      }

      Path characterInfoPath;
      if (!Files.exists(characterInfoPath = this.translationsPath.resolve("character_info.json"))) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/character_info.json", characterInfoPath);
      }

      Path locationsPath;
      if (!Files.exists(locationsPath = this.translationsPath.resolve("locations.json"))) {
         this.copyResourceToFile("/assets/wynncraft_translator/lang/ru/locations.json", locationsPath);
      }
   }

   private void loadPhrasesFile() {
      int count = 0;
      count += this.loadPhrasesFromResource("/assets/wynncraft_translator/lang/ru/phrases.json");
      Path filePath = this.translationsPath.resolve("phrases.json");
      if (Files.exists(filePath)) {
         count += this.loadPhrasesFromFile(filePath);
      }
   }

   private int loadPhrasesFromResource(String resourcePath) {
      try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
         if (is == null) {
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parsePhrasesJson(reader, "resource: " + resourcePath);
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load dialogues from resource {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadPhrasesFromFile(Path filePath) {
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parsePhrasesJson(reader, "file: " + filePath);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load phrases.json from {}: {}", filePath, e.getMessage());
         return 0;
      }
   }

   private int parsePhrasesJson(Reader reader, String source) {
      JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
      if (root == null) {
         return 0;
      }

      int count = 0;
      if (root.has("dialogues") && root.get("dialogues").isJsonObject()) {
         JsonObject dialogues = root.getAsJsonObject("dialogues");

         for (Entry entry : dialogues.entrySet()) {
            if (((JsonElement)entry.getValue()).isJsonPrimitive()) {
               String key = (String)entry.getKey();
               Object value = ((JsonElement)entry.getValue()).getAsString();
               this.addDialogueTranslation(key, (String)value);
               count++;
            }
         }
      }

      if (root.has("quests") && root.get("quests").isJsonObject()) {
         JsonObject quests = root.getAsJsonObject("quests");

         for (Entry questEntry : quests.entrySet()) {
            if (((JsonElement)questEntry.getValue()).isJsonObject()) {
               JsonObject questDialogues = ((JsonElement)questEntry.getValue()).getAsJsonObject();

               for (Entry dialogueEntry : questDialogues.entrySet()) {
                  if (((JsonElement)dialogueEntry.getValue()).isJsonPrimitive()) {
                     String key2 = (String)dialogueEntry.getKey();
                     String value2 = ((JsonElement)dialogueEntry.getValue()).getAsString();
                     this.addDialogueTranslation(key2, value2);
                     count++;
                  }
               }
            }
         }
      }

      if (root.has("ui_messages") && root.get("ui_messages").isJsonObject()) {
         JsonObject uiMessages = root.getAsJsonObject("ui_messages");

         for (Entry entry : uiMessages.entrySet()) {
            if (((JsonElement)entry.getValue()).isJsonPrimitive()) {
               String key = (String)entry.getKey();
               Object value = ((JsonElement)entry.getValue()).getAsString();
               if (key.length() >= 8 || key.endsWith(":")) {
                  this.uniqueAllKeys.add(key);
                  this.allTranslations.put(key, (String)value);
                  count++;
               }
            }
         }
      }

      return count;
   }

   private void saveJsonFile(Path path, JsonObject data) {
      try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
         this.gson.toJson(data, writer);
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to save " + path.getFileName(), e);
      }
   }

   private void showErrorToPlayer(String message) {
      try {
         Minecraft client = Minecraft.getInstance();
         if (client != null && client.player != null) {
            client.player.displayClientMessage(Component.literal("§c[WynncraftTranslator] " + message), false);
         }
      } catch (Exception var3) {
      }
   }

   public void reloadTranslations() {
      this.allTranslations.clear();
      this.dialogueTranslations.clear();
      this.questTrackerTranslations.clear();
      this.npcMenuTranslations.clear();
      this.npcMenuTitleTranslations.clear();
      this.npcMenuDescTranslations.clear();
      this.itemTranslations.clear();
      this.loadTranslations();
      this.classSkillManager.forceReload();
   }

   public int getTranslationCount() {
      return this.uniqueAllKeys.size()
         + this.uniqueDialogueKeys.size()
         + this.uniqueQuestKeys.size()
         + this.uniqueNpcMenuKeys.size()
         + this.uniqueItemKeys.size()
         + this.uniqueCharInfoKeys.size();
   }

   public String getDetailedTranslationCounts() {
      return String.format(
         "UI=%d, dialogues=%d, quests=%d, items=%d, npcMenus=%d, charInfo=%d",
         this.uniqueAllKeys.size(),
         this.uniqueDialogueKeys.size(),
         this.uniqueQuestKeys.size(),
         this.uniqueItemKeys.size(),
         this.uniqueNpcMenuKeys.size(),
         this.uniqueCharInfoKeys.size()
      );
   }

   public String translate(String text) {
      if (text == null || text.isEmpty()) {
         return text;
      }

      if (this.looksLikeChatOrUsername(text)) {
         return text;
      }

      String stripped = this.stripColorCodes(text);
      String exact = this.findTranslation(stripped);
      return exact != null ? exact : this.tryPartialTranslation(stripped);
   }

   private String findDialogueTranslation(String text) {
      if (text == null) {
         return null;
      }

      String normalized = this.normalizeApostrophes(text);
      String exact = this.dialogueTranslations.get(normalized);
      if (exact != null) {
         return exact;
      }

      exact = this.dialogueTranslations.get(text);
      if (exact != null) {
         return exact;
      }

      String lowerNormalized = normalized.toLowerCase();

      for (Entry<String, String> entry : this.dialogueTranslations.entrySet()) {
         String normalizedKey = this.normalizeApostrophes(entry.getKey());
         if (normalizedKey.equalsIgnoreCase(normalized) || entry.getKey().equalsIgnoreCase(normalized)) {
            return entry.getValue();
         }
      }

      String trimmed = normalized.trim();
      exact = this.dialogueTranslations.get(trimmed);
      return exact != null ? exact : null;
   }

   public String findDialogueByPrefix(String partialText) {
      if (partialText != null && partialText.length() >= 5) {
         String normalized = this.normalizeApostrophes(partialText);
         String lowerNormalized = normalized.toLowerCase();

         for (Entry<String, String> entry : this.dialogueTranslations.entrySet()) {
            String key = entry.getKey();
            String normalizedKey = this.normalizeApostrophes(key);
            if (normalizedKey.toLowerCase().startsWith(lowerNormalized) || key.toLowerCase().startsWith(lowerNormalized)) {
               return entry.getValue();
            }

            if (lowerNormalized.startsWith(normalizedKey.toLowerCase())) {
               return entry.getValue();
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public String getQuestTitle(String questName) {
      if (questName == null) {
         return null;
      }

      String normalizedQuestName = this.normalizeApostrophes(questName);
      String exact = this.questTrackerTranslations.get(questName);
      if (exact != null) {
         return processTranslationValue(exact);
      }

      if (!normalizedQuestName.equals(questName) && (exact = this.questTrackerTranslations.get(normalizedQuestName)) != null) {
         return processTranslationValue(exact);
      }

      String lowerQuestName = questName.toLowerCase();
      String lowerNormalizedQuestName = normalizedQuestName.toLowerCase();

      for (Entry<String, String> entry : this.questTrackerTranslations.entrySet()) {
         String lowerKey = entry.getKey().toLowerCase();
         if (lowerKey.equals(lowerQuestName) || lowerKey.equals(lowerNormalizedQuestName)) {
            return processTranslationValue(entry.getValue());
         }
      }

      return null;
   }

   private String findTranslation(String text) {
      String exact = this.allTranslations.get(text);
      if (exact != null) {
         return exact;
      }

      for (Entry<String, String> entry : this.allTranslations.entrySet()) {
         if (entry.getKey().equalsIgnoreCase(text)) {
            return entry.getValue();
         }
      }

      String trimmed = text.trim();
      exact = this.allTranslations.get(trimmed);
      return exact != null ? exact : null;
   }

   private String tryPartialTranslation(String text) {
      if (this.looksLikeChatOrUsername(text)) {
         return text;
      }

      String result = text;

      for (Entry<String, String> entry : this.allTranslations
         .entrySet()
         .stream()
         .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()))
         .toList()) {
         String key = entry.getKey();
         String value;
         if (!key.equals(value = entry.getValue())
            && (key.length() >= 8 || key.endsWith(":"))
            && !this.isCommonEnglishWord(key.toLowerCase())
            && this.containsWholePhrase(result, key)) {
            result = this.replaceWholePhrase(result, key, value);
         }
      }

      return result;
   }

   private boolean isCommonEnglishWord(String word) {
      return switch (word) {
         case "at", "to", "in", "on", "of", "the", "a", "an", "is", "it", "be", "are", "was", "were", "been", "being", "and", "or", "but", "not", "no", "yes", "for", "with", "from", "by", "as", "this", "that", "have", "has", "had", "do", "does", "did", "will", "would", "could", "should", "may", "might", "you", "your", "me", "my", "he", "she", "we", "they", "his", "her", "its", "our", "their" -> true;
         default -> false;
      };
   }

   private boolean containsWholePhrase(String text, String phrase) {
      String lowerText = text.toLowerCase();
      String lowerPhrase;
      if (!lowerText.contains(lowerPhrase = phrase.toLowerCase())) {
         return false;
      }

      for (int idx = lowerText.indexOf(lowerPhrase); idx >= 0; idx = lowerText.indexOf(lowerPhrase, idx + 1)) {
         boolean startOk = idx == 0 || !Character.isLetterOrDigit(text.charAt(idx - 1));
         int endIdx = idx + phrase.length();
         boolean endOk = endIdx >= text.length() || !Character.isLetterOrDigit(text.charAt(endIdx));
         if (startOk && endOk) {
            return true;
         }
      }

      return false;
   }

   private String replaceWholePhrase(String text, String oldPhrase, String newPhrase) {
      StringBuilder result = new StringBuilder();
      String lowerText = text.toLowerCase();
      String lowerPhrase = oldPhrase.toLowerCase();
      int lastEnd = 0;
      int idx = lowerText.indexOf(lowerPhrase);

      while (idx >= 0) {
         boolean startOk = idx == 0 || !Character.isLetterOrDigit(text.charAt(idx - 1));
         int endIdx = idx + oldPhrase.length();
         boolean endOk = endIdx >= text.length() || !Character.isLetterOrDigit(text.charAt(endIdx));
         if (startOk && endOk) {
            result.append(text.substring(lastEnd, idx));
            result.append(newPhrase);
            lastEnd = endIdx;
            idx = lowerText.indexOf(lowerPhrase, lastEnd);
         } else {
            idx = lowerText.indexOf(lowerPhrase, idx + 1);
         }
      }

      result.append(text.substring(lastEnd));
      return result.toString();
   }

   public String stripColorCodes(String text) {
      return text == null ? null : COLOR_CODE_PATTERN.matcher(text).replaceAll("");
   }

   public String normalizeWynncraftString(String text) {
      return text != null && !text.isEmpty() ? text.replace("ÀÀÀ", " ").replace("À", "").replace("֎", "").replace("'", "'") : text;
   }

   public String decodePuaSymbols(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         boolean anyDecoded = false;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            Character decoded = PUA_TO_ASCII.get(c);
            if (decoded != null && decoded >= ' ' && decoded < 127) {
               sb.append(decoded);
               anyDecoded = true;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               int offset1 = c - '\ue000';
               if (offset1 >= 32 && offset1 < 127) {
                  sb.append((char)offset1);
                  anyDecoded = true;
               } else {
                  int offset2 = c - '\ue020' + 32;
                  if (offset2 >= 32 && offset2 < 127) {
                     sb.append((char)offset2);
                     anyDecoded = true;
                  } else if (c >= '\ue061' && c <= '\ue07a') {
                     sb.append((char)(97 + (c - '\ue061')));
                     anyDecoded = true;
                  } else if (c >= '\ue041' && c <= '\ue05a') {
                     sb.append((char)(65 + (c - '\ue041')));
                     anyDecoded = true;
                  } else if (c >= '\ue030' && c <= '\ue039') {
                     sb.append((char)(48 + (c - '\ue030')));
                     anyDecoded = true;
                  }
               }
            } else {
               sb.append(c);
            }
         }

         if (anyDecoded) {
         }

         return sb.toString();
      } else {
         return text;
      }
   }

   public String stripSurrogatePairs(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               char nextChar = text.charAt(i + 1);
               if ((nextChar == 'x' || nextChar == 'X') && i + 13 < text.length()) {
                  sb.append(text, i, i + 14);
                  i += 14;
                  continue;
               }

               if (nextChar >= '0' && nextChar <= '9'
                  || nextChar >= 'a' && nextChar <= 'f'
                  || nextChar >= 'A' && nextChar <= 'F'
                  || nextChar >= 'k' && nextChar <= 'o'
                  || nextChar >= 'K' && nextChar <= 'O'
                  || nextChar == 'r'
                  || nextChar == 'R') {
                  sb.append(c);
                  sb.append(nextChar);
                  i += 2;
                  continue;
               }
            }

            if (Character.isHighSurrogate(c)) {
               if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                  i += 2;
               } else {
                  i++;
               }
            } else if (Character.isLowSurrogate(c)) {
               i++;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               i++;
            } else {
               sb.append(c);
               i++;
            }
         }

         return sb.toString().replaceAll("\\s+", " ").trim();
      } else {
         return text;
      }
   }

   public String stripWynncraftSymbols(String text) {
      if (text == null) {
         return null;
      }

      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         int codePoint = text.codePointAt(i);
         if (codePoint >= 57344 && codePoint <= 63743 || codePoint >= 983040 && codePoint <= 1048573 || codePoint >= 1048576 && codePoint <= 1114109) {
            if (Character.isSupplementaryCodePoint(codePoint)) {
               i++;
            }
         } else if (c != 192 && c != 167) {
            sb.append(c);
         }
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }

   public String getTranslationOnly(String text) {
      if (text != null && !text.isEmpty()) {
         String cleaned = this.stripColorCodes(text);
         String var3;
         return (var3 = this.stripWynncraftSymbols(cleaned)).isEmpty() ? null : this.findTranslation(var3);
      } else {
         return null;
      }
   }

   public String getDialogueTranslationOnly(String text) {
      if (text != null && !text.isEmpty()) {
         String cleaned = this.stripColorCodes(text);
         if ((cleaned = this.stripWynncraftSymbols(cleaned)).isEmpty()) {
            return null;
         }

         String local = this.findDialogueTranslation(cleaned);
         return local != null ? local : null;
      } else {
         return null;
      }
   }

   public String translateQuestTracker(String text) {
      if (text == null || text.isEmpty()) {
         return text;
      }

      if (this.looksLikeChatOrUsername(text)) {
         return text;
      }

      String cached = this.questTranslationCache.get(text);
      if (cached != null) {
         return cached;
      }

      boolean debugMode = WynncraftTranslatorClient.getInstance() != null && WynncraftTranslatorClient.getInstance().getConfigManager().getConfig().debugMode;
      if (this.currentTrackedQuest != null && !this.currentTrackedQuest.isEmpty()) {
         String wikiTranslation = this.tryWikiTranslation(text, this.currentTrackedQuest, debugMode);
         if (wikiTranslation != null && !wikiTranslation.equals(text)) {
            if (this.questTranslationCache.size() < 1000) {
               this.questTranslationCache.put(text, wikiTranslation);
            }

            return wikiTranslation;
         }
      }

      String result = this.translateQuestTrackerInternal(text, debugMode);
      if (this.questTranslationCache.size() < 1000) {
         this.questTranslationCache.put(text, result);
      }

      return result;
   }

   private String tryWikiTranslation(String text, String questName, boolean debugMode) {
      WikiQuestData wikiData = this.wikiService.getCachedQuestData(questName);
      if (wikiData == null) {
         if (!this.wikiService.hasWikiTranslation(questName)) {
            this.wikiService.fetchQuestTranslationAsync(questName);
         }

         return null;
      } else {
         String translation = wikiData.findTrackerTaskTranslation(text);
         if (translation != null) {
            if (debugMode) {
            }

            return translation;
         } else {
            return null;
         }
      }
   }

   public String resolveEnglishQuestName(String questName) {
      if (questName != null && !questName.isEmpty()) {
         String en = this.ruToEnQuestName.get(questName.toLowerCase().trim());
         return en != null ? en : questName;
      } else {
         return questName;
      }
   }

   public void setCurrentTrackedQuest(String questName) {
      questName = this.resolveEnglishQuestName(questName);
      if (questName != null && !questName.isEmpty()) {
         if (!questName.equals(this.currentTrackedQuest)) {
            this.currentTrackedQuest = questName;
            this.currentTrackedObjective = null;
            this.stageDialogueIndex = -1;
            this.lastIndexedStage = null;
            this.questTranslationCache.clear();
            this.wikiService.fetchQuestTranslationAsync(questName);
         }
      } else {
         this.currentTrackedQuest = null;
         this.currentTrackedObjective = null;
      }
   }

   public void setCurrentTrackedObjective(String objective) {
      if (objective != null && !objective.trim().isEmpty()) {
         String trimmed = objective.trim();
         if (!trimmed.equals(this.currentTrackedObjective)) {
            this.currentTrackedObjective = trimmed;
         }
      }
   }

   public String getCurrentTrackedQuest() {
      return this.currentTrackedQuest;
   }

   public String getCurrentTrackedObjective() {
      return this.currentTrackedObjective;
   }

   public WikiTranslationService getWikiService() {
      return this.wikiService;
   }

   public String getNpcWikiTranslation(String npcName, String englishText) {
      if (englishText != null && !englishText.isEmpty()) {
         String cleaned = NpcDialogueRenderer.normalizeDialogue(englishText);
         String local = this.findDialogueTranslation(cleaned);
         return local != null && !local.equals(cleaned) ? local : null;
      } else {
         return null;
      }
   }

   private String translateQuestTrackerInternal(String text, boolean debugMode) {
      if (debugMode) {
         Object apostropheInfo = "";
         if (text.contains("'") || text.contains("’") || text.contains("‘")) {
            apostropheInfo = " [apostrophes: ";

            for (char c : text.toCharArray()) {
               if (c == '\'' || c == 8217 || c == 8216 || c == 700 || c == 8242) {
                  apostropheInfo = (String)apostropheInfo + "U+" + String.format("%04X", Integer.valueOf(c)) + " ";
               }
            }

            apostropheInfo = (String)apostropheInfo + "]";
         }
      }

      Matcher matcher = COORD_EXTRACT_PATTERN.matcher(text);
      Object coordsOnly = "";
      Object textWithoutCoords = text;
      if (matcher.find()) {
         coordsOnly = "[" + matcher.group(2) + ", " + matcher.group(3) + ", " + matcher.group(4) + "]";
         String beforeCoords = text.substring(0, matcher.start()).trim();
         String afterCoords = text.substring(matcher.end()).trim();
         if (beforeCoords.toLowerCase().endsWith(" at")) {
            beforeCoords = beforeCoords.substring(0, beforeCoords.length() - 3).trim();
         }

         textWithoutCoords = !afterCoords.isEmpty() ? beforeCoords + " " + afterCoords : beforeCoords;
         textWithoutCoords = ((String)textWithoutCoords).replaceAll("\\s+", " ").trim();
      }

      String normalizedText = this.normalizeApostrophes(text);
      String normalizedWithoutCoords = this.normalizeApostrophes((String)textWithoutCoords);
      ArrayList<Object> searchVariants = new ArrayList<>();
      searchVariants.add(text);
      if (!normalizedText.equals(text)) {
         searchVariants.add(normalizedText);
      }

      if (!((String)textWithoutCoords).equals(text)) {
         searchVariants.add(textWithoutCoords);
         if (!normalizedWithoutCoords.equals(textWithoutCoords)) {
            searchVariants.add(normalizedWithoutCoords);
         }

         searchVariants.add((String)textWithoutCoords + " at");
         if (!normalizedWithoutCoords.equals(textWithoutCoords)) {
            searchVariants.add(normalizedWithoutCoords + " at");
         }

         int toIndex;
         if ((toIndex = ((String)textWithoutCoords).toLowerCase().indexOf(" to ")) > 0) {
            String withAtInMiddle = ((String)textWithoutCoords).substring(0, toIndex) + " at" + ((String)textWithoutCoords).substring(toIndex);
            searchVariants.add(withAtInMiddle);
            int n;
            if (!normalizedWithoutCoords.equals(textWithoutCoords) && (n = normalizedWithoutCoords.toLowerCase().indexOf(" to ")) > 0) {
               String normWithAtInMiddle = normalizedWithoutCoords.substring(0, n) + " at" + normalizedWithoutCoords.substring(n);
               searchVariants.add(normWithAtInMiddle);
            }
         }
      }

      int currentSize = searchVariants.size();

      for (int i = 0; i < currentSize; i++) {
         String string = (String)searchVariants.get(i);
         if (!string.endsWith(".")) {
            searchVariants.add(string + ".");
         }
      }

      for (int var19 = searchVariants.size() - 1; var19 >= 0; var19--) {
         String string = (String)searchVariants.get(var19);
         String withoutDot;
         if (string.endsWith(".") && !searchVariants.contains(withoutDot = string.substring(0, string.length() - 1).trim())) {
            searchVariants.add(withoutDot);
         }
      }

      for (Object obj : searchVariants) {
         String string = (String)obj;
         String exactMatch = this.questTrackerTranslations.get(string);
         if (exactMatch != null) {
            String translated = processTranslationValue(exactMatch);
            if (!((String)coordsOnly).isEmpty() && !string.equals(text) && !string.equals(normalizedText)) {
               return translated + " " + (String)coordsOnly;
            }

            return translated;
         }
      }

      for (Object obj2 : searchVariants) {
         String string = (String)obj2;
         String lowerSearchText = string.toLowerCase();

         for (Entry<String, String> entry : this.questTrackerTranslations.entrySet()) {
            String lowerKey = entry.getKey().toLowerCase();
            if (lowerKey.equals(lowerSearchText)) {
               String translated = processTranslationValue(entry.getValue());
               if (!((String)coordsOnly).isEmpty() && !string.equals(text) && !string.equals(normalizedText)) {
                  return translated + " " + (String)coordsOnly;
               }

               return translated;
            }
         }
      }

      if (this.hasCoordsPatterns && text.contains("[")) {
         for (Entry entry : this.coordsPatternsCache.entrySet()) {
            Pattern pattern = (Pattern)entry.getKey();
            if (pattern.matcher(text).matches()) {
               return this.buildCoordsTranslation((String)entry.getValue(), text, (String)coordsOnly);
            }

            if (!normalizedText.equals(text) && pattern.matcher(normalizedText).matches()) {
               return this.buildCoordsTranslation((String)entry.getValue(), text, (String)coordsOnly);
            }
         }
      }

      return text;
   }

   private String buildCoordsTranslation(String translationTemplate, String originalText, String coordsOnly) {
      String translated = processTranslationValue(translationTemplate);
      String extractedCoords = coordsOnly;
      Matcher extractMatcher;
      if (extractedCoords.isEmpty() && (extractMatcher = COORDS_ONLY_PATTERN.matcher(originalText)).find()) {
         extractedCoords = "[" + extractMatcher.group(1) + ", " + extractMatcher.group(2) + ", " + extractMatcher.group(3) + "]";
      }

      if (translated.contains("{coords}")) {
         translated = translated.replace("{coords}", extractedCoords);
      } else if (!extractedCoords.isEmpty()) {
         translated = translated + " " + extractedCoords;
      }

      return translated;
   }

   public void clearQuestTranslationCache() {
      this.questTranslationCache.clear();
   }

   private boolean looksLikeChatOrUsername(String text) {
      if (text != null && !text.isEmpty()) {
         if (text.length() < 5) {
            return true;
         } else {
            String lower;
            if (!text.contains(" ")
               && (text.contains("_") || text.matches(".*\\d+.*"))
               && !(lower = text.toLowerCase()).contains("quest")
               && !lower.contains("talk")
               && !lower.contains("find")
               && !lower.contains("enter")
               && !lower.contains("defeat")
               && !lower.contains("kill")) {
               return true;
            } else {
               String beforeColon;
               if (text.contains(":")
                  && !text.toLowerCase().matches(".*(?:quest|mini-quest|cave|discovery).*:.*")
                  && (beforeColon = text.substring(0, text.indexOf(58))).length() <= 25
                  && !beforeColon.contains("  ")) {
                  return true;
               } else if (text.contains("[") && text.indexOf("]") < text.indexOf(" ") && text.indexOf("]") < 15) {
                  return true;
               } else {
                  return !text.toLowerCase().contains("congratulations") && !text.toLowerCase().contains("reached") && !text.toLowerCase().contains("level")
                     ? text.matches(".*\\d+[kK]?❤.*")
                        || text.contains("Dam")
                        || text.contains("Def")
                        || text.contains("Weak")
                        || text.contains("XP")
                        || text.contains("Lv.")
                     : true;
               }
            }
         }
      } else {
         return false;
      }
   }

   public String translateQuestTrackerWithColors(String textWithColors) {
      if (textWithColors != null && !textWithColors.isEmpty()) {
         String leadingColorCode = this.extractLeadingColorCode(textWithColors);
         String stripped = this.stripColorCodes(textWithColors);
         if (stripped.equals(textWithColors)) {
            return this.translateQuestTracker(textWithColors);
         } else {
            String translated = this.translateQuestTracker(stripped);
            if (translated.equals(stripped)) {
               return textWithColors;
            } else {
               return leadingColorCode != null && !leadingColorCode.isEmpty() ? leadingColorCode + translated : translated;
            }
         }
      } else {
         return textWithColors;
      }
   }

   private String extractLeadingColorCode(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder colorCodes = new StringBuilder();
         int pos = 0;

         char c;
         while (pos < text.length() && ((c = text.charAt(pos)) == 167 || c == 167) && pos + 1 < text.length()) {
            char next = text.charAt(pos + 1);
            if ((next == 'x' || next == 'X') && pos + 13 < text.length()) {
               colorCodes.append(text.substring(pos, pos + 14));
               pos += 14;
            } else {
               colorCodes.append(text.substring(pos, pos + 2));
               pos += 2;
            }
         }

         return colorCodes.length() > 0 ? colorCodes.toString() : null;
      } else {
         return null;
      }
   }

   private int findOriginalIndex(String textWithColors, int strippedIndex) {
      int originalPos = 0;
      int strippedPos = 0;

      while (originalPos < textWithColors.length() && strippedPos < strippedIndex) {
         char c = textWithColors.charAt(originalPos);
         if ((c == 167 || c == 167) && originalPos + 1 < textWithColors.length()) {
            char next = textWithColors.charAt(originalPos + 1);
            if ((next == 'x' || next == 'X') && originalPos + 13 < textWithColors.length()) {
               originalPos += 14;
            } else {
               originalPos += 2;
            }
         } else {
            originalPos++;
            strippedPos++;
         }
      }

      return originalPos;
   }

   public String translatePartial(String text) {
      if (text != null && !text.isEmpty()) {
         if (this.looksLikeChatOrUsername(text)) {
            return text;
         }

         String result = text;
         ArrayList<Entry<String, String>> sortedEntries = new ArrayList<>(this.allTranslations.entrySet());
         sortedEntries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

         for (Entry<String, String> entry : sortedEntries) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!key.equals(value)
               && (!key.isEmpty() && !value.isEmpty() && key.length() >= 8 || key.endsWith(":"))
               && !this.isCommonEnglishWord(key.toLowerCase())) {
               String lowerResult = result.toLowerCase();
               String lowerKey = key.toLowerCase();
               int index = lowerResult.indexOf(lowerKey);

               while (index >= 0) {
                  boolean startOk = index == 0 || !Character.isLetterOrDigit(result.charAt(index - 1));
                  int endIdx = index + key.length();
                  boolean endOk = endIdx >= result.length() || !Character.isLetterOrDigit(result.charAt(endIdx));
                  if (startOk && endOk) {
                     String before = result.substring(0, index);
                     String after = result.substring(index + key.length());
                     result = before + processTranslationValue(value) + after;
                     lowerResult = result.toLowerCase();
                     int searchFrom = index + value.length();
                     if (searchFrom >= lowerResult.length()) {
                        break;
                     }

                     index = lowerResult.indexOf(lowerKey, searchFrom);
                  } else {
                     index = lowerResult.indexOf(lowerKey, index + 1);
                  }
               }
            }
         }

         return result;
      } else {
         return text;
      }
   }

   private void addBuiltInTranslationIfMissing(String key, String translation) {
      if (!this.questTrackerTranslations.containsKey(key)) {
         this.questTrackerTranslations.put(key, translation);
      }
   }

   public void logAllTranslations() {
      for (Entry var2 : this.allTranslations.entrySet()) {
         ;
      }
   }

   public static String convertHexColors(String text) {
      if (text != null && !text.isEmpty()) {
         Matcher matcher = HEX_COLOR_PATTERN.matcher(text);
         StringBuffer result = new StringBuffer();

         while (matcher.find()) {
            String hex = matcher.group(2);
            StringBuilder mcColor = new StringBuilder("§x");

            for (char c : hex.toCharArray()) {
               mcColor.append("§").append(Character.toLowerCase(c));
            }

            matcher.appendReplacement(result, mcColor.toString());
         }

         matcher.appendTail(result);
         return result.toString();
      } else {
         return text;
      }
   }

   public static String processTranslationValue(String translation) {
      return translation == null ? null : convertHexColors(translation);
   }

   private void copyResourceToFile(String resourcePath, Path targetPath) {
      try {
         label83: {
            try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
               if (is != null) {
                  Files.createDirectories(targetPath.getParent());

                  try (OutputStream os = Files.newOutputStream(targetPath)) {
                     byte[] buffer = new byte[8192];

                     int bytesRead;
                     while ((bytesRead = is.read(buffer)) != -1) {
                        os.write(buffer, 0, bytesRead);
                     }
                     break label83;
                  }
               }
            }

            return;
         }
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to copy resource {} to {}: {}", new Object[]{resourcePath, targetPath, e.getMessage()});
      }
   }

   private void createDefaultNpcMenusFile(Path filePath) {
      String defaultContent = "{\n    \"_comment\": \"Переводы для NPC меню Wynncraft (Item Identifier, Blacksmith, Trade Market и т.д.)\",\n    \"_format\": \"Формат: 'Английский текст': 'Русский перевод'\",\n    \"_unicode_info\": \"Wynncraft использует специальные Unicode символы в заголовках меню\",\n\n    \"Item Identifier\": {\n        \"_unicode_pattern\": \"\\\\uDAFF\\\\uDFF8\\\\uE018\",\n        \"_comment_multiline\": \"Многострочные тексты записывайте в одну строку через пробел\",\n        \"Add items to identify\": \"Добавьте предметы для идентификации\",\n        \"Add items to identify Click on items in your inventory to add them to be identified\": \"Добавьте предметы для идентификации. Нажмите на предметы в инвентаре, чтобы добавить их для идентификации.\",\n        \"Click on items in your inventory to add them to be identified\": \"Нажмите на предметы в инвентаре, чтобы добавить их для идентификации\",\n        \"inventory\": \"инвентарь\",\n        \"Click an item to identify it\": \"Нажмите на предмет, чтобы идентифицировать его\",\n        \"Identify\": \"Иденти��ицировать\",\n        \"Identified\": \"Идентифицирован\",\n        \"Unidentified\": \"Неиден��ифицирован\",\n        \"Cost\": \"Стоимость\",\n        \"Level\": \"Уровень\",\n        \"Lv.\": \"Ур.\",\n        \"Required Level\": \"Требуемый уровень\",\n        \"Click to identify\": \"Нажмите для идентификации\",\n        \"This item needs to be identified\": \"Этот предмет нужно идентифицировать\",\n        \"Item successfully identified!\": \"Предмет успешно идентифицирован!\",\n        \"Not enough emeralds\": \"Недостаточно изумрудов\",\n        \"Identification Cost\": \"Стоимость идентификации\"\n    },\n\n    \"Blacksmith\": {\n        \"_unicode_pattern\": \"\\\\uDAFF\\\\uDFF8\\\\uE016\",\n        \"Repair\": \"Починить\",\n        \"Repair All\": \"Починить всё\",\n        \"Repair Cost\": \"Стоимость починки\",\n        \"Durability\": \"Прочность\",\n        \"Click to repair\": \"Нажмите для починки\",\n        \"Item repaired!\": \"Предмет починен!\",\n        \"Scrap\": \"Утилизировать\",\n        \"Scrap Item\": \"Утилизировать предмет\",\n        \"You will receive\": \"Вы получите\"\n    },\n\n    \"Powder Master\": {\n        \"Apply Powder\": \"Применить порошок\",\n        \"Remove Powder\": \"Удалить порошок\",\n        \"Powder Slot\": \"Слот для порошка\",\n        \"No powder applied\": \"Порошок не применён\",\n        \"Click to apply\": \"Нажмите дл�� применения\",\n        \"Click to remove\": \"Нажмите для удаления\",\n        \"Fire Powder\": \"Огнен��ый порошок\",\n        \"Water Powder\": \"Водяной порошок\",\n        \"Air Powder\": \"Воздушный порошок\",\n        \"Thunder Powder\": \"Громовой порошок\",\n        \"Earth Powder\": \"Зем��яной порошок\"\n    },\n\n    \"Trade Market\": {\n        \"_unicode_pattern\": \"\\\\uDAFF\\\\uDFE8\\\\uE011\",\n        \"Buy\": \"Купить\",\n        \"Sell\": \"Продать\",\n        \"Price\": \"Цена\",\n        \"Amount\": \"Количес��во\",\n        \"Total\": \"Итого\",\n        \"Your Listings\": \"Ваши объявления\",\n        \"Search\": \"Поиск\",\n        \"Filter\": \"Фильтр\",\n        \"Sort by\": \"Сортировать по\",\n        \"Price: Low to High\": \"Ц��на: от низкой к высокой\",\n        \"Price: High to Low\": \"Цена: от вы��окой к низкой\",\n        \"Click to buy\": \"Н��жмите для покупки\",\n        \"Click to sell\": \"Н��жмите для продажи\",\n        \"Listing created\": \"Объявление создано\",\n        \"Listing removed\": \"Объявление удалено\"\n    },\n\n    \"Bank\": {\n        \"_unicode_pattern_character\": \"\\\\uDAFF\\\\uDFF0\\\\uE00F\\\\uDAFF\\\\uDF68\\\\uF001\",\n        \"_unicode_pattern_account\": \"\\\\uDAFF\\\\uDFF0\\\\uE00F\\\\uDAFF\\\\uDF68\\\\uF000\",\n        \"Character Bank\": \"Банк персонажа\",\n        \"Account Bank\": \"Банк аккаунта\",\n        \"Page\": \"Страница\",\n        \"Next Page\": \"Следующая страница\",\n        \"Previous Page\": \"Предыдущая страница\",\n        \"Deposit\": \"Положить\",\n        \"Withdraw\": \"Забрать\",\n        \"Storage\": \"Хранилище\",\n        \"Quick Jump\": \"Быстрый переход\"\n    },\n\n    \"Common\": {\n        \"_comment\": \"Общи�� фразы д��я всех NPC меню\",\n        \"Click\": \"Нажмите\",\n        \"Right-Click\": \"ПКМ\",\n        \"Left-Click\": \"ЛКМ\",\n        \"Shift-Click\": \"Shift+Клик\",\n        \"Close\": \"Закрыть\",\n        \"Back\": \"Назад\",\n        \"Confirm\": \"Подтвердить\",\n        \"Cancel\": \"Отмена\",\n        \"Yes\": \"Да\",\n        \"No\": \"Нет\",\n        \"emeralds\": \"изумрудов\",\n        \"Emerald\": \"Изумруд\",\n        \"Emeralds\": \"Изумруды\",\n        \"Emerald Block\": \"Блок и��умруда\",\n        \"Liquid Emerald\": \"Жидкий изумруд\"\n    }\n}\n";

      try {
         Files.createDirectories(filePath.getParent());
         Files.writeString(filePath, defaultContent, StandardCharsets.UTF_8);
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to create default npc_menus.json: {}", e.getMessage());
      }
   }

   public String translateSkillText(String text) {
      if (text != null && !text.isEmpty()) {
         String stripped = this.stripColorCodes(text);
         String exact = this.classSkillManager.translate(stripped);
         if (exact != null) {
            return exact;
         }

         String partial = this.classSkillManager.translatePartial(stripped);
         return partial != null && !partial.equals(stripped) ? processTranslationValue(partial) : null;
      } else {
         return null;
      }
   }

   public String getSkillTranslation(String text) {
      return text != null && !text.isEmpty() ? this.classSkillManager.translate(this.stripColorCodes(text)) : null;
   }

   public ClassSkillTranslationManager getClassSkillManager() {
      return this.classSkillManager;
   }

   public AbilityTranslationData getAbilityTranslationData(String snakeKey) {
      return snakeKey != null && !snakeKey.isEmpty() ? this.classSkillManager.getAbilityData(snakeKey) : null;
   }

   public String translateWithPatterns(String text, String category) {
      if (text != null && !text.isEmpty()) {
         if (!"items".equals(category)) {
            return text;
         }

         Map<String, String> translations = this.itemTranslations;
         String stripped = this.stripColorCodes(text).trim();

         for (Entry<String, String> entry : translations.entrySet()) {
            String pattern = entry.getKey();
            if (pattern.contains("{n}") || pattern.contains("{m}") || pattern.contains("{s}")) {
               String regex = this.escapeRegexWithFlexibleSpaces(pattern)
                  .replace("\\{n\\}", "([-+]?\\d+\\.?\\d*%?)")
                  .replace("\\{m\\}", "([-+]?\\d+\\.?\\d*%?)")
                  .replace("\\{s\\}", "([A-Za-z]+)");

               try {
                  Pattern compiledPattern = Pattern.compile("(?i)" + regex);
                  Matcher matcher = compiledPattern.matcher(stripped);
                  if (matcher.matches()) {
                     String translation = entry.getValue();
                     int groupCount = matcher.groupCount();

                     for (int i = 1; i <= groupCount; i++) {
                        String value = matcher.group(i);
                        if (translation.contains("{n}")) {
                           translation = translation.replaceFirst("\\{n\\}", value);
                        } else if (translation.contains("{m}")) {
                           translation = translation.replaceFirst("\\{m\\}", value);
                        } else if (translation.contains("{s}")) {
                           translation = translation.replaceFirst("\\{s\\}", value);
                        }
                     }

                     return processTranslationValue(translation);
                  }
               } catch (Exception var15) {
               }
            }
         }

         return text;
      } else {
         return text;
      }
   }

   private String escapeRegexWithFlexibleSpaces(String input) {
      if (input != null && !input.isEmpty()) {
         StringBuilder result = new StringBuilder();

         for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == ' ') {
               result.append("\\s+");
            } else if ("\\^$.|?*+()[]{}".indexOf(c) >= 0) {
               result.append('\\');
               result.append(c);
            } else {
               result.append(c);
            }
         }

         return result.toString();
      } else {
         return "";
      }
   }

   static {
      for (int i = 0; i < 128; i++) {
         PUA_TO_ASCII.put((char)(57344 + i), (char)i);
      }

      for (int var1 = 0; var1 < 128; var1++) {
         PUA_TO_ASCII.put((char)(57600 + var1), (char)var1);
      }

      for (int var2 = 0; var2 < 128; var2++) {
         PUA_TO_ASCII.put((char)(57856 + var2), (char)var2);
      }

      COORD_EXTRACT_PATTERN = Pattern.compile("\\s*(at|в|on|на|in)?\\s*\\[(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\]\\s*", 2);
      COORDS_ONLY_PATTERN = Pattern.compile("\\[(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\]");
   }
}
