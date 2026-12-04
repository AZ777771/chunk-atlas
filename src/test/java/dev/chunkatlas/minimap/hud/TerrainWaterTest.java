package dev.chunkatlas.minimap.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TerrainWaterTest {
   @Test
   void movingWaterIsOnlyDrawnOverTheLandWhenTheMapIsOpaque() {
      assertTrue(Terrain.overlays(0xFFFFFFFF));
      assertFalse(Terrain.overlays(0x80FFFFFF));
      assertFalse(Terrain.overlays(0x33FFFFFF));
   }
}
