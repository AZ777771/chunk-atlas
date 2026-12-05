package dev.chunkatlas.engine;

public final class ScreenGrid {
   private ScreenGrid() {
   }

   public static int at(double gui, double scale) {
      return (int)Math.floor(gui * scale + 0.5);
   }

   public static float rest(double gui, int whole, double scale) {
      return (float)(at(gui, scale) / scale - whole);
   }
}
