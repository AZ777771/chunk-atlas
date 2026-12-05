package dev.chunkatlas.minimap.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.chunkatlas.minimap.Colours;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LayersTest {
   @Test
   void layersAreOneColourOverTheLand() {
      Random r = new Random(3L);
      for (int n = 0; n < 2000; n++) {
         int land = 0xFF000000 | r.nextInt(1 << 24);
         int a = r.nextInt();
         int b = r.nextInt();
         int one = Colours.blend(Colours.blend(land, a), b);
         int together = Colours.blend(land, Terrain.over(Terrain.over(0, a), b));
         for (int k = 0; k < 24; k += 8) {
            assertEquals(one >> k & 255, together >> k & 255, 3.0);
         }
      }

      assertEquals(0, Terrain.over(0, 0));
      assertEquals(0x80123456, Terrain.over(0, 0x80123456));
      assertEquals(0x80123456, Terrain.over(0x80123456, 0));
   }
}
