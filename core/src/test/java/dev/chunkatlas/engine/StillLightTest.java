package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class StillLightTest {
   @Test
   void itIsTheLiveLightStandingStill() {
      for (String name : Style.SHIPPED) {
         for (Style look : new Style[]{Style.shipped(name), Style.shipped(name).flat()}) {
            Style painted = LandPictures.lit(look.still(), 0);
            assertTrue(painted.isBare(), name);
            int[] still = LiveNumbers.still(look, painted, null, true, 18.0, 0.0, 0.0, 0);
            int[] live;
            if (painted.isOwnBare()) {
               live = LiveNumbers.of(painted.own(), null, new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0), 0.0, 0);
            } else {
               double[] light = look.light(18.0);
               light[Hours.CLOUDS.at()] = 0.0;
               light[Hours.CLOUD_SHADOWS.at()] = 0.0;
               live = LiveNumbers.of(look, light, look.light(18.0), true, look.get(Style.LEAN), new LiveNumbers.Moving(0.0, look.get(Style.LIVE_WATER), 0.0, 0.0));
            }

            assertArrayEquals(live, still, name);
         }
      }
   }

   @Test
   void onlyLooksWithHoursChangeWithThem() {
      for (String name : Style.SHIPPED) {
         Style look = Style.shipped(name).flat();
         Style painted = LandPictures.lit(look.still(), 0);
         int[] noon = LiveNumbers.still(look, painted, null, true, 12.5, 0.0, 0.0, 0);
         int[] night = LiveNumbers.still(look, painted, null, true, 0.0, 0.0, 0.0, 0);
         assertEquals(name.equals("golden") || name.equals("vanilla-game"), !Arrays.equals(noon, night), name);
      }
   }

   @Test
   void aPartSaysHowBigItIsAndWhere() {
      int[] all = LiveNumbers.still(Style.shipped("storybook"), LandPictures.lit(Style.shipped("storybook"), 0), null, true, 12.5, 0.0, 0.0, 0);
      assertEquals(0.0, LiveNumbers.unpack(all[LiveNumbers.MANY - 1]));
      int[] part = LiveNumbers.part(all, -512 - 32, 1024 + 480, 128);
      assertEquals(4 * 256 + 15 * 16 + 15, LiveNumbers.unpack(part[LiveNumbers.MANY - 1]));
      assertArrayEquals(Arrays.copyOf(all, LiveNumbers.MANY - 1), Arrays.copyOf(part, LiveNumbers.MANY - 1));
   }

   @Test
   void viewsHaveNoLight() {
      assertFalse(LandPictures.lit(Style.shipped("storybook"), TileRenderer.BIOMES).isBare());
   }
}
