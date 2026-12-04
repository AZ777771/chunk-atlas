package dev.chunkatlas.engine;

public final class GuiDepth {
   public static final float TOAST = 800.0F;
   public static final float TOOLTIP = 400.0F;
   public static final float LAYER = 100.0F;
   public static final float TEXT = 50.0F;
   public static final float ITEM = 150.0F;
   public static final int MAX_LAYERS = 8;
   public static final float SCREEN_SCALE = 0.25F;
   public static final float HUD_UNDER_CROSSHAIR = 100.0F;
   public static final float HUD_UNDER_CHAT = 250.0F;

   private GuiDepth() {
   }

   public static float screenTop(int layers) {
      return SCREEN_SCALE * ((layers + 1) * LAYER + TOOLTIP + ITEM);
   }

   public static float hudTop(float base) {
      return base + ITEM;
   }
}
