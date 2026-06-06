package com.wynncraft.translator.wiki;

import com.wynncraft.translator.WynncraftTranslatorClient;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class WikiRequestQueue {
   private static final long RATE_MS = 1200L;
   private static final long BACKOFF_MS = 12000L;
   private static final int MAX_RETRIES = 3;
   private final PriorityBlockingQueue<WikiRequestQueue.QueueEntry> queue = new PriorityBlockingQueue<>(
      64, Comparator.comparingInt(e -> e.priority == WikiRequestQueue.Priority.HIGH ? 0 : 1)
   );
   private final Set<String> pending = Collections.synchronizedSet(new HashSet<>());
   private final AtomicBoolean running = new AtomicBoolean(false);
   private final Thread workerThread = new Thread(this::workerLoop, "WikiQueue-Worker");
   private static volatile WikiRequestQueue instance;

   public static WikiRequestQueue getInstance() {
      if (instance == null) {
         synchronized (WikiRequestQueue.class) {
            if (instance == null) {
               instance = new WikiRequestQueue();
            }
         }
      }

      return instance;
   }

   private WikiRequestQueue() {
      this.workerThread.setDaemon(true);
      this.running.set(true);
      this.workerThread.start();
   }

   public CompletableFuture<Void> enqueue(String key, WikiRequestQueue.Priority priority, WikiRequestQueue.WikiFetcher fetcher) {
      if (!this.running.get()) {
         return CompletableFuture.completedFuture(null);
      }

      synchronized (this.pending) {
         if (this.pending.contains(key)) {
            for (WikiRequestQueue.QueueEntry e : this.queue) {
               if (e.key.equals(key)) {
                  return e.future;
               }
            }

            WynncraftTranslatorClient.LOGGER.warn("[WikiQueue] Key '{}' in pending but not in queue — returning completed future", key);
            return CompletableFuture.completedFuture(null);
         } else {
            WikiRequestQueue.QueueEntry entry = new WikiRequestQueue.QueueEntry(key, priority, fetcher);
            this.pending.add(key);
            this.queue.offer(entry);
            return entry.future;
         }
      }
   }

   public int size() {
      return this.queue.size();
   }

   public void shutdown() {
      this.running.set(false);
      this.workerThread.interrupt();
   }

   private void workerLoop() {
      long lastRequestAt = 0L;
      long backoffUntil = 0L;

      while (this.running.get()) {
         try {
            WikiRequestQueue.QueueEntry entry = this.queue.poll(5L, TimeUnit.SECONDS);
            if (entry != null) {
               long now = System.currentTimeMillis();
               if (now < backoffUntil) {
                  long wait = backoffUntil - now;
                  Thread.sleep(wait);
               }

               long elapsed = System.currentTimeMillis() - lastRequestAt;
               if (elapsed < 1200L) {
                  Thread.sleep(1200L - elapsed);
               }

               boolean rateLimited = false;

               try {
                  boolean ok = entry.fetcher.execute();
                  lastRequestAt = System.currentTimeMillis();
                  if (!ok) {
                     rateLimited = true;
                  } else {
                     this.pending.remove(entry.key);
                     entry.future.complete(null);
                  }
               } catch (WikiTranslationService.RateLimitException rle) {
                  lastRequestAt = System.currentTimeMillis();
                  rateLimited = true;
                  WynncraftTranslatorClient.LOGGER.warn("[WikiQueue] RateLimit HTTP {} for '{}'", rle.httpCode, entry.key);
               } catch (Exception e) {
                  lastRequestAt = System.currentTimeMillis();
                  this.pending.remove(entry.key);
                  WynncraftTranslatorClient.LOGGER.error("[WikiQueue] Error for '{}': {}", entry.key, e.getMessage());
                  entry.future.completeExceptionally(e);
               }

               if (rateLimited) {
                  backoffUntil = System.currentTimeMillis() + 12000L;
                  entry.retries++;
                  if (entry.retries <= 3) {
                     WynncraftTranslatorClient.LOGGER.warn("[WikiQueue] Re-queuing '{}' (attempt {}/{})", new Object[]{entry.key, entry.retries, 3});
                     this.queue.offer(entry);
                  } else {
                     WynncraftTranslatorClient.LOGGER.error("[WikiQueue] Max retries reached for '{}', giving up.", entry.key);
                     this.pending.remove(entry.key);
                     entry.future.complete(null);
                  }
               }
            }
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;
         }
      }
   }

   public enum Priority {
      HIGH,
      NORMAL;
   }

   private static class QueueEntry {
      final String key;
      final WikiRequestQueue.Priority priority;
      final WikiRequestQueue.WikiFetcher fetcher;
      final CompletableFuture<Void> future;
      int retries = 0;

      QueueEntry(String key, WikiRequestQueue.Priority priority, WikiRequestQueue.WikiFetcher fetcher) {
         this.key = key;
         this.priority = priority;
         this.fetcher = fetcher;
         this.future = new CompletableFuture<>();
      }
   }

   public interface WikiFetcher {
      boolean execute() throws Exception;
   }
}
