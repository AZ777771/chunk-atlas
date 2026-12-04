package dev.chunkatlas.seed;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public final class SlabStore<V> {
   private final int most;
   private final LinkedHashMap<Long, CompletableFuture<V>> held = new LinkedHashMap<>(256, 0.75F, true);
   private final AtomicLong made = new AtomicLong();
   private final AtomicLong reused = new AtomicLong();

   public SlabStore(int most) {
      this.most = most;
   }

   public static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   public V get(int cx, int cz, Supplier<V> make) {
      long key = key(cx, cz);
      CompletableFuture<V> f;
      boolean mine = false;
      synchronized (this) {
         f = this.held.get(key);
         if (f == null) {
            f = new CompletableFuture<>();
            this.held.put(key, f);
            mine = true;
            var it = this.held.entrySet().iterator();
            while (this.held.size() > this.most && it.hasNext()) {
               it.next();
               it.remove();
            }
         }
      }

      if (mine) {
         this.made.incrementAndGet();
         try {
            f.complete(make.get());
         } catch (RuntimeException | Error e) {
            f.completeExceptionally(e);
            synchronized (this) {
               this.held.remove(key, f);
            }

            throw e;
         }
      } else {
         this.reused.incrementAndGet();
      }

      try {
         return f.join();
      } catch (CompletionException e) {
         throw e.getCause() instanceof RuntimeException r ? r : e;
      }
   }

   public synchronized int size() {
      return this.held.size();
   }

   public String stats() {
      return this.made.get() + " made, " + this.reused.get() + " reused, " + this.size() + " kept of " + this.most;
   }
}
