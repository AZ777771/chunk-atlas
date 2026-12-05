package dev.chunkatlas.engine;

public final class PictureLevels {
   public static final int LAST = 4;
   private static final double SMALLEST = 0.75;
   private static final double STAYS = 0.95;

   private PictureLevels() {
   }

   public static int level(double blockPixels, boolean finer, int last) {
      int level = finer ? -1 : 0;
      while (level < LAST && pixel(blockPixels, level) < (level == last ? STAYS : 1.0 - 1.0E-6) * (level == LAST - 1 ? SMALLEST : 1.0)) {
         level++;
      }

      return level;
   }

   private static double pixel(double blockPixels, int level) {
      return blockPixels * Math.pow(2.0, level);
   }

   public static boolean better(int made, int shown, int wanted) {
      return made == shown || Math.abs(made - wanted) < Math.abs(shown - wanted);
   }
}
