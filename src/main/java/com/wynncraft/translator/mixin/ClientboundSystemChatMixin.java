package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.render.NpcDialogueRenderer;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, priority = 100)
public class ClientboundSystemChatMixin {
   @Unique
   private static final Pattern NPC_END_PATTERN = Pattern.compile("([A-Z][A-Za-z]+(?: [A-Z][A-Za-z]+){0,3})$");
   @Unique
   private static String lastRawBody = "";
   @Unique
   private static String currentEnFull = "";
   @Unique
   private static String currentRuFull = "";
   @Unique
   private static String currentNpc = "";
   @Unique
   private static int fullLengthEN = 0;
   @Unique
   private static long lastChangeMs = 0L;
   @Unique
   private static long translatedAtMs = 0L;
   @Unique
   private static final long DONE_MS = 500L;
   @Unique
   private static final long RETRANSLATE_MS = 60000L;

   @Inject(method = "handleSystemChat", at = @At("HEAD"))
   private void wynncraft_translator$onGameMessage(ClientboundSystemChatPacket packet, CallbackInfo ci) {
      if (packet != null) {
         Component content = packet.content();
         if (content != null && packet.overlay()) {
            String raw = content.getString();
            if (raw.length() >= 100) {
               if (raw.contains("to continue") || raw.contains("continue")) {
                  WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
                  if (mod != null && mod.isEnabled()) {
                     if (mod.getConfigManager().getConfig().translateDialogues) {
                        TranslationManager tm = mod.getTranslationManager();
                        if (tm != null) {
                           String clean = cleanPacket(raw);
                           if (clean.length() >= 8) {
                              String body = clean;
                              int contIdx = clean.indexOf("to continue");
                              if (contIdx >= 0) {
                                 body = clean.substring(contIdx + "to continue".length()).trim();
                              }

                              if (body.length() >= 8) {
                                 String npcName = "NPC";
                                 String diagText = body;
                                 Matcher m = NPC_END_PATTERN.matcher(body);
                                 if (m.find()) {
                                    String candidate = m.group(1).trim();
                                    if (candidate.split(" ").length <= 4 && candidate.length() <= 32) {
                                       npcName = candidate;
                                       diagText = body.substring(0, body.length() - candidate.length()).trim();
                                    }
                                 }

                                 if (diagText.length() >= 8) {
                                    String normText = NpcDialogueRenderer.normalizeDialogue(diagText);
                                    String normNpc = NpcDialogueRenderer.normalizeDialogue(npcName);
                                    long now = System.currentTimeMillis();
                                    boolean isGrowing = normText.length() > lastRawBody.length();
                                    boolean isNewDialogue = !normText.startsWith(
                                          currentEnFull.isEmpty() ? "\u0000" : currentEnFull.substring(0, Math.min(8, currentEnFull.length()))
                                       )
                                       && !currentEnFull.isEmpty()
                                       && normText.length() < lastRawBody.length() - 5;
                                    if (isNewDialogue || currentEnFull.isEmpty()) {
                                       currentEnFull = "";
                                       currentRuFull = "";
                                       fullLengthEN = 0;
                                       translatedAtMs = 0L;
                                    }

                                    lastRawBody = normText;
                                    lastChangeMs = now;
                                    if (currentRuFull.isEmpty() || now - translatedAtMs > 60000L) {
                                       String candidate = normText;
                                       String ruCandidate = bestTranslation(tm, candidate, normNpc);
                                       if (!ruCandidate.equals(candidate)) {
                                          currentEnFull = candidate;
                                          currentRuFull = ruCandidate;
                                          currentNpc = normNpc;
                                          fullLengthEN = candidate.length();
                                          translatedAtMs = now;
                                       }
                                    }

                                    if (!currentRuFull.isEmpty() && fullLengthEN > 0) {
                                       float progress = Math.min(1.0F, (float)normText.length() / fullLengthEN);
                                       int ruCharsToShow = Math.round(progress * currentRuFull.length());
                                       ruCharsToShow = Math.max(0, Math.min(ruCharsToShow, currentRuFull.length()));
                                       if (ruCharsToShow < currentRuFull.length()) {
                                          int nextSpace = currentRuFull.indexOf(32, ruCharsToShow);
                                          if (nextSpace > 0 && nextSpace - ruCharsToShow < 4) {
                                             ruCharsToShow = nextSpace;
                                          }
                                       }

                                       String ruVisible = currentRuFull.substring(0, ruCharsToShow);
                                       NpcDialogueRenderer.setCurrentDialogue(currentNpc, currentEnFull);
                                       NpcDialogueRenderer.updateCurrentDialogue(currentNpc, currentEnFull, ruVisible);
                                    } else {
                                       NpcDialogueRenderer.setCurrentDialogue(normNpc, normText);
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Unique
   private static String bestTranslation(TranslationManager tm, String normalised, String npc) {
      String t = tm.getDialogueTranslationOnly(normalised);
      if (t != null && !t.equals(normalised)) {
         return t;
      }

      t = tm.translateDialogue(normalised);
      return t != null && !t.equals(normalised) ? t : normalised;
   }

   @Unique
   private static String cleanPacket(String raw) {
      String s = raw.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      s = s.replaceAll("[\ue000-\uf8ff]", "");
      StringBuilder sb = new StringBuilder(s.length());
      int i = 0;

      while (i < s.length()) {
         int cp = s.codePointAt(i);
         int charCount = Character.charCount(cp);
         if (cp == 10 || cp == 13) {
            sb.append(' ');
         } else if (cp >= 32 && cp < 57344 && cp != 127) {
            sb.appendCodePoint(cp);
         }

         i += charCount;
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }
}
