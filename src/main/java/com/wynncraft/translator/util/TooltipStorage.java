package com.wynncraft.translator.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

public class TooltipStorage {
   private static List<Component> originalTooltip = new ArrayList<>();
   private static List<Component> translatedTooltip = new ArrayList<>();
   private static String lastOriginalKey = "";
   private static int tooltipX = 0;
   private static int tooltipY = 0;
   private static int tooltipWidth = 0;
   private static int tooltipHeight = 0;
   private static int mouseX = 0;
   private static int mouseY = 0;
   private static String itemRarity = null;
   private static boolean isBeingRendered = false;
   private static boolean isDataFresh = false;

   public static boolean hasOriginalChanged(List<Component> newOriginal) {
      if (newOriginal != null && !newOriginal.isEmpty()) {
         String newKey = computeTooltipKey(newOriginal);
         return !newKey.equals(lastOriginalKey);
      } else {
         return true;
      }
   }

   private static String computeTooltipKey(List<Component> tooltip) {
      if (tooltip != null && !tooltip.isEmpty()) {
         Component first = tooltip.get(0);
         if (first == null) {
            return tooltip.size() + ":null";
         }

         String firstStr = first.getString();
         return tooltip.size() + ":" + (firstStr != null ? firstStr : "null");
      } else {
         return "";
      }
   }

   public static void setLastOriginalTooltip(List<Component> tooltip) {
      originalTooltip = tooltip != null ? new ArrayList<>(tooltip) : new ArrayList<>();
      lastOriginalKey = computeTooltipKey(tooltip);
   }

   public static void setLastTranslatedTooltip(List<Component> tooltip) {
      translatedTooltip = tooltip != null ? new ArrayList<>(tooltip) : new ArrayList<>();
      isDataFresh = true;
   }

   public static List<Component> getOriginalTooltip() {
      return !isDataFresh ? new ArrayList<>() : new ArrayList<>(originalTooltip);
   }

   public static List<Component> getOriginalTooltipRaw() {
      return new ArrayList<>(originalTooltip);
   }

   public static String getLastOriginalKey() {
      return lastOriginalKey;
   }

   public static List<Component> getTranslatedTooltip() {
      return !isDataFresh ? new ArrayList<>() : new ArrayList<>(translatedTooltip);
   }

   public static boolean hasTranslatedTooltip() {
      if (!isDataFresh) {
         return false;
      }

      if (translatedTooltip.isEmpty()) {
         return false;
      }

      for (Component line : translatedTooltip) {
         if (line != null && !line.getString().trim().isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public static void clear() {
      if (!isBeingRendered) {
         originalTooltip.clear();
         translatedTooltip.clear();
         lastOriginalKey = "";
         itemRarity = null;
         tooltipWidth = 0;
         isDataFresh = false;
      }
   }

   public static void invalidate() {
      if (!isBeingRendered) {
         isDataFresh = false;
         tooltipWidth = 0;
      }
   }

   public static void resetTooltipWidth() {
      tooltipWidth = 0;
   }

   public static void setItemRarity(String rarity) {
      itemRarity = rarity;
   }

   public static String getItemRarity() {
      return itemRarity;
   }

   public static void markRenderingStart() {
      isBeingRendered = true;
   }

   public static void markRenderingEnd() {
      isBeingRendered = false;
   }

   public static boolean isBeingRendered() {
      return isBeingRendered;
   }

   public static void setTooltipPosition(int x, int y, int width, int height) {
      tooltipX = x;
      tooltipY = y;
      tooltipWidth = width;
      tooltipHeight = height;
   }

   public static void setTooltipPositionWithMouse(int mx, int my, int width, int height, int screenWidth, int screenHeight) {
      tooltipWidth = width;
      tooltipHeight = height;
      mouseX = mx;
      mouseY = my;
      int tx = mx + 12;
      int ty = my - 12;
      if (tx + width > screenWidth - 4) {
         tx = mx - 4 - width;
      }

      if (ty + height > screenHeight - 4) {
         ty = screenHeight - height - 4;
      }

      if (ty < 4) {
         ty = 4;
      }

      tooltipX = tx;
      tooltipY = ty;
   }

   public static int getTooltipX() {
      return tooltipX;
   }

   public static int getTooltipY() {
      return tooltipY;
   }

   public static int getTooltipWidth() {
      return tooltipWidth;
   }

   public static int getTooltipHeight() {
      return tooltipHeight;
   }

   public static int getMouseX() {
      return mouseX;
   }

   public static int getMouseY() {
      return mouseY;
   }

   @Deprecated
   public static long getLastUpdateTime() {
      return isDataFresh ? System.currentTimeMillis() : 0L;
   }
}
