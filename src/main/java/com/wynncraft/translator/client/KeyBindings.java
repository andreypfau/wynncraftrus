package com.wynncraft.translator.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;

public class KeyBindings {
   private static KeyMapping openMenuKey;

   public static void register() {
      openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.wynncraft_translator.menu", Type.KEYSYM, 297, Category.MISC));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (openMenuKey.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null) {
               mc.setScreen(new TranslatorSettingsScreen());
            }
         }
      });
   }
}
