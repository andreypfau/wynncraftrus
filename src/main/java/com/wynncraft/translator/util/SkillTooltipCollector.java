package com.wynncraft.translator.util;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class SkillTooltipCollector {
   private static final FontDescription DEFAULT_FONT = FontDescription.DEFAULT;
   private static final List<SkillTooltipCollector.SkillTooltipLine> collectedLines = new ArrayList<>();
   private static long lastLineTime = 0L;
   private static boolean isCollecting = false;

   public static void startCollecting() {
      isCollecting = true;
      lastLineTime = System.currentTimeMillis();
      collectedLines.clear();
   }

   public static void collectLine(String text, Style style) {
      if (text != null && !text.isEmpty()) {
         long now = System.currentTimeMillis();
         String cleanText = text.replaceAll("§.", "").trim();
         if (!isCollecting && isSkillTooltipIndicator(cleanText)) {
            isCollecting = true;
            collectedLines.clear();
            lastLineTime = now;
         }

         if (isCollecting) {
            if (now - lastLineTime > 50L) {
               finalizeCollection();
               if (!isSkillTooltipIndicator(cleanText)) {
                  return;
               }

               isCollecting = true;
               collectedLines.clear();
               lastLineTime = now;
            }

            collectedLines.add(new SkillTooltipCollector.SkillTooltipLine(text, style));
            lastLineTime = now;
         }
      }
   }

   private static boolean isSkillTooltipIndicator(String text) {
      if (text.contains("Click Combo:")) {
         return true;
      } else {
         return text.matches(".*Mana Cost: \\d+.*") ? true : text.contains("Required Ability:");
      }
   }

   public static void finalizeCollection() {
      if (isCollecting && !collectedLines.isEmpty()) {
         boolean hasSkillIndicator = false;

         for (SkillTooltipCollector.SkillTooltipLine line : collectedLines) {
            String cleanText = line.text.replaceAll("§.", "").trim();
            if (isSkillTooltipIndicator(cleanText)) {
               hasSkillIndicator = true;
               break;
            }
         }

         if (!hasSkillIndicator) {
            collectedLines.clear();
            isCollecting = false;
         } else {
            WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
            if (instance != null && instance.isEnabled()) {
               TranslationManager manager = instance.getTranslationManager();
               if (manager == null) {
                  collectedLines.clear();
                  isCollecting = false;
               } else {
                  ArrayList<Component> originalLines = new ArrayList<>();
                  ArrayList<Component> translatedLines = new ArrayList<>();

                  for (SkillTooltipCollector.SkillTooltipLine line : collectedLines) {
                     MutableComponent original = Component.literal(line.text).setStyle(line.style);
                     originalLines.add(original);
                     String translated = translateSkillLine(line.text, manager);
                     Style styleWithFont = (line.style != null ? line.style : Style.EMPTY).withFont(DEFAULT_FONT);
                     MutableComponent translatedComp = Component.literal(translated).setStyle(styleWithFont);
                     translatedLines.add(translatedComp);
                  }

                  if (!translatedLines.isEmpty()) {
                     TooltipStorage.setLastOriginalTooltip(originalLines);
                     TooltipStorage.setLastTranslatedTooltip(translatedLines);
                  }

                  collectedLines.clear();
                  isCollecting = false;
               }
            } else {
               collectedLines.clear();
               isCollecting = false;
            }
         }
      } else {
         isCollecting = false;
      }
   }

   private static String translateSkillLine(String text, TranslationManager manager) {
      if (text != null && !text.isEmpty()) {
         String exact = manager.getSkillTranslation(text);
         if (exact != null) {
            return exact;
         }

         String partial = manager.translateSkillPartial(text);
         return partial != null && !partial.equals(text) ? partial : text;
      } else {
         return text;
      }
   }

   public static boolean isCollecting() {
      return isCollecting;
   }

   public static class SkillTooltipLine {
      public final String text;
      public final Style style;

      public SkillTooltipLine(String text, Style style) {
         this.text = text;
         this.style = style != null ? style.withFont(SkillTooltipCollector.DEFAULT_FONT) : Style.EMPTY.withFont(SkillTooltipCollector.DEFAULT_FONT);
      }
   }
}
