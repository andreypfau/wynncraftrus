package com.wynncraft.translator.wiki;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.config.ConfigManager;
import com.wynncraft.translator.util.FuzzyTextMatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public class WikiQuestData {
   private String questName;
   private String russianQuestName;
   private long fetchedAt;
   private long expiresAt;
   private Map<String, String> dialogueMappings = new HashMap<>();
   private Map<String, String> taskMappings = new HashMap<>();
   private List<QuestStage> stages = new ArrayList<>();
   private transient Map<String, String> normalizedDialogueMappings;
   private transient Map<String, String> normalizedTaskMappings;
   private static final long DEFAULT_CACHE_DURATION = 604800000L;
   private static final double DEFAULT_FUZZY_SIMILARITY_THRESHOLD = 0.85;

   private double getFuzzySimilarityThreshold() {
      try {
         WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
         if (client != null && client.getConfigManager() != null) {
            ConfigManager.ModConfig config = client.getConfigManager().getConfig();
            if (config != null) {
               return config.fuzzySimilarityThreshold;
            }
         }
      } catch (Exception var3) {
      }

      return 0.85;
   }

   private boolean isFuzzyMatchingEnabled() {
      try {
         WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
         if (client != null && client.getConfigManager() != null) {
            ConfigManager.ModConfig config = client.getConfigManager().getConfig();
            if (config != null) {
               return config.enableFuzzyMatching;
            }
         }
      } catch (Exception var3) {
      }

      return true;
   }

   private boolean shouldLogFuzzyMatches() {
      try {
         WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
         if (client != null && client.getConfigManager() != null) {
            ConfigManager.ModConfig config = client.getConfigManager().getConfig();
            if (config != null) {
               return config.logFuzzyMatches;
            }
         }
      } catch (Exception var3) {
      }

      return true;
   }

   public WikiQuestData() {
      this.dialogueMappings = new HashMap<>();
      this.taskMappings = new HashMap<>();
      this.stages = new ArrayList<>();
   }

   public WikiQuestData(String questName) {
      this();
      this.questName = questName;
      this.fetchedAt = System.currentTimeMillis();
      this.expiresAt = this.fetchedAt + 604800000L;
   }

   public String getQuestName() {
      return this.questName;
   }

   public String getRussianQuestName() {
      return this.russianQuestName != null ? this.russianQuestName : this.questName;
   }

   public void setRussianQuestName(String russianQuestName) {
      this.russianQuestName = russianQuestName;
   }

   public boolean isExpired() {
      return System.currentTimeMillis() > this.expiresAt;
   }

   public long getFetchedAt() {
      return this.fetchedAt;
   }

   public void addStage(QuestStage stage) {
      if (stage != null) {
         this.stages.add(stage);
      }
   }

   public List<QuestStage> getStages() {
      return this.stages;
   }

   public QuestStage findStageByObjective(String trackerObjective) {
      if (trackerObjective != null && !trackerObjective.isEmpty()) {
         for (QuestStage stage : this.stages) {
            if (stage.matchesObjective(trackerObjective)) {
               return stage;
            }
         }

         return this.stages.isEmpty() ? null : this.stages.get(0);
      } else {
         return this.stages.isEmpty() ? null : this.stages.get(0);
      }
   }

   public List<String> getDialoguesForObjective(String trackerObjective) {
      QuestStage stage = this.findStageByObjective(trackerObjective);
      return stage != null ? stage.getRussianDialogueTexts() : new ArrayList<>();
   }

   public List<String> getAllDialogues() {
      List<String> allDialogues = new ArrayList<>();

      for (QuestStage stage : this.stages) {
         allDialogues.addAll(stage.getRussianDialogueTexts());
      }

      if (allDialogues.isEmpty()) {
         allDialogues.addAll(this.dialogueMappings.values());
      }

      return allDialogues;
   }

   public void addDialogueMapping(String english, String russian) {
      if (english != null && !english.isEmpty() && russian != null && !russian.isEmpty()) {
         int pipeIdx = english.indexOf(124);
         if (pipeIdx > 0 && pipeIdx < 40) {
            english = english.substring(pipeIdx + 1).trim();
         }

         russian = russian.replaceAll("^\\*?\\s*[\\w\\u0400-\\u04FF '-]{1,40}:\\s*", "").trim();
         if (english.isEmpty() || russian.isEmpty()) {
            return;
         }

         if (english.equals(russian)) {
            return;
         }

         this.dialogueMappings.put(english, russian);
         if (this.normalizedDialogueMappings == null) {
            this.normalizedDialogueMappings = new HashMap<>();
         }

         this.normalizedDialogueMappings.put(normalizeQuotes(english), russian);
         if (this.dialogueMappings.size() <= 3) {
            this.logInfo("Added dialogue mapping #%d: EN='%s' -> RU='%s'", this.dialogueMappings.size(), this.truncate(english, 30), this.truncate(russian, 30));
         }
      }
   }

   public boolean hasDialogueMapping(String english) {
      return this.dialogueMappings.containsKey(english);
   }

   public Map<String, String> getDialogueMappings() {
      return this.dialogueMappings;
   }

   public String findDialogueTranslation(String englishText) {
      if (englishText != null && !englishText.isEmpty()) {
         String result = this.dialogueMappings.get(englishText);
         if (result != null) {
            return result;
         }

         String norm = normalizeQuotes(englishText);
         result = this.normalizedDialogueMappings != null ? this.normalizedDialogueMappings.get(norm) : null;
         if (result != null) {
            return result;
         }

         String collapsed = norm.replaceAll("\\s", "");
         if (collapsed.length() >= 15) {
            for (Entry<String, String> e : this.dialogueMappings.entrySet()) {
               String kc = normalizeQuotes(e.getKey()).replaceAll("\\s", "");
               if (kc.equals(collapsed)) {
                  return e.getValue();
               }
            }

            for (Entry<String, String> e : this.dialogueMappings.entrySet()) {
               String kc = normalizeQuotes(e.getKey()).replaceAll("\\s", "");
               if (kc.contains(collapsed) || collapsed.contains(kc)) {
                  int shorter = Math.min(kc.length(), collapsed.length());
                  int longer = Math.max(kc.length(), collapsed.length());
                  if (shorter > 0 && (double)shorter / longer >= 0.85) {
                     return e.getValue();
                  }
               }
            }
         }

         FuzzyTextMatcher.MatchResult fuzzyResult = FuzzyTextMatcher.findBestMatch(englishText, this.dialogueMappings.keySet(), 0.7);
         if (fuzzyResult != null) {
            String fuzzyTranslation = this.dialogueMappings.get(fuzzyResult.getMatchedText());
            if (fuzzyTranslation != null) {
               return fuzzyTranslation;
            }
         }

         int shown = 0;

         for (Entry<String, String> e : this.dialogueMappings.entrySet()) {
            if (++shown >= 5) {
               break;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private FuzzyTextMatcher.MatchResult findFuzzyDialogueMatch(String englishText) {
      return englishText != null && englishText.length() >= 10
         ? FuzzyTextMatcher.findBestMatch(englishText, this.dialogueMappings.keySet(), this.getFuzzySimilarityThreshold())
         : null;
   }

   public String findDialogueTranslationForStage(String englishText, QuestStage stage) {
      if (englishText != null && stage != null) {
         List<DialogueEntry> engDialogues = stage.getEnglishDialogues();
         List<DialogueEntry> rusDialogues = stage.getRussianDialogues();
         if (!engDialogues.isEmpty() && !rusDialogues.isEmpty()) {
            Map<String, String> stageMap = new HashMap<>();
            int pairs = Math.min(engDialogues.size(), rusDialogues.size());

            for (int i = 0; i < pairs; i++) {
               String eng = engDialogues.get(i).text;
               String rus = rusDialogues.get(i).text;
               if (eng != null && !eng.isEmpty() && rus != null && !rus.isEmpty()) {
                  int pipeIdx = eng.indexOf(124);
                  if (pipeIdx > 0 && pipeIdx < 40) {
                     eng = eng.substring(pipeIdx + 1).trim();
                  }

                  if (!eng.isEmpty()) {
                     stageMap.put(eng, rus);
                  }
               }
            }

            if (stageMap.isEmpty()) {
               return null;
            }

            String result = stageMap.get(englishText);
            if (result != null) {
               return result;
            }

            String norm = normalizeQuotes(englishText);

            for (Entry<String, String> e : stageMap.entrySet()) {
               if (normalizeQuotes(e.getKey()).equals(norm)) {
                  return e.getValue();
               }
            }

            String collapsed = norm.replaceAll("\\s", "");
            if (collapsed.length() >= 15) {
               for (Entry<String, String> e : stageMap.entrySet()) {
                  String kc = normalizeQuotes(e.getKey()).replaceAll("\\s", "");
                  if (kc.equals(collapsed)) {
                     return e.getValue();
                  }
               }

               for (Entry<String, String> e : stageMap.entrySet()) {
                  String kc = normalizeQuotes(e.getKey()).replaceAll("\\s", "");
                  if (kc.contains(collapsed) || collapsed.contains(kc)) {
                     int shorter = Math.min(kc.length(), collapsed.length());
                     int longer = Math.max(kc.length(), collapsed.length());
                     if (shorter > 0 && (double)shorter / longer >= 0.85) {
                        return e.getValue();
                     }
                  }
               }
            }

            FuzzyTextMatcher.MatchResult fuzzyResult = FuzzyTextMatcher.findBestMatch(englishText, stageMap.keySet(), 0.7);
            if (fuzzyResult != null) {
               String fuzzyTranslation = stageMap.get(fuzzyResult.getMatchedText());
               if (fuzzyTranslation != null) {
                  return fuzzyTranslation;
               }
            }

            return null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public void addTaskMapping(String english, String russian) {
      if (english != null && russian != null && !english.isEmpty() && !russian.isEmpty()) {
         this.taskMappings.put(english, russian);
         this.normalizedTaskMappings = null;
      }
   }

   public Map<String, String> getTaskMappings() {
      return this.taskMappings;
   }

   public String findTrackerTaskTranslation(String englishTask) {
      if (englishTask != null && !englishTask.isEmpty()) {
         String exact = this.taskMappings.get(englishTask);
         if (exact != null) {
            return exact;
         }

         String trimmed = englishTask.trim();
         exact = this.taskMappings.get(trimmed);
         if (exact != null) {
            return exact;
         }

         String normalized = this.normalize(englishTask);
         this.ensureNormalizedTaskMappings();
         String fromNormalized = this.normalizedTaskMappings.get(normalized);
         if (fromNormalized != null) {
            return fromNormalized;
         }

         for (Entry<String, String> entry : this.taskMappings.entrySet()) {
            String key = entry.getKey();
            String cleanedInput = this.removeTaskPrefix(englishTask);
            String cleanedKey = this.removeTaskPrefix(key);
            if (cleanedInput.equalsIgnoreCase(cleanedKey)) {
               return entry.getValue();
            }

            if (cleanedInput.toLowerCase().contains(cleanedKey.toLowerCase()) || cleanedKey.toLowerCase().contains(cleanedInput.toLowerCase())) {
               return entry.getValue();
            }
         }

         if (this.isFuzzyMatchingEnabled()) {
            FuzzyTextMatcher.MatchResult fuzzyMatch = this.findFuzzyTaskMatch(englishTask);
            if (fuzzyMatch != null) {
               String matchedKey = fuzzyMatch.getMatchedText();
               String translation = this.taskMappings.get(matchedKey);
               if (translation != null) {
                  if (this.shouldLogFuzzyMatches()) {
                     this.logInfo(
                        "Task FUZZY match (%.1f%%): '%s' -> '%s'",
                        fuzzyMatch.getSimilarity() * 100.0,
                        this.truncate(englishTask, 40),
                        this.truncate(matchedKey, 40)
                     );
                  }

                  return translation;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private FuzzyTextMatcher.MatchResult findFuzzyTaskMatch(String englishTask) {
      return englishTask != null && englishTask.length() >= 10
         ? FuzzyTextMatcher.findBestMatch(englishTask, this.taskMappings.keySet(), this.getFuzzySimilarityThreshold())
         : null;
   }

   private String removeTaskPrefix(String task) {
      String cleaned = task.replaceAll("\\[[-\\d,\\s]+\\]", "").trim();
      return cleaned.replaceAll("\\s+at\\s+.*$", "").trim();
   }

   private void ensureNormalizedDialogueMappings() {
      if (this.normalizedDialogueMappings == null) {
         this.normalizedDialogueMappings = new HashMap<>();

         for (Entry<String, String> entry : this.dialogueMappings.entrySet()) {
            this.normalizedDialogueMappings.put(this.normalize(entry.getKey()), entry.getValue());
         }
      }
   }

   private void ensureNormalizedTaskMappings() {
      if (this.normalizedTaskMappings == null) {
         this.normalizedTaskMappings = new HashMap<>();

         for (Entry<String, String> entry : this.taskMappings.entrySet()) {
            this.normalizedTaskMappings.put(this.normalize(entry.getKey()), entry.getValue());
         }
      }
   }

   private static String normalizeQuotes(String text) {
      return text == null
         ? ""
         : text.replace('’', '\'')
            .replace('‘', '\'')
            .replace('ʼ', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace('—', '-')
            .replace('–', '-')
            .replace(' ', ' ')
            .replace("…", "...")
            .replaceAll("\\s+", " ")
            .trim();
   }

   private String normalize(String text) {
      if (text == null) {
         return "";
      }

      String s = text;
      s = s.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      s = s.replaceAll("[\ue000-\uf8ff]", "");
      s = s.replace('’', '\'').replace('‘', '\'');
      s = s.replace('“', '"').replace('”', '"');
      s = s.replace("—", "-").replace("–", "-");
      s = s.replace(' ', ' ');
      s = s.replace("…", "...");
      return s.toLowerCase().replaceAll("[^a-z0-9\\s]", "").replaceAll("\\s+", " ").trim();
   }

   private void logInfo(String format, Object... args) {
   }

   private String truncate(String s, int maxLen) {
      if (s == null) {
         return "";
      } else {
         return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
      }
   }

   @Deprecated
   public List<String> getDialogues() {
      return new ArrayList<>(this.dialogueMappings.values());
   }

   @Deprecated
   public List<String> getTrackerTasks() {
      return new ArrayList<>(this.taskMappings.values());
   }

   @Override
   public String toString() {
      return "WikiQuestData{questName='"
         + this.questName
         + "', russianQuestName='"
         + this.russianQuestName
         + "', dialogueMappings="
         + this.dialogueMappings.size()
         + ", taskMappings="
         + this.taskMappings.size()
         + ", expired="
         + this.isExpired()
         + "}";
   }
}
