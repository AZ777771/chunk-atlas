package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ExploredRects {
   private static final int SIDE = 32;

   private ExploredRects() {
   }

   public static int[][] covering(long[] bits) {
      return rects(bits, true);
   }

   public static int[][] complement(long[] bits) {
      return rects(bits, false);
   }

   public static long[] dimmed(long[] saved, long[] live, long[] explored) {
      long[] out = new long[ChunkSelection.WORDS];
      long any = 0L;
      for (int w = 0; w < out.length; w++) {
         long drawn = (saved == null ? 0L : saved[w]) | (live == null ? 0L : live[w]);
         out[w] = drawn & (explored == null ? -1L : ~explored[w]);
         any |= out[w];
      }

      return any == 0L ? null : out;
   }

   public static int chunks(int[][] rects) {
      int n = 0;
      for (int[] r : rects) {
         n += r[2] * r[3];
      }

      return n;
   }

   private static int[][] rects(long[] bits, boolean wanted) {
      List<int[]> out = new ArrayList<>();
      Map<Integer, int[]> open = new HashMap<>();
      for (int z = 0; z < SIDE; z++) {
         Map<Integer, int[]> next = new HashMap<>();
         int x = 0;
         while (x < SIDE) {
            if (bit(bits, x, z) != wanted) {
               x++;
               continue;
            }

            int start = x;
            while (x < SIDE && bit(bits, x, z) == wanted) {
               x++;
            }

            int key = start << 8 | x - start;
            int[] above = open.get(key);
            if (above == null) {
               above = new int[]{start, z, x - start, 0};
               out.add(above);
            }

            above[3]++;
            next.put(key, above);
         }

         open = next;
      }

      return out.toArray(new int[0][]);
   }

   private static boolean bit(long[] bits, int x, int z) {
      int i = ChunkSelection.index(x, z);
      return bits != null && (bits[i >> 6] & 1L << (i & 63)) != 0L;
   }
}
