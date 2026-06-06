package com.wynncraft.translator.translation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.util.AbilityKeyResolver;
import com.wynncraft.translator.util.PlayerClassDetector;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;

public class ClassSkillTranslationManager {
   private static final String ABILITY_TRANSLATE_DIR = "Ability Translate";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{[nms]\\}");
   private final Map<String, String> classTranslations = new ConcurrentHashMap<>();
   private final Map<String, AbilityTranslationData> abilityDataByKey = new ConcurrentHashMap<>();
   private PlayerClassDetector.WynnClass loadedClass = null;
   private final Path abilityTranslateDir;
   private long lastUnknownCheckMs = 0L;
   private static final long UNKNOWN_RETRY_MS = 3000L;

   public ClassSkillTranslationManager() {
      Path configDir = FabricLoader.getInstance().getConfigDir().resolve("wynncraft_translator");
      this.abilityTranslateDir = configDir.resolve("Ability Translate");
      this.ensureDirectoryAndFiles();
   }

   private void ensureDirectoryAndFiles() {
      try {
         Files.createDirectories(this.abilityTranslateDir);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("[ClassSkillTranslationManager] Cannot create directory: {}", e.getMessage());
         return;
      }

      for (PlayerClassDetector.WynnClass cls : PlayerClassDetector.WynnClass.values()) {
         if (cls != PlayerClassDetector.WynnClass.UNKNOWN) {
            this.copyDefaultIfMissing(cls.folderName + ".json");
         }
      }
   }

   private void copyDefaultIfMissing(String fileName) {
      Path dest = this.abilityTranslateDir.resolve(fileName);
      String capitalized = Character.toUpperCase(fileName.charAt(0)) + fileName.substring(1);
      Path destCapital = this.abilityTranslateDir.resolve(capitalized);
      if (!Files.exists(dest) && !Files.exists(destCapital)) {
         String resourcePath = "/assets/wynncraft_translator/lang/ru/ability_translate/" + fileName;

         try (InputStream is = this.getClass().getResourceAsStream(resourcePath)) {
            if (is != null) {
               Files.copy(is, dest);
            } else {
               String empty = "{\n  \"_comment\": \"FORMAT: \\\"English text\\\": \\\"Русский перевод\\\". Поддерживает {n}, {m}, {s} плейсхолдеры.\",\n  \"_class\": \""
                  + fileName.replace(".json", "")
                  + "\"\n}\n";
               Files.writeString(dest, empty);
            }
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.warn("[ClassSkillTranslationManager] Could not create {}: {}", fileName, e.getMessage());
         }
      }
   }

   public void refreshIfNeeded() {
      PlayerClassDetector.WynnClass current = PlayerClassDetector.getCurrentClass();
      if (current != this.loadedClass) {
         if (current == PlayerClassDetector.WynnClass.UNKNOWN) {
            long now = System.currentTimeMillis();
            if (now - this.lastUnknownCheckMs >= 3000L) {
               this.lastUnknownCheckMs = now;
            }
         } else {
            this.loadedClass = current;
            this.classTranslations.clear();
            this.abilityDataByKey.clear();
            this.loadJsonFile(
               this.resolveClassFile(current), this.classTranslations, "/assets/wynncraft_translator/lang/ru/ability_translate/" + current.folderName + ".json"
            );
         }
      }
   }

   public void forceReload() {
      this.classTranslations.clear();
      this.abilityDataByKey.clear();
      PlayerClassDetector.WynnClass current = this.loadedClass;
      if (current == null || current == PlayerClassDetector.WynnClass.UNKNOWN) {
         current = PlayerClassDetector.getCurrentClass();
      }

      if (current != null && current != PlayerClassDetector.WynnClass.UNKNOWN) {
         this.loadJsonFile(
            this.resolveClassFile(current), this.classTranslations, "/assets/wynncraft_translator/lang/ru/ability_translate/" + current.folderName + ".json"
         );
      } else {
         this.loadedClass = null;
         WynncraftTranslatorClient.LOGGER.warn("[ClassSkillTranslationManager] forceReload: class unknown, translations will reload when class is detected");
      }
   }

   public void forceLoadClass(PlayerClassDetector.WynnClass cls) {
      if (cls != null && cls != PlayerClassDetector.WynnClass.UNKNOWN) {
         if (cls != this.loadedClass) {
            this.loadedClass = cls;
            this.classTranslations.clear();
            this.abilityDataByKey.clear();
            this.loadJsonFile(
               this.resolveClassFile(cls), this.classTranslations, "/assets/wynncraft_translator/lang/ru/ability_translate/" + cls.folderName + ".json"
            );
         }
      }
   }

   public String translate(String text) {
      if (text != null && !text.isEmpty()) {
         this.refreshIfNeeded();
         String stripped = stripColorCodes(text).replaceAll("\\s+", " ").trim();
         String t = this.classTranslations.get(stripped);
         if (t != null) {
            return processValue(t);
         }

         t = this.classTranslations.get(stripped.toLowerCase());
         if (t != null) {
            return processValue(t);
         }

         t = this.tryPatterns(stripped, this.classTranslations);
         if (t != null) {
            return processValue(t);
         }

         String snakeKey = AbilityKeyResolver.toSnakeCase(stripped);
         if (snakeKey != null) {
            AbilityTranslationData abilityData = this.abilityDataByKey.get(snakeKey);
            if (abilityData != null && abilityData.title != null) {
               return abilityData.title;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public String translatePartial(String text) {
      if (text != null && !text.isEmpty()) {
         this.refreshIfNeeded();
         String result = stripColorCodes(text).trim();
         result = this.applyMap(result, this.classTranslations);
         return processValue(result);
      } else {
         return text;
      }
   }

   public boolean hasData() {
      return this.loadedClass != null && this.loadedClass != PlayerClassDetector.WynnClass.UNKNOWN;
   }

   public PlayerClassDetector.WynnClass getCurrentClass() {
      this.refreshIfNeeded();
      return this.loadedClass != null ? this.loadedClass : PlayerClassDetector.WynnClass.UNKNOWN;
   }

   public AbilityTranslationData getAbilityData(String abilityKey) {
      if (abilityKey != null && !abilityKey.isEmpty()) {
         this.refreshIfNeeded();
         return this.abilityDataByKey.get(abilityKey);
      } else {
         return null;
      }
   }

   private Path resolveClassFile(PlayerClassDetector.WynnClass cls) {
      Path lower = this.abilityTranslateDir.resolve(cls.folderName + ".json");
      if (Files.exists(lower)) {
         return lower;
      }

      String capitalized = Character.toUpperCase(cls.folderName.charAt(0)) + cls.folderName.substring(1) + ".json";
      Path upper = this.abilityTranslateDir.resolve(capitalized);
      return Files.exists(upper) ? upper : lower;
   }

   private void loadJsonFile(Path filePath, Map<String, String> target, String fallbackResource) {
      if (Files.exists(filePath)) {
         try (BufferedReader r = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            int var18 = this.parseJsonInto(r, target, filePath.toString());
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.error("[ClassSkillTranslationManager] Error reading {}: {}", filePath, e.getMessage());
         }
      } else {
         try {
            label107: {
               try (InputStream is = this.getClass().getResourceAsStream(fallbackResource)) {
                  if (is != null) {
                     Files.copy(is, filePath);
                     break label107;
                  }

                  WynncraftTranslatorClient.LOGGER.warn("[ClassSkillTranslationManager] No built-in resource found: {}", fallbackResource);
               }

               return;
            }
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.error("[ClassSkillTranslationManager] Could not copy default for {}: {}", filePath.getFileName(), e.getMessage());
            return;
         }

         try (BufferedReader r = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            int var5 = this.parseJsonInto(r, target, filePath.toString());
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.error("[ClassSkillTranslationManager] Error reading newly created {}: {}", filePath, e.getMessage());
         }
      }
   }

   private int parseJsonInto(Reader reader, Map<String, String> target, String source) {
      try {
         JsonObject root = (JsonObject)GSON.fromJson(reader, JsonObject.class);
         if (root == null) {
            return 0;
         }

         if (root.has("abilities") && root.get("abilities").isJsonObject()) {
            this.parseAbilitiesSection(root.getAsJsonObject("abilities"));
         }

         return this.parseObject(root, target);
      } catch (JsonSyntaxException e) {
         WynncraftTranslatorClient.LOGGER.error("[ClassSkillTranslationManager] JSON error in {}: {}", source, e.getMessage());
         return 0;
      }
   }

   private void parseAbilitiesSection(JsonObject abilitiesObj) {
      int count = 0;

      for (Entry<String, JsonElement> entry : abilitiesObj.entrySet()) {
         String key = entry.getKey();
         if (!key.startsWith("_") && entry.getValue().isJsonObject()) {
            AbilityTranslationData data = AbilityTranslationData.fromJson(entry.getValue().getAsJsonObject());
            this.abilityDataByKey.put(key, data);
            count++;
         }
      }
   }

   private int parseObject(JsonObject obj, Map<String, String> target) {
      int count = 0;

      for (Entry<String, JsonElement> entry : obj.entrySet()) {
         String key = entry.getKey();
         JsonElement value = entry.getValue();
         if (!key.startsWith("_") && !key.isEmpty() && !key.equals("abilities")) {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
               String translation = value.getAsString();
               if (!translation.isEmpty() && !translation.equals(key)) {
                  target.put(key, translation);
                  target.put(key.toLowerCase().trim(), translation);
                  String normKey = key.replaceAll("\\s+", " ").trim();
                  target.put(normKey, translation);
                  target.put(normKey.toLowerCase(), translation);
                  count++;
               }
            } else if (value.isJsonObject()) {
               count += this.parseObject(value.getAsJsonObject(), target);
            }
         }
      }

      return count;
   }

   private String tryPatterns(String text, Map<String, String> map) {
      for (Entry<String, String> entry : map.entrySet()) {
         String key = entry.getKey();
         if (PLACEHOLDER_PATTERN.matcher(key).find()) {
            String result = this.matchPattern(text, key, entry.getValue());
            if (result != null) {
               return result;
            }
         }
      }

      return null;
   }

   private String matchPattern(String text, String keyTemplate, String valueTemplate) {
      try {
         String regex = Pattern.quote(keyTemplate);
         regex = regex.replace("\\Q{n}\\E", "\\E([+-]?[\\d,.]+%?)\\Q");
         regex = regex.replace("\\Q{m}\\E", "\\E([+-]?[\\d,.]+%?)\\Q");
         regex = regex.replace("\\Q{s}\\E", "\\E(.+?)\\Q");
         regex = regex.replace("\\Q\\E", "").replace("\\E\\Q", "");
         Pattern p = Pattern.compile(regex, 2);
         Matcher m = p.matcher(text);
         if (!m.matches()) {
            return null;
         }

         String result = valueTemplate;
         int group = 1;
         if (keyTemplate.contains("{n}") && group <= m.groupCount()) {
            result = result.replace("{n}", m.group(group++));
         }

         if (keyTemplate.contains("{m}") && group <= m.groupCount()) {
            result = result.replace("{m}", m.group(group++));
         }

         if (keyTemplate.contains("{s}") && group <= m.groupCount()) {
            result = result.replace("{s}", m.group(group));
         }

         return result;
      } catch (Exception e) {
         return null;
      }
   }

   private String applyMap(String text, Map<String, String> map) {
      for (Entry<String, String> entry : map.entrySet()
         .stream()
         .filter(e -> !e.getKey().startsWith("_") && !e.getKey().equals(e.getValue()))
         .sorted((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()))
         .toList()) {
         String key = entry.getKey();
         String val = entry.getValue();
         if (PLACEHOLDER_PATTERN.matcher(key).find()) {
            text = this.applyPatternReplace(text, key, val);
         } else {
            String lower = text.toLowerCase();
            String lowerKey = key.toLowerCase();
            int idx = lower.indexOf(lowerKey);

            while (idx >= 0) {
               boolean start = idx == 0 || !Character.isLetterOrDigit(text.charAt(idx - 1));
               int end = idx + lowerKey.length();
               boolean finish = end >= text.length() || !Character.isLetterOrDigit(text.charAt(end));
               if (start && finish) {
                  text = text.substring(0, idx) + val + text.substring(end);
                  lower = text.toLowerCase();
                  idx = lower.indexOf(lowerKey, idx + val.length());
               } else {
                  idx = lower.indexOf(lowerKey, idx + 1);
               }
            }
         }
      }

      return text;
   }

   private String applyPatternReplace(String text, String keyTemplate, String valueTemplate) {
      try {
         String regex = Pattern.quote(keyTemplate)
            .replace("\\Q{n}\\E", "\\E([+-]?[\\d,.]+%?)\\Q")
            .replace("\\Q{m}\\E", "\\E([+-]?[\\d,.]+%?)\\Q")
            .replace("\\Q{s}\\E", "\\E(.+?)\\Q")
            .replace("\\Q\\E", "")
            .replace("\\E\\Q", "");
         Pattern p = Pattern.compile(regex, 2);
         Matcher m = p.matcher(text);
         StringBuffer sb = new StringBuffer();

         while (m.find()) {
            String repl = valueTemplate;
            int g = 1;
            if (keyTemplate.contains("{n}") && g <= m.groupCount()) {
               repl = repl.replace("{n}", m.group(g++));
            }

            if (keyTemplate.contains("{m}") && g <= m.groupCount()) {
               repl = repl.replace("{m}", m.group(g++));
            }

            if (keyTemplate.contains("{s}") && g <= m.groupCount()) {
               repl = repl.replace("{s}", m.group(g));
            }

            m.appendReplacement(sb, Matcher.quoteReplacement(repl));
         }

         m.appendTail(sb);
         return sb.toString();
      } catch (Exception e) {
         return text;
      }
   }

   private static String stripColorCodes(String text) {
      return text == null ? "" : text.replaceAll("§[0-9a-fk-orA-FK-OR]", "").replaceAll("§#[0-9a-fA-F]{6}", "").trim();
   }

   private static String processValue(String value) {
      return value == null ? null : value.replace("\\n", "\n");
   }
}
