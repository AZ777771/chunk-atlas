package dev.chunkatlas.minimap;

public final class Colours {
   private Colours() {
   }

   public static int blend(int under, int over) {
      int a = over >>> 24;
      if (a == 0) {
         return under;
      }

      int na = 255 - a;
      int r = ((over >> 16 & 0xFF) * a + (under >> 16 & 0xFF) * na) / 255;
      int g = ((over >> 8 & 0xFF) * a + (under >> 8 & 0xFF) * na) / 255;
      int b = ((over & 0xFF) * a + (under & 0xFF) * na) / 255;
      return 0xFF000000 | r << 16 | g << 8 | b;
   }
}
