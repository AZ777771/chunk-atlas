package dev.chunkatlas.engine;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongSupplier;

public final class LiveQueue<C> {
   static final int SOUTH_CHAIN = 32;
   static final long RETRY_NS = 100_000_000L;

   public interface Game<C> {
      C loaded(int cx, int cz);

      C letGo(int cx, int cz);

      boolean read(C chunk);

      void lost(int cx, int cz);
   }

   private record Waiting<C>(long pos, WeakReference<C> chunk, long at) {
   }

   private final SouthEdges edges;
   private final boolean newestFirst;
   private final int most;
   private final long budget;
   private final long window;
   private final LongSupplier clock;
   private final TreeMap<Long, Waiting<C>> line = new TreeMap<>();
   private final Map<Long, Long> places = new HashMap<>();
   private long oldest;
   private long newest;
   private long windowStart;
   private long spent;

   public LiveQueue(SouthEdges edges, boolean newestFirst, int most, long budget, long window) {
      this(edges, newestFirst, most, budget, window, System::nanoTime);
   }

   LiveQueue(SouthEdges edges, boolean newestFirst, int most, long budget, long window, LongSupplier clock) {
      this.edges = edges;
      this.newestFirst = newestFirst;
      this.most = most;
      this.budget = budget;
      this.window = window;
      this.clock = clock;
      this.windowStart = clock.getAsLong();
   }

   private static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   public int size() {
      return this.line.size();
   }

   public boolean isEmpty() {
      return this.line.isEmpty();
   }

   public boolean waits(int cx, int cz) {
      return this.places.containsKey(key(cx, cz));
   }

   public void clear() {
      this.line.clear();
      this.places.clear();
   }

   public void add(int cx, int cz, C chunk, Game<C> game) {
      long pos = key(cx, cz);
      if (this.newestFirst) {
         this.remove(pos);
      } else if (this.places.containsKey(pos)) {
         return;
      }

      this.put(++this.newest, this.waiting(pos, chunk));
      this.trim(game);
   }

   public void addOldest(int cx, int cz, C chunk, Game<C> game) {
      long pos = key(cx, cz);
      if (!this.places.containsKey(pos)) {
         this.put(--this.oldest, this.waiting(pos, chunk));
         this.trim(game);
      }
   }

   private Waiting<C> waiting(long pos, C chunk) {
      return new Waiting<>(pos, chunk == null ? null : new WeakReference<>(chunk), this.clock.getAsLong());
   }

   private void put(long place, Waiting<C> w) {
      this.line.put(place, w);
      this.places.put(w.pos, place);
   }

   private void remove(long pos) {
      Long place = this.places.remove(pos);
      if (place != null) {
         this.line.remove(place);
      }
   }

   private void trim(Game<C> game) {
      if (this.line.size() > this.most) {
         long pos = this.line.firstEntry().getValue().pos;
         this.remove(pos);
         game.lost((int)(pos >> 32), (int)pos);
      }
   }

   public void read(Game<C> game) {
      long start = this.clock.getAsLong();
      if (start - this.windowStart >= this.window) {
         this.windowStart = start;
         this.spent = Math.min(this.budget, Math.max(0L, this.spent - this.budget));
      }

      long stop = start + this.budget - this.spent;
      TreeMap<Long, Waiting<C>> later = new TreeMap<>();
      while (!this.line.isEmpty() && this.clock.getAsLong() - stop < 0L) {
         Map.Entry<Long, Waiting<C>> next = this.newestFirst ? this.line.lastEntry() : this.line.firstEntry();
         Waiting<C> w = next.getValue();
         int cx = (int)(w.pos >> 32);
         int cz = (int)w.pos;
         C chunk = this.find(game, cx, cz);
         if (chunk == null && w.chunk != null) {
            if (start - w.at < RETRY_NS) {
               this.remove(w.pos);
               later.put(next.getKey(), w);
               continue;
            }

            chunk = w.chunk.get();
         }

         if (chunk == null) {
            this.remove(w.pos);
            game.lost(cx, cz);
            continue;
         }

         this.readWithSouth(game, chunk, cx, cz, stop);
      }

      later.forEach((place, w) -> {
         if (!this.places.containsKey(w.pos)) {
            this.put(place, w);
         }
      });
      this.spent += this.clock.getAsLong() - start;
   }

   private C find(Game<C> game, int cx, int cz) {
      C chunk = game.loaded(cx, cz);
      return chunk != null ? chunk : game.letGo(cx, cz);
   }

   private void readWithSouth(Game<C> game, C chunk, int cx, int cz, long stop) {
      List<C> chain = new ArrayList<>();
      chain.add(chunk);
      for (int i = 1; i <= SOUTH_CHAIN && !this.edges.known(cx, cz + i); i++) {
         C south = this.find(game, cx, cz + i);
         if (south == null) {
            break;
         }

         chain.add(south);
      }

      for (int i = chain.size() - 1; i >= 0; i--) {
         boolean again;
         try {
            again = game.read(chain.get(i));
         } catch (RuntimeException ignored) {
            if (this.waits(cx, cz + i)) {
               this.remove(key(cx, cz + i));
               game.lost(cx, cz + i);
            }

            continue;
         }

         this.remove(key(cx, cz + i));
         if (i == 0 && again) {
            C north = this.find(game, cx, cz - 1);
            if (north != null) {
               this.add(cx, cz - 1, north, game);
            }
         } else if (i > 0 && this.clock.getAsLong() - stop >= 0L) {
            return;
         }
      }
   }
}
