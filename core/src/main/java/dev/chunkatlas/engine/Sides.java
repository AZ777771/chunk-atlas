package dev.chunkatlas.engine;

public final class Sides {
   static final int GAP = 0;
   static final int WEED = 254;
   static final int RISE = 255;
   static final int MOST = 253;
   static final int CLEAR = 1 << 30;
   static final int WATER = 1 << 31 | 1 << 30 | Surface.LAVA;
   private static final byte[] NONE = new byte[256];
   private static final short[] NO_RUNS = new short[0];
   private static final int[] NO_COLOURS = new int[1];

   public static final class Chunk {
      final byte[] count;
      final short[] runs;
      final int[] palette;
      final short[] over;
      final boolean roof;
      private final short[] rock;

      Chunk(byte[] count, short[] runs, int runCount, int[] palette, int colours) {
         this(count, runs, runCount, palette, colours, null);
      }

      Chunk(byte[] count, short[] runs, int runCount, int[] palette, int colours, short[] rock) {
         this.rock = rock;
         this.count = runCount == 0 ? NONE : count.clone();
         this.runs = runCount == 0 ? NO_RUNS : java.util.Arrays.copyOf(runs, runCount);
         this.palette = runCount == 0 ? NO_COLOURS : java.util.Arrays.copyOf(palette, colours);
         this.over = runCount == 0 ? null : this.over();
         boolean roof = false;
         for (int i = 0; i < runCount; i++) {
            roof |= (runs[i] & 255) == RISE;
         }

         this.roof = roof;
      }

      boolean rock(int x, int z) {
         return this.rock != null && (this.rock[z] >> x & 1) != 0;
      }

      private short[] over() {
         int water = -1;
         for (int i = 1; i < this.palette.length; i++) {
            if (this.palette[i] == WATER) {
               water = i;
            }
         }

         if (water < 0) {
            return null;
         }

         short[] over = new short[16];
         int run = 0;
         for (int z = 15; z >= 0; z--) {
            for (int x = 0; x < 16; x++) {
               int end = run + (this.count[z * 16 + x] & 255);
               run += run < end && (this.runs[run] & 255) == WEED ? 1 : 0;
               int left = run < end && (this.runs[run] & 255) == RISE ? this.runs[run++] >> 8 & 255 : 0;
               for (; run < end; run++) {
                  left -= this.runs[run] >> 8 & 255;
                  if ((this.runs[run] & 255) == water && left < 0) {
                     over[z] |= (short)(1 << x);
                  }
               }
            }
         }

         return over;
      }

      long hash() {
         long h = PackedChunk.hash(2L, this.count);
         for (short r : this.runs) {
            h = WorldMap.mix(h, r);
         }

         for (int c : this.palette) {
            h = WorldMap.mix(h, c);
         }

         for (int i = 0; this.rock != null && i < 16; i++) {
            h = WorldMap.mix(h, this.rock[i]);
         }

         return h;
      }

      int bytes() {
         return 32 + (this.rock == null ? 0 : 48)
            + (this.runs == NO_RUNS ? 0 : 16 + 256 + 16 + this.runs.length * 2 + 16 + this.palette.length * 4 + (this.over == null ? 0 : 48));
      }
   }

   static int runsSouthOf(Chunk c, int row) {
      int n = 0;
      for (int i = row * 16 + 16; c != null && i < 256; i++) {
         n += c.count[i] & 255;
      }

      return n;
   }

   static int below(Chunk c, int run, int end) {
      run += run < end && (c.runs[run] & 255) == WEED ? 1 : 0;
      int left = run < end && (c.runs[run] & 255) == RISE ? c.runs[run++] >> 8 & 255 : 0;
      for (; run < end && left > 0; run++) {
         left -= c.runs[run] >> 8 & 255;
      }

      return run;
   }

   static int end(Chunk c, int run, int end, int y) {
      if (run == end || c.runs[end - 1] != GAP) {
         return Land.LOWEST;
      }

      int lowest = y;
      for (; run < end; run++) {
         y -= c.runs[run] >> 8 & 255;
         lowest = (c.runs[run] & 255) == GAP ? lowest : y;
      }

      return lowest;
   }

   public final int chunks;
   private final Chunk[] chunk;

   public Sides(int side) {
      this.chunks = side >> 4;
      this.chunk = new Chunk[this.chunks * this.chunks];
   }

   public Chunk chunk(int cx, int cz) {
      return this.chunk[cz * this.chunks + cx];
   }

   public void put(int cx, int cz, Chunk c) {
      this.chunk[cz * this.chunks + cx] = c;
   }

   public long bytes() {
      long n = 16L + this.chunk.length * 4L;
      for (Chunk c : this.chunk) {
         n += c == null ? 0 : c.bytes();
      }

      return n;
   }
}
