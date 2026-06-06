package com.wynncraft.translator.render;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class WynnStyleTooltipRenderer {
   private static final int BACKGROUND = -267386864;
   private static final int BORDER_START = 1347420415;
   private static final int BORDER_END = 1344798847;
   private static final int PADDING = 4;
   private static final int LINE_HEIGHT = 10;
   private static final int GAP = 8;

   public static void renderTranslatedTooltip(
      GuiGraphics graphics, List<Component> originalTooltip, int originalX, int originalY, int originalWidth, int originalHeight
   ) {
      if (originalTooltip != null && !originalTooltip.isEmpty()) {
         WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
         if (instance != null && instance.isEnabled()) {
            TranslationManager manager = instance.getTranslationManager();
            if (manager != null) {
               Minecraft mc = Minecraft.getInstance();
               Font font = mc.font;
               ArrayList<String> translatedLines = new ArrayList<>();
               boolean hasTranslation = false;

               for (int i = 0; i < originalTooltip.size(); i++) {
                  Component line = originalTooltip.get(i);
                  String lineString = line.getString();
                  String clean = cleanForTranslation(lineString);
                  if (clean.isEmpty()) {
                     translatedLines.add("");
                  } else {
                     String translated = manager.translatePartial(clean);
                     if (!translated.equals(clean)) {
                        translatedLines.add("§f" + translated);
                        hasTranslation = true;
                     } else {
                        translatedLines.add("§7" + clean);
                     }
                  }
               }

               if (hasTranslation) {
                  int width = 0;

                  for (String lineString : translatedLines) {
                     int w = font.width(lineString);
                     if (w > width) {
                        width = w;
                     }
                  }

                  width = Math.max(width + 8, 60);
                  int height = translatedLines.size() * 10 + 8;
                  int n = originalX - width - 8;
                  int y = originalY;
                  int screenWidth = mc.getWindow().getGuiScaledWidth();
                  int screenHeight = mc.getWindow().getGuiScaledHeight();
                  if (n >= 4) {
                     if (y + height > screenHeight - 4) {
                        y = screenHeight - height - 4;
                     }

                     if (y < 4) {
                        y = 4;
                     }

                     int x1 = n;
                     int y1 = y;
                     int x2 = n + width;
                     int y2 = y + height;
                     graphics.fill(x1, y1, x2, y2, -267386864);
                     graphics.fill(x1, y1, x1 + 1, y2, 1347420415);
                     graphics.fill(x2 - 1, y1, x2, y2, 1347420415);
                     graphics.fill(x1, y1, x2, y1 + 1, 1347420415);
                     graphics.fill(x1, y2 - 1, x2, y2, 1344798847);
                     int textX = x1 + 4;
                     int textY = y1 + 4;

                     for (String lineString : translatedLines) {
                        if (!lineString.isEmpty()) {
                           graphics.drawString(font, lineString, textX, textY, 16777215);
                        }

                        textY += 10;
                     }
                  }
               }
            }
         }
      }
   }

   private static String cleanForTranslation(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               i += 2;
            } else if (Character.isHighSurrogate(c)) {
               if (i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) {
                  i += 2;
               } else {
                  i++;
               }
            } else if (Character.isLowSurrogate(c)) {
               i++;
            } else if (c >= '\ue000' && c <= '\uf8ff') {
               i++;
            } else if (Character.isISOControl(c) && c != ' ') {
               i++;
            } else {
               sb.append(c);
               i++;
            }
         }

         return sb.toString().replaceAll("\\s+", " ").trim();
      } else {
         return "";
      }
   }
}
