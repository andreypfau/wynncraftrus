package com.wynncraft.translator.render;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class TooltipPainter {
   private static final Map<String, Integer> RARITY_COLORS = new HashMap<>();
   static final int BG_COLOR = -267386864;
   static final int VANILLA_BORDER_TOP = -11534081;
   static final int VANILLA_BORDER_BOT = -14155696;

   private TooltipPainter() {
   }

   public static void drawRarityTooltip(
      GuiGraphics graphics, Font font, List<Component> lines, int x, int y, int screenWidth, int screenHeight, String detectedRarity
   ) {
      if (lines != null && !lines.isEmpty()) {
         int rarityColor = RARITY_COLORS.getOrDefault(detectedRarity, -1068105729);
         int borderStart = rarityColor;
         int borderEnd = darken(rarityColor, 0.5F);
         int tooltipWidth = computeWidth(lines, font) + 8;
         int tooltipHeight = lines.size() * 10 + 6;
         x = clamp(x, 4, screenWidth - tooltipWidth - 4);
         y = clamp(y, 4, screenHeight - tooltipHeight - 4);
         int left = x - 4;
         int top = y - 4;
         int right = x + tooltipWidth + 4;
         int bottom = y + tooltipHeight + 4;
         graphics.fill(left, top, right, bottom, -267386864);
         graphics.fillGradient(left, top, right, top + 2, borderStart, borderStart);
         graphics.fillGradient(left, bottom - 2, right, bottom, borderEnd, borderEnd);
         graphics.fillGradient(left, top, left + 2, bottom, borderStart, borderEnd);
         graphics.fillGradient(right - 2, top, right, bottom, borderStart, borderEnd);
         int highlight = lighten(borderStart, 0.3F);
         graphics.fill(left + 2, top + 2, right - 2, top + 3, highlight);
         graphics.fill(left + 2, top + 2, left + 3, bottom - 2, highlight);
         int textY = y;

         for (Component line : lines) {
            if (line != null && !line.getString().isEmpty()) {
               graphics.drawString(font, line.getVisualOrderText(), x, textY, -1);
            }

            textY += 10;
         }
      }
   }

   public static void drawVanillaStyleTooltip(GuiGraphics graphics, Font font, List<Component> lines, int x, int y) {
      if (lines != null && !lines.isEmpty()) {
         int tooltipWidth = computeWidth(lines, font) + 8;
         int tooltipHeight = lines.size() * 10 + 6;
         int x1 = x - 3;
         int y1 = y - 3;
         int x2 = x + tooltipWidth + 3;
         int y2 = y + tooltipHeight + 3;
         graphics.fill(x1 - 1, y1, x2 + 1, y2, -267386864);
         graphics.fill(x1, y1 - 1, x2, y2 + 1, -267386864);
         graphics.fillGradient(x1, y1 + 1, x1 + 1, y2, -11534081, -14155696);
         graphics.fillGradient(x2, y1 + 1, x2 + 1, y2, -11534081, -14155696);
         graphics.fill(x1, y1, x2 + 1, y1 + 1, -11534081);
         graphics.fill(x1, y2, x2 + 1, y2 + 1, -14155696);
         int textY = y;
         boolean first = true;

         for (Component line : lines) {
            if (line != null && !line.getString().isEmpty()) {
               graphics.drawString(font, line, x, textY, -1, true);
            }

            textY += 10;
            if (first) {
               textY += 2;
               first = false;
            }
         }
      }
   }

   public static String detectRarity(List<Component> lines) {
      if (lines != null && !lines.isEmpty()) {
         String[] rarities = new String[]{"MYTHIC", "FABLED", "LEGENDARY", "RARE", "UNIQUE", "SET", "CRAFTED", "NORMAL"};

         for (Component line : lines) {
            if (line != null) {
               String upper = line.getString().toUpperCase();

               for (String rarity : rarities) {
                  if (upper.contains(rarity)) {
                     return rarity;
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static int getRarityColor(String rarity) {
      return RARITY_COLORS.getOrDefault(rarity, -1068105729);
   }

   static int computeWidth(List<Component> lines, Font font) {
      int max = 0;

      for (Component line : lines) {
         if (line != null) {
            int w = font.width(line);
            if (w > max) {
               max = w;
            }
         }
      }

      return max;
   }

   private static int clamp(int value, int min, int max) {
      return Math.max(min, Math.min(max, value));
   }

   static int darken(int color, float factor) {
      int a = color >> 24 & 0xFF;
      int r = (int)((color >> 16 & 0xFF) * factor);
      int g = (int)((color >> 8 & 0xFF) * factor);
      int b = (int)((color & 0xFF) * factor);
      return a << 24 | r << 16 | g << 8 | b;
   }

   static int lighten(int color, float factor) {
      int a = color >> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      r = (int)(r + (255 - r) * factor);
      g = (int)(g + (255 - g) * factor);
      b = (int)(b + (255 - b) * factor);
      return a << 24 | r << 16 | g << 8 | b;
   }

   static {
      RARITY_COLORS.put("NORMAL", -1056964609);
      RARITY_COLORS.put("UNIQUE", -1056964779);
      RARITY_COLORS.put("RARE", -1057008129);
      RARITY_COLORS.put("LEGENDARY", -1068105729);
      RARITY_COLORS.put("FABLED", -1057008299);
      RARITY_COLORS.put("MYTHIC", -1062600534);
      RARITY_COLORS.put("SET", -1068105899);
      RARITY_COLORS.put("CRAFTED", -1073698134);
   }
}
