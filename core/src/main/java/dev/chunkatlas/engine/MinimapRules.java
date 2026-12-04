package dev.chunkatlas.engine;

public final class MinimapRules {
   public enum Screen { NONE, CHAT, OTHER }

   public enum Corner {
      TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;

      public static Corner of(boolean right, boolean bottom) {
         return bottom ? (right ? BOTTOM_RIGHT : BOTTOM_LEFT) : (right ? TOP_RIGHT : TOP_LEFT);
      }

      boolean top() {
         return this == TOP_LEFT || this == TOP_RIGHT;
      }
   }

   private static final int EFFECT_STEP = 26;
   private static final int BOSS_STEP = 19;
   private static final int BOSS_FIRST_END = 17;
   private static final int GAP = 2;

   private MinimapRules() {
   }

   public static int enlargedOut(boolean hasSaved, int saved, Boolean oldTick) {
      if (!hasSaved) {
         return Boolean.TRUE.equals(oldTick) ? FULLY_OUT : 1;
      }

      return saved == 2 || saved == 4 || saved == FULLY_OUT ? saved : 1;
   }

   public static final int FULLY_OUT = 0;

   public static double enlargedScale(double scale, int out, double min) {
      if (out == FULLY_OUT) {
         return min;
      }

      return out > 1 ? Math.max(min, scale / out) : scale;
   }

   public static boolean shown(boolean hideScreen, boolean hideDebug, boolean hideChat, Screen screen, boolean debugOpen, boolean needsItem, boolean hasItem) {
      if (hideScreen && screen == Screen.OTHER || hideChat && screen == Screen.CHAT || hideDebug && debugOpen) {
         return false;
      }

      return !needsItem || hasItem;
   }

   public static int bossBarsDrawn(int bossBars, int screenH) {
      int drawn = 0;
      int y = BOSS_FIRST_END - 5;
      while (drawn < bossBars) {
         drawn++;
         y += BOSS_STEP;
         if (y >= screenH / 3) {
            break;
         }
      }

      return drawn;
   }

   public static int shift(int top, int effectRows, int bossBars, Corner corner) {
      if (!corner.top()) {
         return 0;
      }

      int bottom = 0;
      if (corner == Corner.TOP_RIGHT && effectRows > 0) {
         bottom = effectRows * EFFECT_STEP - 1;
      }

      if (bossBars > 0) {
         bottom = Math.max(bottom, BOSS_FIRST_END + (bossBars - 1) * BOSS_STEP);
      }

      return bottom == 0 ? 0 : Math.max(0, bottom + GAP - top);
   }
}
