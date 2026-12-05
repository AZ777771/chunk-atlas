package dev.chunkatlas.engine;

import java.util.Arrays;

final class Daylight {
   static final int NEAR = 2;
   static final int WIDE = 7;
   static final int STEP = 5;
   static final int FAR = 100;
   private static final int OPEN = 5;
   static final int MARGIN = 32;
   private static final int STRETCH = 64;
   static final int LONGEST = 2 * STRETCH;
   private static final int OUTSIDE = 16;
   private static final short DARK_NOWHERE = -20000;

   int cells;
   int across;
   private static final int FINE = 8;
   short[] grounded = new short[0];
   short[] base;
   private long[] over;
   private short[] clear;
   private short[] shade = new short[0];
   private long[] shadeOver;
   private int[] runAt = new int[0];
   private int low;

   int[] near = new int[0];
   int[] wide;
   int[] shore;
   int[] open;
   private int[] acrossSum;
   private int[] count;
   private int[] row = new int[0];

   static double[] sun(Style s) {
      double x = s.get(Style.SUN_EAST);
      double y = s.get(Style.SUN_UP);
      double z = s.get(Style.SUN_SOUTH);
      double l = Math.sqrt(x * x + y * y + z * z);
      return Math.max(Math.abs(x), Math.abs(z)) < 0.05 ? new double[]{0.0, 1.0, 0.0} : new double[]{x / l, y / l, z / l};
   }

   static boolean shadows(Style s) {
      return !s.isBare() && s.get(Style.SHADOWS) > 0.0 && sun(s)[1] < 1.0;
   }

   static int[] reach(Style style, int x0, int x1, int z0, int z1) {
      int[] out = {x0 - 1, x1 + 1, z0 - 1, z1 + 1};
      if (!shadows(style)) {
         return out;
      }

      double[] s = sun(style);
      boolean alongX = Math.abs(s[0]) >= Math.abs(s[2]);
      int a = alongX ? 0 : 2;
      double way = alongX ? s[0] : s[2];
      if (way < 0.0) {
         out[a] = Math.floorDiv(out[a] + OUTSIDE, STRETCH) * STRETCH - OUTSIDE - STRETCH;
      } else {
         out[a + 1] = -(Math.floorDiv(-out[a + 1] + OUTSIDE, STRETCH) * STRETCH - OUTSIDE - STRETCH);
      }

      double side = alongX ? s[2] / Math.abs(way) : s[0] / Math.abs(way);
      int most = (int)Math.ceil(Math.abs(side) * (2 * STRETCH)) + 2;
      if (side < 0.0) {
         out[2 - a] -= most;
      } else if (side > 0.0) {
         out[3 - a] += most;
      }

      return out;
   }

   void light(Land land, Style style, int cells, int from, int to) {
      int w = land.wide;
      this.cells = cells;
      this.across = w * cells;
      int n = w * w;
      if (this.grounded.length < n) {
         this.grounded = new short[n];
         this.base = new short[n];
         this.over = new long[n];
         this.clear = new short[n];
      }

      if (this.shade.length < n * cells * cells) {
         this.shade = new short[n * cells * cells];
         this.shadeOver = new long[n * cells * cells];
      }

      this.low = (int)Math.round(style.get(Style.LOW_SHADES) * 16.0);
      this.standing(land, from, to);
      this.sweep(land, style, from, to);
   }

   private void standing(Land l, int from, int to) {
      int w = l.wide;
      int chunks = w >> 4;
      if (this.runAt.length < chunks) {
         this.runAt = new int[chunks];
      }

      for (int row = to - 1; row >= from; row--) {
         int in = row & 15;
         for (int cx = 0; cx < chunks; cx++) {
            Sides.Chunk c = l.sides[(row >> 4) * chunks + cx];
            int at = row * w + cx * 16;
            if (row == to - 1 || in == 15) {
               this.runAt[cx] = Sides.runsSouthOf(c, in);
            }

            int run = this.runAt[cx];
            for (int k = 0; k < 16; k++) {
               int i = at + k;
               int many = c == null ? 0 : c.count[in * 16 + k] & 255;
               int ground = l.ground[i];
               if (ground == Land.NOTHING) {
                  this.grounded[i] = DARK_NOWHERE;
                  this.base[i] = 126;
                  this.over[i] = 0L;
               } else {
                  this.over[i] = 0L;
                  int stands = ground;
                  if (many > 0) {
                     stands = stands(c, run, run + many, ground);
                  } else if (c == null && (l.top[i] & Surface.LEAVES) != 0) {
                     stands = ground - 7;
                  }

                  int base = Math.max(stands, l.height[i] - 28);
                  this.grounded[i] = (short)(stands * 16 - this.low);
                  this.base[i] = (short)(base * 2);
                  if (stands < ground) {
                     this.over[i] = c == null ? bits(ground - 4 - base, ground - base) : hanging(c, run, run + many, ground, base);
                  }
               }

               run += many;
            }

            this.runAt[cx] = run;
         }
      }
   }

   private static long bits(int from, int to) {
      int a = Math.max(0, from * 2);
      int b = Math.min(64, to * 2);
      return a >= b ? 0L : -1L >>> 64 - (b - a) << a;
   }

   static int stands(Sides.Chunk c, int run, int end, int ground) {
      int y = ground - 1;
      int stands = ground;
      boolean open = false;
      for (run = Sides.below(c, run, end); run < end; run++) {
         int t = c.palette[c.runs[run] & 255];
         if (c.runs[run] == Sides.GAP) {
            break;
         }

         if (t == 0 || (t & Sides.CLEAR) != 0) {
            open = true;
         } else if (open) {
            stands = y;
            open = false;
         }

         y -= c.runs[run] >> 8 & 255;
      }

      return open ? y : stands;
   }

   static int hangs(Sides.Chunk c, int run, int end, int ground, boolean leaves) {
      if (c == null) {
         return leaves ? 4 | 7 << 8 : 0;
      }

      int stands = stands(c, run, end, ground);
      int y = ground - 1;
      int low = y;
      for (run = Sides.below(c, run, end); run < end && y > stands; run++) {
         int t = c.palette[c.runs[run] & 255];
         y -= c.runs[run] >> 8 & 255;
         low = t != 0 && (t & Sides.CLEAR) == 0 ? y : low;
      }

      return stands >= ground ? 0 : Math.min(255, ground - Math.max(low, stands)) | Math.min(255, ground - stands) << 8;
   }

   private static long hanging(Sides.Chunk c, int run, int end, int ground, int base) {
      long out = bits(ground - 1 - base, ground - base);
      int y = ground - 1;
      for (run = Sides.below(c, run, end); run < end && y > base; run++) {
         int t = c.palette[c.runs[run] & 255];
         int n = c.runs[run] >> 8 & 255;
         if (t != 0 && (t & Sides.CLEAR) == 0) {
            out |= bits(y - n - base, y - base);
         }

         y -= n;
      }

      return out;
   }

   private final short[][] ownShade = new short[2][0];
   private final long[][] ownOver = new long[2][0];
   private final short[][] oldShade = new short[2][0];
   private final long[][] oldOver = new long[2][0];
   private int[] down = new int[0];
   private int[] downHalf = new int[0];
   private int[] edge = new int[0];
   private int[] edgeHalf = new int[0];
   private int[] aside = new int[0];
   private boolean[] line = new boolean[0];

   private void sweep(Land land, Style style, int from, int to) {
      int w = this.across;
      int rows = to - from;
      Arrays.fill(this.clear, from * land.wide, to * land.wide, DARK_NOWHERE);
      if (!shadows(style)) {
         Arrays.fill(this.shade, from * this.cells * w, to * this.cells * w, DARK_NOWHERE);
         Arrays.fill(this.shadeOver, from * this.cells * w, to * this.cells * w, 0L);
         return;
      }

      double[] s = sun(style);
      boolean alongX = Math.abs(s[0]) >= Math.abs(s[2]);
      double way = alongX ? s[0] : s[2];
      int toSun = way < 0.0 ? -1 : 1;
      double side = (alongX ? s[2] : s[0]) / Math.abs(way);
      double climb = s[1] / Math.abs(way) * 2.0 / this.cells;
      int n = alongX ? w : land.wide * this.cells;
      if (this.down.length < n) {
         this.down = new int[n];
         this.downHalf = new int[n];
         this.edge = new int[n];
         this.edgeHalf = new int[n];
         this.aside = new int[n];
         this.line = new boolean[n];
      }

      long first = (long)(alongX ? land.x : land.z) * this.cells;
      for (int k = 0; k < n; k++) {
         long t = (first + k) * toSun;
         this.downHalf[k] = (int)(floor((t + 1) * climb) - floor(t * climb));
         this.edgeHalf[k] = (int)(floor((t + 0.5) * climb) - floor(t * climb));
         this.down[k] = (int)(floor((t + 1) * climb * FINE) - floor(t * climb * FINE));
         this.edge[k] = (int)(floor((t + 0.5) * climb * FINE) - floor(t * climb * FINE));
         this.aside[k] = (int)(floor((t + 1) * side) - floor(t * side));
         long cell = toSun < 0 ? first + k : -(first + k) - 1;
         this.line[k] = Math.floorMod(cell + OUTSIDE * this.cells, (long)STRETCH * this.cells) == 0;
      }

      for (int k = 0; k < 2; k++) {
         if (this.ownShade[k].length < w) {
            this.ownShade[k] = new short[w];
            this.ownOver[k] = new long[w];
            this.oldShade[k] = new short[w];
            this.oldOver[k] = new long[w];
         }

         Arrays.fill(this.ownShade[k], DARK_NOWHERE);
         Arrays.fill(this.ownOver[k], 0L);
         Arrays.fill(this.oldShade[k], DARK_NOWHERE);
         Arrays.fill(this.oldOver[k], 0L);
      }

      boolean northward = alongX ? side >= 0.0 : toSun > 0;
      for (int k = 0; k < rows * this.cells; k++) {
         int cz = northward ? to * this.cells - 1 - k : from * this.cells + k;
         int before = k == 0 ? -1 : northward ? cz + 1 : cz - 1;
         if (alongX) {
            this.rowAlongX(land.wide, cz, before, toSun);
         } else {
            this.rowAlongZ(land.wide, cz, before);
         }
      }
   }

   private static long floor(double v) {
      return (long)Math.floor(v);
   }

   private void rowAlongX(int wide, int cz, int before, int toSun) {
      int w = this.across;
      int half = this.cells - 1;
      int which = cz & 1;
      short[] own = this.ownShade[which];
      long[] ownOver = this.ownOver[which];
      short[] old = this.oldShade[which];
      long[] oldOver = this.oldOver[which];
      short[] ownBefore = this.ownShade[which ^ 1];
      long[] ownOverBefore = this.ownOver[which ^ 1];
      short[] oldBefore = this.oldShade[which ^ 1];
      long[] oldOverBefore = this.oldOver[which ^ 1];
      short[] shade = this.shade;
      long[] shadeOver = this.shadeOver;
      short[] grounded = this.grounded;
      short[] base = this.base;
      long[] over = this.over;
      short[] clear = this.clear;
      int[] downs = this.down;
      int[] downsHalf = this.downHalf;
      int[] edges = this.edge;
      int[] edgesHalf = this.edgeHalf;
      int[] asides = this.aside;
      boolean[] lines = this.line;
      int at = cz * w;
      int columns = (cz >> half) * wide;
      int columnsBefore = before < 0 ? -1 : (before >> half) * wide;
      int cx = toSun < 0 ? 0 : w - 1;
      int a = DARK_NOWHERE;
      int b = DARK_NOWHERE;
      long ao = 0L;
      long bo = 0L;
      own[cx] = DARK_NOWHERE;
      old[cx] = DARK_NOWHERE;
      ownOver[cx] = 0L;
      oldOver[cx] = 0L;
      shade[at + cx] = DARK_NOWHERE;
      shadeOver[at + cx] = 0L;
      for (int k = 1; k < w; k++) {
         int from = cx;
         cx -= toSun;
         int source = columns;
         if (asides[cx] != 0) {
            source = columnsBefore;
            if (source < 0) {
               a = DARK_NOWHERE;
               b = DARK_NOWHERE;
               ao = 0L;
               bo = 0L;
               source = columns;
            } else {
               a = ownBefore[from];
               b = oldBefore[from];
               ao = ownOverBefore[from];
               bo = oldOverBefore[from];
            }
         }

         int c = columns + (cx >> half);
         source += from >> half;
         int down = downs[cx];
         a = Math.max(Math.max(a - down, grounded[source] - edges[cx]), DARK_NOWHERE);
         b = Math.max(b - down, DARK_NOWHERE);
         int up = base[c] - base[source];
         if ((ao | bo) != 0L) {
            ao = lower(ao, up + downsHalf[cx]);
            bo = lower(bo, up + downsHalf[cx]);
         }

         long hanging = over[source];
         if (hanging != 0L) {
            ao |= lower(hanging, up + edgesHalf[cx]);
         }

         if (lines[cx]) {
            b = a;
            bo = ao;
            a = DARK_NOWHERE;
            ao = 0L;
         }

         own[cx] = (short)a;
         old[cx] = (short)b;
         ownOver[cx] = ao;
         oldOver[cx] = bo;
         int most = Math.max(a, b);
         long bits = ao | bo;
         shade[at + cx] = (short)most;
         shadeOver[at + cx] = bits;
         if (bits != 0L) {
            most = Math.max(most, (base[c] + 64 - Long.numberOfLeadingZeros(bits)) * FINE);
         }

         if (most > clear[c]) {
            clear[c] = (short)most;
         }
      }
   }

   private void rowAlongZ(int wide, int cz, int before) {
      int w = this.across;
      int half = this.cells - 1;
      int which = cz & 1;
      short[] own = this.ownShade[which];
      long[] ownOver = this.ownOver[which];
      short[] old = this.oldShade[which];
      long[] oldOver = this.oldOver[which];
      short[] ownBefore = this.ownShade[which ^ 1];
      long[] ownOverBefore = this.ownOver[which ^ 1];
      short[] oldBefore = this.oldShade[which ^ 1];
      long[] oldOverBefore = this.oldOver[which ^ 1];
      int down = this.down[cz];
      int downHalf = this.downHalf[cz];
      int edge = this.edge[cz];
      int edgeHalf = this.edgeHalf[cz];
      int aside = this.aside[cz];
      boolean line = this.line[cz];
      for (int cx = 0; cx < w; cx++) {
         int from = cx + aside;
         int c = (cz >> half) * wide + (cx >> half);
         int a = DARK_NOWHERE;
         int b = DARK_NOWHERE;
         long ao = 0L;
         long bo = 0L;
         if (before >= 0 && from >= 0 && from < w) {
            int source = (before >> half) * wide + (from >> half);
            int up = this.base[c] - this.base[source];
            a = Math.max(Math.max(ownBefore[from] - down, this.grounded[source] - edge), DARK_NOWHERE);
            b = Math.max(oldBefore[from] - down, DARK_NOWHERE);
            ao = lower(ownOverBefore[from], up + downHalf) | lower(this.over[source], up + edgeHalf);
            bo = lower(oldOverBefore[from], up + downHalf);
            if (line) {
               b = a;
               bo = ao;
               a = DARK_NOWHERE;
               ao = 0L;
            }
         }

         own[cx] = (short)a;
         old[cx] = (short)b;
         ownOver[cx] = ao;
         oldOver[cx] = bo;
         int most = Math.max(a, b);
         long bits = ao | bo;
         this.shade[cz * w + cx] = (short)most;
         this.shadeOver[cz * w + cx] = bits;
         if (bits != 0L) {
            most = Math.max(most, (this.base[c] + 64 - Long.numberOfLeadingZeros(bits)) * FINE);
         }

         if (most > this.clear[c]) {
            this.clear[c] = (short)most;
         }
      }
   }

   private static long lower(long bits, int down) {
      return bits == 0L || down >= 64 || down <= -64 ? 0L : down >= 0 ? bits >>> down : bits << -down;
   }

   boolean shaded(int cell, int column, int y) {
      int bit = (y >> 3) - this.base[column];
      return this.shade[cell] > y || bit >= 0 && bit < 64 && (this.shadeOver[cell] >>> bit & 1L) != 0L;
   }

   private boolean blocked(int cell, int column, int y) {
      int bit = (y >> 3) - this.base[column];
      return this.grounded[column] > y || bit >= 0 && bit < 64 && (this.over[column] >>> bit & 1L) != 0L || this.shaded(cell, column, y);
   }

   private int top(int column) {
      int over = this.over[column] == 0L ? DARK_NOWHERE : (this.base[column] + 64 - Long.numberOfLeadingZeros(this.over[column])) * FINE;
      return Math.max(Math.max(this.grounded[column], over), this.clear[column]);
   }

   static final int LIT = 0;
   static final int MOSTLY = 1;
   static final int HARDLY = 2;
   static final int DARK = 3;
   static final int ALL_DARK = 0xFF;

   int on(int column, int y, int wide) {
      y *= 16;
      if (y >= this.clear[column] && y >= this.top(column - 1) && y >= this.top(column + 1) && y >= this.top(column - wide) && y >= this.top(column + wide)) {
         return LIT;
      }

      int n = this.cells;
      int first = column / wide * n * this.across + column % wide * n;
      int out = 0;
      for (int v = 0; v < n; v++) {
         for (int u = 0; u < n; u++) {
            int cell = first + v * this.across + u;
            boolean dark = this.shaded(cell, column, y);
            int round = 0;
            round += this.beside(cell - 1, u > 0 ? column : column - 1, column, y);
            round += this.beside(cell + 1, u < n - 1 ? column : column + 1, column, y);
            round += this.beside(cell - this.across, v > 0 ? column : column - wide, column, y);
            round += this.beside(cell + this.across, v < n - 1 ? column : column + wide, column, y);
            out |= (dark ? round <= 2 ? HARDLY : DARK : round >= 2 ? MOSTLY : LIT) << (v * n + u) * 2;
         }
      }

      return out;
   }

   private int beside(int cell, int column, int own, int y) {
      return (column == own ? this.shaded(cell, column, y) : this.blocked(cell, column, y)) ? 1 : 0;
   }

   void around(Land land, int from, int to) {
      int n = land.wide * land.wide;
      if (this.near.length < n) {
         this.near = new int[n];
         this.wide = new int[n];
         this.shore = new int[n];
         this.open = new int[n];
         this.acrossSum = new int[n];
         this.count = new int[n];
      }

      if (this.row.length < land.wide) {
         this.row = new int[land.wide];
      }

      land.look(from, to);
      this.around(land, NEAR, from, to, this.near);
      this.around(land, WIDE, from, to, this.wide);
      if (land.water) {
         this.shore(land, from, to);
      }
   }

   private void around(Land land, int r, int from, int to, int[] out) {
      int w = land.wide;
      int area = (2 * r + 1) * (2 * r + 1);
      this.addAcross(land.height, w, r, from, to, land.missing);
      this.down(w, r, from, to, out);
      if (!land.missing) {
         return;
      }

      for (int z = from; z < to; z++) {
         int at = z * w;
         int sum = 0;
         for (int x = -r; x < w; x++) {
            sum += x + r < w && land.height[at + x + r] != Land.NOTHING ? 1 : 0;
            sum -= x - r - 1 >= 0 && land.height[at + x - r - 1] != Land.NOTHING ? 1 : 0;
            if (x >= 0) {
               this.acrossSum[at + x] = sum;
            }
         }
      }

      this.down(w, r, from, to, this.count);
      for (int i = from * w; i < to * w; i++) {
         int c = this.count[i];
         out[i] = c == area ? out[i] : c == 0 ? 0 : out[i] * area / c;
      }
   }

   private void addAcross(short[] v, int w, int r, int from, int to, boolean missing) {
      int[] out = this.acrossSum;
      for (int z = from; z < to; z++) {
         int at = z * w;
         int sum = 0;
         for (int x = 0; x < r; x++) {
            sum += missing && v[at + x] == Land.NOTHING ? 0 : v[at + x];
         }

         for (int x = 0; x < w; x++) {
            int in = x + r < w ? v[at + x + r] : 0;
            int gone = x - r > 0 ? v[at + x - r - 1] : 0;
            if (missing) {
               in = in == Land.NOTHING ? 0 : in;
               gone = gone == Land.NOTHING ? 0 : gone;
            }

            sum += in - gone;
            out[at + x] = sum;
         }
      }
   }

   private void down(int w, int r, int from, int to, int[] out) {
      int[] sum = this.row;
      Arrays.fill(sum, 0);
      for (int z = from; z < Math.min(to, from + r); z++) {
         add(sum, this.acrossSum, z * w, w);
      }

      for (int z = from; z < to; z++) {
         if (z + r < to) {
            add(sum, this.acrossSum, (z + r) * w, w);
         }

         if (z - r - 1 >= from) {
            less(sum, this.acrossSum, (z - r - 1) * w, w);
         }

         System.arraycopy(sum, 0, out, z * w, w);
      }
   }

   private static void add(int[] sum, int[] v, int at, int n) {
      for (int x = 0; x < n; x++) {
         sum[x] += v[at + x];
      }
   }

   private static void less(int[] sum, int[] v, int at, int n) {
      for (int x = 0; x < n; x++) {
         sum[x] -= v[at + x];
      }
   }

   static void shore(Land land, int[] d, int from, int to) {
      int w = land.wide;
      for (int z = from; z < to; z++) {
         int at = z * w;
         for (int x = 0; x < w; x++) {
            int i = at + x;
            int h = land.height[i];
            d[i] = h != Land.NOTHING && h == land.ground[i] && (land.light[i] & Land.BRIDGE) == 0 ? 0 : FAR;
         }

         if (z > from) {
            nearer(d, at, at - w, w);
         }

         int left = FAR;
         for (int x = 0; x < w; x++) {
            left = Math.min(left + STEP, d[at + x]);
            d[at + x] = left;
         }
      }

      for (int z = to - 1; z >= from; z--) {
         int at = z * w;
         if (z < to - 1) {
            nearer(d, at, at + w, w);
         }

         int right = FAR;
         for (int x = w - 1; x >= 0; x--) {
            right = Math.min(right + STEP, d[at + x]);
            d[at + x] = right;
         }
      }
   }

   private void shore(Land land, int from, int to) {
      int w = land.wide;
      int[] d = this.shore;
      shore(land, d, from, to);
      for (int z = from; z < to; z++) {
         int at = z * w;
         System.arraycopy(d, at, this.acrossSum, at, w);
         for (int x = OPEN; x < w - OPEN; x++) {
            this.acrossSum[at + x] = Math.max(d[at + x], Math.max(d[at + x - OPEN], d[at + x + OPEN]));
         }
      }

      System.arraycopy(this.acrossSum, from * w, this.open, from * w, (to - from) * w);
      for (int z = from + OPEN; z < to - OPEN; z++) {
         int at = z * w;
         for (int x = 0; x < w; x++) {
            this.open[at + x] = Math.max(this.acrossSum[at + x], Math.max(this.acrossSum[at + x - OPEN * w], this.acrossSum[at + x + OPEN * w]));
         }
      }
   }

   private static void nearer(int[] d, int at, int before, int w) {
      d[at] = Math.min(d[at], Math.min(d[before] + STEP, d[before + 1] + STEP + 2));
      for (int x = 1; x < w - 1; x++) {
         d[at + x] = Math.min(d[at + x], Math.min(d[before + x] + STEP, Math.min(d[before + x - 1], d[before + x + 1]) + STEP + 2));
      }

      d[at + w - 1] = Math.min(d[at + w - 1], Math.min(d[before + w - 1] + STEP, d[before + w - 2] + STEP + 2));
   }
}
