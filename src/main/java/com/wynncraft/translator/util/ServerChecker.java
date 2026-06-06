package com.wynncraft.translator.util;

import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

public class ServerChecker {
   private static final String WYNNCRAFT_ADDRESS = "wynncraft";
   public static final UUID WYNNCRAFT_WORLD_UUID = UUID.fromString("16ff7452-714f-2752-b3cd-c3cb2068f6af");
   private static final Pattern WORLD_NAME_PATTERN = Pattern.compile("^§f {2}§lGlobal \\[.+\\]$");
   private static volatile boolean fullyInWorld = false;

   public static void onWorldEntered() {
      fullyInWorld = true;
   }

   public static void onWorldLeft() {
      fullyInWorld = false;
   }

   public static boolean isOnWynncraft() {
      Minecraft client = Minecraft.getInstance();
      if (client != null && client.getCurrentServer() != null) {
         String address = client.getCurrentServer().ip.toLowerCase();
         return address.contains("wynncraft") || address.contains("play.wynncraft.com") || address.contains("lobby.wynncraft.com");
      } else {
         return false;
      }
   }

   public static String getCurrentServerAddress() {
      Minecraft client = Minecraft.getInstance();
      return client != null && client.getCurrentServer() != null ? client.getCurrentServer().ip : "Unknown";
   }

   public static boolean isConnectedToServer() {
      Minecraft client = Minecraft.getInstance();
      return client != null && client.getCurrentServer() != null;
   }

   public static boolean isPlayerFullyInGame() {
      return isOnWynncraft() && fullyInWorld;
   }

   public static Pattern getWorldNamePattern() {
      return WORLD_NAME_PATTERN;
   }
}
