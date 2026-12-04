package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GuiDepthTest {
   private static final int LAYERS_USED = 4;

   @Test
   void screensStayUnderToastsWithRoomToSpare() {
      assertTrue(GuiDepth.screenTop(LAYERS_USED) < GuiDepth.TOAST / 2.0F);
      assertTrue(GuiDepth.screenTop(GuiDepth.MAX_LAYERS) < GuiDepth.TOAST);
   }

   @Test
   void hudStaysUnderToasts() {
      assertTrue(GuiDepth.hudTop(GuiDepth.HUD_UNDER_CHAT) < GuiDepth.TOAST - GuiDepth.LAYER);
      assertTrue(GuiDepth.HUD_UNDER_CROSSHAIR < GuiDepth.HUD_UNDER_CHAT);
   }

   @Test
   void moreLayersReachHigher() {
      assertTrue(GuiDepth.screenTop(5) > GuiDepth.screenTop(4));
      assertEquals(GuiDepth.screenTop(1) + GuiDepth.LAYER * GuiDepth.SCREEN_SCALE, GuiDepth.screenTop(2), 0.001F);
   }
}
