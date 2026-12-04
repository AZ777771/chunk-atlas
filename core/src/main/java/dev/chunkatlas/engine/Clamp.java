package dev.chunkatlas.engine;

public final class Clamp {
   private Clamp() {
   }

   public static int clamp(long value, int min, int max) {
      if (min > max) {
         throw new IllegalArgumentException(min + " > " + max);
      }

      return (int)Math.min(max, Math.max(value, min));
   }

   public static long clamp(long value, long min, long max) {
      if (min > max) {
         throw new IllegalArgumentException(min + " > " + max);
      }

      return Math.min(max, Math.max(value, min));
   }

   public static double clamp(double value, double min, double max) {
      if (!(min <= max)) {
         throw new IllegalArgumentException(min + " > " + max);
      }

      return Math.min(max, Math.max(value, min));
   }

   public static float clamp(float value, float min, float max) {
      if (!(min <= max)) {
         throw new IllegalArgumentException(min + " > " + max);
      }

      return Math.min(max, Math.max(value, min));
   }
}
