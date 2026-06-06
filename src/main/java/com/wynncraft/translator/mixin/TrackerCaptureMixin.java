package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.integration.WynntilsIntegration;
import com.wynncraft.translator.render.QuestTrackerOverlay;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class TrackerCaptureMixin {
   @Unique
   private static final Pattern QUEST_TYPE_PATTERN = Pattern.compile("^.*?(Quest|Mini-Quest|Cave|Discovery|Secret Discovery)\\s*[-–—]\\s*(.+?)\\s*$", 2);
   @Unique
   private static final Pattern COORDS_PATTERN = Pattern.compile("\\[(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\]");
   @Unique
   private static final Pattern OBJECTIVE_WITH_COORDS_PATTERN = Pattern.compile("^(.+?)\\s+at\\s+(\\[.+\\])\\s*$", 2);
   @Unique
   private static long lastCaptureTime = 0L;
   @Unique
   private static String capturedType = "";
   @Unique
   private static String capturedName = "";
   @Unique
   private static String capturedObjective = "";
   @Unique
   private static String capturedCoords = "";
   @Unique
   private static final float RIGHT_SIDE_THRESHOLD = 0.5F;
   @Unique
   private static long lastDebugTime = 0L;

   @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V", at = @At("HEAD"))
   private void wynncraft_translator$captureString(Font font, String text, int x, int y, int color, boolean shadow, CallbackInfo ci) {
      if (!WynntilsIntegration.isWynntilsDetected() || !WynntilsIntegration.isReflectionAvailable()) {
         this.captureTrackerText(text, x, y);
      }
   }

   @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", at = @At("HEAD"))
   private void wynncraft_translator$captureComponent(Font font, Component text, int x, int y, int color, boolean shadow, CallbackInfo ci) {
      if (!WynntilsIntegration.isWynntilsDetected() || !WynntilsIntegration.isReflectionAvailable()) {
         if (text != null) {
            this.captureTrackerText(text.getString(), x, y);
         }
      }
   }

   @Unique
   private void captureTrackerText(String text, int x, int y) {
      if (text != null && !text.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getWindow() != null) {
            WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
            if (client != null && client.isEnabled()) {
               String stripped = this.stripColorCodes(text);
               if (stripped.length() >= 3) {
                  int screenWidth = mc.getWindow().getGuiScaledWidth();
                  boolean debugMode = client.getConfigManager().getConfig().debugMode;
                  boolean isQuestRelated = stripped.contains("Quest")
                     || stripped.contains("Talk to")
                     || stripped.contains("Grand Youth")
                     || stripped.contains("Isfurus")
                     || stripped.contains("Mini-Quest")
                     || stripped.contains("Cave")
                     || stripped.contains("Discovery");
                  if (debugMode && isQuestRelated) {
                  }

                  if (!stripped.contains("Click")
                     && !stripped.contains("click")
                     && !stripped.contains("v2.")
                     && !stripped.contains("v1.")
                     && !stripped.contains("Lv.")
                     && !stripped.contains("HP")
                     && !stripped.contains("Mana")
                     && !stripped.equals("Search...")
                     && !stripped.contains("Craft Items")
                     && !stripped.contains("XP")
                     && (!stripped.contains("/") || stripped.length() >= 15)) {
                     Matcher typeMatcher = QUEST_TYPE_PATTERN.matcher(stripped);
                     if (typeMatcher.find()) {
                        capturedType = typeMatcher.group(1);
                        capturedName = typeMatcher.group(2).trim();
                        this.updateOverlay();
                     } else {
                        if (stripped.contains("Quest -") || stripped.contains("Quest —") || stripped.contains("Quest –")) {
                           int dashIdx = stripped.indexOf(" -");
                           if (dashIdx == -1) {
                              dashIdx = stripped.indexOf(" —");
                           }

                           if (dashIdx == -1) {
                              dashIdx = stripped.indexOf(" –");
                           }

                           if (dashIdx > 0) {
                              String beforeDash = stripped.substring(0, dashIdx).trim();
                              String afterDash = stripped.substring(dashIdx + 2).trim();
                              if (beforeDash.toLowerCase().contains("quest")) {
                                 capturedType = beforeDash.contains("Mini") ? "Mini-Quest" : "Quest";
                                 capturedName = afterDash;
                                 this.updateOverlay();
                                 return;
                              }
                           }
                        }

                        Matcher objWithCoordsMatcher;
                        if ((objWithCoordsMatcher = OBJECTIVE_WITH_COORDS_PATTERN.matcher(stripped)).find()) {
                           capturedObjective = objWithCoordsMatcher.group(1).trim();
                           capturedCoords = objWithCoordsMatcher.group(2).trim();
                           this.updateOverlay();
                        } else {
                           Matcher coordMatcher = COORDS_PATTERN.matcher(stripped);
                           if (coordMatcher.find()) {
                              capturedCoords = "[" + coordMatcher.group(1) + ", " + coordMatcher.group(2) + ", " + coordMatcher.group(3) + "]";
                              String beforeCoords = stripped.substring(0, coordMatcher.start()).trim();
                              if (beforeCoords.toLowerCase().endsWith(" at")) {
                                 beforeCoords = beforeCoords.substring(0, beforeCoords.length() - 3).trim();
                              }

                              if (!beforeCoords.isEmpty() && beforeCoords.length() > 3) {
                                 capturedObjective = beforeCoords;
                              }

                              this.updateOverlay();
                           } else {
                              capturedObjective = stripped;
                              this.updateOverlay();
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
   private void updateOverlay() {
      long now = System.currentTimeMillis();
      if (now - lastCaptureTime >= 100L) {
         lastCaptureTime = now;
         QuestTrackerOverlay overlay = QuestTrackerOverlay.getInstance();
         overlay.setTrackedQuest(capturedType, capturedName, capturedObjective, capturedCoords);
      }
   }

   @Unique
   private String stripColorCodes(String text) {
      if (text == null) {
         return "";
      }

      String result = text.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      result = result.replaceAll("^[^a-zA-Z0-9\\[]+", "");
      result = result.replaceAll("[\\uE000-\\uF8FF]", "");
      return result.trim();
   }
}
