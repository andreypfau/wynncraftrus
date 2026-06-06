package com.wynncraft.translator.mixin.npc;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.npc.NpcNameTranslationManager;
import com.wynncraft.translator.util.ServerChecker;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.world.entity.Display.TextDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SynchedEntityData.class)
public class NpcNameTranslatorMixin {
   @Unique
   private static final Pattern NPC_NAMED_PATTERN = Pattern.compile(
      "^(?<prefix>§f.\n§)(?<color>[cd])(?<name>[A-Za-z][A-Za-z '.-]*)(?<suffix>(?:§f)?\n§[789].*)$", 32
   );
   @Unique
   private static final Pattern NPC_SERVICE_PATTERN = Pattern.compile("^§d(?<name>[A-Za-z][A-Za-z '.-]*)(?<suffix>\n§[789].*)$", 32);
   @Unique
   private static int cachedTextId = Integer.MIN_VALUE;
   @Unique
   private static Method cachedIdMethod = null;
   @Unique
   private static Field cachedValueField = null;

   @Inject(method = "assignValues", at = @At("HEAD"), require = 0)
   private void wynncraft_translator$onWriteUpdatedEntries(List<DataValue<?>> entries, CallbackInfo ci) {
      if (shouldTranslate()) {
         if (entries != null && !entries.isEmpty()) {
            int textId = getTextId();
            if (textId >= 0) {
               for (DataValue<?> entry : entries) {
                  if (getEntryIntId(entry) == textId && entry.value() instanceof Component text) {
                     WynncraftTranslatorClient.LOGGER
                        .info(
                           "[NpcNameTranslator] TEXT entry hit. getString='{}' contentClass={}",
                           text.getString(),
                           text.getContents().getClass().getSimpleName()
                        );
                     String raw = getLegacyString(text);
                     WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] getLegacyString='{}'", raw);
                     if (raw != null && raw.contains("§")) {
                        String newRaw = translate(raw);
                        if (newRaw != null) {
                           Field vf = getValueField(entry);
                           if (vf != null) {
                              try {
                                 vf.set(entry, Component.nullToEmpty(newRaw));
                                 WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] OK: '{}' -> '{}'", raw, newRaw);
                              } catch (Exception e) {
                                 WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslator] set failed: {}", e.toString());
                              }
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
   private static int getTextId() {
      if (cachedTextId != Integer.MIN_VALUE) {
         return cachedTextId;
      }

      try {
         Field f = TextDisplay.class.getDeclaredField("TEXT");
         f.setAccessible(true);
         EntityDataAccessor<?> td = (EntityDataAccessor<?>)f.get(null);
         cachedTextId = td.id();
         WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] TEXT tracked id = {}", cachedTextId);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslator] can't get TEXT field: {}", e.toString());
         cachedTextId = -1;
      }

      return cachedTextId;
   }

   @Unique
   private static int getEntryIntId(DataValue<?> entry) {
      if (cachedIdMethod == null) {
         try {
            Method m = entry.getClass().getDeclaredMethod("id");
            m.setAccessible(true);
            cachedIdMethod = m;
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.warn("[NpcNameTranslator] no id() method, scanning fields");

            for (Field f : entry.getClass().getDeclaredFields()) {
               if (f.getType() == int.class) {
                  f.setAccessible(true);
                  cachedIdMethod = null;

                  try {
                     return (Integer)f.get(entry);
                  } catch (Exception ex) {
                     return -1;
                  }
               }
            }

            return -1;
         }
      }

      try {
         return (Integer)cachedIdMethod.invoke(entry);
      } catch (Exception e) {
         return -1;
      }
   }

   @Unique
   private static Field getValueField(DataValue<?> entry) {
      if (cachedValueField != null) {
         return cachedValueField;
      }

      for (Field f : entry.getClass().getDeclaredFields()) {
         if (!f.getType().isPrimitive() && !f.getType().getName().contains("TrackedDataHandler") && !f.getType().getName().contains("class_2941")) {
            f.setAccessible(true);
            cachedValueField = f;
            WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] value field: {}", f.getName());
            return f;
         }
      }

      WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslator] value field not found!");
      return null;
   }

   @Unique
   private static String getLegacyString(Component text) {
      if (text == null) {
         return null;
      } else if (text.getContents() instanceof LiteralContents lit) {
         return lit.text();
      } else {
         for (Component sibling : text.getSiblings()) {
            String s = getLegacyString(sibling);
            if (s != null && s.contains("§")) {
               return s;
            }
         }

         return null;
      }
   }

   @Unique
   private static String translate(String raw) {
      Matcher m = NPC_NAMED_PATTERN.matcher(raw);
      if (m.matches()) {
         String en = m.group("name").trim();
         String ru = NpcNameTranslationManager.getInstance().getTranslation(en);
         if (ru == null) {
            WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] no entry: '{}'", en);
            return null;
         } else {
            return m.group("prefix") + m.group("color") + ru + m.group("suffix");
         }
      } else {
         Matcher ms = NPC_SERVICE_PATTERN.matcher(raw);
         if (ms.matches()) {
            String en = ms.group("name").trim();
            String ru = NpcNameTranslationManager.getInstance().getTranslation(en);
            if (ru == null) {
               WynncraftTranslatorClient.LOGGER.info("[NpcNameTranslator] no entry: '{}'", en);
               return null;
            } else {
               return "§d" + ru + ms.group("suffix");
            }
         } else {
            return null;
         }
      }
   }

   @Unique
   private static boolean shouldTranslate() {
      WynncraftTranslatorClient c = WynncraftTranslatorClient.getInstance();
      return c != null && c.isEnabled() && ServerChecker.isOnWynncraft();
   }
}
