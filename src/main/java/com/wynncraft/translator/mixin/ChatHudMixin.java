package com.wynncraft.translator.mixin;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.util.TextTranslationHelper;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ChatComponent.class, priority = 9999)
public abstract class ChatHudMixin {
   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private Component processAllChatModifications(Component message) {
      if (message == null) {
         return message;
      }

      WynncraftTranslatorClient instance = WynncraftTranslatorClient.getInstance();
      if (instance == null || !instance.isEnabled()) {
         return message;
      }

      if (!instance.getConfigManager().getConfig().translateChat) {
         return message;
      }

      try {
         return TextTranslationHelper.translateText(message);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("Error translating chat message", e);
         return message;
      }
   }
}
