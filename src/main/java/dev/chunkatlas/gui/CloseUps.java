package dev.chunkatlas.gui;

import dev.chunkatlas.MapStyles;
import dev.chunkatlas.engine.LandPictures;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.seed.SeedCache;
import dev.chunkatlas.seed.SeedSampler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class CloseUps {
   private static final int MAX_HELD = 12;
   private static final int MAX_KEPT = 256;
   private static final int KEPT_SIZE = 128;

   record Pic(Tex id, int size, long[] mask) {
   }

   private record Prepared(int[] abgr, long[] mask, SeedSampler.Terrain from, int[] small) {
   }

   interface Shader {
      int[] argb(SeedCache.Job key, SeedSampler.Terrain terrain);
   }

   private final Shader shader;
   private final Map<SeedCache.Job, Pic> held = new LinkedHashMap<>(16, 0.75F, true);
   private final Map<SeedCache.Job, SeedSampler.Terrain> from = new HashMap<>();
   private final Map<SeedCache.Job, Integer> beside = new HashMap<>();
   private final Map<SeedCache.Job, Pic> kept = new LinkedHashMap<>(64, 0.75F, true);
   private final Map<String, Prepared> prepared = new java.util.concurrent.ConcurrentHashMap<>();
   private final Set<String> preparing = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private final List<Tex> retired = new ArrayList<>();
   private Set<Object> used = new java.util.HashSet<>();
   private Set<Object> usedBefore = new java.util.HashSet<>();
   private int retiredEver;
   private volatile int run;

   CloseUps(Shader shader) {
      this.shader = shader;
   }

   void frame() {
      this.release();
      Set<Object> spare = this.usedBefore;
      this.usedBefore = this.used;
      this.used = spare;
      this.used.clear();
   }

   void release() {
      for (Tex id : this.retired) {
         id.close();
      }

      this.retired.clear();
   }

   private void retire(Tex id) {
      this.retired.add(id);
      this.retiredEver++;
   }

   private boolean inUse(Object texture) {
      return this.used.contains(texture) || this.usedBefore.contains(texture);
   }

   void meet(SeedCache cache, SeedCache.Job key) {
      int now = LandPictures.farSighted(MapStyles.flat()) ? cache.beside(key) : 0;
      if (now != 0 && this.held.containsKey(key) && !this.preparing.contains("d" + key)) {
         Integer was = this.beside.put(key, now);
         if (was == null || was != now) {
            this.from.remove(key);
         }
      }
   }

   boolean stale(SeedCache.Job key, SeedSampler.Terrain made, long[] mask) {
      Pic d = this.held.get(key);
      return d == null || this.from.get(key) != made || !Arrays.equals(d.mask(), mask);
   }

   Pic held(SeedCache.Job key) {
      return this.held.get(key);
   }

   Pic kept(SeedCache.Job key) {
      return this.kept.get(key);
   }

   int keptCount() {
      return this.kept.size();
   }

   int heldCount() {
      return this.held.size();
   }

   int retiredEver() {
      return this.retiredEver;
   }

   long pixels() {
      return (long)this.held.size() * 512L * 512L;
   }

   Pic take(SeedCache.Job key, SeedSampler.Terrain terrain, long[] mask) {
      String pk = "d" + key;
      Prepared p = this.prepared.get(pk);
      if (p != null && p.from() == terrain && Arrays.equals(p.mask(), mask)) {
         this.prepared.remove(pk);
         Pic old = this.held.remove(key);
         if (old != null) {
            this.retire(old.id());
         }

         Tex image = Tex.create("Chunk Atlas seed map", 512, 512);
         image.putAbgr(p.abgr());
         image.upload();
         Pic t = new Pic(image, 512, mask);
         this.held.put(key, t);
         this.from.put(key, terrain);
         Pic gone = this.kept.remove(key);
         if (gone != null) {
            this.retire(gone.id());
         }

         this.keep(key, p.small(), mask);
         return t;
      }

      if (this.preparing.add(pk)) {
         int mine = this.run;
         SeedMapLayer.SHADING.execute(() -> {
            try {
               int[] abgr = SeedMapLayer.cut(this.shader.argb(key, terrain), 512, mask, false);
               if (mine == this.run) {
                  this.prepared.put(pk, new Prepared(abgr, mask, terrain, shrink(abgr, 512)));
               }
            } catch (RuntimeException ignored) {
            } finally {
               this.preparing.remove(pk);
            }
         });
      }

      return null;
   }

   private void keep(SeedCache.Job key, int[] small, long[] mask) {
      if (small == null) {
         return;
      }

      Tex image = Tex.create("Chunk Atlas seed map", KEPT_SIZE, KEPT_SIZE);
      image.putAbgr(small);
      image.upload();
      this.kept.put(key, new Pic(image, KEPT_SIZE, mask));
   }

   void draw(Gfx g, Pic d, SeedCache.Job key, int x, int y, int w, int h) {
      if (d == null) {
         d = this.kept.get(key);
      }

      if (d != null) {
         this.used.add(d);
         g.blit(d.id(), x, y, 0.0F, 0.0F, w, h, d.size(), d.size(), d.size(), d.size());
      }
   }

   List<SeedCache.Job> keptKeys() {
      return new ArrayList<>(this.kept.keySet());
   }

   void drop() {
      this.run++;
      this.prepared.clear();
      for (Pic t : this.held.values()) {
         this.retire(t.id());
      }

      for (Pic t : this.kept.values()) {
         this.retire(t.id());
      }

      this.held.clear();
      this.from.clear();
      this.beside.clear();
      this.kept.clear();
   }

   void close() {
      this.drop();
      this.used.clear();
      this.usedBefore.clear();
      this.release();
   }

   void trim() {
      Iterator<Map.Entry<SeedCache.Job, Pic>> it = this.held.entrySet().iterator();
      int over = this.held.size() - MAX_HELD;
      while (over > 0 && it.hasNext()) {
         Map.Entry<SeedCache.Job, Pic> e = it.next();
         if (this.inUse(e.getValue())) {
            continue;
         }

         this.retire(e.getValue().id());
         this.from.remove(e.getKey());
         this.beside.remove(e.getKey());
         it.remove();
         over--;
      }

      it = this.kept.entrySet().iterator();
      over = this.kept.size() - MAX_KEPT;
      while (over > 0 && it.hasNext()) {
         Pic t = it.next().getValue();
         if (this.inUse(t)) {
            continue;
         }

         this.retire(t.id());
         it.remove();
         over--;
      }
   }

   private static int[] shrink(int[] abgr, int n) {
      int k = KEPT_SIZE;
      int per = n / k;
      int[] out = new int[k * k];
      for (int z = 0; z < k; z++) {
         for (int x = 0; x < k; x++) {
            int a = 0;
            int b = 0;
            int c = 0;
            int count = 0;
            for (int dz = 0; dz < per; dz++) {
               int row = (z * per + dz) * n + x * per;
               for (int dx = 0; dx < per; dx++) {
                  int p = abgr[row + dx];
                  if (p >>> 24 != 0) {
                     a += p >> 16 & 0xFF;
                     b += p >> 8 & 0xFF;
                     c += p & 0xFF;
                     count++;
                  }
               }
            }

            out[z * k + x] = count * 2 < per * per ? 0 : 0xFF000000 | a / count << 16 | b / count << 8 | c / count;
         }
      }

      return out;
   }
}
