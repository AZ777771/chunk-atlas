package dev.chunkatlas.gui;

import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.port.Tex;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

final class StandIns {
   static final int SIDE = 128;
   private static final int LEAST = 32;
   private static final long MOST = 384L * SIDE * SIDE;

   private record Small(int side, int[] abgr, int[] what, int[] air) {
      Tex tex() {
         if (this.what != null) {
            return StillLight.land("Chunk Atlas map backup", this.abgr, this.what, this.air, this.side);
         }

         Tex tex = Tex.create("Chunk Atlas map backup", this.side, this.side);
         tex.putAbgr(this.abgr);
         tex.upload();
         return tex;
      }
   }

   private record Both(Small small, Small big) {
   }

   private final Map<Long, Tex> small = new HashMap<>();
   private final Map<Long, Tex> big = new LinkedHashMap<>();
   private long bigPixels;
   private final Map<Long, CompletableFuture<Both>> coming = new HashMap<>();
   private final Map<Long, Small> ready = new HashMap<>();

   boolean has(long key) {
      return this.small.containsKey(key) || this.big.containsKey(key) || this.coming.containsKey(key);
   }

   Tex get(long key) {
      Tex tex = this.big.get(key);
      return tex != null ? tex : this.small.get(key);
   }

   int size() {
      return this.small.size();
   }

   void shown(long key, int[] argb, LiveLand live, int size, boolean old) {
      boolean first = !this.has(key);
      if (size < LEAST || old && !first) {
         return;
      }

      this.dropBig(key);
      this.ready.remove(key);
      this.coming.put(key, CompletableFuture.supplyAsync(() -> new Both(smaller(argb, live, size, LEAST), size > SIDE ? smaller(argb, live, size, SIDE) : null), Background::start));
      if (first && size <= SIDE) {
         this.arrive(key);
      }
   }

   void arrive() {
      if (this.coming.isEmpty()) {
         return;
      }

      for (long key : new ArrayList<>(this.coming.keySet())) {
         if (this.coming.get(key).isDone()) {
            this.arrive(key);
         }
      }
   }

   private void arrive(long key) {
      CompletableFuture<Both> made = this.coming.remove(key);
      if (made != null) {
         Both both = made.exceptionally(e -> null).join();
         if (both == null) {
            return;
         }

         close(this.small.put(key, both.small.tex()));
         if (both.big != null) {
            this.ready.put(key, both.big);
         }
      }
   }

   void letGo(long key, Tex picture) {
      this.arrive(key);
      Small made = this.ready.remove(key);
      Tex tex = picture != null ? picture : made != null ? made.tex() : null;
      if (tex != null) {
         this.dropBig(key);
         this.big.put(key, tex);
         this.bigPixels = this.bigPixels + pixels(tex);
      }

      while (this.bigPixels > MOST) {
         this.dropBig(this.big.keySet().iterator().next());
      }
   }

   private void dropBig(long key) {
      Tex tex = this.big.remove(key);
      if (tex != null) {
         this.bigPixels = this.bigPixels - pixels(tex);
         tex.close();
      }
   }

   private static long pixels(Tex tex) {
      return (long)tex.width() * tex.width();
   }

   List<Long> over(int most) {
      return this.small.size() > most ? new ArrayList<>(this.small.keySet()) : new ArrayList<>();
   }

   void forget(long key) {
      close(this.small.remove(key));
      this.dropBig(key);
   }

   void allGone() {
      this.ready.clear();
   }

   void clear() {
      this.small.values().forEach(Tex::close);
      this.big.values().forEach(Tex::close);
      this.small.clear();
      this.big.clear();
      this.bigPixels = 0L;
      this.coming.clear();
      this.ready.clear();
   }

   private static void close(Tex tex) {
      if (tex != null) {
         tex.close();
      }
   }

   private static Small smaller(int[] argb, LiveLand live, int size, int side) {
      int step = size / side;
      int[] abgr = new int[side * side];
      int[] what = live == null ? null : new int[side * side];
      for (int y = 0; y < side; y++) {
         for (int x = 0; x < side; x++) {
            int r = 0;
            int gr = 0;
            int b = 0;
            int n = 0;
            for (int dy = 0; dy < step; dy++) {
               int row = (y * step + dy) * size + x * step;
               for (int dx = 0; dx < step; dx++) {
                  int c = argb[row + dx];
                  if (c >>> 24 != 0) {
                     r += c >> 16 & 0xFF;
                     gr += c >> 8 & 0xFF;
                     b += c & 0xFF;
                     n++;
                  }
               }
            }

            abgr[y * side + x] = n * 2 < step * step ? 0 : 0xFF000000 | (b / n) << 16 | (gr / n) << 8 | r / n;
            if (live != null) {
               what[y * side + x] = live.among(live.pixels[(y * step + step / 2) * size + x * step + step / 2]);
            }
         }
      }

      return new Small(side, abgr, what, live == null ? null : live.air(side));
   }
}
