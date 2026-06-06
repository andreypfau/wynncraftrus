package com.wynncraft.translator.integration;

import com.wynncraft.translator.WynncraftTranslatorClient;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;

public class WynntilsIntegration {
   private static boolean wynntilsLoaded = false;
   private static boolean reflectionInitialized = false;
   private static boolean reflectionAvailable = false;
   private static Object activityModel = null;
   private static Method getTrackedNameMethod = null;
   private static Method getTrackedTypeMethod = null;
   private static Method getTrackedTaskMethod = null;
   private static Method isTrackingMethod = null;
   private static Method getStringMethod = null;
   private static Method getStringWithoutFormattingMethod = null;
   private static Method activityTypeNameMethod = null;
   private static Object dialogueModel = null;
   private static Method isDialogueActiveMethod = null;
   private static Method getCurrentDialogueMethod = null;
   private static Method getDialogueLinesMethod = null;
   private static boolean dialogueReflectionAvailable = false;
   private static String lastTrackedName = "";
   private static String lastTrackedType = "";
   private static String lastTrackedTask = "";
   private static long lastUpdateTime = 0L;
   private static final long UPDATE_INTERVAL = 100L;
   private static String lastDialogueText = "";
   private static String lastDialogueSpeaker = "";
   private static long lastDialogueUpdateTime = 0L;
   private static boolean lastTrackingState = false;
   private static int debugCallCount = 0;
   private static boolean confirmedInWorld = false;
   private static long lastWorldCheck = 0L;

   public static void initialize() {
      wynntilsLoaded = FabricLoader.getInstance().isModLoaded("wynntils");
      if (wynntilsLoaded) {
      }
   }

   private static void initializeReflection() {
      if (!reflectionInitialized) {
         reflectionInitialized = true;
         if (wynntilsLoaded) {
            try {
               Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
               Field activityField = modelsClass.getField("Activity");
               activityModel = activityField.get(null);
               if (activityModel == null) {
                  reflectionInitialized = false;
                  return;
               }

               Class<?> activityModelClass = activityModel.getClass();

               for (Method m : activityModelClass.getMethods()) {
                  if (!m.getName().contains("Track") && !m.getName().contains("track")) {
                  }
               }

               getTrackedNameMethod = activityModelClass.getMethod("getTrackedName");
               getTrackedTypeMethod = activityModelClass.getMethod("getTrackedType");
               getTrackedTaskMethod = activityModelClass.getMethod("getTrackedTask");
               isTrackingMethod = activityModelClass.getMethod("isTracking");
               Class<?> styledTextClass = Class.forName("com.wynntils.core.text.StyledText");
               getStringMethod = styledTextClass.getMethod("getString");

               try {
                  getStringWithoutFormattingMethod = styledTextClass.getMethod("getStringWithoutFormatting");
               } catch (NoSuchMethodException var12) {
               }

               Class<?> activityTypeClass = Class.forName("com.wynntils.models.activities.type.ActivityType");
               activityTypeNameMethod = activityTypeClass.getMethod("name");
               reflectionAvailable = true;

               try {
                  Field dialogueField = modelsClass.getField("Dialogue");
                  dialogueModel = dialogueField.get(null);
                  if (dialogueModel != null) {
                     Class<?> dialogueModelClass = dialogueModel.getClass();

                     for (Method m : dialogueModelClass.getMethods()) {
                        String name = m.getName().toLowerCase();
                        if ((name.contains("active") || name.contains("indialogue")) && m.getParameterCount() == 0) {
                           isDialogueActiveMethod = m;
                        }

                        if (name.contains("current") && name.contains("dialogue") && m.getParameterCount() == 0) {
                           getCurrentDialogueMethod = m;
                        }

                        if (name.contains("dialogueline") && m.getParameterCount() == 0) {
                           getDialogueLinesMethod = m;
                        }
                     }

                     dialogueReflectionAvailable = getCurrentDialogueMethod != null || getDialogueLinesMethod != null;
                  }
               } catch (Exception var13) {
               }
            } catch (ClassNotFoundException var14) {
            } catch (NoSuchFieldException | NoSuchMethodException var15) {
            } catch (Exception e) {
               WynncraftTranslatorClient.LOGGER.error("[WynntilsIntegration] Failed to initialize reflection: {}", e.getMessage());
            }
         }
      }
   }

   public static boolean isWynntilsDetected() {
      return wynntilsLoaded;
   }

   public static boolean isReflectionAvailable() {
      if (!reflectionInitialized && wynntilsLoaded) {
         initializeReflection();
      }

      return reflectionAvailable;
   }

   public static boolean isTracking() {
      if (!isReflectionAvailable()) {
         return false;
      }

      updateCache();

      try {
         return (Boolean)isTrackingMethod.invoke(activityModel);
      } catch (Exception e) {
         return false;
      }
   }

   public static String getTrackedName() {
      updateCache();
      return lastTrackedName;
   }

   public static String getTrackedType() {
      updateCache();
      return lastTrackedType;
   }

   public static String getTrackedTask() {
      updateCache();
      return lastTrackedTask;
   }

   private static void updateCache() {
      if (isReflectionAvailable()) {
         long now = System.currentTimeMillis();
         if (now - lastUpdateTime >= 100L) {
            lastUpdateTime = now;
            if (WynncraftTranslatorClient.getInstance() != null
               && WynncraftTranslatorClient.getInstance().getConfigManager() != null
               && WynncraftTranslatorClient.getInstance().getConfigManager().getConfig().debugMode) {
               boolean debugMode = true;
            } else {
               boolean debugMode = false;
            }

            try {
               if (activityModel == null) {
                  reflectionInitialized = false;
                  reflectionAvailable = false;
                  initializeReflection();
                  if (activityModel == null) {
                     return;
                  }
               }

               Object trackingResult;
               boolean tracking = (trackingResult = isTrackingMethod.invoke(activityModel)) != null && (Boolean)trackingResult;
               debugCallCount++;
               if (tracking != lastTrackingState) {
                  lastTrackingState = tracking;
               }

               if (!tracking) {
                  lastTrackedName = "";
                  lastTrackedType = "";
                  lastTrackedTask = "";
                  return;
               }

               Object nameResult = getTrackedNameMethod.invoke(activityModel);
               lastTrackedName = nameResult != null ? nameResult.toString() : "";
               Object typeResult = getTrackedTypeMethod.invoke(activityModel);
               if (typeResult != null && activityTypeNameMethod != null) {
                  String enumName = (String)activityTypeNameMethod.invoke(typeResult);
                  lastTrackedType = formatActivityType(enumName);
               } else {
                  lastTrackedType = "";
               }

               Object taskResult = getTrackedTaskMethod.invoke(activityModel);
               if (taskResult != null) {
                  if (getStringWithoutFormattingMethod != null) {
                     try {
                        lastTrackedTask = (String)getStringWithoutFormattingMethod.invoke(taskResult);
                     } catch (Exception e) {
                        if (getStringMethod != null) {
                           lastTrackedTask = (String)getStringMethod.invoke(taskResult);
                        }
                     }
                  } else if (getStringMethod != null) {
                     lastTrackedTask = (String)getStringMethod.invoke(taskResult);
                  }

                  lastTrackedTask = lastTrackedTask != null ? stripColorCodes(lastTrackedTask) : "";
               } else {
                  lastTrackedTask = "";
               }
            } catch (Exception e) {
               WynncraftTranslatorClient.LOGGER.error("[WynntilsIntegration] Error in updateCache: {}", e.getMessage());
            }
         }
      }
   }

   private static String formatActivityType(String enumName) {
      if (enumName != null && !enumName.isEmpty()) {
         return switch (enumName.toUpperCase()) {
            case "QUEST" -> "Quest";
            case "MINI_QUEST" -> "Mini-Quest";
            case "CAVE" -> "Cave";
            case "DUNGEON" -> "Dungeon";
            case "RAID" -> "Raid";
            case "DISCOVERY" -> "Discovery";
            case "SECRET_DISCOVERY" -> "Secret Discovery";
            case "WORLD_EVENT" -> "World Event";
            case "STORYLINE_QUEST" -> "Storyline Quest";
            case "RECOMMENDED" -> "Recommended";
            case "CONTENT" -> "Content";
            default -> enumName.replace("_", " ");
         };
      } else {
         return "";
      }
   }

   private static String stripColorCodes(String text) {
      if (text == null) {
         return "";
      }

      String result = text.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
      result = result.replaceAll("§[xX](§[0-9a-fA-F]){6}", "");
      return result.trim();
   }

   public static boolean isDialogueActive() {
      if (isReflectionAvailable() && dialogueReflectionAvailable && dialogueModel != null) {
         try {
            if (isDialogueActiveMethod != null) {
               Object result = isDialogueActiveMethod.invoke(dialogueModel);
               return result != null && (Boolean)result;
            }
         } catch (Exception var1) {
         }

         return false;
      } else {
         return false;
      }
   }

   public static String getCurrentDialogueText() {
      if (isReflectionAvailable() && dialogueReflectionAvailable && dialogueModel != null) {
         updateDialogueCache();
         return lastDialogueText;
      } else {
         return "";
      }
   }

   public static String getCurrentDialogueSpeaker() {
      if (isReflectionAvailable() && dialogueReflectionAvailable && dialogueModel != null) {
         updateDialogueCache();
         return lastDialogueSpeaker;
      } else {
         return "";
      }
   }

   private static void updateDialogueCache() {
      long now = System.currentTimeMillis();
      if (now - lastDialogueUpdateTime >= 50L) {
         lastDialogueUpdateTime = now;

         try {
            if (getCurrentDialogueMethod != null) {
               Object dialogueResult = getCurrentDialogueMethod.invoke(dialogueModel);
               if (dialogueResult != null) {
                  String dialogueStr = extractTextFromObject(dialogueResult);
                  if (dialogueStr != null && !dialogueStr.isEmpty()) {
                     lastDialogueText = stripColorCodes(dialogueStr);
                  }
               }
            }

            if (getDialogueLinesMethod != null && getDialogueLinesMethod.invoke(dialogueModel) instanceof List<?> lines && !lines.isEmpty()) {
               StringBuilder sb = new StringBuilder();

               for (Object line : lines) {
                  String lineText = extractTextFromObject(line);
                  if (lineText != null && !lineText.isEmpty()) {
                     if (sb.length() > 0) {
                        sb.append(" ");
                     }

                     sb.append(lineText);
                  }
               }

               if (sb.length() > 0) {
                  lastDialogueText = stripColorCodes(sb.toString());
               }
            }
         } catch (Exception var8) {
         }
      }
   }

   private static String extractTextFromObject(Object obj) {
      if (obj == null) {
         return null;
      }

      if (getStringMethod != null) {
         try {
            return (String)getStringMethod.invoke(obj);
         } catch (Exception var3) {
         }
      }

      if (getStringWithoutFormattingMethod != null) {
         try {
            return (String)getStringWithoutFormattingMethod.invoke(obj);
         } catch (Exception var2) {
         }
      }

      return obj.toString();
   }

   public static boolean isOnWynncraftServer() {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) {
         return false;
      }

      ClientPacketListener networkHandler = mc.getConnection();
      if (networkHandler == null) {
         return false;
      }

      ServerData serverInfo = networkHandler.getServerData();
      if (serverInfo == null) {
         return false;
      }

      String ip = serverInfo.ip.toLowerCase();
      return ip.contains("wynncraft") || ip.contains("wynn");
   }

   public static boolean isInGameWorld() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null && mc.level != null) {
         if (!isOnWynncraftServer()) {
            confirmedInWorld = false;
            return false;
         }

         if (wynntilsLoaded) {
            try {
               Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
               Field characterField = modelsClass.getField("Character");
               Object characterModel = characterField.get(null);
               if (characterModel != null) {
                  Method hasCharacterMethod = characterModel.getClass().getMethod("hasCharacter");
                  Object result = hasCharacterMethod.invoke(characterModel);
                  if (result instanceof Boolean) {
                     confirmedInWorld = (Boolean)result;
                     return confirmedInWorld;
                  }
               }
            } catch (Exception var6) {
            }
         }

         if (mc.player.tickCount < 100) {
            return false;
         }

         int nonEmptySlots = 0;

         for (int i = 0; i < 9; i++) {
            if (!mc.player.getInventory().getItem(i).isEmpty()) {
               nonEmptySlots++;
            }
         }

         if (nonEmptySlots >= 2) {
            confirmedInWorld = true;
            return true;
         } else {
            double velocity = mc.player.getDeltaMovement().length();
            if (velocity > 0.001 && mc.player.tickCount > 200) {
               confirmedInWorld = true;
               return true;
            } else {
               float maxHealth = mc.player.getMaxHealth();
               if (maxHealth > 20.0F && mc.player.tickCount > 150) {
                  confirmedInWorld = true;
                  return true;
               } else {
                  return confirmedInWorld;
               }
            }
         }
      } else {
         confirmedInWorld = false;
         return false;
      }
   }

   public static void resetWorldState() {
      confirmedInWorld = false;
   }

   public static String getPlayerClass() {
      if (!wynntilsLoaded) {
         return null;
      }

      try {
         Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
         Field characterField = modelsClass.getField("Character");
         Object characterModel = characterField.get(null);
         if (characterModel == null) {
            return null;
         }

         Class<?> characterModelClass = characterModel.getClass();
         Method classMethod = null;

         for (String candidate : new String[]{"getActualClass", "getClassType", "getCurrentClass", "getClassInfo"}) {
            try {
               classMethod = characterModelClass.getMethod(candidate);
               break;
            } catch (NoSuchMethodException var11) {
            }
         }

         if (classMethod == null) {
            for (Method m : characterModelClass.getMethods()) {
               if (m.getParameterCount() == 0) {
                  String mn = m.getName().toLowerCase();
                  if ((mn.contains("class") || mn.contains("type")) && !mn.equals("getclass")) {
                     classMethod = m;
                     break;
                  }
               }
            }
         }

         if (classMethod == null) {
            return null;
         }

         Object classTypeObj = classMethod.invoke(characterModel);
         if (classTypeObj == null) {
            return null;
         }

         String className = null;

         try {
            Method getNameMethod = classTypeObj.getClass().getMethod("getName");
            Object nameObj = getNameMethod.invoke(classTypeObj);
            if (nameObj != null) {
               className = nameObj.toString();
            }
         } catch (NoSuchMethodException var10) {
         }

         if (className == null) {
            className = classTypeObj.getClass().getMethod("name").invoke(classTypeObj).toString();
         }

         return className;
      } catch (Exception e) {
         return null;
      }
   }
}
