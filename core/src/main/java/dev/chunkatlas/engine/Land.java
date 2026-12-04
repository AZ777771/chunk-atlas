package dev.chunkatlas.engine;

import java.util.Arrays;
import java.util.List;

public final class Land {
   static final int NOTHING = -10000;
   static final int LOWEST = -64;
   static final int HIGHEST = 320;
   int x;
   int z;
   int wide;
   int deep;
   Surface surface;
   int[] top;
   int[] cover;
   short[] biome;
   byte[] light;
   static final int BRIDGE = 16;
   short[] height;
   short[] ground;
   Sides.Chunk[] sides;
   private boolean[] there = {};
   boolean water;
   boolean missing;
   int scale;
   int earth = 0x866043;
   int stone = 0x7D7D7D;
   int grass = 0x939393;

   public void ground(int earth, int stone, int grass) {
      this.earth = earth & 0xFFFFFF;
      this.stone = stone & 0xFFFFFF;
      this.grass = grass & 0xFFFFFF;
   }

   public void start(int[] around) {
      this.x = around[0];
      this.z = around[1];
      this.deep = around[3];
      int side = Math.max(around[2], around[3]);
      if (this.surface == null || this.surface.side != side) {
         this.surface = new Surface(side);
         this.top = this.surface.top;
         this.cover = this.surface.cover;
         this.biome = this.surface.biome;
         this.light = this.surface.light;
         this.height = new short[side * side];
         this.ground = new short[side * side];
         this.sides = new Sides.Chunk[(side >> 4) * (side >> 4)];
      } else {
         this.surface.clear();
         Arrays.fill(this.sides, null);
      }

      if (this.there.length == this.sides.length) {
         Arrays.fill(this.there, false);
      } else {
         this.there = new boolean[this.sides.length];
      }

      this.wide = side;
      Arrays.fill(this.height, (short)NOTHING);
      Arrays.fill(this.ground, (short)NOTHING);
      this.water = false;
      this.missing = true;
      this.scale = 1;
   }

   public void put(Surface s, Sides sides, int sx, int sz) {
      int x0 = Math.max(sx, this.x);
      int z0 = Math.max(sz, this.z);
      int x1 = Math.min(sx + s.side, this.x + this.wide);
      int z1 = Math.min(sz + s.side, this.z + this.deep);
      int n = x1 - x0;
      if (n <= 0 || z1 <= z0) {
         return;
      }

      for (int z = z0; z < z1; z++) {
         int from = (z - sz) * s.side + x0 - sx;
         int to = (z - this.z) * this.wide + x0 - this.x;
         System.arraycopy(s.top, from, this.top, to, n);
         System.arraycopy(s.cover, from, this.cover, to, n);
         System.arraycopy(s.biome, from, this.biome, to, n);
         System.arraycopy(s.light, from, this.light, to, n);
         System.arraycopy(s.height, from, this.surface.height, to, n);
         System.arraycopy(s.depth, from, this.surface.depth, to, n);
         for (int k = 0; k < n; k++) {
            int i = from + k;
            if (s.drawn(i)) {
               this.heights(s, i, to + k);
            }
         }
      }

      if (sides != null) {
         this.put(sides, sx, sz);
      }
   }

   void fill(LandPictures.Beside b) {
      Surface s = b.surface();
      int n = (s.side - 2 * b.edge()) * b.scale();
      for (int z = Math.max(b.z(), this.z); z < Math.min(b.z() + n, this.z + this.deep); z++) {
         int row = ((z - b.z()) / b.scale() + b.edge()) * s.side + b.edge();
         for (int x = Math.max(b.x(), this.x); x < Math.min(b.x() + n, this.x + this.wide); x++) {
            int from = row + (x - b.x()) / b.scale();
            if (s.drawn(from)) {
               this.column(s, from, (z - this.z) * this.wide + x - this.x);
            }
         }
      }
   }

   void level(LandPictures.Beside own, List<LandPictures.Beside> beside) {
      Surface s = own.surface();
      int n = s.side - 2 * own.edge();
      for (int z = 0; z < n; z++) {
         for (int x = 0; x < n; x++) {
            boolean along = (z & 15) == 0 || (z & 15) == 15;
            int from = (z + own.edge()) * s.side + x + own.edge();
            if (!along && (x & 15) != 0 && (x & 15) != 15 || !s.drawn(from)) {
               continue;
            }

            for (int way = 0; way < 4; way++) {
               int bx = x + (way == 0 ? -1 : way == 1 ? 1 : 0);
               int bz = z + (way == 2 ? -1 : way == 3 ? 1 : 0);
               int to = (bz - this.z) * this.wide + bx - this.x;
               if (this.height[to] != NOTHING && !fine(own, bx, bz) && beside.stream().noneMatch(b -> fine(b, bx, bz))) {
                  this.column(s, from, to);
               }
            }
         }
      }
   }

   private static boolean fine(LandPictures.Beside b, int x, int z) {
      int n = b.surface().side - 2 * b.edge();
      int bx = x - b.x();
      int bz = z - b.z();
      return b.scale() == 1 && bx >= 0 && bz >= 0 && bx < n && bz < n && b.surface().drawn((bz + b.edge()) * b.surface().side + bx + b.edge());
   }

   private void column(Surface s, int from, int to) {
      this.top[to] = s.top[from];
      this.cover[to] = s.cover[from];
      this.biome[to] = s.biome[from];
      this.light[to] = s.light[from];
      this.surface.height[to] = s.height[from];
      this.surface.depth[to] = s.depth[from];
      this.heights(s, from, to);
   }

   static int height(Surface s, int i) {
      return Math.max(LOWEST + 1, Math.min(HIGHEST, s.height[i] + 1));
   }

   static int ground(Surface s, int i) {
      int d = s.depth[i] & 255;
      return d == 0 ? height(s, i) : Math.max(LOWEST, height(s, i) - (d == 255 ? Painter.DEEP : d));
   }

   private void heights(Surface s, int from, int to) {
      this.height[to] = (short)height(s, from);
      this.ground[to] = (short)ground(s, from);
      this.water |= s.depth[from] != 0;
   }

   public void there(int sx, int sz) {
      int cx = sx - this.x >> 4;
      int cz = sz - this.z >> 4;
      if (cx >= 0 && cz >= 0 && cx < this.wide >> 4 && cz < this.deep >> 4) {
         this.there[cz * (this.wide >> 4) + cx] = true;
      }
   }

   void put(Sides sides, int sx, int sz) {
      for (int cz = Math.max(sz, this.z) >> 4; cz < Math.min(sz + sides.chunks * 16, this.z + this.deep) + 15 >> 4; cz++) {
         for (int cx = Math.max(sx, this.x) >> 4; cx < Math.min(sx + sides.chunks * 16, this.x + this.wide) + 15 >> 4; cx++) {
            Sides.Chunk c = sides.chunk(cx - (sx >> 4), cz - (sz >> 4));
            this.sides[(cz - (this.z >> 4)) * (this.wide >> 4) + cx - (this.x >> 4)] = c;
            if (c != null && c.over != null) {
               this.water = true;
               this.bridges(c.over, cx * 16 - this.x, cz * 16 - this.z);
            }
         }
      }
   }

   private void bridges(short[] over, int x, int z) {
      for (int i = 0; i < 256; i++) {
         if ((over[i >> 4] >> (i & 15) & 1) != 0) {
            this.light[(z + (i >> 4)) * this.wide + x + (i & 15)] |= BRIDGE;
         }
      }
   }

   void byBiome() {
      int[] tops = new int[64];
      for (int i = 0; i < this.wide * this.deep; i++) {
         int b = this.biome[i];
         if (b < 0 || this.height[i] == NOTHING) {
            continue;
         }

         if (b >= tops.length) {
            tops = Arrays.copyOf(tops, Math.max(b + 1, tops.length * 2));
         }

         if (tops[b] == 0) {
            String name = BiomeIndex.name(b);
            int c = name == null ? 0 : BiomePalette.colour(name);
            tops[b] = c == 0 ? -1 : Surface.top(Look.of(c, 255, Look.TINT_NONE, 0L, 0));
         }

         if (tops[b] != -1) {
            this.top[i] = tops[b] | this.top[i] & Surface.LEAVES;
            this.cover[i] = 0;
            this.surface.depth[i] = 0;
            this.ground[i] = this.height[i];
         }
      }
   }

   void shrink(int scale) {
      this.scale = scale;
      for (int i = 0; i < this.wide * this.deep; i++) {
         if (this.height[i] != NOTHING) {
            int h = (int)Math.round(Painter.SEA + (double)(this.height[i] - Painter.SEA) / scale);
            this.ground[i] = (short)Math.max(LOWEST, h - (this.height[i] - this.ground[i]));
            this.height[i] = (short)h;
         }
      }
   }

   void spread(Surface s, int edge) {
      int last = s.side - 1;
      for (int z = 0; z < this.deep; z++) {
         for (int x = 0; x < this.wide; x++) {
            int sx = x + this.x + edge;
            int sz = z + this.z + edge;
            int i = z * this.wide + x;
            if ((sx < 0 || sz < 0 || sx > last || sz > last) && this.height[i] == NOTHING) {
               this.biome[i] = s.biome[Math.max(0, Math.min(last, sz)) * s.side + Math.max(0, Math.min(last, sx))];
            }
         }
      }
   }

   boolean known(int x, int z) {
      int chunk = (z >> 4) * (this.wide >> 4) + (x >> 4);
      if (this.sides[chunk] != null || this.there[chunk]) {
         return true;
      }

      for (int row = z & -16; row < (z & -16) + 16; row++) {
         for (int i = row * this.wide + (x & -16); i < row * this.wide + (x | 15) + 1; i++) {
            if (this.height[i] != NOTHING) {
               return true;
            }
         }
      }

      return false;
   }

   void look(int from, int to) {
      this.missing = false;
      for (int i = from * this.wide; i < to * this.wide; i++) {
         if (this.height[i] == NOTHING) {
            this.missing = true;
            return;
         }
      }
   }
}
