package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class VanillaLookTest {
   @Test
   void nothingButShadeChangesColours() {
      Style s = Style.shipped("vanilla");
      for (Style.Key k : new Style.Key[]{Style.SUN_LIGHT, Style.SATURATION, Style.BRIGHTNESS, Style.PLANT_SATURATION, Style.PLANT_BRIGHTNESS, Style.LEAF_LIGHT, Style.WATER_LIGHT, Style.PLAIN_WATER, Style.UNDER}) {
         assertEquals(1.0, s.get(k), k.name);
      }

      for (Style.Key k : new Style.Key[]{Style.CONTRAST, Style.GRASS, Style.LEAVES, Style.GRAIN, Style.RELIEF, Style.SNOW, Style.EDGES, Style.INK, Style.HAZE_USUAL}) {
         assertEquals(0.0, s.get(k), k.name);
      }

      assertEquals(0xFFFFFF, s.rgb(Style.SUN_COLOUR));
      assertEquals(0.8, s.get(Style.WALLS) * s.get(Style.SUN_WALLS), 1.0E-9);
   }
}
