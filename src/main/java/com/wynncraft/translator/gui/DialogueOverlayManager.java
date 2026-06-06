package com.wynncraft.translator.gui;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;

public class DialogueOverlayManager {
   private static DialogueOverlayManager instance;
   private String currentQuestName = "";
   private String currentQuestType = "";
   private String currentObjective = "";

   private DialogueOverlayManager() {
   }

   public static DialogueOverlayManager getInstance() {
      if (instance == null) {
         instance = new DialogueOverlayManager();
      }

      return instance;
   }

   public void onQuestTrackerUpdate(String questType, String questName, String objective) {
      if (questName != null && !questName.isEmpty()) {
         boolean questChanged = !questName.equals(this.currentQuestName);
         boolean objectiveChanged = !this.safeEquals(objective, this.currentObjective);
         if (!questChanged && objectiveChanged) {
         }

         this.currentQuestName = questName;
         this.currentQuestType = questType != null ? questType : "";
         this.currentObjective = objective != null ? objective : "";
         WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
         if (client != null) {
            TranslationManager tm = client.getTranslationManager();
            if (tm != null) {
               if (questChanged && !questName.isEmpty()) {
                  tm.setCurrentTrackedQuest(tm.resolveEnglishQuestName(questName));
               }

               if (objectiveChanged && objective != null && !objective.isEmpty()) {
                  tm.setCurrentTrackedObjective(objective);
               }
            }
         }
      }
   }

   public void tick() {
   }

   public void toggleDialogueWindow() {
   }

   public String getCurrentQuestName() {
      return this.currentQuestName;
   }

   public String getCurrentObjective() {
      return this.currentObjective;
   }

   public void reset() {
      this.currentQuestName = "";
      this.currentQuestType = "";
      this.currentObjective = "";
   }

   private boolean safeEquals(String a, String b) {
      if (a == null && b == null) {
         return true;
      } else {
         return a != null && b != null ? a.equals(b) : false;
      }
   }
}
