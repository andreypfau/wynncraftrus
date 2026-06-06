package com.wynncraft.translator.npc;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.util.ServerChecker;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.TextDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TextDisplay.class, priority = 950)
public abstract class NpcNameTranslatorMixin {
   @Unique
   private static final Pattern NPC_LABEL_PATTERN = Pattern.compile(
      "^(?<prefix>§f.\n§)(?<color>[cd])(?<name>[A-Za-z][A-Za-z '.-]*)(?<suffix>(?:§f)?\n§[789].*)$", 32
   );

   @Inject(method = "setText", at = @At("HEAD"), cancellable = true, require = 0)
   private void wynncraft_translator$onSetText(Component text, CallbackInfo ci) {
      if (this.shouldTranslate()) {
         if (text != null) {
            String raw = text.getString();
            if (raw != null && !raw.isBlank()) {
               Matcher m = NPC_LABEL_PATTERN.matcher(raw);
               if (m.matches()) {
                  String englishName = m.group("name").trim();
                  String translatedName = NpcNameTranslationManager.getInstance().getTranslation(englishName);
                  if (translatedName != null) {
                     String newRaw = m.group("prefix") + m.group("color") + translatedName + m.group("suffix");
                     Component translatedText = Component.nullToEmpty(newRaw);
                     ci.cancel();
                     ((TextDisplay)(Object)this).setText(translatedText);
                     WynncraftTranslatorClient.LOGGER.debug("[NpcNameTranslator] {} → {}", englishName, translatedName);
                  }
               }
            }
         }
      }
   }

   @Unique
   private boolean shouldTranslate() {
      WynncraftTranslatorClient client = WynncraftTranslatorClient.getInstance();
      return client != null && client.isEnabled() ? ServerChecker.isOnWynncraft() : false;
   }
}
