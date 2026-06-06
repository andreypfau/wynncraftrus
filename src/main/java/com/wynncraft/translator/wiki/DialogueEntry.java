package com.wynncraft.translator.wiki;

public class DialogueEntry {
   public final String npc;
   public final String text;

   public DialogueEntry(String npc, String text) {
      this.npc = npc;
      this.text = text;
   }

   public String getNpc() {
      return this.npc;
   }

   public String getText() {
      return this.text;
   }

   @Override
   public String toString() {
      return this.npc + ": " + this.text;
   }
}
