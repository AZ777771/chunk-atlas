package dev.chunkatlas.engine;

import java.util.Arrays;

final class IsoPainter {
   private static final int SEA = Painter.SEA;
   private static final int NONE = Painter.EMPTY_HEIGHT;
   private static final int FALLING = 1 << 30;
   private static final int STEP = 32;

   private final Painter colours = new Painter();
   private Land land;
   private int px;
   private int side;
   private int rise;
   private long perRise;

   private int[] colour = new int[0];
   private short[] tall;
   private byte[] kinds;
   private int[] wet;
   private short[] wetTall;
   private byte[] near;
   private int[] glass = new int[0];
   private boolean anyWet;
   private boolean anyGlass;
   private int[] low = new int[0];
   private int[] edge = new int[0];

   private int at;
   private int wx;
   private int wz;
   private int first;
   private int from;
   private int to;
   private int back;
   private int shore;
   private boolean drew;
   private boolean contours;

   private int[] highest = new int[0];
   private int[] rowAt;
   private int[] runAt;
   private final int[] runs = new int[17];

   LiveLand live;
   int x;
   int z;

   void paint(Land land, int u, int v, int side, int pixels, Style style, Shader.Options options, int[] out) {
      if (!style.isBare() || style.isOwnBare()) {
         throw new IllegalArgumentException("only for styles that are lit live");
      }

      this.prepare(land, side, pixels);
      this.colours.colours(land, pixels, style, options);
      this.contours = options.contours();
      int[] shown = this.walk(u, v, side);
      this.finish(out);
      this.glass(u, v, out);
      this.live(u, v, side, style, options, shown);
   }

   private void prepare(Land land, int blocks, int pixels) {
      this.land = land;
      this.px = pixels;
      this.side = blocks * pixels;
      this.rise = IsoView.RISE_65536 * pixels;
      this.perRise = (16L << 32) / this.rise;
      int n = this.side * this.side;
      if (this.colour.length < n) {
         this.colour = new int[n];
         this.tall = new short[n];
         this.kinds = new byte[n];
         this.wet = new int[n];
         this.wetTall = new short[n];
         this.near = new byte[n];
      } else {
         Arrays.fill(this.colour, 0, n, 0);
         if (this.anyWet) {
            Arrays.fill(this.wet, 0);
         }
      }

      if (this.anyGlass) {
         Arrays.fill(this.glass, 0);
      }

      this.anyWet = false;
      this.anyGlass = false;
      if (this.low.length < this.side) {
         this.low = new int[this.side];
      }

      Arrays.fill(this.low, 0, this.side, this.side);
      this.edge = new int[2 * pixels];
      for (int k = 0; k < 2 * pixels; k++) {
         this.edge[k] = Math.abs(2 * k + 1 - 2 * pixels) * 16384;
      }

      int chunks = land.sides.length;
      if (this.highest.length < chunks) {
         this.highest = new int[chunks];
         this.rowAt = new int[chunks];
         this.runAt = new int[chunks];
      }

      Arrays.fill(this.highest, 0, chunks, Integer.MIN_VALUE);
      Arrays.fill(this.rowAt, 0, chunks, -1);
   }

   private int[] walk(int u, int v, int blocks) {
      Land l = this.land;
      int[] shown = {l.wide, l.deep, -1, -1};
      int least = 2 * v - (int)Math.ceil((SEA - Land.LOWEST) * IsoView.RISE * 2.0) - 2;
      int most = 2 * (v + blocks) + (int)Math.ceil((Land.HIGHEST - SEA) * IsoView.RISE * 2.0);
      int chunksWide = l.wide >> 4;
      for (int row = l.deep - 1 - LiveLand.AROUND / 2; row >= LiveLand.AROUND / 2; row--) {
         this.wz = l.z + row;
         int x0 = Math.max(this.wz + u, least - this.wz) - l.x;
         int x1 = Math.min(this.wz + u + blocks, most - this.wz) - l.x;
         x0 = Math.max(x0, LiveLand.AROUND / 2);
         x1 = Math.min(x1, l.wide - 1 - LiveLand.AROUND / 2);
         for (int cx = x1 >> 4; cx >= x0 >> 4 && x1 >= x0; cx--) {
            int chunk = (row >> 4) * chunksWide + cx;
            if (this.below(chunk, cx, row >> 4, u, v)) {
               continue;
            }

            Sides.Chunk c = l.sides[chunk];
            boolean any = c != null && c.runs.length > 0;
            if (any) {
               this.runsOf(c, chunk, row);
            }

            for (int x = Math.min(x1, cx * 16 + 15); x >= Math.max(x0, cx * 16); x--) {
               this.at = row * l.wide + x;
               if (l.ground[this.at] == Land.NOTHING) {
                  continue;
               }

               this.wx = l.x + x;
               this.first = (this.wx - this.wz - u - 1) * this.px;
               this.from = Math.max(0, -this.first);
               this.to = Math.min(2 * this.px, this.side - this.first);
               this.back = (this.wx + this.wz - 2 * v) * this.px * 32768;
               this.drew = false;
               this.column(x, row, c, any ? this.runs[x & 15] : 0, any ? this.runs[(x & 15) + 1] : 0);
               if (this.drew) {
                  shown[0] = Math.min(shown[0], x);
                  shown[1] = Math.min(shown[1], row);
                  shown[2] = Math.max(shown[2], x);
                  shown[3] = Math.max(shown[3], row);
               }
            }
         }
      }

      return shown;
   }

   private boolean below(int chunk, int cx, int cz, int u, int v) {
      Land l = this.land;
      int high = this.highest[chunk];
      if (high == Integer.MIN_VALUE) {
         high = Land.NOTHING;
         for (int row = cz * 16; row < cz * 16 + 16; row++) {
            for (int i = row * l.wide + cx * 16; i < row * l.wide + cx * 16 + 16; i++) {
               high = Math.max(high, l.height[i]);
            }
         }

         high = high != Land.NOTHING && l.sides[chunk] != null && l.sides[chunk].roof ? Land.HIGHEST : high;
         this.highest[chunk] = high;
      }

      return high == Land.NOTHING || (l.x + cx * 16 + l.z + cz * 16 - 2 * v) * this.px * 32768 - (high - SEA) * this.rise >= this.side << 16;
   }

   private void runsOf(Sides.Chunk c, int chunk, int row) {
      int in = row & 15;
      int run = this.rowAt[chunk] == in ? this.runAt[chunk] : Sides.runsSouthOf(c, in);
      for (int k = 0; k < 16; k++) {
         this.runs[k] = run;
         run += c.count[in * 16 + k] & 255;
      }

      this.runs[16] = run;
      this.rowAt[chunk] = in - 1;
      this.runAt[chunk] = run;
   }

   private static int row(int place) {
      return place + 32767 >> 16;
   }

   private int backRow(int k, int y) {
      return row(this.back + this.edge[k] - (y - SEA) * this.rise);
   }

   private int frontRow(int k, int y) {
      return row(this.back + (this.px << 16) - this.edge[k] - (y - SEA) * this.rise);
   }

   private boolean hidden(int y) {
      for (int k = this.from; k < this.to; k++) {
         int low = this.low[this.first + k];
         if (low > 0 && this.backRow(k, y) < low) {
            return false;
         }
      }

      return true;
   }

   private void column(int x, int row, Sides.Chunk c, int run, int end) {
      Land l = this.land;
      int i = this.at;
      int ground = l.ground[i];
      int height = l.height[i];
      if (l.height[i + l.wide] == Land.NOTHING) {
         this.cut(this.from, Math.min(this.to, this.px), this.last(x, row, x, row + 1), ground, height);
      }

      if (l.height[i + 1] == Land.NOTHING) {
         this.cut(Math.max(this.from, this.px), this.to, this.last(x, row, x + 1, row), ground, height);
      }

      int weeds = run < end && (c.runs[run] & 255) == Sides.WEED ? c.runs[run++] >> 8 & 255 : 0;
      int roof = run < end && (c.runs[run] & 255) == Sides.RISE ? ground + (c.runs[run] >> 8 & 255) : Land.NOTHING;
      if (this.hidden(Math.max(roof, height))) {
         return;
      }

      this.colours.at(i, this.wx, this.wz);
      this.shore = -1;
      if (roof != Land.NOTHING) {
         run = this.roof(c, run + 1, end, roof, ground);
      }

      if (height > ground) {
         this.wetTop(height);
         this.wetSides(height, l.height[i + l.wide], l.height[i + 1], ground);
         if (weeds > 0) {
            this.weeds(ground, Math.min(height - 1, ground + weeds));
         }
      }

      this.top(ground, height, weeds > 0 || roof != Land.NOTHING);
      int top = l.top[i];
      if (top == 0 || this.hidden(ground)) {
         return;
      }

      if (c == null) {
         this.guess(ground, top);
      } else {
         this.sides(c, run, end, ground, top);
      }
   }

   private int last(int x, int row, int bx, int bz) {
      Land l = this.land;
      Sides.Chunk beside = l.sides[(bz >> 4) * (l.wide >> 4) + (bx >> 4)];
      if (beside != null) {
         return beside.rock(bx & 15, bz & 15) ? Painter.BY_ROCK : Painter.NO;
      }

      return bx >> 4 == x >> 4 && bz >> 4 == row >> 4 || l.known(bx, bz) ? Painter.HOLE : Painter.UNKNOWN;
   }

   private void cut(int from, int to, int last, int ground, int height) {
      for (int k = from; k < to && last != Painter.NO; k++) {
         int p = this.first + k;
         this.low[p] = Math.min(this.low[p], Math.max(0, this.frontRow(k, last == Painter.HOLE ? Math.min(ground - 1, SEA - 3) : height)));
      }
   }

   private void sides(Sides.Chunk c, int run, int end, int ground, int top) {
      Painter p = this.colours;
      int y = ground;
      p.earth = p.earthAt(c, run, end);
      int last = p.under(top);
      this.wall(y, y - 1, p.sideColour(top), p.halfWayDown(top), (top & Surface.LEAVES) != 0, (top & (Surface.GLOW | Surface.LAVA)) != 0);
      y--;
      boolean open = false;
      for (; run < end && y > Land.LOWEST; run++) {
         if (this.hidden(y)) {
            return;
         }

         int n = c.runs[run] >> 8 & 255;
         int t = c.palette[c.runs[run] & 255];
         if (t == 0 && n == 0) {
            return;
         } else if (t == 0) {
            open = true;
         } else if (t == Sides.WATER) {
            if (open) {
               this.wetTop(y);
            }

            this.wetSides(y, Land.LOWEST, Land.LOWEST, Math.max(Land.LOWEST, y - n));
            open = true;
         } else if ((t & Sides.CLEAR) != 0) {
            this.glassRows(y, Math.max(Land.LOWEST, y - n), false, t);
            open = true;
         } else {
            boolean glow = (t & (Surface.GLOW | Surface.LAVA)) != 0;
            boolean leaf = (t & Surface.LEAVES) != 0;
            int rgb = p.sideColour(t);
            p.earth = p.earthAt(c, run + 1, end);
            if (open) {
               this.lowerTop(y, rgb, leaf, glow);
            }

            this.wall(y, y - 1, rgb, open ? p.halfWayDown(t) : rgb, leaf, glow);
            this.wall(y - 1, Math.max(Land.LOWEST, y - n), rgb, rgb, leaf, glow);
            last = p.under(t);
            open = false;
         }

         y -= n;
      }

      if (y > Land.LOWEST) {
         if (open) {
            this.lowerTop(y, last, false, false);
         }

         this.wall(y, Land.LOWEST, last, last, false, false);
      }
   }

   private void guess(int ground, int top) {
      Painter p = this.colours;
      Land l = this.land;
      int stone = p.solid(l.stone, 0);
      p.earth = p.solid(l.earth, 0);
      int own = p.sideColour(top);
      boolean glow = (top & (Surface.GLOW | Surface.LAVA)) != 0;
      if ((top & Surface.LEAVES) != 0) {
         int below = p.groundNear(this.at);
         int foot = below < 0 ? ground - 7 : l.ground[below];
         this.wall(ground, Math.max(Land.LOWEST, Math.max(ground - 4, foot + 1)), own, own, true, false);
         if (foot > Land.LOWEST && !this.hidden(foot)) {
            int t = below < 0 ? l.grass | Look.TINT_GRASS << 24 | 1 << 31 : l.top[below];
            this.lowerTop(foot, p.sideColour(t), false, false);
            this.wall(foot, foot - 1, p.sideColour(t), p.halfWayDown(t), false, false);
            this.wall(foot - 1, Land.LOWEST, p.under(t), p.under(t), false, false);
         }

         return;
      }

      this.wall(ground, ground - 1, own, p.halfWayDown(top), false, glow);
      if ((top >> 24 & 7) == Look.TINT_GRASS) {
         this.wall(ground - 1, Math.max(Land.LOWEST, ground - 4), p.under(top), p.under(top), false, false);
         this.wall(ground - 4, Land.LOWEST, stone, stone, false, false);
      } else {
         this.wall(ground - 1, Land.LOWEST, own, own, false, glow);
      }
   }

   private void drawn(int p, int a, int b) {
      int low = b >= this.low[p] ? a : this.low[p];
      while (low > 0 && this.colour[(low - 1) * this.side + p] != 0) {
         low--;
      }

      this.low[p] = low;
      this.drew = true;
   }

   private void flat(int y, int c, int kind) {
      short tall = (short)(y * 16);
      for (int k = this.from; k < this.to; k++) {
         int p = this.first + k;
         int a = Math.max(0, this.backRow(k, y));
         int b = Math.min(this.low[p], this.frontRow(k, y));
         if (a >= b) {
            continue;
         }

         for (int i = a * this.side + p; i < b * this.side; i += this.side) {
            if (this.colour[i] == 0) {
               this.colour[i] = 0xFF000000 | c;
               this.tall[i] = tall;
               this.kinds[i] = (byte)kind;
            }
         }

         this.drawn(p, a, b);
      }
   }

   private static int dark(int c, int f) {
      return f == 256 ? c : Math.min(255, (c >> 16 & 255) * f >> 8) << 16 | Math.min(255, (c >> 8 & 255) * f >> 8) << 8 | Math.min(255, (c & 255) * f >> 8);
   }

   private void top(int ground, int height, boolean coverDrawn) {
      if (this.hidden(ground)) {
         return;
      }

      Painter p = this.colours;
      Land l = this.land;
      int i = this.at;
      boolean wet = height > ground;
      int t = l.top[i];
      int lamps = l.light[i] & 15;
      if ((t & Surface.LEAVES) != 0) {
         int tones = p.leafTones(p.tinted(t, i));
         float facing = p.leaves == 0.0F ? 0.0F : p.facing(i, ground - 1);
         this.flat(ground, Painter.pixel(p.leaf(tones, facing, ground - 1, Daylight.LIT, lamps), p.leafEven(ground - 1)), lamps | LiveLand.LEAF);
         return;
      }

      t = this.contours && !wet && Painter.contour(l, i) ? t & 0xFF000000 | Painter.times(t & 0xFFFFFF, 0.72F, 0.72F, 0.72F) : t;
      int cover = coverDrawn ? 0 : l.cover[i];
      boolean plant = (t & Surface.PLANT) != 0 && !wet && cover != 0;
      int c = t == 0 ? 0x35507A : p.tinted(t, i);
      if (cover > 0 && !plant) {
         c = t == 0 && !wet ? p.tinted(cover, i) : Painter.blend(c, p.tinted(cover, i), (cover >> 27 & 15) * 17);
      }

      c = p.solid(c, (t >> 24 & 7) == Look.TINT_GRASS ? p.meadow() : 0);
      boolean glow = (t & (Surface.GLOW | Surface.LAVA)) != 0;
      c = glow ? p.glowing(c) : c;
      int kind = glow ? LiveLand.GLOW | 15 : lamps;
      int even = this.grain(ground - 1);
      int n = Math.min(2, this.px);
      int round = p.round(i, ground) * n * n;
      boolean corners = false;
      for (int k = 0; k < n * n; k++) {
         corners |= p.corner[round + k] != 0;
      }

      if (!corners && !plant) {
         this.flat(ground, dark(c, even), kind);
         return;
      }

      int chance = !plant ? 0 : (cover >> 24 & 7) != 0 ? p.tufts : p.plants;
      int plants = plant ? dark(p.vivid(p.tinted(cover, i), p.plantSaturation, p.plantBrightness), 205) : 0;
      short tall = (short)(ground * 16);
      for (int k = this.from; k < this.to; k++) {
         int q = this.first + k;
         int a = Math.max(0, this.backRow(k, ground));
         int b = Math.min(this.low[q], this.frontRow(k, ground));
         for (int row = a; row < b; row++) {
            int j = row * this.side + q;
            if (this.colour[j] != 0) {
               continue;
            }

            int along = this.along(row, ground);
            int aside = (2 * k + 1 - 2 * this.px) * 16384;
            int cx = Math.max(0, Math.min(n - 1, (along + aside) * n / (this.px << 16)));
            int cz = Math.max(0, Math.min(n - 1, (along - aside) * n / (this.px << 16)));
            boolean leaf = along >= this.px << 15 && Painter.hash((this.wx * n + cx) * 7, this.wz * n + cz) < chance;
            int f = even * (256 - Math.min(107, p.corner[round + cz * n + cx] & 0xFFFF)) >> 8;
            this.colour[j] = 0xFF000000 | dark(leaf ? plants : c, f);
            this.tall[j] = tall;
            this.kinds[j] = (byte)kind;
         }

         if (a < b) {
            this.drawn(q, a, b);
         }
      }
   }

   private int along(int row, int y) {
      return (row << 16) + 32768 + (y - SEA) * this.rise - this.back;
   }

   private int grain(int y) {
      int grain = this.colours.grain;
      return grain == 0 ? 256 : 256 - (grain >> 1) + (grain * Painter.hash(this.wx * 31 + y, this.wz * 17) >> 8);
   }

   private void lowerTop(int y, int rgb, boolean leaf, boolean glow) {
      if (this.hidden(y)) {
         return;
      }

      Painter p = this.colours;
      int south = this.at + this.land.wide;
      int lamps = Math.max(this.lamps(south, y), this.lamps(this.at + 1, y));
      int c = leaf ? p.leafTone[p.leafTones(rgb) + 1] : glow ? p.glowing(rgb) : rgb;
      int f = 256 + (p.grain * Painter.hash(this.wx * 31 + y - 1, this.wz * 17) >> 8);
      this.flat(y, dark(c, f), (glow ? LiveLand.GLOW | 15 : lamps) | (leaf ? LiveLand.LEAF : 0));
   }

   private int lamps(int beside, int y) {
      Land l = this.land;
      return Math.max(0, Math.max((l.light[beside] & 15) - Math.abs(y - l.ground[beside]), (l.light[this.at] & 15) - (l.ground[this.at] - y)));
   }

   private void wall(int y, int end, int rgb, int half, boolean leaf, boolean glow) {
      if (y <= end) {
         return;
      }

      if (glow) {
         half = half == rgb ? this.colours.glowing(rgb) : this.colours.glowing(half);
         rgb = this.colours.glowing(rgb);
      }

      this.wall(this.from, Math.min(this.to, this.px), this.at + this.land.wide, false, y, end, rgb, half, leaf, glow);
      this.wall(Math.max(this.from, this.px), this.to, this.at + 1, true, y, end, rgb, half, leaf, glow);
   }

   private void wall(int from, int to, int beside, boolean east, int y, int end, int rgb, int half, boolean leaf, boolean glow) {
      Painter p = this.colours;
      Land l = this.land;
      int kind = (east ? LiveLand.EAST_WALL : LiveLand.WALL) | (leaf ? LiveLand.LEAF : 0) | (glow ? LiveLand.GLOW | 15 : 0);
      int tones = -1;
      int left = 0;
      int right = 0;
      for (int k = from; k < to; k++) {
         int q = this.first + k;
         int a = Math.max(0, this.frontRow(k, y));
         int b = Math.min(this.low[q], this.frontRow(k, end));
         if (a >= b) {
            continue;
         }

         if (tones < 0) {
            tones = leaf ? p.leafTones(rgb) : 0;
            left = leaf ? Land.NOTHING : l.ground[beside + (east ? l.wide : -1)];
            right = leaf ? Land.NOTHING : l.ground[beside + (east ? -l.wide : 1)];
         }

         int front = this.back + (this.px << 16) - this.edge[k];
         int cell = (k % this.px) * Math.min(2, this.px) / this.px;
         int block = Integer.MIN_VALUE;
         int part = 0;
         int c = 0;
         int lamps = 0;
         for (int row = a; row < b; row++) {
            int tall = SEA * 16 + (int)((front - (row << 16) - 32768) * this.perRise >> 32);
            int by = Math.max(end, Math.min(y - 1, tall >> 4));
            int low = rgb != half && (tall & 15) < p.earthTo ? 1 : 0;
            if (by != block || low != part) {
               block = by;
               part = low;
               lamps = glow ? 0 : this.lamps(beside, by);
               int even;
               if (leaf) {
                  c = Painter.pixel(p.leaf(tones, p.leaves == 0.0F ? 0.0F : p.facing(this.at, by) - 0.1F, by, Daylight.LIT, lamps), 256);
                  even = p.leafEven(by);
               } else {
                  c = low == 1 ? half : rgb;
                  even = this.grain(by);
                  even = by < left ? even * (256 - p.westCorner[cell]) >> 8 : even;
                  even = by < right ? even * (256 - p.eastCorner[cell]) >> 8 : even;
               }

               c = 0xFF000000 | dark(c, even);
            }

            int j = row * this.side + q;
            if (this.colour[j] == 0) {
               this.colour[j] = c;
               this.tall[j] = (short)tall;
               this.kinds[j] = (byte)(kind | lamps);
            }
         }

         this.drawn(q, a, b);
      }
   }

   private void wetTop(int y) {
      for (int k = this.from; k < this.to; k++) {
         this.wetRows(k, this.backRow(k, y), this.frontRow(k, y), y, 0);
      }
   }

   private void wetSides(int y, int south, int east, int end) {
      for (int k = this.from; k < this.to; k++) {
         int beside = k < this.px ? south : east;
         if (beside < y && beside != Land.NOTHING) {
            this.wetRows(k, this.frontRow(k, y), this.frontRow(k, Math.max(beside, end)), y, FALLING);
         }
      }
   }

   private void wetRows(int k, int a, int b, int y, int mark) {
      int q = this.first + k;
      int from = Math.max(0, a);
      int to = Math.min(b, this.low[q]);
      for (int row = from; row < to; row++) {
         int j = row * this.side + q;
         if (this.wet[j] == 0 && this.colour[j] == 0) {
            this.wet[j] = this.at + 1 | mark;
            this.wetTall[j] = (short)y;
            this.near[j] = (byte)(mark == 0 ? this.shoreNear(k, this.along(row, y)) : 0);
            this.anyWet = true;
            this.drew = true;
         }
      }
   }

   private int shoreNear(int k, int along) {
      if (this.shore < 0) {
         this.shore = 0;
         for (int i = 0; i < 25 && this.shore == 0; i++) {
            this.shore = this.dry(this.at + (i / 5 - 2) * this.land.wide + i % 5 - 2) ? 1 : 0;
         }
      }

      if (this.shore == 0) {
         return 0;
      }

      int half = this.px << 15;
      int aside = (2 * k + 1 - 2 * this.px) * 16384;
      for (int r = 1; r <= 3; r++) {
         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               int x = Math.floorDiv(along + aside + dx * r * half, 2 * half);
               int z = Math.floorDiv(along - aside + dz * r * half, 2 * half);
               if ((x != 0 || z != 0) && this.dry(this.at + z * this.land.wide + x)) {
                  return r;
               }
            }
         }
      }

      return 0;
   }

   private boolean dry(int i) {
      Land l = this.land;
      return l.height[i] != Land.NOTHING && l.height[i] == l.ground[i] && (l.light[i] & Land.BRIDGE) == 0;
   }

   private void weeds(int ground, int top) {
      Painter p = this.colours;
      int c = -1;
      int wide = this.px > 4 ? this.px / 4 : Math.max(1, this.px / 2);
      for (int k = this.from; k < this.to; k++) {
         int q = this.first + k;
         int front = this.back + (this.px << 16) - this.edge[k];
         int a = Math.max(0, this.frontRow(k, top));
         int b = Math.min(this.low[q], this.frontRow(k, ground));
         boolean any = false;
         for (int row = a; row < b; row++) {
            int tall = SEA * 16 + (int)((front - (row << 16) - 32768) * this.perRise >> 32);
            int j = row * this.side + q;
            if (this.colour[j] == 0 && Painter.hash(this.wx * 7 + k / wide * 131, this.wz * 31 + (tall >> 5)) > 158) {
               c = c < 0 ? p.vivid(p.tinted(this.land.cover[this.at], this.at), p.saturation, p.brightness) & 0xFFFFFF : c;
               this.colour[j] = 0xFF000000 | dark(c, 225 + (Painter.hash(this.wx, tall >> 4) >> 3));
               this.tall[j] = (short)tall;
               this.kinds[j] = (byte)(this.land.light[this.at] & 15);
               any = true;
            }
         }

         if (any) {
            this.drawn(q, a, a);
         }
      }
   }

   private int roof(Sides.Chunk c, int run, int end, int y, int ground) {
      for (; run < end && y > ground; run++) {
         int n = c.runs[run] >> 8 & 255;
         int t = c.palette[c.runs[run] & 255];
         if (t != 0 && t != Sides.WATER) {
            this.glassRows(y, y - n, true, t);
         }

         y -= n;
      }

      return run;
   }

   private void glassRows(int y, int end, boolean top, int packed) {
      Painter p = this.colours;
      if (p.glassMix == 0) {
         return;
      }

      if (this.glass.length < this.colour.length) {
         this.glass = new int[this.colour.length];
      }

      int c = 0xFF000000 | p.vivid(p.tinted(packed, this.at), 1.1F, 1.1F);
      for (int k = this.from; k < this.to; k++) {
         int q = this.first + k;
         int b = Math.min(this.low[q], this.frontRow(k, end));
         for (int row = Math.max(0, top ? this.backRow(k, y) : this.frontRow(k, y)); row < b; row++) {
            int j = row * this.side + q;
            if (this.glass[j] == 0 && this.colour[j] == 0) {
               this.glass[j] = c;
               this.anyGlass = true;
            }
         }
      }
   }

   private void finish(int[] out) {
      int n = this.side * this.side;
      System.arraycopy(this.colour, 0, out, 0, n);
      for (int i = 0; i < n && this.anyWet; i++) {
         if (this.wet[i] == 0) {
            continue;
         }

         int c = (this.wet[i] & ~FALLING) - 1;
         int deep = this.deep(i);
         if (this.land.cover[c] < 0) {
            out[i] = this.colours.iced(out[i], deep, c);
         } else if (out[i] == 0) {
            out[i] = 0xFF000000 | this.colours.deepWater(c);
         }
      }
   }

   private int deep(int i) {
      return this.colour[i] == 0 ? 255 : Math.max(0, Math.min(255, this.wetTall[i] * 4 - (this.tall[i] >> 2)));
   }

   private void glass(int u, int v, int[] out) {
      for (int i = 0; i < this.side * this.side && this.anyGlass; i++) {
         if (this.glass[i] != 0 && this.colour[i] != 0) {
            int x = u * this.px + i % this.side;
            int y = v * this.px + i / this.side;
            int c = Painter.blend(out[i], this.glass[i], this.colours.glassMix);
            boolean shine = Painter.hash(Math.floorDiv(x, 3) + Math.floorDiv(y, 3), Math.floorDiv(x + y, this.px * 2)) > 204;
            out[i] = 0xFF000000 | (shine ? Painter.blend(c, 0xFFFFFF, 56) : c);
         }
      }
   }

   private void live(int u, int v, int blocks, Style style, Shader.Options options, int[] shown) {
      Land l = this.land;
      int n = this.side * this.side;
      int[] out = new int[n];
      int[] far = new int[this.anyWet ? l.wide * l.deep : 0];
      if (this.anyWet) {
         Daylight.shore(l, far, 0, l.deep);
      }

      for (int i = 0; i < n; i++) {
         int w = this.anyWet ? this.wet[i] : 0;
         if (w != 0) {
            int c = (w & ~FALLING) - 1;
            out[i] = l.cover[c] < 0 ? LiveLand.land(this.wetTall[i] * 16, l.light[c] & 15)
               : LiveLand.water(this.wetTall[i], this.near[i], this.deep(i), l.light[c] & 15, (w & FALLING) != 0, far[c], this.colours.flow(c));
         } else if (this.colour[i] != 0) {
            out[i] = LiveLand.land(this.tall[i], this.kinds[i] & 255);
         }
      }

      int[] air = style.get(Style.GAME_LIGHT) > 0.0 ? this.waterColours(u, v, blocks, options, out) : new int[0];
      this.heights(u, v, blocks, shown, out, air);
   }

   private int[] waterColours(int u, int v, int blocks, Shader.Options options, int[] pixels) {
      Land l = this.land;
      int many = blocks / LiveLand.SQUARE;
      int wide = LiveLand.SQUARE * this.px;
      int[] out = new int[many * many * 2];
      for (int i = 0; i < many * many; i++) {
         for (int k = 0; k < wide * wide; k++) {
            int j = (k + wide * wide / 2 + wide / 2) % (wide * wide);
            int x = i % many * wide + j % wide;
            int y = i / many * wide + j / wide;
            int[] at = IsoView.column(u + (x + 0.5) / this.px, v + (y + 0.5) / this.px, pixels[y * this.side + x]);
            if (at != null) {
               out[i * 2] = LiveLand.fog(Shader.multiply(options.water(), this.colours.tint(Look.TINT_WATER, (at[1] - l.z) * l.wide + at[0] - l.x)), 1.0);
               out[i * 2 + 1] = 0xFF000000;
               break;
            }
         }
      }

      return out;
   }

   private void heights(int u, int v, int blocks, int[] shown, int[] pixels, int[] air) {
      Land l = this.land;
      if (shown[2] < 0) {
         this.x = 0;
         this.z = 0;
         this.live = new LiveLand(pixels, new int[0], 2 * LiveLand.AROUND, 0, air, new int[0], new int[0]);
         return;
      }

      int x0 = l.x + shown[0] - LiveLand.AROUND & -STEP;
      int z0 = l.z + shown[1] - LiveLand.AROUND & -STEP;
      int x1 = l.x + shown[2] + LiveLand.AROUND + STEP & -STEP;
      int z1 = l.z + shown[3] + LiveLand.AROUND + STEP & -STEP;
      int wide = (x1 - x0) / 2;
      int[] heights = new int[wide * (z1 - z0)];
      for (int cz = Math.max(z0, l.z) >> 4; cz < Math.min(z1, l.z + l.deep) >> 4; cz++) {
         for (int cx = Math.max(x0, l.x) >> 4; cx < Math.min(x1, l.x + l.wide) >> 4; cx++) {
            if (!IsoView.needs(u, v, blocks, cx, cz)) {
               continue;
            }

            for (int i = 0; i < 256; i++) {
               int h = l.height[(cz * 16 + (i >> 4) - l.z) * l.wide + cx * 16 + (i & 15) - l.x];
               int at = cx * 16 + (i & 15) - x0;
               if (h != Land.NOTHING) {
                  heights[(cz * 16 + (i >> 4) - z0) * wide + (at >> 1)] |= (h - LiveLand.LOW) * 16 << (at & 1) * 16;
               }
            }
         }
      }

      this.x = x0 + LiveLand.AROUND;
      this.z = z0;
      this.live = new LiveLand(pixels, heights, wide, 0, air, new int[0], new int[0]);
   }
}
