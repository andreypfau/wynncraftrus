package com.wynncraft.translator.util;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;

public class TooltipData {
   private static List<Component> lastTooltipLines = new CopyOnWriteArrayList<>();
   private static int lastMouseX = 0;
   private static int lastMouseY = 0;

   public static void setLastTooltip(List<Component> lines, int mouseX, int mouseY) {
      lastTooltipLines = new CopyOnWriteArrayList<>(lines);
      lastMouseX = mouseX;
      lastMouseY = mouseY;
   }

   public static List<Component> getLastTooltipLines() {
      return lastTooltipLines;
   }

   public static int getLastMouseX() {
      return lastMouseX;
   }

   public static int getLastMouseY() {
      return lastMouseY;
   }

   public static void clear() {
      lastTooltipLines.clear();
      lastMouseX = 0;
      lastMouseY = 0;
   }
}
