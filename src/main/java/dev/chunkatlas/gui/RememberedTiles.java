package dev.chunkatlas.gui;

import dev.chunkatlas.Remembered;
import dev.chunkatlas.engine.KeptChunks;
import dev.chunkatlas.engine.KeptStore;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class RememberedTiles {
   static final int ALPHA = 0xFF;
   private final MapScreen map;
   private final Map<Long, RememberedTiles.Pic> pics = new HashMap<>();

   private static final class Pic {
      Tex texture;
      long generation = -1L;
      long[] saved;
      boolean ready;
   }

   RememberedTiles(MapScreen map) {
      this.map = map;
   }

   void draw(Gfx g, int baseRx, int baseRz) {
      KeptStore kept = this.map.keptChunks();
      if (kept == null || kept.count() == 0) {
         this.release();
         return;
      }

      double halfW = this.map.width / 2.0 / this.map.seedZoom();
      double halfH = (this.map.seedBottom() - this.map.seedTop()) / 2.0 / this.map.seedZoom();
      int rx0 = Math.floorDiv((int)Math.floor(this.map.seedCx() - halfW), 512);
      int rz0 = Math.floorDiv((int)Math.floor(this.map.seedCz() - halfH), 512);
      int rx1 = Math.floorDiv((int)Math.floor(this.map.seedCx() + halfW), 512);
      int rz1 = Math.floorDiv((int)Math.floor(this.map.seedCz() + halfH), 512);
      String world = this.map.rememberedWorld();
      String dimension = this.map.rememberedDimension();
      for (Iterator<Map.Entry<Long, RememberedTiles.Pic>> it = this.pics.entrySet().iterator(); it.hasNext(); ) {
         Map.Entry<Long, RememberedTiles.Pic> e = it.next();
         int rx = (int)(e.getKey() >> 32);
         int rz = (int)(long)e.getKey();
         if (rx < rx0 || rx > rx1 || rz < rz0 || rz > rz1 || kept.count(rx, rz) == 0) {
            close(e.getValue());
            it.remove();
         }
      }

      int inView = 0;
      for (long key : kept.regions()) {
         int rx = (int)(key >> 32);
         int rz = (int)key;
         if (rx < rx0 || rx > rx1 || rz < rz0 || rz > rz1) {
            continue;
         }

         if (++inView > KeptStore.CAP) {
            break;
         }

         RememberedTiles.Pic p = this.pics.computeIfAbsent(key, k -> new RememberedTiles.Pic());
         KeptChunks region = kept.cached(rx, rz);
         if (region == null) {
            kept.request(rx, rz);
            if (p.texture != null) {
               this.map.blitRegion(g, p.texture, 512, rx, rz, baseRx, baseRz);
            }

            continue;
         }

         long[] saved = this.map.savedBits(key);
         boolean ready = saved == null || this.map.pictureArrived(key);
         if (ready && (!p.ready || !Arrays.equals(p.saved, saved))) {
            Remembered.reconcile(world, dimension, rx, rz, saved);
         }

         long generation = region.generation();
         if (p.generation != generation || !Arrays.equals(p.saved, saved)) {
            this.paint(p, region, rx, rz, saved);
            p.generation = generation;
            p.saved = saved == null ? null : saved.clone();
         }

         p.ready = ready;
         if (p.texture != null) {
            this.map.blitRegion(g, p.texture, 512, rx, rz, baseRx, baseRz);
         }
      }
   }

   private void paint(RememberedTiles.Pic p, KeptChunks kept, int rx, int rz, long[] saved) {
      int[] abgr = null;
      for (int i = 0; i < 1024; i++) {
         if (saved != null && (saved[i >> 6] & 1L << (i & 63)) != 0L) {
            continue;
         }

         int[] px = kept.get(rx * 32 + (i & 31), rz * 32 + (i >> 5));
         if (px == null) {
            continue;
         }

         if (abgr == null) {
            abgr = new int[512 * 512];
         }

         int ox = (i & 31) * 16;
         int oz = (i >> 5) * 16;
         for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
               int c = px[z * 16 + x];
               abgr[(oz + z) * 512 + ox + x] = ALPHA << 24 | (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF;
            }
         }
      }

      if (abgr == null) {
         close(p);
         return;
      }

      if (p.texture == null) {
         p.texture = Tex.create("Chunk Atlas remembered land", 512, 512);
      }

      p.texture.putAbgr(abgr);
      p.texture.upload();
   }

   private static void close(RememberedTiles.Pic p) {
      if (p.texture != null) {
         p.texture.close();
         p.texture = null;
      }
   }

   void release() {
      for (RememberedTiles.Pic p : this.pics.values()) {
         close(p);
      }

      this.pics.clear();
   }
}
