package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.util.TextTranslationHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Screen.class)
public abstract class ScreenMixin {
   @ModifyArg(
      method = "renderBackground",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
      ),
      index = 1,
      require = 0
   )
   private Component translateRenderedTitle(Component original) {
      if (original == null) {
         return original;
      }

      WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
      if (instance == null || !instance.isEnabled()) {
         return original;
      }

      if (!instance.getConfigManager().getConfig().translateUI) {
         return original;
      }

      try {
         return TextTranslationHelper.translateText(original);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Error translating screen title", e);
         return original;
      }
   }
}
