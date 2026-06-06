package com.wynncraft.translator.mixin;

import com.wynncraft.translator.util.ServerChecker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, priority = 900)
public class WynncraftWorldStateMixin {
   @Inject(method = "handlePlayerInfoUpdate", at = @At("RETURN"))
   private void onPlayerList(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
      if (ServerChecker.isOnWynncraft()) {
         boolean hasUpdateDisplayName = packet.actions().contains(Action.UPDATE_DISPLAY_NAME);
         if (hasUpdateDisplayName) {
            for (Entry entry : packet.entries()) {
               if (ServerChecker.WYNNCRAFT_WORLD_UUID.equals(entry.profileId())) {
                  Component displayName = entry.displayName();
                  if (displayName != null) {
                     String raw = displayName.getString();
                     String stripped = ChatFormatting.stripFormatting(raw);
                     if (ServerChecker.getWorldNamePattern().matcher(raw).matches() || stripped != null && stripped.trim().startsWith("Global [")) {
                        ServerChecker.onWorldEntered();
                     }
                     break;
                  }
               }
            }
         }
      }
   }
}
