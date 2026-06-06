package com.wynncraft.translator.npc;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wynncraft.translator.WynncraftTranslatorClient;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;

public final class NpcNameTranslationManager {
   private static final String NPC_NAME_RESOURCE = "/assets/wynncraft_translator/lang/ru/npc_name.json";
   private static final String NPC_RESOURCE = "/assets/wynncraft_translator/lang/ru/npc.json";
   private static final String USER_FILE_NAME = "npc_name.json";
   private static NpcNameTranslationManager instance;
   private final Gson gson = new Gson();
   private final Map<String, String> translations = new ConcurrentHashMap<>();
   private final Path configDir = FabricLoader.getInstance().getConfigDir().resolve("wynncraft_translator");

   private NpcNameTranslationManager() {
   }

   public static void init() {
      if (instance != null) {
         WynncraftTranslatorClient.LOGGER.warn("[NpcNameTranslationManager] init() вызван повторно — игнорируем.");
      } else {
         instance = new NpcNameTranslationManager();
         instance.load();
      }
   }

   public static NpcNameTranslationManager getInstance() {
      if (instance == null) {
         throw new IllegalStateException("[NpcNameTranslationManager] getInstance() вызван до init()!");
      } else {
         return instance;
      }
   }

   public String getTranslation(String englishName) {
      return englishName != null && !englishName.isBlank() ? this.translations.get(englishName.trim()) : null;
   }

   public void reload() {
      this.load();
   }

   public int getTranslationCount() {
      return this.translations.size();
   }

   private void load() {
      this.translations.clear();
      int fromNames = this.loadFromResourceWithKey("/assets/wynncraft_translator/lang/ru/npc_name.json", "npc_names");
      int fromServices = this.loadFromResourceWithKey("/assets/wynncraft_translator/lang/ru/npc.json", "services");
      int fromFile = this.loadFromUserFile();
      WynncraftTranslatorClient.LOGGER
         .info(
            "[NpcNameTranslationManager] Загружено {} переводов имён NPC ({} именных, {} сервисных, {} из пользовательского файла).",
            new Object[]{this.translations.size(), fromNames, fromServices, fromFile}
         );
   }

   private int loadFromResourceWithKey(String resourcePath, String rootKey) {
      try (InputStream is = NpcNameTranslationManager.class.getResourceAsStream(resourcePath)) {
         if (is == null) {
            WynncraftTranslatorClient.LOGGER.warn("[NpcNameTranslationManager] Ресурс не найден: {}", resourcePath);
            return 0;
         }

         try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return this.parseAndMerge(reader, rootKey, "resource:" + resourcePath);
         }
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslationManager] Ошибка чтения {}: {}", resourcePath, e.getMessage());
         return 0;
      }
   }

   private int loadFromUserFile() {
      Path filePath = this.configDir.resolve("npc_name.json");
      if (!Files.exists(filePath)) {
         return 0;
      }

      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
         return this.parseAndMerge(reader, "npc_names", "file:" + filePath);
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslationManager] Ошибка чтения {}: {}", filePath, e.getMessage());
         return 0;
      }
   }

   private int parseAndMerge(Reader reader, String rootKey, String source) {
      try {
         JsonObject root = (JsonObject)this.gson.fromJson(reader, JsonObject.class);
         if (root == null) {
            WynncraftTranslatorClient.LOGGER.warn("[NpcNameTranslationManager] Пустой JSON в {}", source);
            return 0;
         }

         if (root.has(rootKey) && root.get(rootKey).isJsonObject()) {
            JsonObject namesObj = root.getAsJsonObject(rootKey);
            int count = 0;

            for (Entry<String, JsonElement> entry : namesObj.entrySet()) {
               String key = entry.getKey();
               if (!key.startsWith("_") && entry.getValue().isJsonPrimitive()) {
                  String translation = entry.getValue().getAsString();
                  if (!translation.isBlank()) {
                     this.translations.put(key, translation);
                     count++;
                  }
               }
            }

            return count;
         } else {
            WynncraftTranslatorClient.LOGGER.warn("[NpcNameTranslationManager] Ключ \"{}\" не найден в {}", rootKey, source);
            return 0;
         }
      } catch (Exception e) {
         WynncraftTranslatorClient.LOGGER.error("[NpcNameTranslationManager] Ошибка парсинга JSON из {}: {}", source, e.getMessage());
         return 0;
      }
   }
}
