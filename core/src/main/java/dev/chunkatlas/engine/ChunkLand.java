package dev.chunkatlas.engine;

import java.util.Arrays;

public final class ChunkLand {
   public final int side;
   public final Style in;
   private final int[] argb;
   private final LiveLand live;
   private final int[] columns;

   private ChunkLand(int side, Style in, int[] argb, LiveLand live, int[] columns) {
      this.side = side;
      this.in = in;
      this.argb = argb;
      this.live = live;
      this.columns = columns;
   }

   public static ChunkLand of(int[] argb, LiveLand live, int size, int blocks, int x, int z, Style in) {
      int[] own = LiveLand.cut(argb, size, 1, blocks, x, z);
      return new ChunkLand(size * 16 / blocks, in, own, live == null ? null : live.chunk(size, blocks, x, z), live == null ? new int[0] : live.columns(blocks, x, z));
   }

   public ChunkLand at(int side) {
      ChunkLand c = this;
      while (c.side > side) {
         int n = c.side / 2;
         if (c.live == null) {
            c = new ChunkLand(n, this.in, Tile.half(c.argb, c.side), null, c.columns);
         } else {
            int[] to = new int[n * n];
            LiveLand live = c.live.half(c.argb, c.side, to);
            c = new ChunkLand(n, this.in, to, live, lower(c.columns, live.painted, n));
         }
      }

      return c;
   }

   private static int[] lower(int[] from, boolean hang, int side) {
      int had = (int)Math.round(Math.sqrt(from.length));
      if (had <= (hang ? side * 2 : side)) {
         return from;
      }

      int n = had / 2;
      int[] out = new int[n * n];
      for (int i = 0; i < out.length; i++) {
         int sum = 0;
         int many = 0;
         int over = 0;
         int gap = 0;
         int hangs = 0;
         for (int k = 0; k < 4; k++) {
            int h = from[(i / n * 2 + (k >> 1)) * had + i % n * 2 + (k & 1)];
            sum += h & 0xFFFF;
            many += (h & 0xFFFF) != 0 ? 1 : 0;
            over += h >> 16 & 255;
            gap += h >>> 24;
            hangs += h >>> 16 != 0 ? 1 : 0;
         }

         out[i] = many == 0 ? 0 : sum / many | (hangs == 0 || hangs * 2 < many ? 0 : over / hangs << 16 | gap / hangs << 24);
      }

      return out;
   }

   public int colour(int x, int z, int n) {
      int c = at(this.argb, this.side, x, z, n);
      return c == 0 ? 0 : c | 0xFF000000;
   }

   public int what(int x, int z, int n) {
      return this.live == null ? 0 : at(this.live.pixels, this.side, x, z, n);
   }

   public int column(int x, int z, int n) {
      return this.columns.length == 0 ? 0 : at(this.columns, (int)Math.round(Math.sqrt(this.columns.length)), x, z, n);
   }

   public int air(int x, int z, int n, int which) {
      if (this.live == null || this.live.air.length == 0) {
         return 15;
      }

      int side = (int)Math.round(Math.sqrt(this.live.air.length / 2.0));
      return this.live.air[(z * side / n * side + x * side / n) * 2 + which];
   }

   public int[] squares() {
      return this.live == null || this.live.squares.length != 16 ? null : this.live.squares;
   }

   private static int at(int[] of, int side, int x, int z, int n) {
      return of[z * side / n * side + x * side / n];
   }

   public boolean same(ChunkLand o) {
      return o != null && this.side == o.side && this.in.equals(o.in) && Arrays.equals(this.argb, o.argb) && Arrays.equals(this.columns, o.columns) && (this.live == null) == (o.live == null)
         && (this.live == null || Arrays.equals(this.live.pixels, o.live.pixels) && Arrays.equals(this.live.air, o.live.air) && Arrays.equals(this.live.squares, o.live.squares));
   }

   public int size() {
      return this.argb.length + this.columns.length + (this.live == null ? 0 : this.live.pixels.length + this.live.air.length + this.live.squares.length);
   }
}
