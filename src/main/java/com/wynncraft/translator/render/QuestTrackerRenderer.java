package com.wynncraft.translator.render;

import com.wynncraft.translator.WynncraftTranslatorClient;
import com.wynncraft.translator.translation.TranslationManager;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.loader.api.FabricLoader;

public class QuestTrackerRenderer {
   private static final QuestTrackerRenderer INSTANCE = new QuestTrackerRenderer();
   private static boolean wynntilsPresent = false;
   private static boolean reflectReady = false;
   private static boolean reflectFailed = false;
   private static Object activityModel = null;
   private static Field trackedActivityField = null;
   private static Method taTrackedName = null;
   private static Method taTrackedType = null;
   private static Method taTrackedTask = null;
   private static Constructor<?> taConstructor = null;
   private static Method styledFromString = null;
   private static Method styledGetStr = null;
   private static Class<?> styledTextClass = null;
   private static final long POLL_MS = 250L;
   private static long lastPollTime = 0L;
   private static String lastRawName = "";
   private static String lastRawTask = "";
   private static String lastInjected = "";

   private QuestTrackerRenderer() {
   }

   public static void init() {
      wynntilsPresent = FabricLoader.getInstance().isModLoaded("wynntils");
      if (wynntilsPresent) {
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
            long now = System.currentTimeMillis();
            if (now - lastPollTime >= 250L) {
               lastPollTime = now;
               if (mc.player != null && mc.level != null) {
                  INSTANCE.patchWynntilsTracker();
               }
            }
         });
         WynncraftTranslatorClient.LOGGER.info("[QuestTrackerRenderer] Initialized (data-patch mode)");
      }
   }

   public static void clear() {
      lastRawName = "";
      lastRawTask = "";
      lastInjected = "";
   }

   private void patchWynntilsTracker() {
      if (!reflectFailed) {
         if (reflectReady || this.initReflection()) {
            WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
            if (mod != null && mod.isEnabled()) {
               TranslationManager tm = mod.getTranslationManager();
               if (tm != null) {
                  try {
                     Object tracked = trackedActivityField.get(activityModel);
                     if (tracked == null) {
                        if (!lastRawName.isEmpty()) {
                           clear();
                        }

                        return;
                     }

                     String rawName = safeStr(taTrackedName.invoke(tracked));
                     Object rawType = taTrackedType.invoke(tracked);
                     String rawTask = this.extractStyledText(taTrackedTask.invoke(tracked));
                     boolean changed = !rawName.equals(lastRawName) || !rawTask.equals(lastRawTask);
                     if (changed) {
                        lastRawName = rawName;
                        lastRawTask = rawTask;
                        lastInjected = "";
                     }

                     String tTask = rawTask.isEmpty() ? "" : tm.translateQuestTracker(rawTask);
                     boolean translated = !tTask.isEmpty() && !tTask.equals(rawTask);
                     if (!translated) {
                        return;
                     }

                     if (tTask.equals(lastInjected)) {
                        return;
                     }

                     Object translatedST = this.buildStyledText(tTask);
                     if (translatedST == null) {
                        return;
                     }

                     Object newTracked = taConstructor.newInstance(rawName, rawType, translatedST);
                     trackedActivityField.set(activityModel, newTracked);
                     lastInjected = tTask;
                     WynncraftTranslatorClient.LOGGER.debug("[QuestTrackerRenderer] Patched: '{}' → '{}'", rawTask, tTask);
                  } catch (Exception e) {
                     WynncraftTranslatorClient.LOGGER.warn("[QuestTrackerRenderer] patch error: {}", e.getMessage());
                  }
               }
            }
         }
      }
   }

   private boolean initReflection() {
      try {
         Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
         Field actField = modelsClass.getField("Activity");
         activityModel = actField.get(null);
         if (activityModel == null) {
            return false;
         }

         openModule("com.wynntils.models.activities", activityModel.getClass().getModule());

         Class<?> taClass;
         try {
            taClass = Class.forName("com.wynntils.models.activities.ActivityModel$TrackedActivity");
         } catch (ClassNotFoundException e) {
            taClass = Class.forName("com.wynntils.models.activities.TrackedActivity");
         }

         taTrackedName = taClass.getMethod("trackedName");
         taTrackedType = taClass.getMethod("trackedType");
         taTrackedTask = taClass.getMethod("trackedTask");
         taTrackedName.setAccessible(true);
         taTrackedType.setAccessible(true);
         taTrackedTask.setAccessible(true);
         trackedActivityField = activityModel.getClass().getDeclaredField("trackedActivity");
         trackedActivityField.setAccessible(true);
         openModule("com.wynntils.models.activities.type", activityModel.getClass().getModule());
         Class<?> actTypeClass = Class.forName("com.wynntils.models.activities.type.ActivityType");
         openModule("com.wynntils.core.text", activityModel.getClass().getModule());
         styledTextClass = Class.forName("com.wynntils.core.text.StyledText");

         try {
            styledFromString = styledTextClass.getMethod("fromString", String.class);
         } catch (NoSuchMethodException e) {
            styledFromString = styledTextClass.getMethod("fromLegacyText", String.class);
         }

         try {
            styledGetStr = styledTextClass.getMethod("getStringWithoutFormatting");
         } catch (NoSuchMethodException e) {
            styledGetStr = styledTextClass.getMethod("getString");
         }

         styledGetStr.setAccessible(true);
         taConstructor = taClass.getDeclaredConstructor(String.class, actTypeClass, styledTextClass);
         taConstructor.setAccessible(true);
         reflectReady = true;
         WynncraftTranslatorClient.LOGGER.info("[QuestTrackerRenderer] Reflection ready");
         return true;
      } catch (ClassNotFoundException e) {
         WynncraftTranslatorClient.LOGGER.info("[QuestTrackerRenderer] Wynntils not found, disabling");
         reflectFailed = true;
         return false;
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.warn("[QuestTrackerRenderer] Reflection init failed: {} — {}", e.getClass().getSimpleName(), e.getMessage());
         reflectFailed = true;
         return false;
      }
   }

   private static void openModule(String packageName, Module targetModule) {
      try {
         Module ourModule = QuestTrackerRenderer.class.getModule();
         Method implAddOpens = Module.class.getDeclaredMethod("implAddOpens", String.class, Module.class);
         implAddOpens.setAccessible(true);
         implAddOpens.invoke(targetModule, packageName, ourModule);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.debug("[QuestTrackerRenderer] openModule({}) failed: {}", packageName, e.getMessage());
      }
   }

   private String extractStyledText(Object st) {
      if (st == null) {
         return "";
      }

      if (styledGetStr != null) {
         try {
            String s = (String)styledGetStr.invoke(st);
            return s != null ? s.replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim() : "";
         } catch (Exception var3) {
         }
      }

      return st.toString().replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim();
   }

   private Object buildStyledText(String text) {
      if (styledFromString == null) {
         return null;
      }

      try {
         return styledFromString.invoke(null, text);
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.warn("[QuestTrackerRenderer] buildStyledText failed: {}", e.getMessage());
         return null;
      }
   }

   private static String safeStr(Object o) {
      return o != null ? o.toString().trim() : "";
   }
}
