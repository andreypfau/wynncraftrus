package com.wynncraft.translator;

import com.wynncraft.translator.client.KeyBindings;
import com.wynncraft.translator.config.ConfigManager;
import com.wynncraft.translator.render.NpcDialogueRenderer;
import com.wynncraft.translator.render.QuestTrackerRenderer;
import com.wynncraft.translator.render.TooltipRenderer;
import com.wynncraft.translator.translation.TranslationManager;
import com.wynncraft.translator.util.ServerChecker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WynncraftTranslatorClient implements ClientModInitializer {
   public static final String MOD_ID = "wynncraft_translator";
   public static final String MOD_VERSION = FabricLoader.getInstance()
      .getModContainer("wynncraft_translator")
      .map(container -> container.getMetadata().getVersion().getFriendlyString())
      .orElse("unknown");
   public static final Logger LOGGER = LoggerFactory.getLogger("wynncraft_translator");
   private static WynncraftTranslatorClient instance;
   private TranslationManager translationManager;
   private ConfigManager configManager;
   private boolean enabled = true;

   public void onInitializeClient() {
      instance = this;
      this.configManager = new ConfigManager();
      this.configManager.loadConfig();
      this.enabled = this.configManager.getConfig().enabled;
      this.translationManager = new TranslationManager();
      this.translationManager.loadTranslations();
      KeyBindings.register();
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> ServerChecker.onWorldLeft());
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> ServerChecker.onWorldLeft());
      TooltipRenderer.init();
      NpcDialogueRenderer.init();
      QuestTrackerRenderer.init();
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> this.configManager.saveConfig());
   }

   public static WynncraftTranslatorClient getInstance() {
      return instance;
   }

   public TranslationManager getTranslationManager() {
      return this.translationManager;
   }

   public ConfigManager getConfigManager() {
      return this.configManager;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public void toggleEnabled() {
      this.enabled = !this.enabled;
   }

   public boolean isOnWynncraftServer() {
      return ServerChecker.isOnWynncraft();
   }
}
