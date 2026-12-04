package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.List;

public final class Repaint {
   private static final int CELL = 32;
   private static final int NEAR = 1;
   private static final int FAR = 2;
   private static final int MORE = 3;

   private final Style style;
   private final double[] sun;
   private final boolean airy;
   private final int side;
   private final int cx;
   private final int cz;
   private final int wide;
   private final int deep;
   private final int x;
   private final int z;
   private final long[] was;
   private final long[] now;
   private final int cells;
   private final boolean[] cell;

   private Repaint(Style style, double[] sun, boolean airy, int x, int z, int side, int[] around, long[] was, long[] now) {
      this.style = style;
      this.sun = sun;
      this.airy = airy;
      this.x = x;
      this.z = z;
      this.side = side;
      this.cx = around[0] >> 4;
      this.cz = around[1] >> 4;
      this.wide = around[2] >> 4;
      this.deep = around[3] >> 4;
      this.was = was;
      this.now = now;
      this.cells = side / CELL;
      this.cell = new boolean[this.cells * this.cells];
   }

   public static List<int[]> squares(Style style, boolean airy, int x, int z, int side, int[] around, long[] was, long[] now) {
      return squares(style, Daylight.shadows(style) ? Daylight.sun(style) : null, airy, x, z, side, around, was, now);
   }

   public static List<int[]> lit(Style style, int[] numbers, boolean airy, int x, int z, int side, int[] around, long[] was, long[] now) {
      double[] sun = LiveNumbers.sun(numbers);
      return squares(style, Math.max(Math.abs(sun[0]), Math.abs(sun[2])) < 0.02 ? null : sun, airy, x, z, side, around, was, now);
   }

   private static List<int[]> squares(Style style, double[] sun, boolean airy, int x, int z, int side, int[] around, long[] was, long[] now) {
      Repaint r = new Repaint(style, sun, airy, x, z, side, around, was, now);
      r.mark();
      List<int[]> out = new ArrayList<>();
      r.squares(0, 0, r.cells, out);
      return out;
   }

   public static long like(Surface s) {
      return RegionMarks.like(PackedChunk.of(s), s, null);
   }

   private void mark() {
      double lean = this.style.get(Style.LEAN);
      int deepest = Land.HIGHEST;
      for (int i = 0; i < this.now.length; i++) {
         deepest = Math.min(deepest, Math.min(this.was[i] == 0L ? deepest : RegionMarks.floor(this.was[i]), this.now[i] == 0L ? deepest : RegionMarks.floor(this.now[i])));
      }

      byte[] other = new byte[this.now.length];
      for (int z = 0; z < this.deep; z++) {
         for (int x = 0; x < this.wide; x++) {
            int i = z * this.wide + x;
            if (this.was[i] != this.now[i]) {
               this.round(other, x, z, (this.was[i] == 0L) != (this.now[i] == 0L) || RegionMarks.mixed(this.was[i]));
               if (this.sun != null) {
                  this.shade(other, x, z, this.sun);
               }
            }
         }
      }

      for (int z = 0; z < this.deep; z++) {
         for (int x = 0; x < this.wide; x++) {
            int i = z * this.wide + x;
            if (other[i] == 0 || this.was[i] == 0L && this.now[i] == 0L) {
               continue;
            }

            int top = Land.LOWEST;
            int floor = other[i] == 2 ? deepest : Land.HIGHEST;
            for (long like : new long[]{this.was[i], this.now[i]}) {
               top = like == 0L ? top : Math.max(top, RegionMarks.top(like));
               floor = like == 0L ? floor : Math.min(floor, RegionMarks.floor(like));
            }

            floor = Math.min(floor, this.floor(i + this.wide));
            int from = (int)Math.floor(-Math.max(0, top - Painter.SEA) * lean);
            int to = (int)Math.ceil(Math.max(0, Painter.SEA - floor) * lean);
            int bx = (this.cx + x) * 16 - this.x;
            int bz = (this.cz + z) * 16 - this.z;
            this.fill(bx - MORE, bz + from - MORE, bx + 16 + MORE, bz + 16 + to + MORE);
         }
      }
   }

   private int floor(int i) {
      if (i >= this.now.length) {
         return Land.LOWEST;
      }

      return Math.min(this.was[i] == 0L ? Land.HIGHEST : RegionMarks.floor(this.was[i]), this.now[i] == 0L ? Land.HIGHEST : RegionMarks.floor(this.now[i]));
   }

   private void round(byte[] other, int x, int z, boolean come) {
      for (int dz = -FAR; dz <= FAR; dz++) {
         for (int dx = -FAR; dx <= FAR; dx++) {
            if (x + dx < 0 || z + dz < 0 || x + dx >= this.wide || z + dz >= this.deep) {
               continue;
            }

            int i = (z + dz) * this.wide + x + dx;
            if (Math.max(Math.abs(dx), Math.abs(dz)) <= NEAR) {
               other[i] = come ? 2 : (byte)Math.max(1, other[i]);
            } else if (this.airy || RegionMarks.wet(this.was[i]) || RegionMarks.wet(this.now[i])) {
               other[i] = (byte)Math.max(1, other[i]);
            }
         }
      }
   }

   private void shade(byte[] other, int x, int z, double[] sun) {
      int i = z * this.wide + x;
      int top = Math.max(this.was[i] == 0L ? Land.LOWEST : RegionMarks.top(this.was[i]), this.now[i] == 0L ? Land.LOWEST : RegionMarks.top(this.now[i]));
      boolean alongX = Math.abs(sun[0]) >= Math.abs(sun[2]);
      double way = alongX ? sun[0] : sun[2];
      double aside = (alongX ? sun[2] : sun[0]) / Math.abs(way);
      double climb = sun[1] / Math.abs(way);
      int step = way < 0.0 ? 1 : -1;
      for (int k = 0; k <= Daylight.LONGEST / 16 + 1; k++) {
         int near = Math.max(0, (k - 1) * 16 - 1);
         int far = (k + 1) * 16;
         double a = -aside * near;
         double b = -aside * far;
         int first = (int)Math.floor((Math.min(a, b) - 17.0) / 16.0);
         int last = (int)Math.ceil((Math.max(a, b) + 17.0) / 16.0);
         for (int s = first; s <= last; s++) {
            int tx = x + (alongX ? k * step : s);
            int tz = z + (alongX ? s : k * step);
            if (tx < 0 || tz < 0 || tx >= this.wide || tz >= this.deep) {
               continue;
            }

            int to = tz * this.wide + tx;
            if (top - climb * near + 1.0 >= Math.min(this.floor(to), this.floor(to + this.wide))) {
               other[to] = (byte)Math.max(1, other[to]);
            }
         }
      }
   }

   private void fill(int x0, int z0, int x1, int z1) {
      for (int z = Math.max(0, Math.floorDiv(z0, CELL)); z <= Math.min(this.cells - 1, Math.floorDiv(z1 - 1, CELL)); z++) {
         for (int x = Math.max(0, Math.floorDiv(x0, CELL)); x <= Math.min(this.cells - 1, Math.floorDiv(x1 - 1, CELL)); x++) {
            this.cell[z * this.cells + x] = true;
         }
      }
   }

   private double squares(int x, int z, int n, List<int[]> out) {
      boolean any = false;
      for (int i = 0; i < n * n && !any; i++) {
         any = this.cell[(z + i / n) * this.cells + x + i % n];
      }

      if (!any) {
         return 0.0;
      }

      int blocks = n * CELL;
      int[] land = Painter.around(this.style, this.x + x * CELL, this.z + z * CELL, blocks);
      double whole = 3000.0 + 0.35 * land[2] * land[3] + (double)blocks * blocks;
      if (n == 1) {
         out.add(new int[]{this.x + x * CELL, this.z + z * CELL, blocks});
         return whole;
      }

      int before = out.size();
      int h = n / 2;
      double parts = this.squares(x, z, h, out) + this.squares(x + h, z, h, out) + this.squares(x, z + h, h, out) + this.squares(x + h, z + h, h, out);
      if (parts < whole) {
         return parts;
      }

      out.subList(before, out.size()).clear();
      out.add(new int[]{this.x + x * CELL, this.z + z * CELL, blocks});
      return whole;
   }
}
