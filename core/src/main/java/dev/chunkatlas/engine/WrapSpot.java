package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.List;

public final class WrapSpot {
   public static final byte AIR = 0;
   public static final byte SOLID = 1;
   public static final byte WATER = 2;
   public static final byte DEADLY = 3;
   public static final int SEARCH = 8;

   private WrapSpot() {
   }

   public static int stand(byte[] column, int y, boolean keepIfOpen, boolean nearest, int top) {
      int limit = Math.min(top, column.length);
      if (keepIfOpen && y > 0 && y + 1 < limit && column[y] == AIR && column[y + 1] == AIR && column[y - 1] != DEADLY) {
         return y;
      }

      int best = -1;
      for (int f = limit - 2; f >= 1; f--) {
         if (column[f] == AIR && column[f + 1] == AIR && (column[f - 1] == SOLID || column[f - 1] == WATER)) {
            if (!nearest) {
               return f;
            }

            if (best < 0 || Math.abs(f - y) < Math.abs(best - y)) {
               best = f;
            }
         }
      }

      return best;
   }

   public static int[][] offsets(int max) {
      List<int[]> out = new ArrayList<>();
      for (int dx = -max; dx <= max; dx++) {
         for (int dz = -max; dz <= max; dz++) {
            out.add(new int[]{dx, dz});
         }
      }

      out.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
      return out.toArray(new int[0][]);
   }
}
