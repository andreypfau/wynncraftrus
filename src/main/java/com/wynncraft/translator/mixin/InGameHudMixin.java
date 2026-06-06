package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.render.NpcDialogueRenderer;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Gui.class, priority = 1500)
public abstract class InGameHudMixin {
   @Unique
   private static final int MAX_WIDTH = 234;
   @Unique
   private static final char SPECIAL_CHAR = '\udaff';
   @Unique
   private static final char ZERO_W_CHAR = '\ue000';
   @Unique
   private static final int STABLE_TICKS = 4;
   @Unique
   private static final Pattern STRUCTURED = Pattern.compile("^\\[(\\d+/\\d+)]\\s*([^:]+):\\s*(.+)$", 32);
   @Unique
   private static final Style[] BODY_STYLES = new Style[5];
   @Unique
   private static boolean isModifying;
   @Unique
   private static String lastKey;
   @Unique
   private static int stableCount;
   @Unique
   private static String cachedTranslation;
   @Unique
   private static Component cachedReplaced;
   @Unique
   private static String cachedSourceKey;

   @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
   private void wynncraft_translator$translateOverlay(Component message, boolean tinted, CallbackInfo ci) {
      if (message != null && !isModifying) {
         WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
         if (mod != null && mod.isEnabled()) {
            if (mod.getConfigManager().getConfig().translateDialogues) {
               try {
                  Component replaced = this.tryReplaceDialogue(message, mod.getTranslationManager());
                  if (replaced != null) {
                     isModifying = true;
                     ((Gui)(Object)this).setOverlayMessage(replaced, tinted);
                     isModifying = false;
                     ci.cancel();
                  }
               } catch (Exception e) {
                  isModifying = false;
                  WynncraftTranslatorClient.LOGGER.error("[InGameHudMixin] error: {}", e.getMessage());
               }
            }
         }
      }
   }

   @Unique
   private Component tryReplaceDialogue(Component message, TranslationManager tm) {
      MutableComponent root = message.copy();
      List<Component> siblings = root.getSiblings();
      ArrayList<Integer> textIndices = new ArrayList<>();
      ArrayList<Component> textSibs = new ArrayList<>();

      for (int i = 0; i < siblings.size(); i++) {
         Component sib = siblings.get(i);
         if (sib.getStyle().getFont() != null && sib.getStyle().getFont().toString().contains("body_")) {
            String clean = this.extractCleanText(sib.getString());
            if (!clean.trim().isEmpty()) {
               textIndices.add(i);
               textSibs.add(sib);
            }
         }
      }

      if (textSibs.isEmpty()) {
         return this.tryStructuredFallback(message, tm);
      }

      StringBuilder keyBuilder = new StringBuilder();

      for (Component sib : textSibs) {
         if (keyBuilder.length() > 0) {
            keyBuilder.append(" ");
         }

         keyBuilder.append(this.extractCleanText(sib.getString()));
      }

      String key = keyBuilder.toString().trim().replaceAll(" +", " ");
      if (key.isEmpty()) {
         return null;
      }

      String playerName = this.getPlayerName();
      if (playerName != null && !playerName.isEmpty()) {
         key = key.replace(playerName, "<playername>");
      }

      if (!key.equals(lastKey)) {
         lastKey = key;
         stableCount = 1;
         cachedTranslation = null;
         cachedReplaced = null;
         cachedSourceKey = null;
         return null;
      }

      stableCount++;
      if (stableCount < 4) {
         return null;
      }

      if (key.equals(cachedSourceKey) && cachedReplaced != null) {
         return cachedReplaced;
      }

      if (cachedTranslation == null) {
         cachedTranslation = this.getTranslation(tm, key);
      }

      if (cachedTranslation != null && !cachedTranslation.equals(key)) {
         String translation = cachedTranslation;
         if (playerName != null && !playerName.isEmpty()) {
            translation = translation.replace("<playername>", playerName);
         }

         ArrayList<String> lines = this.splitTextIntoLines(translation, BODY_STYLES[0]);
         if (lines.isEmpty()) {
            return null;
         }

         TextColor origColor = textSibs.get(0).getStyle().getColor();
         if (textSibs.size() == 1) {
            String rawText = textSibs.get(0).getString();
            String startPos = rawText.length() >= 2 && Character.isHighSurrogate(rawText.charAt(0)) ? rawText.substring(0, 2) : "";
            int originalWidth = this.getRenderWidth(textSibs.get(0));
            MutableComponent copy = Component.literal(startPos).setStyle(BODY_STYLES[0]);

            for (int i = 0; i < lines.size() && i < 5; i++) {
               Style ls = origColor != null ? BODY_STYLES[i].withColor(origColor) : BODY_STYLES[i];
               MutableComponent line = this.parseBrackets(lines.get(i), ls);
               line = this.manageWidth(line);
               copy.append(line);
            }

            int adjust = originalWidth - this.getRenderWidth(copy);
            copy = this.applyWidthAdjust(copy, adjust, BODY_STYLES[0]);
            siblings.set(textIndices.get(0), copy);
         } else {
            Style ls0 = origColor != null ? BODY_STYLES[0].withColor(origColor) : BODY_STYLES[0];
            MutableComponent copy = this.parseBrackets(lines.get(0), ls0);

            for (int i = 1; i < lines.size() && i < 5; i++) {
               copy = this.manageWidth(copy);
               Style ls = origColor != null ? BODY_STYLES[i].withColor(origColor) : BODY_STYLES[i];
               copy.append(this.parseBrackets(lines.get(i), ls));
            }

            int originalTotalWidth = this.getRenderWidth(message);
            siblings.set(textIndices.get(0), copy);
            int lastTextIdx = textIndices.get(textIndices.size() - 1);
            int cursorResetIdx = -1;

            for (int i = lastTextIdx + 1; i < siblings.size(); i++) {
               Component sib = siblings.get(i);
               String sibStr = sib.getString();
               boolean hasSurrogate = sibStr.chars().anyMatch(c -> c >= 55296 && c <= 57343);
               if (sib.getStyle().getFont() != null && sib.getStyle().getFont().toString().contains("body_") && sibStr.length() <= 2 && hasSurrogate) {
                  cursorResetIdx = i;
                  break;
               }
            }

            int clearEnd = cursorResetIdx > 0 ? cursorResetIdx : lastTextIdx + 1;

            for (int i = textIndices.get(0) + 1; i < clearEnd; i++) {
               Component sib = siblings.get(i);
               if (sib.getStyle().getFont() != null && sib.getStyle().getFont().toString().contains("body_")) {
                  siblings.set(i, Component.literal(""));
               }
            }

            int newTotalWidth = this.getRenderWidth(root);
            int diff = originalTotalWidth - newTotalWidth;
            copy = this.applyWidthAdjust(copy, diff, BODY_STYLES[0]);
            siblings.set(textIndices.get(0), copy);
         }

         NpcDialogueRenderer.clear();
         cachedSourceKey = key;
         cachedReplaced = root;
         return root;
      } else {
         cachedSourceKey = key;
         cachedReplaced = null;
         return null;
      }
   }

   @Unique
   private Component tryStructuredFallback(Component message, TranslationManager tm) {
      String raw = message.getString();
      Matcher m = STRUCTURED.matcher(raw);
      if (!m.find()) {
         return null;
      }

      String npcRaw = NpcDialogueRenderer.normalizeDialogue(m.group(2).trim());
      String diagRaw = NpcDialogueRenderer.normalizeDialogue(m.group(3).trim());
      String diagTr = this.getTranslation(tm, diagRaw);
      if (diagTr == null || diagTr.equals(diagRaw)) {
         diagTr = diagRaw;
      }

      NpcDialogueRenderer.setCurrentDialogue(npcRaw, diagRaw);
      if (!diagTr.equals(diagRaw)) {
         NpcDialogueRenderer.updateCurrentDialogue(npcRaw, diagRaw, diagTr);
      }

      return null;
   }

   @Unique
   private String extractCleanText(String text) {
      if (text.length() <= 2) {
         return "";
      }

      StringBuilder out = new StringBuilder();
      boolean skipNext = false;

      for (char c : text.toCharArray()) {
         if (skipNext) {
            skipNext = false;
         } else if (c == '\udaff') {
            out.append(" ");
            skipNext = true;
         } else if (c >= '\ud800' && c <= '\udbff') {
            skipNext = true;
         } else if ((c < '\udc00' || c > '\udfff') && (c < '\ue000' || c > '\uf8ff')) {
            out.append(c);
         }
      }

      return out.toString();
   }

   @Unique
   private ArrayList<String> splitTextIntoLines(String text, Style style) {
      ArrayList<String> lines = new ArrayList<>();
      String remaining = text;

      while (!remaining.isEmpty()) {
         if (lines.size() == 5) {
            lines.set(4, lines.get(4) + " " + remaining);
            break;
         }

         if (this.getRenderWidth(Component.literal(remaining).setStyle(style)) <= 234) {
            lines.add(remaining);
            break;
         }

         int split = this.findBestSplitIndex(remaining, style, 234);
         if (split <= 0) {
            split = 1;
         }

         lines.add(remaining.substring(0, split).stripTrailing());
         remaining = remaining.substring(split).stripLeading();
      }

      return lines;
   }

   @Unique
   private int findBestSplitIndex(String text, Style style, int maxWidth) {
      int lo = 0;
      int hi = text.length();

      while (lo < hi) {
         int mid = lo + hi + 1 >>> 1;
         if (this.getRenderWidth(Component.literal(text.substring(0, mid)).setStyle(style)) <= maxWidth) {
            lo = mid;
         } else {
            hi = mid - 1;
         }
      }

      int space = text.lastIndexOf(32, lo);
      return space > 0 ? space : lo;
   }

   @Unique
   private MutableComponent manageWidth(MutableComponent component) {
      int width = this.getRenderWidth(component);
      if (width == 0) {
         return component;
      }

      String ctrl;
      if (width > 0) {
         ctrl = "\udaff" + (char)(57344 - width);
      } else {
         int needed = -width;
         int spaces = (needed + 3) / 4;
         int mod = needed % 4;
         StringBuilder sb = new StringBuilder(" ".repeat(spaces));
         if (mod != 0) {
            sb.append('\udaff').append((char)(57344 - (4 - mod)));
         }

         ctrl = sb.toString();
      }

      return component.append(Component.literal(ctrl).setStyle(component.getStyle()));
   }

   @Unique
   private MutableComponent applyWidthAdjust(MutableComponent text, int diff, Style style) {
      if (diff == 0) {
         return text;
      }

      String ctrl;
      if (diff > 0) {
         int spaces = (diff + 3) / 4;
         int mod = diff % 4;
         StringBuilder sb = new StringBuilder(" ".repeat(spaces));
         if (mod != 0) {
            sb.append('\udaff').append((char)(57344 - (4 - mod)));
         }

         ctrl = sb.toString();
      } else {
         ctrl = "\udaff" + (char)(57344 - -diff);
      }

      return text.append(Component.literal(ctrl).setStyle(style));
   }

   @Unique
   private MutableComponent parseBrackets(String text, Style base) {
      MutableComponent result = Component.literal("").setStyle(base);
      int last = 0;

      for (int start = text.indexOf(91); start != -1; start = text.indexOf(91, last)) {
         int end = text.indexOf(93, start);
         if (end == -1) {
            break;
         }

         if (start > last) {
            result.append(Component.literal(text.substring(last, start)).setStyle(base));
         }

         result.append(Component.literal(text.substring(start, end + 1)).setStyle(base.withColor(ChatFormatting.AQUA)));
         last = end + 1;
      }

      if (last < text.length()) {
         result.append(Component.literal(text.substring(last)).setStyle(base));
      }

      return result;
   }

   @Unique
   private int getRenderWidth(Component text) {
      return Minecraft.getInstance().font.width(text);
   }

   @Unique
   private String getTranslation(TranslationManager tm, String text) {
      if (tm != null && text != null && !text.isEmpty()) {
         String t = tm.getDialogueTranslationOnly(text);
         if (t != null && !t.equals(text)) {
            return t;
         }

         t = tm.translateDialogue(text);
         return t != null && !t.equals(text) ? t : null;
      } else {
         return null;
      }
   }

   @Unique
   private String getPlayerName() {
      try {
         Minecraft mc = Minecraft.getInstance();
         return mc != null && mc.player != null ? mc.player.getName().getString() : null;
      } catch (Exception e) {
         return null;
      }
   }

   static {
      for (int i = 0; i < 5; i++) {
         BODY_STYLES[i] = Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("wynncraft_translator", "dialogue/body_" + i)));
      }

      isModifying = false;
      lastKey = null;
      stableCount = 0;
      cachedTranslation = null;
      cachedReplaced = null;
      cachedSourceKey = null;
   }
}
