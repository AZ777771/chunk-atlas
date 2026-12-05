package dev.chunkatlas.gui;

import dev.chunkatlas.engine.PasteLimit;
import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.PasteTerrain;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.WorldLayout;
import dev.chunkatlas.engine.WorldMap;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.client.Minecraft;

final class PasteView {
   private static final long SETTLE = 250L;
   private static final int DOTS = 256;
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private ExecutorService worker;
   private volatile int generation;
   private WorldLayout.Dimension source;
   private ChunkSelection chunks;
   private BlockColours colours;

   private final ArrayDeque<Map.Entry<Long, int[]>> uploads = new ArrayDeque<>();
   private final Map<Long, Tex> textures = new HashMap<>();
   private int side;
   private boolean pictureAsked;
   private boolean pictureIn;
   private Tex dots;

   private Rings rings;
   private String ringsAsked;
   private boolean ringsBusy;

   private PasteTerrain.Lift lift;
   private String liftFor;
   private String liftAsked;
   private boolean liftBusy;
   private String movedKey;
   private long movedAt;

   private record Rings(ChunkSelection ring, ChunkSelection band, int dx, int dz, int blend, int[] corner) {
   }

   record Here(
      int dx, int dz, int blend, boolean keep, boolean smart, ChunkSelection shown, ChunkSelection guard, WorldMap.Index index, PasteTerrain.SeedGround seed,
      boolean band
   ) {
      Here(int dx, int dz, int blend, boolean keep, boolean smart, ChunkSelection shown, ChunkSelection guard, WorldMap.Index index, PasteTerrain.SeedGround seed) {
         this(dx, dz, blend, keep, smart, shown, guard, index, seed, true);
      }
   }

   PasteView(MapScreen map) {
      this.map = map;
   }

   void start(WorldLayout.Dimension source, ChunkSelection chunks, BlockColours colours, Style style, int look) {
      this.stop();
      this.source = source;
      this.chunks = chunks;
      this.colours = colours;
      int mine = this.generation;
      this.pictureAsked = true;
      this.run(() -> {
         PasteTerrain.Picture p = PasteTerrain.picture(source, chunks, colours, style, look, () -> mine != this.generation);
         this.mc.execute(() -> {
            if (mine == this.generation && p != null) {
               this.side = p.side();
               this.uploads.addAll(p.regions().entrySet());
               this.pictureIn = this.uploads.isEmpty() && !p.regions().isEmpty();
            }
         });
      });
   }

   void startInPlace(WorldLayout.Dimension dimension, ChunkSelection chunks, BlockColours colours) {
      this.stop();
      this.source = dimension;
      this.chunks = chunks;
      this.colours = colours;
   }

   ChunkSelection shownChunks() {
      return this.chunks;
   }

   static final class Picture {
      private final Map<Long, Tex> textures;
      private final int side;
      private final int dx;
      private final int dz;
      private final ChunkSelection ring;
      private final ChunkSelection band;
      private final int ringDx;
      private final int ringDz;
      private boolean closed;

      private Picture(Map<Long, Tex> textures, int side, int dx, int dz, Rings r) {
         this.textures = textures;
         this.side = side;
         this.dx = dx;
         this.dz = dz;
         this.ring = r == null ? null : r.ring();
         this.band = r == null ? null : r.band();
         this.ringDx = r == null ? dx : r.dx();
         this.ringDz = r == null ? dz : r.dz();
      }

      boolean hasTerrain() {
         return !this.closed && !this.textures.isEmpty();
      }

      void drawTerrain(Gfx g, double ox, double oz, double px) {
         if (!this.hasTerrain()) {
            return;
         }

         int size = (int)Math.ceil(32 * px);
         for (Map.Entry<Long, Tex> e : this.textures.entrySet()) {
            int rx = (int)(e.getKey() >> 32);
            int rz = (int)(long)e.getKey();
            int x = (int)Math.floor(ox + (rx * 32 + this.dx) * px);
            int z = (int)Math.floor(oz + (rz * 32 + this.dz) * px);
            g.blit(e.getValue(), x, z, 0.0F, 0.0F, size, size, this.side, this.side, this.side, this.side, MapInk.HELD);
         }
      }

      void drawBlend(Gfx g, double ox, double oz, double px) {
         if (this.closed) {
            return;
         }

         int shiftX = this.dx - this.ringDx;
         int shiftZ = this.dz - this.ringDz;
         this.tint(g, this.band, shiftX, shiftZ, ox, oz, px, MapInk.PASTE_BAND | MapInk.SELECTED);
         this.tint(g, this.ring, shiftX, shiftZ, ox, oz, px, MapInk.PASTE_RING | MapInk.SELECTED);
      }

      private void tint(Gfx g, ChunkSelection sel, int shiftX, int shiftZ, double ox, double oz, double px, int colour) {
         if (sel != null) {
            sel.forEach((cx, cz) -> {
               int x0 = (int)Math.floor(ox + (cx + shiftX) * px);
               int z0 = (int)Math.floor(oz + (cz + shiftZ) * px);
               g.fill(x0, z0, Math.max(x0 + 1, (int)Math.floor(ox + (cx + shiftX + 1) * px)), Math.max(z0 + 1, (int)Math.floor(oz + (cz + shiftZ + 1) * px)), colour);
            });
         }
      }

      void close() {
         this.closed = true;
         for (Tex t : this.textures.values()) {
            t.close();
         }

         this.textures.clear();
      }
   }

   Picture release(int dx, int dz, int blend) {
      Rings r = blend > 0 ? this.rings : null;
      r = r != null && r.blend() == blend ? r : null;
      Map<Long, Tex> taken = new HashMap<>();
      if (this.pictureIn) {
         taken.putAll(this.textures);
         this.textures.clear();
      }

      return new Picture(taken, this.side, dx, dz, r);
   }

   void stop() {
      this.generation++;
      for (Tex t : this.textures.values()) {
         t.close();
      }

      this.textures.clear();
      this.uploads.clear();
      this.pictureAsked = false;
      this.pictureIn = false;
      this.rings = null;
      this.ringsAsked = null;
      this.ringsBusy = false;
      this.lift = null;
      this.liftFor = null;
      this.liftAsked = null;
      this.liftBusy = false;
      this.movedKey = null;
      this.chunks = null;
   }

   void dispose() {
      this.stop();
      if (this.dots != null) {
         this.dots.close();
         this.dots = null;
      }

      if (this.worker != null) {
         this.worker.shutdownNow();
         this.worker = null;
      }
   }

   private void run(Runnable work) {
      if (this.worker == null) {
         this.worker = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "Chunk Atlas paste");
            t.setDaemon(true);
            return t;
         });
      }

      try {
         this.worker.submit(() -> {
            try {
               work.run();
            } catch (RuntimeException e) {
               this.mc.execute(() -> {
                  this.ringsBusy = false;
                  this.liftBusy = false;
               });
            }
         });
      } catch (RejectedExecutionException ignored) {
      }
   }

   void frame(PasteView.Here h) {
      if (this.chunks == null) {
         return;
      }

      this.takePictures();
      String ringKey = h.dx() + "," + h.dz() + "," + h.blend() + "," + h.keep() + "," + h.band();
      if (h.blend() > 0 && !ringKey.equals(this.ringsAsked) && !this.ringsBusy && h.index() != null) {
         this.askRings(h, ringKey);
      }

      String key = h.dx() + "," + h.dz() + "," + h.blend();
      long now = System.currentTimeMillis();
      if (!key.equals(this.movedKey)) {
         this.movedKey = key;
         this.movedAt = now;
      }

      if (h.smart() && h.blend() > 0 && h.index() != null && !key.equals(this.liftAsked) && !this.liftBusy && now - this.movedAt >= SETTLE) {
         this.askLift(h, key);
      }
   }

   private void takePictures() {
      long deadline = System.nanoTime() + 4_000_000L;
      Map.Entry<Long, int[]> e;
      while (System.nanoTime() < deadline && (e = this.uploads.poll()) != null) {
         int[] px = e.getValue();
         Tex image = Tex.create("Chunk Atlas paste", this.side, this.side);
         int[] abgr = new int[px.length];
         for (int k = 0; k < px.length; k++) {
            int c = px[k];
            abgr[k] = c & 0xFF00FF00 | (c >> 16 & 0xFF) | (c & 0xFF) << 16;
         }

         image.putAbgr(abgr);
         image.upload();
         this.textures.put(e.getKey(), image);
         if (this.uploads.isEmpty()) {
            this.pictureIn = true;
         }
      }
   }

   private void askRings(PasteView.Here h, String key) {
      this.ringsAsked = key;
      this.ringsBusy = true;
      int mine = this.generation;
      ChunkSelection shown = h.shown().copy();
      ChunkSelection guard = h.guard().copy();
      WorldMap.Index index = h.index();
      this.run(() -> {
         PasteLimit limit = PasteLimit.of(shown, h.blend(), h.keep(), guard, index::has, h.band());
         ChunkSelection ring = limit.ring();
         ChunkSelection band = limit.band();
         int[] bounds = Thumbnail.bounds(ring);
         Rings r = new Rings(ring, band, h.dx(), h.dz(), h.blend(), bounds);
         this.mc.execute(() -> {
            if (mine == this.generation) {
               this.rings = r;
               this.ringsBusy = false;
            }
         });
      });
   }

   private void askLift(PasteView.Here h, String key) {
      this.liftAsked = key;
      this.liftBusy = true;
      int mine = this.generation;
      WorldLayout.Dimension from = this.source;
      ChunkSelection chunks = this.chunks;
      BlockColours colours = this.colours;
      WorldMap.Index index = h.index();
      this.run(() -> {
         PasteTerrain.Lift l = PasteTerrain.lift(from, chunks, index.dimension(), index::has, h.dx(), h.dz(), h.blend(), h.seed(), colours, () -> mine != this.generation);
         this.mc.execute(() -> {
            if (mine == this.generation) {
               this.lift = l;
               this.liftFor = key;
               this.liftBusy = false;
            }
         });
      });
   }

   PasteTerrain.Lift lift(int dx, int dz, int blend) {
      return (dx + "," + dz + "," + blend).equals(this.liftFor) ? this.lift : null;
   }

   boolean liftDone(int dx, int dz, int blend) {
      return (dx + "," + dz + "," + blend).equals(this.liftFor);
   }

   PasteTerrain.Lift lastLift() {
      return this.lift;
   }

   boolean ringReady(int dx, int dz, int blend) {
      Rings r = this.rings;
      return blend <= 0 || r != null && r.dx() == dx && r.dz() == dz && r.blend() == blend;
   }

   boolean pictureReady() {
      return this.pictureIn;
   }

   boolean pictureAsked() {
      return this.pictureAsked;
   }

   void drawPicture(Gfx g, int baseRx, int baseRz, int dx, int dz) {
      for (Map.Entry<Long, Tex> e : this.textures.entrySet()) {
         int rx = (int)(e.getKey() >> 32);
         int rz = (int)(long)e.getKey();
         int x = (rx * 32 + dx) * 16 - baseRx * 512;
         int z = (rz * 32 + dz) * 16 - baseRz * 512;
         g.blit(e.getValue(), x, z, 0.0F, 0.0F, 512, 512, this.side, this.side, this.side, this.side, MapInk.HELD);
      }
   }

   int[] drawScreen(Gfx g, ChunkSelection shown, int dx, int dz, int blend) {
      int[] label = null;
      int one = ScreenPixels.begin(g);
      Rings r = this.rings;
      if (blend > 0 && r != null && r.blend() == blend) {
         int ox = dx - r.dx();
         int oz = dz - r.dz();
         this.edges(g, r.band(), ox, oz, MapInk.PASTE_BAND_EDGE | MapInk.SELECTED, false, one);
         this.hatch(g, r.ring(), ox, oz, one);
         this.edges(g, r.ring(), ox, oz, 0xFF000000 | MapInk.SELECTED, true, one);
         if (r.corner() != null) {
            label = new int[]{(int)Math.floor(this.map.seedScreenX((r.corner()[0] + ox) * 16.0)), (int)Math.floor(this.map.seedScreenY((r.corner()[1] + oz) * 16.0))};
         }
      }

      this.edges(g, shown, 0, 0, MapInk.EDGE, true, one);
      g.pop();
      return label;
   }

   private void hatch(Gfx g, ChunkSelection sel, int ox, int oz, int one) {
      Tex tex = this.dotTexture();
      int top = this.map.seedTop();
      int bottom = this.map.seedBottom();
      int width = this.map.width;
      for (long region : sel.regions()) {
         int rx = (int)(region >> 32);
         int rz = (int)region;
         int bx = (rx * 32 + ox) * 16;
         int bz = (rz * 32 + oz) * 16;
         if (this.map.seedScreenX(bx + 512.0) < 0 || this.map.seedScreenX(bx) > width || this.map.seedScreenY(bz + 512.0) < top || this.map.seedScreenY(bz) > bottom) {
            continue;
         }

         long[] bits = sel.bits(rx, rz);
         for (int row = 0; row < 32; row++) {
            int y0 = ScreenPixels.at(this.map.seedScreenY(bz + row * 16.0));
            int y1 = ScreenPixels.at(this.map.seedScreenY(bz + row * 16.0 + 16.0));
            if (y1 < top * one || y0 > bottom * one || y1 <= y0) {
               continue;
            }

            int col = 0;
            while (col < 32) {
               int i = row * 32 + col;
               if ((bits[i >> 6] & 1L << (i & 63)) == 0L) {
                  col++;
                  continue;
               }

               int start = col;
               while (col < 32 && (bits[(row * 32 + col) >> 6] & 1L << ((row * 32 + col) & 63)) != 0L) {
                  col++;
               }

               int x0 = ScreenPixels.at(this.map.seedScreenX(bx + start * 16.0));
               int x1 = ScreenPixels.at(this.map.seedScreenX(bx + col * 16.0));
               ScreenPixels.pattern(g, tex, DOTS, 4, 0, Math.max(x0, -4 * one), Math.max(y0, (top - 4) * one), Math.min(x1, (width + 4) * one), Math.min(y1, (bottom + 4) * one), one);
            }
         }
      }
   }

   private Tex dotTexture() {
      if (this.dots == null) {
         Tex image = Tex.create("Chunk Atlas paste ring", DOTS, DOTS);
         int[] abgr = new int[DOTS * DOTS];
         int accent = MapInk.SELECTED;
         int fill = MapInk.PASTE_HATCH | (accent & 0xFF) << 16 | (accent >> 8 & 0xFF) << 8 | accent >> 16 & 0xFF;
         int dot = MapInk.PASTE_DOT | (accent & 0xFF) << 16 | (accent >> 8 & 0xFF) << 8 | accent >> 16 & 0xFF;
         for (int y = 0; y < DOTS; y++) {
            for (int x = 0; x < DOTS; x++) {
               boolean on = (y & 3) == 0 && (x & 3) == 0 || (y & 3) == 2 && (x & 3) == 2;
               abgr[y * DOTS + x] = on ? dot : fill;
            }
         }

         image.putAbgr(abgr);
         image.upload();
         this.dots = image;
      }

      return this.dots;
   }

   private void edges(Gfx g, ChunkSelection sel, int ox, int oz, int colour, boolean dashed, int one) {
      double px = this.map.seedZoom() * 16.0;
      if (px < 2.0) {
         return;
      }

      int top = this.map.seedTop();
      int bottom = this.map.seedBottom();
      int width = this.map.width;
      for (long region : sel.regions()) {
         int rx = (int)(region >> 32);
         int rz = (int)region;
         double bx = (rx * 32 + ox) * 16.0;
         double bz = (rz * 32 + oz) * 16.0;
         if (this.map.seedScreenX(bx + 512.0) < 0 || this.map.seedScreenX(bx) > width || this.map.seedScreenY(bz + 512.0) < top || this.map.seedScreenY(bz) > bottom) {
            continue;
         }

         long[] bits = sel.bits(rx, rz);
         for (int i = 0; i < 1024; i++) {
            if ((bits[i >> 6] >>> (i & 63) & 1L) == 0L) {
               continue;
            }

            int cx = rx * 32 + (i & 31);
            int cz = rz * 32 + (i >> 5);
            int x0 = ScreenPixels.at(this.map.seedScreenX((cx + ox) * 16.0));
            int y0 = ScreenPixels.at(this.map.seedScreenY((cz + oz) * 16.0));
            int x1 = ScreenPixels.at(this.map.seedScreenX((cx + ox) * 16.0 + 16.0));
            int y1 = ScreenPixels.at(this.map.seedScreenY((cz + oz) * 16.0 + 16.0));
            if (x1 < 0 || x0 > width * one || y1 < top * one || y0 > bottom * one) {
               continue;
            }

            if (!sel.contains(cx, cz - 1)) {
               line(g, x0, y0, x1 + one, true, colour, dashed, one);
            }

            if (!sel.contains(cx, cz + 1)) {
               line(g, x0, y1, x1 + one, true, colour, dashed, one);
            }

            if (!sel.contains(cx - 1, cz)) {
               line(g, x0, y0, y1 + one, false, colour, dashed, one);
            }

            if (!sel.contains(cx + 1, cz)) {
               line(g, x1, y0, y1 + one, false, colour, dashed, one);
            }
         }
      }
   }

   private static void line(Gfx g, int x, int y, int end, boolean across, int colour, boolean dashed, int one) {
      int from = across ? x : y;
      if (!dashed) {
         if (across) {
            g.fill(x, y, end, y + one, colour);
         } else {
            g.fill(x, y, x + one, end, colour);
         }

         return;
      }

      for (int a = from; a < end; ) {
         int phase = Math.floorMod(a, 6 * one);
         int b = Math.min(end, a + (phase < 3 * one ? 3 * one - phase : 6 * one - phase));
         if (phase < 3 * one) {
            if (across) {
               g.fill(a, y, b, y + one, colour);
            } else {
               g.fill(x, a, x + one, b, colour);
            }
         }

         a = b;
      }
   }
}
