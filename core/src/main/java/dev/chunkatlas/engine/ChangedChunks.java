package dev.chunkatlas.engine;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

public final class ChangedChunks {
   static final long AGAIN_NS = 1_000_000_000L;
   static final long SETTLE_NS = 250_000_000L;

   public interface Due {
      void chunk(int cx, int cz, boolean block);
   }

   private static final class Change {
      private long at;
      private long last;
      private boolean block;

      private Change(long at) {
         this.at = at;
      }

      private boolean rest(long now) {
         this.at = this.last;
         return this.block && now - this.last < SETTLE_NS;
      }
   }

   private final LongSupplier clock;
   private final Map<Long, Change> changed = new HashMap<>();
   private final LinkedHashMap<Long, Long> read = new LinkedHashMap<>();
   private long last;
   private Change recent;

   public ChangedChunks() {
      this(System::nanoTime);
   }

   ChangedChunks(LongSupplier clock) {
      this.clock = clock;
   }

   private static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   public void add(int cx, int cz) {
      long k = key(cx, cz);
      long now = this.clock.getAsLong();
      if (this.recent == null || k != this.last) {
         this.recent = this.changed.computeIfAbsent(k, x -> new Change(now));
         this.recent.block = true;
         this.last = k;
      }

      this.recent.last = now;
   }

   public void southChanged(int cx, int cz) {
      this.changed.putIfAbsent(key(cx, cz), new Change(this.clock.getAsLong()));
   }

   public void read(int cx, int cz) {
      long k = key(cx, cz);
      long now = this.clock.getAsLong();
      Change c = this.changed.get(k);
      if (c != null && !c.rest(now)) {
         this.changed.remove(k);
         this.recent = null;
      }

      this.read.remove(k);
      this.read.put(k, now);
      this.forget(now);
   }

   public boolean justRead(int cx, int cz) {
      this.forget(this.clock.getAsLong());
      return this.read.containsKey(key(cx, cz));
   }

   private void forget(long now) {
      for (Iterator<Long> it = this.read.values().iterator(); it.hasNext() && now - it.next() >= AGAIN_NS;) {
         it.remove();
      }
   }

   public void due(Due to) {
      if (this.changed.isEmpty()) {
         return;
      }

      long now = this.clock.getAsLong();
      this.forget(now);
      this.recent = null;
      for (Iterator<Map.Entry<Long, Change>> it = this.changed.entrySet().iterator(); it.hasNext();) {
         Map.Entry<Long, Change> e = it.next();
         long k = e.getKey();
         if (now - e.getValue().at >= SETTLE_NS && !this.read.containsKey(k)) {
            boolean block = e.getValue().block;
            if (!e.getValue().rest(now)) {
               it.remove();
            }

            to.chunk((int)(k >> 32), (int)k, block);
         }
      }
   }

   public int size() {
      return this.changed.size();
   }

   public void clear() {
      this.changed.clear();
      this.read.clear();
      this.recent = null;
   }
}
