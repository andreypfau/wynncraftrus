package com.wynncraft.translator.render;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

public final class TooltipPositioner {
   private static final int GAP = 16;

   private TooltipPositioner() {
   }

   public static TooltipPositioner.Position forSpecialScreen(
      int mouseX, int mouseY, int origWidth, int origHeight, int translatedWidth, int translatedHeight, int screenWidth, int screenHeight
   ) {
      int origX = clampX(mouseX + 12, origWidth, screenWidth);
      int origY = clampY(mouseY - 12, origHeight, screenHeight);
      return placeLeftThenRightThenBelow(origX, origY, origWidth, origHeight, translatedWidth, translatedHeight, screenWidth, screenHeight);
   }

   public static TooltipPositioner.Position forDualTooltip(
      int mouseX,
      int mouseY,
      int storedX,
      int storedY,
      int storedW,
      int ourWidth,
      int ourHeight,
      List<Component> originalLines,
      Font font,
      int screenWidth,
      int screenHeight
   ) {
      int origWidth;
      int origX;
      int origY;
      if (storedW > 0) {
         origWidth = storedW;
         origX = storedX;
         origY = storedY;
      } else {
         origWidth = computeTextWidth(originalLines, font) + 8;
         if (origWidth <= 8) {
            origWidth = 160;
         }

         int origHeight = Math.max(originalLines.size() * 10 + 6, ourHeight);
         origX = clampX(mouseX + 12, origWidth, screenWidth);
         origY = clampY(mouseY - 12, origHeight, screenHeight);
      }

      int GAP_DUAL = 8;
      int tooltipX = origX + origWidth + 8;
      int tooltipY = origY;
      if (tooltipX + ourWidth + 4 > screenWidth) {
         tooltipX = origX - ourWidth - 8;
      }

      tooltipX = clamp(tooltipX, 4, screenWidth - ourWidth - 4);
      tooltipY = clamp(tooltipY, 4, screenHeight - ourHeight - 4);
      return new TooltipPositioner.Position(tooltipX, tooltipY);
   }

   public static TooltipPositioner.Position forSubscriptionPrompt(
      int mouseX, int mouseY, int origWidth, int promptWidth, int totalHeight, int screenWidth, int screenHeight
   ) {
      int OUTER_PAD = 8;
      int px = mouseX + 12 + origWidth + 4;
      int py = mouseY - 12;
      int totalBoxWidth = promptWidth;
      if (px - 8 + totalBoxWidth > screenWidth - 4) {
         px = mouseX + 12 - totalBoxWidth + 8 - 16;
      }

      if (px - 8 < 4) {
         px = mouseX + 12 + 8;
      }

      py = clamp(py, 4, screenHeight - totalHeight - 4);
      return new TooltipPositioner.Position(px, py);
   }

   private static TooltipPositioner.Position placeLeftThenRightThenBelow(
      int origX, int origY, int origWidth, int origHeight, int translatedWidth, int translatedHeight, int screenWidth, int screenHeight
   ) {
      int tooltipX = origX - translatedWidth - 16;
      int tooltipY = origY;
      if (tooltipX < 4) {
         tooltipX = origX + origWidth + 16;
      }

      if (tooltipX + translatedWidth > screenWidth - 4) {
         tooltipX = Math.max(4, origX);
         tooltipY = origY + origHeight + 16;
      }

      tooltipY = clamp(tooltipY, 4, screenHeight - translatedHeight - 4);
      return new TooltipPositioner.Position(tooltipX, tooltipY);
   }

   static int computeTextWidth(List<Component> lines, Font font) {
      int maxWidth = 0;

      for (Component line : lines) {
         if (line != null) {
            int w = font.width(line);
            if (w > maxWidth) {
               maxWidth = w;
            }
         }
      }

      return maxWidth;
   }

   private static int clampX(int preferred, int width, int screenWidth) {
      int x = preferred;
      if (x + width > screenWidth - 4) {
         x = preferred - width - 4 - 12;
      }

      return Math.max(4, x);
   }

   private static int clampY(int preferred, int height, int screenHeight) {
      int y = preferred;
      if (y + height > screenHeight - 4) {
         y = screenHeight - height - 4;
      }

      return Math.max(4, y);
   }

   private static int clamp(int value, int min, int max) {
      return Math.max(min, Math.min(max, value));
   }

   public static final class Position {
      public final int x;
      public final int y;

      Position(int x, int y) {
         this.x = x;
         this.y = y;
      }
   }
}
