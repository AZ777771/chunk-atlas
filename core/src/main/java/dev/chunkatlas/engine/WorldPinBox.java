package dev.chunkatlas.engine;

import dev.chunkatlas.engine.TopLayout.Box;

public final class WorldPinBox {
   private static final int PIN_LEFT = -5;
   private static final int PIN_RIGHT = 6;
   private static final int PIN_TOP = -14;
   private static final int LABEL_TOP = 3;
   private static final int LABEL_BOTTOM = 14;

   private WorldPinBox() {
   }

   public static Box of(int x, int y, float scale, int labelW) {
      int left = PIN_LEFT;
      int right = PIN_RIGHT;
      int bottom = 0;
      if (labelW > 0) {
         left = Math.min(left, -labelW / 2 - 2);
         right = Math.max(right, -labelW / 2 + labelW + 3);
         bottom = LABEL_BOTTOM;
      }

      int x0 = x + (int)Math.floor(left * scale);
      int x1 = x + (int)Math.ceil(right * scale);
      int y0 = y + (int)Math.floor(PIN_TOP * scale);
      int y1 = y + (int)Math.ceil(bottom * scale);
      return new Box(x0, y0, x1 - x0, y1 - y0);
   }

   public static boolean shown(Box pin, Box... covered) {
      for (Box c : covered) {
         if (c != null && pin.overlaps(c)) {
            return false;
         }
      }

      return true;
   }
}
