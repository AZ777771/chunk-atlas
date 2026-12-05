package dev.chunkatlas.minimap.hud;

import dev.chunkatlas.Explored;
import dev.chunkatlas.Perf;
import dev.chunkatlas.SpawnLight;
import dev.chunkatlas.engine.ChunkHeat;
import dev.chunkatlas.engine.ChunkLand;
import dev.chunkatlas.engine.ExploredChunks;
import dev.chunkatlas.engine.RegionFacts;
import dev.chunkatlas.engine.Unexplored;
import dev.chunkatlas.gui.MinimapLight;
import dev.chunkatlas.minimap.map.FarTiles;
import dev.chunkatlas.minimap.map.MapCache;
import dev.chunkatlas.minimap.map.SeedTiles;
import dev.chunkatlas.minimap.map.Tile;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;

final class Terrain {
   private static final int MAX_SIDE = 1024;
   private static final long EMPTY = Long.MIN_VALUE;

   private final LandPicture land = new LandPicture();
   private Tex tex;
   private int side;
   private int shift = -1;
   private int cellBits;
   private long[] keys = new long[0];
   private int options = Integer.MIN_VALUE;
   private int mapGeneration = -1;
   private int seedGeneration = -1;
   private int farGeneration = -1;
   private final IntArrayList dirty = new IntArrayList();
   private int drawnTexels;
   private float[] quads = new float[64 * 16];
   static final class Look {
      MapCache cache;
      SeedTiles seed;
      boolean seeded;
      FarTiles far;
      boolean useFar;
      Slimes slimes;
      boolean slimesShown;
      boolean light;
      MinimapLight.On on;
      boolean grid;
      int lightTint = SpawnLight.ALWAYS_TINT;
      int gridTint = 0x60000000;
      int gridWidth = 1;
      int blank;

      boolean layers() {
         return this.grid || this.slimesShown || this.light || this.heat != null || this.explored != null && this.unexplored == Unexplored.GREYED;
      }

      ExploredChunks explored;
      int unexplored;
      dev.chunkatlas.engine.KeptStore kept;
      ChunkHeat.Kind heat;
      double[] heatRange;
      long heatNow;
      int match;
      double blocksPerTexel;
      int line;
   }

   static int shiftFor(double density) {
      double perChunk = density * 16.0;
      int s = 0;
      if (density >= 1.0) {
         while (s < 8 && (1 << s + 1) <= perChunk) {
            s++;
         }
      } else {
         while (s < 4 && (1 << s) < perChunk) {
            s++;
         }
      }

      return s;
   }

   int level(double density) {
      return this.land.ready() ? 4 - Integer.numberOfTrailingZeros((int)(this.land.fine() * 16.0)) : Math.max(0, 4 - shiftFor(density));
   }

   void update(Look look, double px, double pz, double reach, double density, int options) {
      if (look.cache.painted() == null) {
         return;
      }

      int c0x = (int)Math.floor(px - reach) >> 4;
      int c0z = (int)Math.floor(pz - reach) >> 4;
      int c1x = (int)Math.floor(px + reach) >> 4;
      int c1z = (int)Math.floor(pz + reach) >> 4;
      int under = (((options & UNDER) * 31 + look.blank) * 31 + (look.explored == null ? 0 : look.unexplored + 1)) * 31 + (look.unexplored == Unexplored.HIDDEN ? Explored.generation() : 0);
      under = under * 31 + (look.kept == null ? 0 : (int)look.kept.generation() * 31 + 1);
      int mapGen = look.cache.generation();
      int seedGen = look.seed.generation();
      int farGen = look.far.generation();
      boolean others = mapGen != this.mapGeneration || seedGen != this.seedGeneration || farGen != this.farGeneration || under != this.under;
      if (others) {
         this.mapGeneration = mapGen;
         this.seedGeneration = seedGen;
         this.farGeneration = farGen;
         this.under = under;
         this.land.again(look);
      }

      boolean layers = look.layers();
      if (layers) {
         this.fit(look, reach, density, options, others);
      } else if (this.tex != null) {
         this.tex.close();
         this.tex = null;
      }

      LongArrayList changed = look.cache.takeChanged();
      for (int i = 0; i < changed.size(); i++) {
         this.changed((int)(changed.getLong(i) >> 32), (int)changed.getLong(i));
      }

      LongArrayList explored = Explored.takeFresh();
      if (look.explored != null && look.unexplored != Unexplored.SHOWN) {
         for (int i = 0; i < explored.size(); i++) {
            this.changed((int)(explored.getLong(i) >> 32), (int)explored.getLong(i));
         }
      }

      this.regions(look, look.far.takeFresh());
      this.regions(look, look.seed.takeFresh());
      if (look.seeded) {
         for (int rz = c0z >> 5; rz <= c1z >> 5; rz++) {
            for (int rx = c0x >> 5; rx <= c1x >> 5; rx++) {
               look.seed.looked(rx, rz);
            }
         }
      }

      this.land.update(look, c0x, c0z, c1x, c1z, 2.0 * reach, density, look.on);
      this.dirty.clear();
      this.drawnTexels = 0;
      int uploaded = 0;
      if (layers) {
         for (int cz = c0z; cz <= c1z; cz++) {
            for (int cx = c0x; cx <= c1x; cx++) {
               if (this.keys[this.cell(cx, cz)] != Tile.key(cx, cz)) {
                  this.draw(look, cx, cz);
               }
            }
         }

         uploaded = this.upload();
      }

      Perf.terrain(this.drawnTexels + this.land.drawn(), uploaded + this.land.sent(), this.dirty.size() + this.land.drawn() / Math.max(1, (int)(this.land.fine() * this.land.fine() * 256.0)));
   }

   private static final int UNDER = 8 | 16 | 32;
   private int under;

   private void fit(Look look, double reach, double density, int options, boolean others) {
      int s = shiftFor(density);
      int chunks = ((int)Math.ceil(2.0 * reach) >> 4) + 4;
      int want = Integer.highestOneBit(Math.max(1, (chunks << s) - 1)) << 1;
      while (want > MAX_SIDE && s > 0) {
         s--;
         want = Integer.highestOneBit(Math.max(1, (chunks << s) - 1)) << 1;
      }

      want = Math.min(MAX_SIDE, Math.max(16, want));
      if (this.tex == null || this.side != want) {
         if (this.tex != null) {
            this.tex.close();
         }

         this.side = want;
         this.tex = Tex.create("Minimap layers", want, want);
         this.shift = -1;
      }

      look.line = look.grid ? Math.max(1, (int)Math.ceil(look.gridWidth * Math.max(look.blocksPerTexel, 1.0 / 16.0) * (1 << s) / 16.0 - 1.0E-6)) : 0;
      options = (((options * 31 + look.line) * 31 + look.lightTint) * 31 + look.gridTint) * 31 + (look.explored == null ? 0 : look.unexplored) * 7919 + Explored.generation() + look.match * 104729;
      if (s != this.shift || options != this.options || others) {
         this.shift = s;
         this.options = options;
         this.cellBits = Integer.numberOfTrailingZeros(this.side) - s;
         int cells = 1 << this.cellBits * 2;
         if (this.keys.length != cells) {
            this.keys = new long[cells];
         }

         java.util.Arrays.fill(this.keys, EMPTY);
      }
   }

   private int cell(int cx, int cz) {
      int mask = (1 << this.cellBits) - 1;
      return (cz & mask) << this.cellBits | cx & mask;
   }

   private void changed(int cx, int cz) {
      this.land.changed(cx, cz);
      if (this.tex != null) {
         int c = this.cell(cx, cz);
         this.keys[c] = this.keys[c] == Tile.key(cx, cz) ? EMPTY : this.keys[c];
      }
   }

   private void regions(Look look, LongArrayList fresh) {
      for (int i = 0; i < fresh.size(); i++) {
         int rx = (int)(fresh.getLong(i) >> 32);
         int rz = (int)fresh.getLong(i);
         for (int cz = rz << 5; cz < (rz << 5) + 32; cz++) {
            for (int cx = rx << 5; cx < (rx << 5) + 32; cx++) {
               if (look.cache.tile(cx, cz) == null || look.heat != null) {
                  this.changed(cx, cz);
               }
            }
         }
      }
   }

   private void draw(Look look, int cx, int cz) {
      int c = this.cell(cx, cz);
      this.keys[c] = Tile.key(cx, cz);
      this.dirty.add(c);
      Tile tile = look.cache.tile(cx, cz);
      int mask = (1 << this.cellBits) - 1;
      int s = this.shift;
      int n = 1 << s;
      int u0 = (cx & mask) << s;
      int v0 = (cz & mask) << s;
      boolean slime = tile != null && look.slimesShown && look.slimes.slime(cx, cz);
      boolean explored = look.explored == null || look.explored.has(cx, cz);
      int mode = look.explored == null ? Unexplored.SHOWN : look.unexplored;
      int line = look.line;
      RegionFacts facts = look.heat == null ? null : look.far.facts(cx, cz);
      int heat = facts == null ? 0 : ChunkHeat.heat(look.heat, facts, (cz & 31) << 5 | cx & 31, look.heatNow, look.heatRange);
      boolean asks = !explored && mode != Unexplored.SHOWN && tile == null;
      int[] kept = asks && look.kept != null ? look.kept.get(cx, cz) : null;
      ChunkLand far = asks ? LandPicture.land(look, null, cx, cz, 16) : null;
      for (int v = 0; v < n; v++) {
         int lz = s >= 4 ? v >> s - 4 : (v << 4 - s) + (1 << 4 - s >> 1);
         for (int u = 0; u < n; u++) {
            int lx = s >= 4 ? u >> s - 4 : (u << 4 - s) + (1 << 4 - s >> 1);
            int i = lz << 4 | lx;
            boolean saved = tile != null || kept != null && kept[i] != 0 || far != null && far.colour(lx, lz, 16) != 0;
            boolean hidden = Unexplored.hidden(mode, false, saved, explored);
            int colour = hidden ? 0 : heat;
            if (tile != null && !hidden) {
               colour = look.light ? over(colour, SpawnLight.tint(tile.spawn(i), look.lightTint)) : colour;
               colour = slime ? over(colour, 0x6040E040) : colour;
            }

            if (Unexplored.dimmed(mode, false, saved, explored)) {
               colour = over(colour, ExploredChunks.VEIL_ALPHA << 24 | look.blank & 0xFFFFFF);
            }

            this.tex.set(u0 + u, v0 + v, u < line || v < line ? over(colour, look.gridTint) : colour);
         }
      }

      this.drawnTexels += n * n;
   }

   static int over(int under, int top) {
      int a = top >>> 24;
      int left = (under >>> 24) * (255 - a);
      int all = a * 255 + left;
      if (all == 0) {
         return 0;
      }

      int out = (all + 127) / 255 << 24;
      for (int k = 0; k <= 16; k += 8) {
         out |= ((top >> k & 255) * a * 255 + (under >> k & 255) * left + all / 2) / all << k;
      }

      return out;
   }

   private int upload() {
      int count = this.dirty.size();
      if (count == 0) {
         return 0;
      }

      int n = 1 << this.shift;
      if ((long)count * n * n * 4L > (long)this.side * this.side || count > 512) {
         this.tex.upload();
         return this.side * this.side;
      }

      int[] cells = this.dirty.toIntArray();
      java.util.Arrays.sort(cells);
      int mask = (1 << this.cellBits) - 1;
      int sent = 0;
      for (int i = 0; i < cells.length; ) {
         int start = cells[i];
         int end = start;
         int j = i + 1;
         while (j < cells.length && (cells[j] == end || cells[j] == end + 1 && (cells[j] & mask) != 0)) {
            end = cells[j];
            j++;
         }

         int x = (start & mask) * n;
         int y = (start >> this.cellBits) * n;
         int w = (end - start + 1) * n;
         this.tex.upload(x, y, w, n);
         sent += w * n;
         i = j;
      }

      return sent;
   }

   void draw(Gfx g, float[] strips, int rows, float centreX, float centreY, double px, double pz, double rx, double rz, double fx, double fz, double scale, int argb, boolean smooth) {
      if (!this.land.ready() || rows == 0) {
         return;
      }

      if (this.quads.length < rows * 16) {
         this.quads = new float[rows * 16];
      }

      this.corners(strips, rows, centreX, centreY, px, pz, rx, rz, fx, fz, scale, this.land.fine(), this.land.side());
      this.land.draw(g, this.quads, rows, argb, smooth);
      if (this.tex != null) {
         this.corners(strips, rows, centreX, centreY, px, pz, rx, rz, fx, fz, scale, (1 << this.shift) / 16.0, this.side);
         g.quads(this.tex, this.quads, rows, argb, false);
      }
   }

   private void corners(float[] strips, int rows, float centreX, float centreY, double px, double pz, double rx, double rz, double fx, double fz, double scale, double r, int side) {
      double baseU = Math.floor(px * r / side) * side;
      double baseV = Math.floor(pz * r / side) * side;
      float[] q = this.quads;
      int k = 0;
      for (int row = 0; row < rows; row++) {
         float x0 = strips[row * 4];
         float x1 = strips[row * 4 + 1];
         float y0 = strips[row * 4 + 2];
         float y1 = strips[row * 4 + 3];
         k = this.corner(q, k, x0, y0, centreX, centreY, px, pz, rx, rz, fx, fz, scale, r, baseU, baseV, side);
         k = this.corner(q, k, x0, y1, centreX, centreY, px, pz, rx, rz, fx, fz, scale, r, baseU, baseV, side);
         k = this.corner(q, k, x1, y1, centreX, centreY, px, pz, rx, rz, fx, fz, scale, r, baseU, baseV, side);
         k = this.corner(q, k, x1, y0, centreX, centreY, px, pz, rx, rz, fx, fz, scale, r, baseU, baseV, side);
      }

   }

   private int corner(float[] q, int k, float sx, float sy, float centreX, float centreY, double px, double pz, double rx, double rz, double fx, double fz,
      double scale, double r, double baseU, double baseV, int side) {
      double ox = sx - centreX;
      double oy = sy - centreY;
      double wx = px + (rx * ox - fx * oy) / scale;
      double wz = pz + (rz * ox - fz * oy) / scale;
      q[k] = sx;
      q[k + 1] = sy;
      q[k + 2] = (float)((wx * r - baseU) / side);
      q[k + 3] = (float)((wz * r - baseV) / side);
      return k + 4;
   }

   void close() {
      this.land.close();
      if (this.tex != null) {
         this.tex.close();
         this.tex = null;
      }
   }
}
