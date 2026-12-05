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
               live = LiveNumbers.of(LiveNumbers.at(look, painted.own(), 18.0), null, new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0), 0.0, 0);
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
   void everyLookHasANightButThoseWithTheMapsOwnTops() {
      for (String name : Style.SHIPPED) {
         Style look = Style.shipped(name).flat();
         Style painted = LandPictures.lit(look.still(), 0);
         int[] noon = LiveNumbers.still(look, painted, null, true, 12.5, 0.0, 0.0, 0);
         int[] night = LiveNumbers.still(look, painted, null, true, 0.0, 0.0, 0.0, 0);
         assertEquals(look.get(Style.MAP_TOPS) < 0.5 || look.get(Style.LIVE_LIGHT) > 0.0, !Arrays.equals(noon, night), name);
      }
   }

   @Test
   void aRepeatingPictureSaysHowOftenItWasHalved() {
      int[] all = LiveNumbers.still(Style.shipped("storybook"), LandPictures.lit(Style.shipped("storybook"), 0), null, true, 12.5, 0.0, 0.0, 0);
      assertEquals(0.0, LiveNumbers.unpack(all[LiveNumbers.REPEATS]));
      int[] repeats = LiveNumbers.repeating(all, 2);
      assertEquals(-3.0, LiveNumbers.unpack(repeats[LiveNumbers.REPEATS]));
      repeats[LiveNumbers.REPEATS] = all[LiveNumbers.REPEATS];
      assertArrayEquals(all, repeats);
   }

   @Test
   void waterIsDarkerThanLandAtNightOnly() {
      for (String name : new String[]{"vanilla", "vanilla-game"}) {
         Style look = Style.shipped(name);
         int at = name.equals("vanilla") ? 47 : 20;
         int[] night = LiveNumbers.still(look, LandPictures.lit(look.still(), 0), null, true, 0.0, 0.0, 0.0, 0);
         assertEquals(look.get(Style.NIGHT_WATER), LiveNumbers.unpack(night[at]), 0.001, name);
         assertTrue(look.get(Style.NIGHT_WATER) < 0.6, name);
      }

      Style game = Style.shipped("vanilla-game");
      assertEquals(1.0, LiveNumbers.unpack(LiveNumbers.still(game, LandPictures.lit(game.still(), 0), null, true, 12.0, 0.0, 0.0, 0)[20]), 0.001);
   }

   @Test
   void everyFeatureHasItsOwnNumber() {
      for (String name : Style.OFFERED) {
         Style look = Style.shipped(name);
         assertTrue(look.get(Style.CLOUDS) > 0.0 && look.get(Style.LIVE_WAVES) > 0.0 && look.get(Style.LIVE_SHIMMER) > 0.0 && look.get(Style.LIVE_CLOUDS) > 0.0, name);
         assertTrue(look.get(Style.CLOUD_THROUGH) >= 0.65, name);
         LiveNumbers.Features all = LiveNumbers.Features.of(look, 192.0, 2.0, 2.0);
         assertTrue(all.waves() > 0.0 && all.shimmer() > 0.0, name);
         Style none = look.with(Style.LIVE_WAVES, 0.0).with(Style.SHORE_LINES, 0.0).with(Style.LIVE_SHIMMER, 0.0);
         LiveNumbers.Features off = LiveNumbers.Features.of(none, 192.0, 2.0, 2.0);
         assertEquals(0.0, off.waves() + off.shore() + off.shimmer(), name);
      }

      assertEquals(Style.shipped("vanilla").get(Style.SHORE_LINES), Style.shipped("vanilla-game").get(Style.SHORE_LINES));
      LiveNumbers.Features far = LiveNumbers.Features.of(Style.shipped("vanilla"), 192.0, 0.25, 0.25);
      assertEquals(0.0, far.waves() + far.shore());
   }

   @Test
   void pixelsOfEffectsAreAsBigAsBlocksAndHalfAsBigFromCloseBy() {
      Style look = Style.shipped("vanilla");
      double[][] seen = {{1.0, 0.25, 1.0}, {1.0, 2.0, 1.0}, {1.0, 3.9, 1.0}, {1.0, 4.0, 0.5}, {1.0, 16.0, 0.5}, {2.0, 2.0, 2.0}, {2.0, 8.0, 1.0}, {0.7, 2.0, 0.5}, {0.125, 8.0, 0.125}};
      for (double[] s : seen) {
         LiveNumbers.Features f = LiveNumbers.Features.of(look.with(Style.EFFECT_PIXEL, s[0]), 192.0, s[1] * 2.0, s[1]);
         assertEquals(s[2], f.pixel(), s[0] + " at " + s[1]);
         double packed = LiveNumbers.unpack(LiveNumbers.with(new int[LiveNumbers.MANY], f, 0.0)[53]);
         assertEquals(s[2] * 8.0, Math.floor(packed));
         assertEquals(f.shore(), packed - Math.floor(packed), 0.001);
      }
   }

   @Test
   void effectsFadeWithTheZoom() {
      for (double gui : new double[]{1.0, 2.0, 6.0}) {
         for (String name : Style.OFFERED) {
            Style look = Style.shipped(name).with(Style.SHORE_LINES, 1.0).with(Style.LIVE_WAVES, 1.0);
            double[] had = null;
            for (double z = 0.2; z < 30.0; z *= 1.002) {
               double[] now = effects(look, z, z / gui);
               for (int i = 0; had != null && i < now.length; i++) {
                  assertEquals(had[i], now[i], 0.03, name + ", gui " + gui + ", number " + i + " at " + z);
               }

               had = now;
            }
         }
      }
   }

   private static double[] effects(Style look, double z, double zoom) {
      LiveNumbers.Features f = LiveNumbers.Features.of(look, 192.0, z, zoom);
      int[] n = LiveNumbers.with(new int[LiveNumbers.MANY], f, 0.0);
      double next = Math.floor(LiveNumbers.unpack(n[54])) / 1000.0;
      double size = Math.floor(LiveNumbers.unpack(n[53])) / 8.0;
      double shows = Math.floor(LiveNumbers.unpack(n[52])) * 0.5;
      while (shows > size) {
         size *= 2.0;
      }

      double shore = LiveNumbers.unpack(n[53]);
      return new double[]{f.waves(), shore - Math.floor(shore), LiveNumbers.Features.moves(z), Math.log(size) / Math.log(2.0) + next};
   }

   @Test
   void closeInNothingIsFaded() {
      Style look = Style.shipped("default");
      for (double z = 2.0; z < 20.0; z += 0.5) {
         LiveNumbers.Features f = LiveNumbers.Features.of(look, 192.0, z, z / 6.0);
         assertEquals(look.get(Style.LIVE_WAVES), f.waves());
         assertEquals(look.get(Style.SHORE_LINES), f.shore());
         assertEquals(0.0, f.next());
         assertEquals(1.0, LiveNumbers.Features.moves(z));
         double packed = LiveNumbers.unpack(LiveNumbers.with(new int[LiveNumbers.MANY], f, 0.0)[54]);
         assertEquals(f.shimmer(), (packed - Math.floor(packed)) * 4.0, 0.001);
      }
   }

   @Test
   void viewsHaveNoLight() {
      assertFalse(LandPictures.lit(Style.shipped("storybook"), TileRenderer.BIOMES).isBare());
   }
}
