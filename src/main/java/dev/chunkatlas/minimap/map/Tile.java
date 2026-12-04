package dev.chunkatlas.minimap.map;

import dev.chunkatlas.engine.Surface;

public final class Tile {
   public static final int SURFACE = Integer.MIN_VALUE;

   public final int cx;
   public final int cz;
   final byte[] spawn = new byte[256];
   Surface columns;
   long like;
   Surface likeOf;
   boolean painted;
   public final int[] pixels = new int[256];
   int[] water;
   int layer = SURFACE;
   long scanned;

   Tile(int cx, int cz) {
      this.cx = cx;
      this.cz = cz;
   }

   public int[] water() {
      return this.water;
   }

   public byte spawn(int i) {
      return this.spawn[i];
   }

   public static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }
}
