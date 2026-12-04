package dev.chunkatlas.engine;

public final class MinimapMatch {
   private MinimapMatch() {
   }

   public static boolean chunkLines(int gridMode) {
      return gridMode == 1 || gridMode == 3;
   }

   public static boolean layer(boolean linked, boolean own, boolean full) {
      return linked ? full : own;
   }

   public static int flipChunkLines(int gridMode) {
      return gridMode ^ 1;
   }

   public static String allowedView(String saved, boolean server) {
      return server || saved == null ? "TERRAIN" : saved;
   }

   public static int key(boolean on, ChunkHeat.Kind view, double[] range, boolean lines, boolean slime, boolean spawnable) {
      if (!on) {
         return 0;
      }

      int h = 1;
      h = h * 31 + (view == null ? 0 : view.ordinal() + 1);
      if (range != null) {
         h = h * 31 + Double.hashCode(range[0]);
         h = h * 31 + Double.hashCode(range[1]);
      }

      return ((h * 31 + (lines ? 1 : 0)) * 31 + (slime ? 1 : 0)) * 31 + (spawnable ? 1 : 0) + 1;
   }
}
