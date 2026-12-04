package dev.chunkatlas.engine;

import java.util.function.IntPredicate;

public final class CaveRule {
   public static final int ROOF = 8;
   public static final int NETHER_ROOF = 40;
   public static final int SLICE = -1;

   public static final int NO_SURFACE = Integer.MIN_VALUE;
   public static final int SLACK = 48;

   private CaveRule() {
   }

   public static int roof(String dimension, boolean slice) {
      return slice ? SLICE : "minecraft:the_nether".equals(dimension) ? NETHER_ROOF : ROOF;
   }

   public static int view(int y, int roof) {
      return y * 64 + Math.max(SLICE, Math.min(62, roof)) + 1;
   }

   public static int viewY(int view) {
      return Math.floorDiv(view, 64);
   }

   public static int viewRoof(int view) {
      return Math.floorMod(view, 64) - 1;
   }

   public record Floor(int y, boolean surface) {
      public static final Floor NONE = new Floor(Integer.MIN_VALUE, false);

      public boolean none() {
         return this.y == Integer.MIN_VALUE;
      }
   }

   public static Floor find(IntPredicate solid, int y, int roof, int step, int drop, int minY, int surfaceY) {
      boolean known = surfaceY != NO_SURFACE;
      int near = known ? surfaceY - 2 * step : Integer.MAX_VALUE;
      boolean rock = solid.test(y);
      int at = y;
      int stop = Math.max(minY + 1, y - drop);
      if (rock && roof < 0) {
         return new Floor(y, y >= near);
      }

      if (rock) {
         for (int k = 0; rock && k < roof / step; k++) {
            at -= step;
            rock = solid.test(at);
         }

         if (rock) {
            return Floor.NONE;
         }

         stop = Math.max(minY + 1, at - drop);
      } else if (known && y > surfaceY + SLACK) {
         int low = surfaceY + SLACK;
         int to = y - (y - low + step - 1) / step * step;
         if (!solid.test(to)) {
            at = to;
            stop = Math.max(minY + 1, Math.min(at - drop, surfaceY - SLACK));
         }
      }

      while (at > stop && !solid.test(at - step)) {
         at -= step;
      }

      if (at <= stop) {
         return Floor.NONE;
      }

      int floor = at - step;
      return new Floor(floor, floor >= near);
   }
}
