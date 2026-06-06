package com.wynncraft.translator.render;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.gui.DialogueOverlayManager;
import com.wynncraft.translator.integration.WynntilsIntegration;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public class QuestTrackerOverlay {
   private static QuestTrackerOverlay instance;
   private String questType = "";
   private String questName = "";
   private String objective = "";
   private String originalObjective = "";
   private String coordinates = "";
   private int offsetX = 5;
   private int offsetY = 85;
   private static final int HEADER_COLOR = -171;
   private static final int OBJECTIVE_COLOR = -5592406;
   private static final int COORDS_COLOR = -11141121;
   private static final Pattern TRACKING_PATTERN = Pattern.compile("(?:§.)*(?:Tracking|Now tracking):?\\s*(?:§.)*(.+)", 2);
   private static final Pattern QUEST_TYPE_PATTERN = Pattern.compile("(?:§.)*(Quest|Mini-Quest|Cave|Discovery|Secret Discovery)\\s*[-–]\\s*(.+)", 2);
   private static final Pattern OBJECTIVE_PATTERN = Pattern.compile("(?:§.)*(?:Objective|Task|Goal):?\\s*(?:§.)*(.+)", 2);
   private static final Pattern COORDS_PATTERN = Pattern.compile("\\[(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\]");

   private QuestTrackerOverlay() {
   }

   public static QuestTrackerOverlay getInstance() {
      if (instance == null) {
         instance = new QuestTrackerOverlay();
      }

      return instance;
   }

   public void register() {
      HudRenderCallback.EVENT.register(this::render);
   }

   public void processMessage(String message) {
      if (message != null && !message.isEmpty()) {
         String stripped = this.stripColorCodes(message);
         Matcher trackingMatcher = TRACKING_PATTERN.matcher(message);
         if (trackingMatcher.find()) {
            this.parseTrackedContent(trackingMatcher.group(1));
         } else {
            Matcher typeMatcher = QUEST_TYPE_PATTERN.matcher(message);
            if (typeMatcher.find()) {
               this.questType = typeMatcher.group(1);
               this.questName = this.stripColorCodes(typeMatcher.group(2));
            } else {
               Matcher objMatcher = OBJECTIVE_PATTERN.matcher(message);
               if (objMatcher.find()) {
                  this.objective = this.stripColorCodes(objMatcher.group(1));
                  Matcher coordMatcher = COORDS_PATTERN.matcher(this.objective);
                  if (coordMatcher.find()) {
                     this.coordinates = "[" + coordMatcher.group(1) + ", " + coordMatcher.group(2) + ", " + coordMatcher.group(3) + "]";
                     this.objective = this.objective.substring(0, coordMatcher.start()).trim();
                  }
               }
            }
         }
      }
   }

   public void setTrackedQuest(String type, String name, String obj, String coords) {
      boolean changed = !this.safeEquals(this.questType, type)
         || !this.safeEquals(this.questName, name)
         || !this.safeEquals(this.objective, obj)
         || !this.safeEquals(this.coordinates, coords);
      this.questType = type != null ? type : "";
      this.questName = name != null ? name : "";
      this.objective = obj != null ? obj : "";
      this.originalObjective = obj != null && coords != null && !coords.isEmpty() && !COORDS_PATTERN.matcher(obj).find()
         ? obj + " " + coords
         : (obj != null ? obj : "");
      this.coordinates = coords != null ? coords : "";
      if (changed && name != null && !name.isEmpty()) {
         DialogueOverlayManager.getInstance().onQuestTrackerUpdate(type, name, obj);
      }

      if (changed) {
         WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
         if (client != null) {
            TranslationManager tm = client.getTranslationManager();
            if (tm != null) {
               if (name != null && !name.isEmpty()) {
                  String englishQuestName = tm.resolveEnglishQuestName(name);
                  tm.setCurrentTrackedQuest(englishQuestName);
               }

               if (obj != null && !obj.isEmpty()) {
                  tm.setCurrentTrackedObjective(obj);
               }
            }
         }
      }
   }

   private boolean safeEquals(String a, String b) {
      if (a == null && b == null) {
         return true;
      } else {
         return a != null && b != null ? a.equals(b) : false;
      }
   }

   public void updateObjective(String newObjective) {
      if (newObjective != null && !newObjective.isEmpty()) {
         String cleanObjective = this.stripColorCodes(newObjective);
         Matcher coordMatcher = COORDS_PATTERN.matcher(cleanObjective);
         if (coordMatcher.find()) {
            this.coordinates = "[" + coordMatcher.group(1) + ", " + coordMatcher.group(2) + ", " + coordMatcher.group(3) + "]";
            String beforeCoords = cleanObjective.substring(0, coordMatcher.start()).trim();
            String afterCoords = cleanObjective.substring(coordMatcher.end()).trim();
            if (beforeCoords.toLowerCase().endsWith(" at")) {
               beforeCoords = beforeCoords.substring(0, beforeCoords.length() - 3).trim();
            }

            this.objective = !afterCoords.isEmpty() ? beforeCoords + " " + afterCoords : beforeCoords;
            this.objective = this.objective.replaceAll("\\s+", " ").trim();
         } else {
            this.objective = cleanObjective;
            this.coordinates = "";
         }
      }
   }

   private void parseTrackedContent(String content) {
      String stripped = this.stripColorCodes(content);
      Matcher typeMatcher = QUEST_TYPE_PATTERN.matcher(content);
      if (typeMatcher.find()) {
         this.questType = typeMatcher.group(1);
         this.questName = this.stripColorCodes(typeMatcher.group(2));
      } else {
         this.questName = stripped;
         this.questType = "Quest";
      }
   }

   private void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
      WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
      if (client != null && client.isEnabled()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen == null) {
            if (client.isOnWynncraftServer()) {
               Font font = mc.font;
               int screenWidth = mc.getWindow().getGuiScaledWidth();
               boolean debugMode = false;
               if (WynntilsIntegration.isWynntilsDetected() && WynntilsIntegration.isReflectionAvailable()) {
                  boolean isTracking = WynntilsIntegration.isTracking();
                  String wynntilsName = WynntilsIntegration.getTrackedName();
                  String wynntilsType = WynntilsIntegration.getTrackedType();
                  String wynntilsTask = WynntilsIntegration.getTrackedTask();
                  if (!isTracking && wynntilsName.isEmpty() && wynntilsTask.isEmpty()) {
                     if (!this.questName.isEmpty() || !this.objective.isEmpty()) {
                        this.clear();
                     }
                  } else if (!wynntilsName.isEmpty() || !wynntilsTask.isEmpty()) {
                     TranslationManager translationManager = client.getTranslationManager();
                     if (translationManager != null) {
                        if (!wynntilsName.isEmpty()) {
                           translationManager.setCurrentTrackedQuest(translationManager.resolveEnglishQuestName(wynntilsName));
                        }

                        if (!wynntilsTask.isEmpty()) {
                           translationManager.setCurrentTrackedObjective(wynntilsTask);
                        }
                     }

                     if (!wynntilsName.isEmpty()) {
                        DialogueOverlayManager.getInstance().onQuestTrackerUpdate(wynntilsType, wynntilsName, wynntilsTask);
                     }

                     this.questName = wynntilsName;
                     this.questType = wynntilsType;
                     this.originalObjective = wynntilsTask;
                     Matcher coordMatcher = COORDS_PATTERN.matcher(wynntilsTask);
                     if (coordMatcher.find()) {
                        this.coordinates = "[" + coordMatcher.group(1) + ", " + coordMatcher.group(2) + ", " + coordMatcher.group(3) + "]";
                        String[] lines = wynntilsTask.split("\n");
                        StringBuilder processedTask = new StringBuilder();

                        for (int i = 0; i < lines.length; i++) {
                           String line = lines[i];
                           Matcher lineMatcher = COORDS_PATTERN.matcher(line);
                           if (lineMatcher.find()) {
                              String beforeCoords = line.substring(0, lineMatcher.start()).trim();
                              String afterCoords = line.substring(lineMatcher.end()).trim();
                              if (beforeCoords.toLowerCase().endsWith(" at")) {
                                 beforeCoords = beforeCoords.substring(0, beforeCoords.length() - 3).trim();
                              }

                              line = !afterCoords.isEmpty() ? beforeCoords + " " + afterCoords : beforeCoords;
                           }

                           if (i > 0) {
                              processedTask.append("\n");
                           }

                           processedTask.append(line.trim());
                        }

                        this.objective = processedTask.toString();
                     } else {
                        this.objective = wynntilsTask;
                        this.coordinates = "";
                     }
                  }
               }

               if (!this.questName.isEmpty() || !this.objective.isEmpty()) {
                  TranslationManager manager = client.getTranslationManager();
                  if (manager != null) {
                     ArrayList<String> texts = new ArrayList<>();
                     ArrayList<Integer> colors = new ArrayList<>();
                     if (!this.questName.isEmpty()) {
                        String translatedType = this.translateType(this.questType);
                        String translatedName = manager.translateQuestTracker(this.questName);
                        String line = !this.questType.isEmpty() ? translatedType + " — " + translatedName : translatedName;
                        texts.add(line);
                        colors.add(-22016);
                     }

                     boolean coordsIncludedInTranslation = false;
                     int MAX_TEXT_WIDTH = Math.min(520, Math.max(350, screenWidth * 55 / 100));
                     if (!this.objective.isEmpty()) {
                        String textForCoordsPattern = !this.originalObjective.isEmpty() ? this.originalObjective : this.objective;
                        String translatedFull = manager.translateQuestTracker(textForCoordsPattern);
                        if (!translatedFull.equals(textForCoordsPattern)) {
                           if (COORDS_PATTERN.matcher(translatedFull).find()) {
                              coordsIncludedInTranslation = true;
                           }

                           String[] lines = translatedFull.split("\n");

                           for (String line : lines) {
                              String trimmed = line.trim();
                              if (!trimmed.isEmpty()) {
                                 for (String wrappedLine : this.wrapText(trimmed, font, MAX_TEXT_WIDTH)) {
                                    texts.add(wrappedLine);
                                    colors.add(-5592406);
                                 }
                              }
                           }
                        } else {
                           String[] lines = this.objective.split("\n");

                           for (String line : lines) {
                              String trimmedLine = line.trim();
                              if (!trimmedLine.isEmpty()) {
                                 String lineWithAt = trimmedLine;
                                 if (!this.coordinates.isEmpty() && !trimmedLine.toLowerCase().endsWith(" at")) {
                                    lineWithAt = trimmedLine + " at";
                                 }

                                 String translatedLine = manager.translateQuestTracker(lineWithAt);
                                 if (translatedLine.equals(lineWithAt) && !lineWithAt.equals(trimmedLine)) {
                                    translatedLine = manager.translateQuestTracker(trimmedLine);
                                 }

                                 for (String wrappedLine : this.wrapText(translatedLine, font, MAX_TEXT_WIDTH)) {
                                    texts.add(wrappedLine);
                                    colors.add(-5592406);
                                 }
                              }
                           }
                        }
                     }

                     if (!this.coordinates.isEmpty() && !coordsIncludedInTranslation) {
                        texts.add("§b" + this.coordinates);
                        colors.add(-11141121);
                     }

                     int maxWidth = 0;

                     for (String text : texts) {
                        String stripped = text.replaceAll("§[0-9a-fklmnor]", "");
                        int width = font.width(stripped);
                        if (width > maxWidth) {
                           maxWidth = width;
                        }
                     }

                     int lineHeight = 9;
                     int x = Math.max(this.offsetX, screenWidth - maxWidth - this.offsetX);
                     int y = this.offsetY;

                     for (int i = 0; i < texts.size(); i++) {
                        String textLine = texts.get(i);
                        int color = colors.get(i);
                        graphics.drawString(font, textLine, x, y, color);
                        y += lineHeight;
                     }
                  }
               }
            }
         }
      }
   }

   private List<String> wrapText(String text, Font font, int maxWidth) {
      ArrayList<String> lines = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
         String[] words = text.split(" ");
         StringBuilder currentLine = new StringBuilder();

         for (String word : words) {
            String testLine = currentLine.length() > 0 ? currentLine + " " + word : word;
            if (font.width(testLine) > maxWidth && currentLine.length() > 0) {
               lines.add(currentLine.toString());
               currentLine = new StringBuilder(word);
            } else {
               if (currentLine.length() > 0) {
                  currentLine.append(" ");
               }

               currentLine.append(word);
            }
         }

         if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
         }

         return lines;
      } else {
         return lines;
      }
   }

   private String translateType(String type) {
      if (type != null && !type.isEmpty()) {
         return switch (type.toLowerCase()) {
            case "quest" -> "Квест";
            case "mini-quest" -> "Мини-Квест";
            case "cave" -> "Пещера";
            case "discovery" -> "Открытие";
            case "secret discovery" -> "Секретное Открытие";
            case "storyline quest" -> "Сюжетный Квест";
            case "raid" -> "Рейд";
            case "dungeon" -> "Подземелье";
            case "world event" -> "Мировое Событие";
            case "content" -> "Контент";
            default -> type;
         };
      } else {
         return "";
      }
   }

   private String stripColorCodes(String text) {
      return text == null ? "" : text.replaceAll("§[0-9a-fklmnor]", "");
   }

   public void clear() {
      this.questType = "";
      this.questName = "";
      this.objective = "";
      this.coordinates = "";
   }

   public String getQuestName() {
      return this.questName;
   }

   public String getObjective() {
      return this.objective;
   }

   public boolean hasTrackedQuest() {
      return !this.questName.isEmpty() || !this.objective.isEmpty();
   }
}
