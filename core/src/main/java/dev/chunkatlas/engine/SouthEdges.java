package dev.chunkatlas.engine;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SouthEdges {
   private static final int MOST = 16384;

   public record Result(Sides.Chunk sides, boolean south, boolean northAgain, boolean westAgain) {
   }

   private record Entry(short[] south, short[] north, short[] east, short[] west) {
   }

   private final boolean corner;

   public SouthEdges() {
      this(false);
   }

   private SouthEdges(boolean corner) {
      this.corner = corner;
   }

   public static SouthEdges corner() {
      return new SouthEdges(true);
   }

   private final Map<Long, Entry> read = new LinkedHashMap<>();
   private String dimension;

   private static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   public synchronized void use(String dimension) {
      if (!dimension.equals(this.dimension)) {
         this.read.clear();
         this.dimension = dimension;
      }
   }

   public synchronized void clear() {
      this.read.clear();
      this.dimension = null;
   }

   public synchronized boolean known(int cx, int cz) {
      return this.read.containsKey(key(cx, cz));
   }

   public Result read(ChunkDecoder d, int cx, int cz, Surface s, int[] clearY, ChunkDecoder.Blocks blocks, int floor, int tall) {
      short[] south;
      short[] east;
      synchronized (this) {
         Entry below = this.read.get(key(cx, cz + 1));
         south = below == null ? null : below.north;
         Entry beside = this.corner ? this.read.get(key(cx + 1, cz)) : null;
         east = beside == null ? null : beside.west;
      }

      d.corner = this.corner;
      d.openSouth = south;
      d.openEast = east;
      Sides.Chunk sides;
      try {
         sides = d.sides(s, clearY, blocks, floor, tall);
      } finally {
         d.openSouth = null;
         d.openEast = null;
         d.corner = false;
      }

      short[] north = d.openNorth.clone();
      short[] west = this.corner ? d.openWest : null;
      synchronized (this) {
         long k = key(cx, cz);
         this.read.remove(k);
         this.read.put(k, new Entry(south, north, east, west));
         if (this.read.size() > MOST) {
            this.read.remove(this.read.keySet().iterator().next());
         }

         Entry above = this.read.get(key(cx, cz - 1));
         Entry before = this.corner ? this.read.get(key(cx - 1, cz)) : null;
         return new Result(sides, south != null && (east != null || !this.corner), above != null && !Arrays.equals(above.south, north),
            before != null && !Arrays.equals(before.east, west));
      }
   }
}
