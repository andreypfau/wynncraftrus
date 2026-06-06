package com.wynncraft.translator.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class QuestDialogueScreen extends Screen {
   public QuestDialogueScreen(String questName, String objective) {
      super(Component.literal(""));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public String getQuestName() {
      return "";
   }
}
