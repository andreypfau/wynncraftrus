package com.wynncraft.translator.util;

import com.wynncraft.translator.WynncraftTranslatorClient;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public class PlayerClassDetector {
   private static final Pattern CLASS_LV_PATTERN = Pattern.compile(
      "\\b(Archer|Hunter|Assassin|Ninja|Mage|Dark Wizard|Shaman|Skyseer|Warrior|Knight)\\s+Lv\\.", 2
   );
   private static final Pattern ABILITY_TREE_TITLE_PATTERN = Pattern.compile(
      "^(Archer|Hunter|Assassin|Ninja|Mage|Dark Wizard|Shaman|Skyseer|Warrior|Knight)\\s+Ability\\s+Tree", 2
   );
   private static PlayerClassDetector.WynnClass lastDetected = PlayerClassDetector.WynnClass.UNKNOWN;
   private static long lastDetectTime = 0L;
   private static final long CACHE_MS = 10000L;

   private PlayerClassDetector() {
   }

   public static PlayerClassDetector.WynnClass getCurrentClass() {
      long now = System.currentTimeMillis();
      if (lastDetected != PlayerClassDetector.WynnClass.UNKNOWN && now - lastDetectTime < 10000L) {
         return lastDetected;
      }

      PlayerClassDetector.WynnClass detected = detectFromWynntils();
      if (detected == PlayerClassDetector.WynnClass.UNKNOWN) {
         detected = detectFromScreen();
      }

      if (detected == PlayerClassDetector.WynnClass.UNKNOWN) {
         detected = detectFromScoreboard();
      }

      if (detected != PlayerClassDetector.WynnClass.UNKNOWN) {
         if (detected != lastDetected) {
         }

         lastDetected = detected;
         lastDetectTime = now;
      }

      return lastDetected;
   }

   public static PlayerClassDetector.WynnClass detect() {
      return getCurrentClass();
   }

   public static void setFromScreenTitle(String screenTitle) {
      if (screenTitle != null) {
         String stripped = stripCodes(screenTitle);
         Matcher m = ABILITY_TREE_TITLE_PATTERN.matcher(stripped);
         if (m.find()) {
            PlayerClassDetector.WynnClass cls = PlayerClassDetector.WynnClass.fromString(m.group(1).replace(" ", ""));
            if (cls != PlayerClassDetector.WynnClass.UNKNOWN && cls != lastDetected) {
               lastDetected = cls;
               lastDetectTime = System.currentTimeMillis();
               notifyClassChanged(cls);
            }
         } else {
            if (stripped.contains("Ability Tree") || stripped.contains("Abilities") || stripped.contains("Mastery")) {
               lastDetectTime = 0L;
               PlayerClassDetector.WynnClass cls = getCurrentClass();
               if (cls != PlayerClassDetector.WynnClass.UNKNOWN && cls != lastDetected) {
                  lastDetected = cls;
                  lastDetectTime = System.currentTimeMillis();
                  notifyClassChanged(cls);
               } else if (cls == PlayerClassDetector.WynnClass.UNKNOWN) {
                  WynncraftTranslatorClient.LOGGER.warn("[ClassDetect] Could not detect class. Make sure the Wynncraft sidebar scoreboard is visible.");
               }
            }
         }
      }
   }

   public static PlayerClassDetector.WynnClass getCached() {
      return lastDetected;
   }

   public static void reset() {
      lastDetected = PlayerClassDetector.WynnClass.UNKNOWN;
      lastDetectTime = 0L;
   }

   private static PlayerClassDetector.WynnClass detectFromWynntils() {
      if (!FabricLoader.getInstance().isModLoaded("wynntils")) {
         return PlayerClassDetector.WynnClass.UNKNOWN;
      }

      try {
         Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
         Field characterField = modelsClass.getField("Character");
         Object characterModel = characterField.get(null);
         if (characterModel == null) {
            return PlayerClassDetector.WynnClass.UNKNOWN;
         }

         Method classMethod = null;

         for (String candidate : new String[]{"getActualClass", "getClassType", "getCurrentClass"}) {
            try {
               classMethod = characterModel.getClass().getMethod(candidate);
               break;
            } catch (NoSuchMethodException var10) {
            }
         }

         if (classMethod == null) {
            return PlayerClassDetector.WynnClass.UNKNOWN;
         }

         Object classTypeObj = classMethod.invoke(characterModel);
         if (classTypeObj == null) {
            return PlayerClassDetector.WynnClass.UNKNOWN;
         }

         String className = null;

         try {
            Method getNameMethod = classTypeObj.getClass().getMethod("getName");
            Object nameObj = getNameMethod.invoke(classTypeObj);
            if (nameObj != null) {
               className = nameObj.toString();
            }
         } catch (NoSuchMethodException var9) {
         }

         if (className == null) {
            className = classTypeObj.getClass().getMethod("name").invoke(classTypeObj).toString();
         }

         if (className != null && !className.isEmpty()) {
            PlayerClassDetector.WynnClass cls = PlayerClassDetector.WynnClass.fromString(className.trim());
            if (cls != PlayerClassDetector.WynnClass.UNKNOWN) {
               return cls;
            }

            if (className.contains("/")) {
               cls = PlayerClassDetector.WynnClass.fromString(className.split("/")[0].trim());
            }

            return cls;
         } else {
            return PlayerClassDetector.WynnClass.UNKNOWN;
         }
      } catch (Exception e) {
         return PlayerClassDetector.WynnClass.UNKNOWN;
      }
   }

   private static PlayerClassDetector.WynnClass detectFromScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.screen != null) {
         String title = mc.screen.getTitle().getString();
         String stripped = stripCodes(title);
         Matcher m = ABILITY_TREE_TITLE_PATTERN.matcher(stripped);
         return m.find() ? PlayerClassDetector.WynnClass.fromString(m.group(1).replace(" ", "")) : PlayerClassDetector.WynnClass.UNKNOWN;
      } else {
         return PlayerClassDetector.WynnClass.UNKNOWN;
      }
   }

   private static PlayerClassDetector.WynnClass detectFromScoreboard() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.level != null) {
         Scoreboard sb = mc.level.getScoreboard();
         if (sb == null) {
            return PlayerClassDetector.WynnClass.UNKNOWN;
         }

         Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (sidebar != null) {
            PlayerClassDetector.WynnClass cls = scanObjective(sb, sidebar);
            if (cls != PlayerClassDetector.WynnClass.UNKNOWN) {
               return cls;
            }
         }

         return PlayerClassDetector.WynnClass.UNKNOWN;
      } else {
         return PlayerClassDetector.WynnClass.UNKNOWN;
      }
   }

   private static PlayerClassDetector.WynnClass scanObjective(Scoreboard sb, Objective obj) {
      for (PlayerScoreEntry entry : sb.listPlayerScores(obj)) {
         String name = entry.owner();
         PlayerTeam team = sb.getPlayersTeam(name);
         String line;
         if (team != null) {
            line = team.getPlayerPrefix().getString() + name + team.getPlayerSuffix().getString();
         } else {
            line = name;
         }

         line = stripCodes(line);
         Matcher m = CLASS_LV_PATTERN.matcher(line);
         if (m.find()) {
            return PlayerClassDetector.WynnClass.fromString(m.group(1).replace(" ", ""));
         }
      }

      return PlayerClassDetector.WynnClass.UNKNOWN;
   }

   private static void notifyClassChanged(PlayerClassDetector.WynnClass cls) {
      WynncraftTranslatorClient mod = WynncraftTranslatorClient.getInstance();
      if (mod != null) {
         try {
            mod.getTranslationManager().loadAbilityTranslations(cls);
         } catch (Exception e) {
            WynncraftTranslatorClient.LOGGER.warn("[ClassDetect] Failed to load abilities for {}: {}", cls.displayName, e.getMessage());
         }
      }
   }

   private static String stripCodes(String text) {
      if (text == null) {
         return "";
      }

      String s = text.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      s = s.replaceAll("[\ue000-\uf8ff]", "");
      StringBuilder sb = new StringBuilder(s.length());
      int i = 0;

      while (i < s.length()) {
         char c = s.charAt(i);
         if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
            i += 2;
         } else {
            if (c >= ' ' && c != 127 && (c < '\ue000' || c > '\uf8ff')) {
               sb.append(c);
            }

            i++;
         }
      }

      return sb.toString().replaceAll("\\s+", " ").trim();
   }

   public enum WynnClass {
      UNKNOWN("unknown", "Unknown"),
      ARCHER("archer", "Archer"),
      ASSASSIN("assassin", "Assassin"),
      MAGE("mage", "Mage"),
      SHAMAN("shaman", "Shaman"),
      WARRIOR("warrior", "Warrior");

      public final String folderName;
      public final String displayName;

      WynnClass(String folderName, String displayName) {
         this.folderName = folderName;
         this.displayName = displayName;
      }

      public static PlayerClassDetector.WynnClass fromString(String raw) {
         if (raw == null) {
            return UNKNOWN;
         }

         switch (raw.toUpperCase(Locale.ROOT).trim()) {
            case "ARCHER":
               return ARCHER;
            case "HUNTER":
               return ARCHER;
            case "ASSASSIN":
               return ASSASSIN;
            case "NINJA":
               return ASSASSIN;
            case "MAGE":
               return MAGE;
            case "DARK_WIZARD":
            case "DARKWIZARD":
               return MAGE;
            case "DARK WIZARD":
               return MAGE;
            case "SHAMAN":
               return SHAMAN;
            case "SKYSEER":
               return SHAMAN;
            case "WARRIOR":
               return WARRIOR;
            case "KNIGHT":
               return WARRIOR;
            default:
               return UNKNOWN;
         }
      }

      public String jsonFileName() {
         return this.folderName + ".json";
      }
   }
}
