package dev.chunkatlas.engine;

import java.util.Arrays;

final class PackedChunk {
   private static final int KINDS = 6;
   private static final int BIOME = 4;
   private static final int[] ZERO = {0};

   private final int[][] values = new int[KINDS][];
   private final byte[][] at = new byte[KINDS][];

   private PackedChunk() {
   }

   static PackedChunk of(Surface s) {
      PackedChunk c = new PackedChunk();
      int[] values = new int[256];
      byte[] at = new byte[256];
      boolean any = false;
      for (int kind = 0; kind < KINDS; kind++) {
         int n = 0;
         int last = 0;
         for (int i = 0; i < 256; i++) {
            int v = get(s, kind, i);
            if (n == 0 || values[last] != v) {
               last = 0;
               while (last < n && values[last] != v) {
                  last++;
               }

               if (last == n) {
                  values[n++] = v;
               }
            }

            at[i] = (byte)last;
         }

         c.values[kind] = n == 1 && values[0] == 0 ? ZERO : Arrays.copyOf(values, n);
         if (n > 16) {
            c.at[kind] = at.clone();
         } else if (n > 1) {
            byte[] half = new byte[128];
            for (int i = 0; i < 256; i++) {
               half[i >> 1] |= (byte)(at[i] << (i & 1) * 4);
            }

            c.at[kind] = half;
         }

         any |= n > 1 || values[0] != (kind == BIOME ? -1 : 0);
      }

      return any ? c : null;
   }

   void to(Surface s) {
      for (int kind = 0; kind < KINDS; kind++) {
         int[] v = this.values[kind];
         byte[] a = this.at[kind];
         for (int i = 0; i < 256; i++) {
            set(s, kind, i, a == null ? v[0] : a.length == 256 ? v[a[i] & 255] : v[a[i >> 1] >> (i & 1) * 4 & 15]);
         }
      }
   }

   private static int get(Surface s, int kind, int i) {
      return switch (kind) {
         case 0 -> s.top[i];
         case 1 -> s.cover[i];
         case 2 -> s.height[i];
         case 3 -> s.depth[i];
         case BIOME -> s.biome[i];
         default -> s.light[i];
      };
   }

   private static void set(Surface s, int kind, int i, int v) {
      switch (kind) {
         case 0 -> s.top[i] = v;
         case 1 -> s.cover[i] = v;
         case 2 -> s.height[i] = (short)v;
         case 3 -> s.depth[i] = (byte)v;
         case BIOME -> s.biome[i] = (short)v;
         default -> s.light[i] = (byte)v;
      }
   }

   long hash() {
      long h = 1L;
      for (int kind = 0; kind < KINDS; kind++) {
         for (int v : this.values[kind]) {
            String biome = kind == BIOME ? BiomeIndex.name(v) : null;
            h = WorldMap.mix(h, biome == null ? v : biome.hashCode());
         }

         h = hash(h, this.at[kind]);
      }

      return h;
   }

   static long hash(long h, byte[] a) {
      for (int i = 0; a != null && i < a.length; i += 8) {
         h = WorldMap.mix(h, (long)LONGS.get(a, i));
      }

      return h;
   }

   private static final java.lang.invoke.VarHandle LONGS = java.lang.invoke.MethodHandles.byteArrayViewVarHandle(long[].class, java.nio.ByteOrder.LITTLE_ENDIAN);

   int bytes() {
      int n = 24 + 2 * (16 + KINDS * 4);
      for (int kind = 0; kind < KINDS; kind++) {
         n += (this.values[kind] == ZERO ? 0 : 16 + (this.values[kind].length + 1 & -2) * 4) + (this.at[kind] == null ? 0 : 16 + this.at[kind].length);
      }

      return n;
   }
}
