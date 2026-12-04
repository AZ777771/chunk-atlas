package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CloseUpPlan {
   private CloseUpPlan() {
   }

   public static boolean on(boolean features, boolean biomesShown, double zoom, double guiScale) {
      return features && biomesShown && zoom * guiScale >= 2.0;
   }

   public static int[] chunkView(double cx, double cz, double halfW, double halfH) {
      return new int[]{
         Math.floorDiv((int)Math.floor(cx - halfW), 16), Math.floorDiv((int)Math.floor(cz - halfH), 16),
         Math.floorDiv((int)Math.floor(cx + halfW), 16), Math.floorDiv((int)Math.floor(cz + halfH), 16),
         Math.floorDiv((int)Math.floor(cx), 16), Math.floorDiv((int)Math.floor(cz), 16)
      };
   }

   public static String key(long seed, String dimension, boolean features, int look, String style, boolean biomes, int settings) {
      return seed + "|" + dimension + "|" + features + "|" + look + "|" + style + "|" + biomes + "|" + settings;
   }

   public static List<int[]> nearestFirst(int[] view, double mx, double mz) {
      List<int[]> order = new ArrayList<>();
      for (int rz = view[1]; rz <= view[3]; rz++) {
         for (int rx = view[0]; rx <= view[2]; rx++) {
            order.add(new int[]{rx, rz});
         }
      }

      order.sort(Comparator.comparingDouble(a -> (a[0] + 0.5 - mx) * (a[0] + 0.5 - mx) + (a[1] + 0.5 - mz) * (a[1] + 0.5 - mz)));
      return order;
   }
}
