package com.wynncraft.translator.render;

import java.util.regex.Pattern;

public class NpcDialogueRenderer {
   private static final Pattern NPC_CHAT_PATTERN = Pattern.compile("^\\[(\\d+/\\d+)]\\s*([^:]+):\\s*(.+)$");

   public static void init() {
   }

   public static boolean handleChatMessage(String rawContent) {
      return false;
   }

   public static void setCurrentDialogue(String npcName, String dialogueText) {
   }

   public static void updateCurrentDialogue(String npcName, String original, String translation) {
   }

   public static void clear() {
   }

   public static boolean toggleOverlay() {
      return false;
   }

   public static boolean isOverlayEnabled() {
      return false;
   }

   public static String normalizeDialogue(String text) {
      if (text == null) {
         return "";
      }

      String s = text;
      s = s.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      s = s.replaceAll("[\ue000-\uf8ff]", " ");
      StringBuilder sb = new StringBuilder(s.length());
      int i = 0;

      while (i < s.length()) {
         char c = s.charAt(i);
         if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
            sb.append(' ');
            i += 2;
         } else {
            if (c == '\n' || c == '\r') {
               sb.append(' ');
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               sb.append(' ');
            } else if (c >= ' ' && c != 127) {
               sb.append(c);
            }

            i++;
         }
      }

      s = sb.toString();
      s = s.replace('’', '\'').replace('‘', '\'');
      s = s.replace('“', '"').replace('”', '"');
      s = s.replace("—", "-").replace("–", "-");
      s = s.replace(' ', ' ');
      s = s.replace("…", "...");
      return s.replaceAll("\\s+", " ").trim();
   }
}
