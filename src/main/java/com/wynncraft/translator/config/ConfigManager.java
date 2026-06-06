package com.wynncraft.translator.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.wynncraft.translator.WynncraftTranslatorClient;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class ConfigManager {
   private final Path configPath = FabricLoader.getInstance().getConfigDir().resolve("wynncraft_translator").resolve("config.json");
   private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
   private ConfigManager.ModConfig config = new ConfigManager.ModConfig();

   public void loadConfig() {
      try {
         Files.createDirectories(this.configPath.getParent());
         if (Files.exists(this.configPath)) {
            try (BufferedReader reader = Files.newBufferedReader(this.configPath, StandardCharsets.UTF_8)) {
               this.config = (ConfigManager.ModConfig)this.gson.fromJson(reader, ConfigManager.ModConfig.class);
               if (this.config == null) {
                  this.config = new ConfigManager.ModConfig();
               }
            }
         } else {
            this.config = new ConfigManager.ModConfig();
            this.saveConfig();
         }
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to load config", e);
         this.config = new ConfigManager.ModConfig();
      }
   }

   public void saveConfig() {
      try {
         Files.createDirectories(this.configPath.getParent());

         try (BufferedWriter writer = Files.newBufferedWriter(this.configPath, StandardCharsets.UTF_8)) {
            this.gson.toJson(this.config, writer);
         }
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("Failed to save config", e);
      }
   }

   public ConfigManager.ModConfig getConfig() {
      return this.config;
   }

   public static class ModConfig {
      public boolean enabled = true;
      public boolean translateChat = true;
      public boolean translateTooltips = true;
      public boolean translateUI = true;
      public boolean translateQuests = true;
      public boolean translateDialogues = true;
      public boolean translateQuestTracker = true;
      public boolean showOriginalWithTranslation = true;
      public boolean debugMode = false;
      public String translationTitle = "[Translation]";
      public boolean preserveColors = true;
      public int maxCacheSize = 10000;
      public boolean partialTranslation = true;
      public String targetServer = "wynncraft";
      public boolean onlyOnWynncraft = true;
      public boolean showModTags = true;
      public boolean showTagsInChat = true;
      public boolean showTagsAboveHead = false;
      public boolean showDiscordLinkOnJoin = true;
      public boolean discordNotificationsEnabled = true;
      public long lastDiscordLinkPrompt = 0L;
      public int discordLinkPromptDelay = 86400000;
      public double fuzzySimilarityThreshold = 0.85;
      public boolean enableFuzzyMatching = true;
      public boolean logFuzzyMatches = true;
   }
}
