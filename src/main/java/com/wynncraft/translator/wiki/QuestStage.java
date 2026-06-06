package com.wynncraft.translator.wiki;

import java.util.ArrayList;
import java.util.List;

public class QuestStage {
   private int stageNumber;
   private String englishObjective;
   private String russianObjective;
   private List<DialogueEntry> englishDialogues = new ArrayList<>();
   private List<DialogueEntry> russianDialogues = new ArrayList<>();

   public QuestStage(int stageNumber) {
      this.stageNumber = stageNumber;
   }

   public int getStageNumber() {
      return this.stageNumber;
   }

   public String getEnglishObjective() {
      return this.englishObjective;
   }

   public void setEnglishObjective(String englishObjective) {
      this.englishObjective = englishObjective;
   }

   public String getRussianObjective() {
      return this.russianObjective;
   }

   public void setRussianObjective(String russianObjective) {
      this.russianObjective = russianObjective;
   }

   public List<DialogueEntry> getEnglishDialogues() {
      return this.englishDialogues;
   }

   public void addEnglishDialogue(DialogueEntry dialogue) {
      if (dialogue != null && dialogue.text != null) {
         int pipeIdx = dialogue.text.indexOf(124);
         if (pipeIdx > 0 && pipeIdx < 40) {
            dialogue = new DialogueEntry(dialogue.npc, dialogue.text.substring(pipeIdx + 1).trim());
         }
      }

      this.englishDialogues.add(dialogue);
   }

   public List<DialogueEntry> getRussianDialogues() {
      return this.russianDialogues;
   }

   public void addRussianDialogue(DialogueEntry dialogue) {
      this.russianDialogues.add(dialogue);
   }

   public List<String> getRussianDialogueTexts() {
      List<String> texts = new ArrayList<>();

      for (DialogueEntry d : this.russianDialogues) {
         texts.add(d.npc + ": " + d.text);
      }

      return texts;
   }

   public boolean matchesObjective(String trackerObjective) {
      if (trackerObjective != null && this.englishObjective != null) {
         String normalizedTracker = this.normalizeObjective(trackerObjective);
         String normalizedStage = this.normalizeObjective(this.englishObjective);
         if (normalizedTracker.equals(normalizedStage)) {
            return true;
         } else if (!normalizedTracker.contains(normalizedStage) && !normalizedStage.contains(normalizedTracker)) {
            String trackerAction = this.extractActionTarget(normalizedTracker);
            String stageAction = this.extractActionTarget(normalizedStage);
            return !trackerAction.isEmpty() && trackerAction.equals(stageAction);
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private String normalizeObjective(String objective) {
      if (objective == null) {
         return "";
      }

      String normalized = objective.toLowerCase();
      normalized = normalized.replaceAll("\\[[-\\d,\\s]+\\]", "");
      normalized = normalized.replaceAll("\\s+at\\s+$", "");
      normalized = normalized.replaceAll("\\s+", " ").trim();
      return normalized.replaceAll("[»]", "").trim();
   }

   private String extractActionTarget(String objective) {
      if (objective != null && !objective.isEmpty()) {
         String[] words = objective.split("\\s+");
         if (words.length < 2) {
            return objective;
         }

         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < Math.min(4, words.length); i++) {
            String word = words[i].toLowerCase();
            if (i > 2 && (word.equals("in") || word.equals("at") || word.equals("from"))) {
               break;
            }

            if (sb.length() > 0) {
               sb.append(" ");
            }

            sb.append(word);
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   @Override
   public String toString() {
      return "QuestStage{stage=" + this.stageNumber + ", objective='" + this.englishObjective + "', dialogues=" + this.englishDialogues.size() + "}";
   }
}
