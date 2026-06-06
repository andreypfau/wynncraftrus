package com.wynncraft.translator.util;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.integration.WynntilsIntegration;
import com.wynncraft.translator.render.QuestTrackerOverlay;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public class ScoreboardParser {
   private static long lastParseTime = 0L;
   private static final long PARSE_INTERVAL = 250L;
   private static final String WYNNTILS_SCOREBOARD_KEY = "wynntilsSB";
   private static final Pattern TRACKER_HEADER_PATTERN = Pattern.compile(
      "Tracked\\s+(Quest|Mini-Quest|Cave|Discovery|Storyline Quest|Raid|Dungeon|World Event|Secret Discovery|Content)\\s*:?", 2
   );
   private static final Pattern SEPARATOR_PATTERN = Pattern.compile("^[ÀÁ]+$");
   private static final Pattern COORDS_PATTERN = Pattern.compile("\\[(-?\\d+),?\\s*(-?\\d+),?\\s*(-?\\d+)\\]");
   private static long lastDebugTime = 0L;
   private static boolean debugEnabled = false;

   public static void parseAndUpdate() {
      long now = System.currentTimeMillis();
      if (now - lastParseTime >= 250L) {
         lastParseTime = now;
         if (!WynntilsIntegration.isWynntilsDetected() || !WynntilsIntegration.isReflectionAvailable()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
               WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
               if (client != null && client.isEnabled()) {
                  debugEnabled = client.getConfigManager().getConfig().debugMode;
                  Scoreboard scoreboard = mc.level.getScoreboard();
                  if (scoreboard != null) {
                     Objective wynntilsObjective = scoreboard.getObjective("wynntilsSB");
                     List<String> lines2;
                     if (wynntilsObjective != null && !(lines2 = getScoreboardLines(scoreboard, wynntilsObjective)).isEmpty()) {
                        if (debugEnabled && now - lastDebugTime > 5000L) {
                           lastDebugTime = now;
                        }

                        parseWynntilsTrackerSegment(lines2);
                     } else {
                        Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
                        List<String> lines;
                        if (sidebar != null && !(lines = getScoreboardLines(scoreboard, sidebar)).isEmpty()) {
                           if (debugEnabled && now - lastDebugTime > 5000L) {
                              lastDebugTime = now;
                           }

                           parseWynntilsTrackerSegment(lines);
                        }

                        PlayerClassDetector.WynnClass cls = PlayerClassDetector.detect();
                        if (cls != null) {
                           WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
                           if (mod != null && mod.getTranslationManager() != null) {
                              mod.getTranslationManager().loadAbilityTranslations(cls);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static List<String> getScoreboardLines(Scoreboard scoreboard, Objective objective) {
      ArrayList<ScoreboardParser.ScoreEntry> entries = new ArrayList<>();

      for (PlayerScoreEntry scoreEntry : scoreboard.listPlayerScores(objective)) {
         String name = scoreEntry.owner();
         int score = scoreEntry.value();
         PlayerTeam team = scoreboard.getPlayersTeam(name);
         Object line;
         if (team != null) {
            String prefix = team.getPlayerPrefix().getString();
            String suffix = team.getPlayerSuffix().getString();
            line = prefix + name + suffix;
         } else {
            line = name;
         }

         entries.add(new ScoreboardParser.ScoreEntry((String)line, score));
      }

      entries.sort(Comparator.comparingInt(ScoreboardParser.ScoreEntry::score).reversed());
      ArrayList<String> lines = new ArrayList<>();

      for (ScoreboardParser.ScoreEntry entry : entries) {
         lines.add(entry.line());
      }

      return lines;
   }

   private static void parseWynntilsTrackerSegment(List<String> lines) {
      QuestTrackerOverlay overlay = QuestTrackerOverlay.getInstance();
      String questType = "";
      ArrayList<String> questNameParts = new ArrayList<>();
      StringBuilder taskBuilder = new StringBuilder();
      boolean inTrackerSection = false;
      boolean foundQuestName = false;

      for (int i = 0; i < lines.size(); i++) {
         String line = lines.get(i);
         String stripped = stripAllCodes(line);
         if (SEPARATOR_PATTERN.matcher(stripped).matches()) {
            if (inTrackerSection) {
               break;
            }
         } else {
            Matcher headerMatcher = TRACKER_HEADER_PATTERN.matcher(stripped);
            if (headerMatcher.find()) {
               inTrackerSection = true;
               questType = headerMatcher.group(1);
            } else if (inTrackerSection) {
               if (!foundQuestName) {
                  if (!stripped.isEmpty()) {
                     String lower = stripped.toLowerCase();
                     boolean looksLikeTask = lower.contains("talk to")
                        || lower.contains("speak to")
                        || lower.contains("go to")
                        || lower.contains("find")
                        || lower.contains("kill")
                        || lower.contains("slay")
                        || lower.contains("collect")
                        || lower.contains("return")
                        || lower.contains("enter")
                        || lower.contains("exit")
                        || lower.contains("defeat")
                        || lower.contains("at [")
                        || lower.contains("at [-")
                        || COORDS_PATTERN.matcher(stripped).find();
                     if (looksLikeTask) {
                        foundQuestName = true;
                        appendTask(taskBuilder, stripped);
                     } else {
                        questNameParts.add(stripped);
                     }
                  }
               } else if (!stripped.isEmpty()) {
                  appendTask(taskBuilder, stripped);
               }
            }
         }
      }

      String questName = String.join(" ", questNameParts).trim();
      String task = taskBuilder.toString().trim();
      Object coords = "";
      String objective = task;
      Matcher coordMatcher = COORDS_PATTERN.matcher(task);
      if (coordMatcher.find()) {
         coords = "[" + coordMatcher.group(1) + ", " + coordMatcher.group(2) + ", " + coordMatcher.group(3) + "]";
      }

      if (!questName.isEmpty() || !objective.isEmpty()) {
         overlay.setTrackedQuest(questType, questName, objective, (String)coords);
      } else if (inTrackerSection) {
         overlay.clear();
      }
   }

   private static void appendTask(StringBuilder builder, String text) {
      char lastChar;
      if (builder.length() > 0 && (lastChar = builder.charAt(builder.length() - 1)) != ' ' && lastChar != '-') {
         builder.append(" ");
      }

      builder.append(text);
   }

   private static String stripAllCodes(String text) {
      if (text == null) {
         return "";
      }

      String result = text.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
      result = result.replaceAll("§[xX](§[0-9a-fA-F]){6}", "");
      result = result.replaceAll("[\\uE000-\\uF8FF]", "");
      result = result.replaceAll("[\\uDB00-\\uDBFF][\\uDC00-\\uDFFF]", "");
      result = result.replaceAll("\\s+", " ");
      return result.trim();
   }

   private record ScoreEntry(String line, int score) {
   }
}
