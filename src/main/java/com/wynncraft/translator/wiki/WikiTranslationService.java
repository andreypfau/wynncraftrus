package com.wynncraft.translator.wiki;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynncraft.translator.WynncraftTranslatorClient;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;

public class WikiTranslationService {
   private static final String API_URL = "https://wynncraft.wiki.gg/api.php";
   private static final String[] USER_AGENTS = new String[]{
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:125.0) Gecko/20100101 Firefox/125.0",
      "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Safari/605.1.15",
      "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
   };
   private static final int CONNECTION_TIMEOUT = 15000;
   private static final int READ_TIMEOUT = 20000;
   private static final long CACHE_EXPIRY_MS = 604800000L;
   private static final long NO_PAGE_TTL_MS = 86400000L;
   private static final Pattern DIALOGUE_TEMPLATE = Pattern.compile(
      "\\{\\{\\s*(?:Dialogue|npc|NPC)\\s*\\|\\s*([^|\\}\\n]+?)\\s*\\|\\s*([^}\\n]+?)\\s*\\}\\}", 2
   );
   private static final Pattern DIALOGUE_TEMPLATE_ML = Pattern.compile(
      "\\{\\{\\s*(?:Dialogue|npc|NPC)\\s*\\n\\s*\\|\\s*([^|\\n}]+?)\\s*\\n\\s*\\|\\s*([^\\n}]+?)\\s*\\n\\s*\\}\\}", 10
   );
   private static final Pattern DIALOGUE_BOLD = Pattern.compile("^\\*?\\s*'''([^:''']+):'''\\s*(.+)$", 8);
   private static final Pattern DIALOGUE_PLAIN = Pattern.compile(
      "^\\*?\\s*([A-Z\\u0410-\\u042F\\u0401][\\w\\u0430-\\u044f\\u0451\\u0410-\\u042F\\u0401' -]{1,40}):\\s*(.+)$", 8
   );
   private static final Pattern OBJECTIVE_LINE = Pattern.compile("^[»>]{1,2}\\s*(.+)$", 8);
   private static final Pattern STAGE_HEADER = Pattern.compile("==+\\s*(?:Stage|\\p{L}+)\\s+(\\d+)\\s*==+", 258);
   private final Path cacheDir;
   private final Gson gson;
   private final WikiRequestQueue requestQueue;
   private final AtomicInteger userAgentIndex = new AtomicInteger(0);
   private final Random random = new Random();
   private final Map<String, WikiQuestData> memoryCache = new ConcurrentHashMap<>();
   private final Map<String, Long> noTranslationCache = new ConcurrentHashMap<>();

   public WikiTranslationService() {
      this.cacheDir = FabricLoader.getInstance().getConfigDir().resolve("wynncraft_translator").resolve("wynncraft_translator_cache");
      this.gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
      this.requestQueue = WikiRequestQueue.getInstance();
      this.initCacheDirectory();
   }

   private void initCacheDirectory() {
      try {
         Files.createDirectories(this.cacheDir);
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("[WikiService] Failed to create cache dir", e);
      }
   }

   public boolean hasWikiTranslation(String questName) {
      if (questName != null && !questName.isEmpty()) {
         Long noTr = this.noTranslationCache.get(questName);
         if (noTr != null && System.currentTimeMillis() - noTr < 86400000L) {
            return false;
         }

         if (this.memoryCache.containsKey(questName)) {
            return true;
         }

         if (Files.exists(this.getCacheFilePath(questName))) {
            try {
               WikiQuestData d = this.loadFromCache(questName);
               if (d != null && !d.isExpired()) {
                  this.memoryCache.put(questName, d);
                  return true;
               }
            } catch (Exception var4) {
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public CompletableFuture<WikiQuestData> fetchQuestTranslationAsync(String questName) {
      return this.fetchQuestTranslationAsync(questName, WikiRequestQueue.Priority.HIGH);
   }

   public CompletableFuture<WikiQuestData> fetchQuestTranslationAsync(String questName, WikiRequestQueue.Priority priority) {
      if (questName != null && !questName.isEmpty()) {
         WikiQuestData fromMem = this.memoryCache.get(questName);
         if (fromMem != null && !fromMem.isExpired() && !fromMem.getDialogueMappings().isEmpty() && !hasPipeArtifacts(fromMem)) {
            return CompletableFuture.completedFuture(fromMem);
         }

         try {
            WikiQuestData fromDisk = this.loadFromCache(questName);
            if (fromDisk != null && !fromDisk.isExpired() && !fromDisk.getDialogueMappings().isEmpty() && !hasPipeArtifacts(fromDisk)) {
               this.memoryCache.put(questName, fromDisk);
               return CompletableFuture.completedFuture(fromDisk);
            }

            if (fromDisk != null) {
               Files.deleteIfExists(this.getCacheFilePath(questName));
               this.memoryCache.remove(questName);
            }
         } catch (Exception var10) {
         }

         Long noTr = this.noTranslationCache.get(questName);
         if (noTr != null && System.currentTimeMillis() - noTr < 86400000L) {
            return CompletableFuture.completedFuture(null);
         }

         CompletableFuture<WikiQuestData> result = new CompletableFuture<>();
         String keyEn = "quest-en:" + questName;
         String keyRu = "quest-ru:" + questName;
         String[] enHolder = new String[1];
         String[] resolvedQuestName = new String[]{questName};
         this.requestQueue
            .enqueue(
               keyEn,
               priority,
               () -> {
                  String wikitext = this.rawFetchWikitext(questName, false);
                  if (wikitext == null || wikitext.startsWith("#REDIRECT") || wikitext.startsWith("#redirect") || isDisambiguationPage(wikitext)) {
                     String questVariant = questName + " (Quest)";
                     String variantWikitext = this.rawFetchWikitext(questVariant, false);
                     if (variantWikitext != null
                        && !variantWikitext.startsWith("#REDIRECT")
                        && !variantWikitext.startsWith("#redirect")
                        && !isDisambiguationPage(variantWikitext)) {
                        resolvedQuestName[0] = questVariant;
                        wikitext = variantWikitext;
                     }
                  }

                  enHolder[0] = wikitext;
                  return true;
               }
            )
            .thenRun(() -> {
               if (enHolder[0] != null && !enHolder[0].startsWith("#REDIRECT") && !enHolder[0].startsWith("#redirect")) {
                  String[] ruHolder = new String[1];
                  this.requestQueue.enqueue(keyRu, priority, () -> {
                     String wikitext = this.rawFetchWikitext(resolvedQuestName[0], true);
                     ruHolder[0] = wikitext;
                     return true;
                  }).thenRun(() -> {
                     if (ruHolder[0] == null) {
                        this.noTranslationCache.put(questName, System.currentTimeMillis());
                        result.complete(null);
                     } else {
                        WikiQuestData data = this.buildQuestData(questName, enHolder[0], ruHolder[0]);
                        if (data != null) {
                           this.saveToCache(data);
                           this.memoryCache.put(questName, data);
                        }

                        result.complete(data);
                     }
                  });
               } else {
                  this.noTranslationCache.put(questName, System.currentTimeMillis());
                  result.complete(null);
               }
            });
         return result;
      } else {
         return CompletableFuture.completedFuture(null);
      }
   }

   public WikiQuestData getCachedQuestData(String questName) {
      if (questName == null) {
         return null;
      }

      WikiQuestData m = this.memoryCache.get(questName);
      if (m != null) {
         return m;
      }

      try {
         WikiQuestData d = this.loadFromCache(questName);
         if (d != null && !d.isExpired()) {
            this.memoryCache.put(questName, d);
            return d;
         }
      } catch (Exception var4) {
      }

      return null;
   }

   public void shutdown() {
      this.requestQueue.shutdown();
   }

   private String rawFetchWikitext(String pageName, boolean russian) throws IOException {
      String wikiPageName = pageName.replace(" ", "_");
      if (russian) {
         wikiPageName = wikiPageName + "/ru";
      }

      String encodedPage = URLEncoder.encode(wikiPageName, StandardCharsets.UTF_8.name());
      String apiCall = "https://wynncraft.wiki.gg/api.php?action=parse&page=" + encodedPage + "&prop=wikitext&formatversion=2&format=json";
      HttpURLConnection conn = null;

      try {
         conn = (HttpURLConnection)new URL(apiCall).openConnection();
         conn.setRequestMethod("GET");
         int uaIdx = this.userAgentIndex.getAndIncrement() % USER_AGENTS.length;
         conn.setRequestProperty("User-Agent", USER_AGENTS[uaIdx]);
         conn.setRequestProperty("Accept", "application/json, */*");
         conn.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8");
         conn.setRequestProperty("Referer", "https://wynncraft.wiki.gg/");
         conn.setConnectTimeout(15000);
         conn.setReadTimeout(20000);
         conn.setInstanceFollowRedirects(true);
         int code = conn.getResponseCode();
         if (code == 429 || code == 503) {
            throw new WikiTranslationService.RateLimitException(code);
         }

         if (code == 403) {
            WynncraftTranslatorClient.LOGGER.warn("[WikiService] HTTP 403 for '{}' — blocked. Will retry via queue.", wikiPageName);
            throw new WikiTranslationService.RateLimitException(403);
         }

         if (code != 200) {
            WynncraftTranslatorClient.LOGGER.warn("[WikiService] HTTP {} for '{}', treating as not found", code, wikiPageName);
            return null;
         }

         BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));

         String json;
         try {
            StringBuilder sb = new StringBuilder();

            String line;
            while ((line = br.readLine()) != null) {
               sb.append(line).append('\n');
            }

            json = sb.toString();
         } catch (Throwable var38) {
            try {
               br.close();
            } catch (Throwable var36) {
               var38.addSuppressed(var36);
            }

            throw var38;
         }

         br.close();
         JsonObject root = JsonParser.parseString(json).getAsJsonObject();
         if (root.has("error")) {
            String errCode = root.getAsJsonObject("error").get("code").getAsString();
            return null;
         }

         if (!root.has("parse")) {
            return null;
         }

         JsonObject parse = root.getAsJsonObject("parse");
         if (!parse.has("wikitext")) {
            return null;
         }

         String wikitext = parse.get("wikitext").getAsString();
         if (!wikitext.startsWith("#REDIRECT") && !wikitext.startsWith("#redirect")) {
            return wikitext;
         }

         Matcher redirectMatcher = Pattern.compile("\\[\\[([^\\]]+)\\]\\]").matcher(wikitext);
         if (redirectMatcher.find()) {
            String targetPage = redirectMatcher.group(1).trim().replace(' ', '_');
            String redirectUrl = "https://wynncraft.wiki.gg/api.php?action=parse&page="
               + URLEncoder.encode(russian ? targetPage + "/ru" : targetPage, "UTF-8")
               + "&prop=wikitext&formatversion=2&format=json";
            HttpURLConnection rConn = null;

            try {
               rConn = (HttpURLConnection)new URL(redirectUrl).openConnection();
               rConn.setRequestMethod("GET");
               rConn.setConnectTimeout(8000);
               rConn.setReadTimeout(15000);
               rConn.setRequestProperty("User-Agent", "WynncraftTranslatorMod/1.0");
               int rCode = rConn.getResponseCode();
               if (rCode == 200) {
                  InputStream rIs = rConn.getInputStream();
                  BufferedReader rBr = new BufferedReader(new InputStreamReader(rIs, StandardCharsets.UTF_8));
                  StringBuilder rSb = new StringBuilder();

                  String rLine;
                  while ((rLine = rBr.readLine()) != null) {
                     rSb.append(rLine);
                  }

                  JsonObject rRoot = JsonParser.parseString(rSb.toString()).getAsJsonObject();
                  if (!rRoot.has("error") && rRoot.has("parse")) {
                     JsonObject rParse = rRoot.getAsJsonObject("parse");
                     if (rParse.has("wikitext")) {
                        return rParse.get("wikitext").getAsString();
                     }
                  }
               }
            } finally {
               if (rConn != null) {
                  rConn.disconnect();
               }
            }
         }

         return null;
      } finally {
         if (conn != null) {
            conn.disconnect();
         }
      }
   }

   private WikiQuestData buildQuestData(String questName, String enWikitext, String ruWikitext) {
      WikiQuestData data = new WikiQuestData(questName);
      this.mapStages(data, this.parseStages(enWikitext), this.parseStages(ruWikitext));
      this.mapDialogues(data, this.parseDialoguesFromWikitext(enWikitext), this.parseDialoguesFromWikitext(ruWikitext));
      this.mapTasks(data, this.parseObjectives(enWikitext), this.parseObjectives(ruWikitext));
      filterSilentDialogues(data);
      return data;
   }

   private List<DialogueEntry> parseDialoguesFromWikitext(String wikitext) {
      List<DialogueEntry> result = new ArrayList<>();
      if (wikitext != null && !wikitext.isEmpty()) {
         Matcher m1 = DIALOGUE_TEMPLATE.matcher(wikitext);

         while (m1.find()) {
            String npc = this.cleanWikitext(m1.group(1)).trim();
            String text = this.cleanWikitext(m1.group(2)).trim();
            if (!npc.isEmpty() && !text.isEmpty() && !this.containsEntry(result, npc, text)) {
               result.add(new DialogueEntry(npc, text));
            }
         }

         Matcher m1ml = DIALOGUE_TEMPLATE_ML.matcher(wikitext);

         while (m1ml.find()) {
            String npc = this.cleanWikitext(m1ml.group(1)).trim();
            String text = this.cleanWikitext(m1ml.group(2)).trim();
            if (!npc.isEmpty() && !text.isEmpty() && !this.containsEntry(result, npc, text)) {
               result.add(new DialogueEntry(npc, text));
            }
         }

         Matcher m2 = DIALOGUE_BOLD.matcher(wikitext);

         while (m2.find()) {
            String npc = this.cleanWikitext(m2.group(1)).trim();
            String text = this.cleanWikitext(m2.group(2)).trim();
            if (!npc.isEmpty() && !text.isEmpty() && !this.containsEntry(result, npc, text)) {
               result.add(new DialogueEntry(npc, text));
            }
         }

         if (result.isEmpty()) {
            Matcher m3 = DIALOGUE_PLAIN.matcher(wikitext);

            while (m3.find()) {
               String npc = m3.group(1).trim();
               String text = this.cleanWikitext(m3.group(2)).trim();
               if (!text.contains("{{") && !text.contains("[[") && !text.contains("==")) {
                  int pipeIdx = text.indexOf(124);
                  if (pipeIdx > 0 && pipeIdx < 40) {
                     text = text.substring(pipeIdx + 1).trim();
                  }

                  text = text.replaceAll("^\\*?\\s*[A-Za-zА-ЯЁа-яёA-Z][\\w '-]{1,39}:\\s*", "").trim();
                  if (!npc.isEmpty() && !text.isEmpty() && !this.containsEntry(result, npc, text)) {
                     result.add(new DialogueEntry(npc, text));
                  }
               }
            }
         }

         return result;
      } else {
         return result;
      }
   }

   private List<QuestStage> parseStages(String wikitext) {
      List<QuestStage> stages = new ArrayList<>();
      if (wikitext != null && !wikitext.isEmpty()) {
         Matcher header = STAGE_HEADER.matcher(wikitext);
         List<int[]> positions = new ArrayList<>();

         while (header.find()) {
            positions.add(new int[]{Integer.parseInt(header.group(1)), header.end()});
         }

         for (int i = 0; i < positions.size(); i++) {
            int stageNum = positions.get(i)[0];
            int start = positions.get(i)[1];
            int end = i + 1 < positions.size() ? positions.get(i + 1)[1] - 10 : wikitext.length();
            String section = wikitext.substring(start, Math.min(end, wikitext.length()));
            QuestStage stage = new QuestStage(stageNum);
            Matcher obj = OBJECTIVE_LINE.matcher(section);
            if (obj.find()) {
               stage.setEnglishObjective(this.cleanWikitext(obj.group(1)).trim());
            }

            for (DialogueEntry d : this.parseDialoguesFromWikitext(section)) {
               stage.addEnglishDialogue(d);
            }

            stages.add(stage);
         }

         return stages;
      } else {
         return stages;
      }
   }

   private List<String> parseObjectives(String wikitext) {
      List<String> result = new ArrayList<>();
      if (wikitext == null) {
         return result;
      }

      Matcher m = OBJECTIVE_LINE.matcher(wikitext);

      while (m.find()) {
         String t = this.cleanWikitext(m.group(1)).trim();
         if (!t.isEmpty() && !result.contains(t)) {
            result.add(t);
         }
      }

      return result;
   }

   private void mapStages(WikiQuestData data, List<QuestStage> en, List<QuestStage> ru) {
      for (QuestStage enStage : en) {
         QuestStage ruStage = null;

         for (QuestStage rs : ru) {
            if (rs.getStageNumber() == enStage.getStageNumber()) {
               ruStage = rs;
               break;
            }
         }

         if (ruStage != null) {
            enStage.setRussianObjective(ruStage.getEnglishObjective());

            for (DialogueEntry rd : ruStage.getEnglishDialogues()) {
               enStage.addRussianDialogue(rd);
            }
         }

         data.addStage(enStage);
      }
   }

   private void mapDialogues(WikiQuestData data, List<DialogueEntry> english, List<DialogueEntry> russian) {
      Map<String, List<DialogueEntry>> enByNpc = new LinkedHashMap<>();
      Map<String, List<DialogueEntry>> ruByNpc = new LinkedHashMap<>();

      for (DialogueEntry e : english) {
         enByNpc.computeIfAbsent(e.npc.toLowerCase(), k -> new ArrayList<>()).add(e);
      }

      for (DialogueEntry e : russian) {
         ruByNpc.computeIfAbsent(e.npc.toLowerCase(), k -> new ArrayList<>()).add(e);
      }

      for (Entry<String, List<DialogueEntry>> entry : enByNpc.entrySet()) {
         List<DialogueEntry> enList = entry.getValue();
         List<DialogueEntry> ruList = ruByNpc.get(entry.getKey());
         if (ruList != null && !ruList.isEmpty()) {
            int min = Math.min(enList.size(), ruList.size());

            for (int i = 0; i < min; i++) {
               data.addDialogueMapping(enList.get(i).text, ruList.get(i).text);
            }
         }
      }

      int min = Math.min(english.size(), russian.size());

      for (int i = 0; i < min; i++) {
         String en = english.get(i).text;
         if (!data.hasDialogueMapping(en)) {
            data.addDialogueMapping(en, russian.get(i).text);
         }
      }
   }

   private void mapTasks(WikiQuestData data, List<String> english, List<String> russian) {
      int min = Math.min(english.size(), russian.size());

      for (int i = 0; i < min; i++) {
         data.addTaskMapping(english.get(i), russian.get(i));
      }
   }

   private String normForMatch(String s) {
      return s == null
         ? ""
         : s.toLowerCase()
            .replaceAll("§[0-9a-fklmnorA-FK-OR]", "")
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace("—", "-")
            .replace("–", "-")
            .replaceAll("\\s+", " ")
            .trim();
   }

   private String normCollapsed(String s) {
      return this.normForMatch(s).replaceAll("\\s", "");
   }

   private String cleanWikitext(String text) {
      if (text == null) {
         return "";
      }

      text = text.replaceAll("<ref[^/]*/?>.*?</ref>", "").replaceAll("<ref[^>]*/\\s*>", "");
      text = text.replaceAll("<[^>]+>", "");
      text = text.replaceAll("\\[\\[(?:File|Image):[^\\]]*\\]\\]", "");
      text = text.replaceAll("\\[\\[[^\\]|]+\\|([^\\]]+)\\]\\]", "$1");
      text = text.replaceAll("\\[\\[([^\\]]+)\\]\\]", "$1");
      text = text.replaceAll("\\[https?://\\S+ ([^\\]]+)\\]", "$1");
      text = text.replaceAll("\\[https?://\\S+\\]", "");
      text = text.replaceAll("\\{\\{[^}]*\\}\\}", "");
      text = text.replaceAll("'{2,3}", "");
      text = text.replaceAll("§[0-9a-fklmnorA-FK-OR]", "");
      return text.replaceAll("\\s+", " ").trim();
   }

   private Path getCacheFilePath(String questName) {
      String safe = questName.replaceAll("[^a-zA-Z0-9_\\-]", "_");
      return this.cacheDir.resolve(safe + ".json");
   }

   private void saveToCache(WikiQuestData data) {
      try {
         Files.writeString(this.getCacheFilePath(data.getQuestName()), this.gson.toJson(data), StandardCharsets.UTF_8);
      } catch (IOException e) {
         WynncraftTranslatorClient.LOGGER.error("[WikiService] Failed to save cache for '{}'", data.getQuestName(), e);
      }
   }

   private WikiQuestData loadFromCache(String questName) throws IOException {
      Path f = this.getCacheFilePath(questName);
      if (!Files.exists(f)) {
         return null;
      }

      WikiQuestData data = (WikiQuestData)this.gson.fromJson(Files.readString(f, StandardCharsets.UTF_8), WikiQuestData.class);
      if (data != null) {
         filterSilentDialogues(data);
      }

      return data;
   }

   private static void filterSilentDialogues(WikiQuestData data) {
      if (data != null && data.getStages() != null) {
         for (QuestStage stage : data.getStages()) {
            filterList(stage.getEnglishDialogues());
            filterList(stage.getRussianDialogues());
         }
      }
   }

   private static void filterList(List<DialogueEntry> list) {
      if (list != null) {
         list.removeIf(d -> d == null || isSilentDialogue(d.text));
      }
   }

   private static boolean isSilentDialogue(String text) {
      if (text == null) {
         return true;
      }

      String t = text.trim();
      return t.equals("...") || t.equals("….") || t.equals("…") ? true : t.replaceAll("[.…!? ]+", "").isEmpty();
   }

   private boolean containsEntry(List<DialogueEntry> list, String npc, String text) {
      for (DialogueEntry e : list) {
         if (e.npc.equals(npc) && e.text.equals(text)) {
            return true;
         }
      }

      return false;
   }

   private static boolean isDisambiguationPage(String wikitext) {
      if (wikitext == null) {
         return false;
      }

      String lower = wikitext.toLowerCase();
      return lower.contains("{{disambig") || lower.contains("{{disambiguation");
   }

   private static boolean hasPipeArtifacts(WikiQuestData data) {
      for (QuestStage stage : data.getStages()) {
         for (DialogueEntry d : stage.getEnglishDialogues()) {
            if (d != null && d.text != null) {
               int p = d.text.indexOf(124);
               if (p > 0 && p < 40) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static class RateLimitException extends IOException {
      public final int httpCode;

      public RateLimitException(int code) {
         super("Rate limited: HTTP " + code);
         this.httpCode = code;
      }
   }
}
