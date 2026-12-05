package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class WeatherTest {
   private static final Weather.On ALL = new Weather.On(true, true, true, true, true, true, true);
   private static final Weather.Now STORM = new Weather.Now(1.0, 1.0, 0L, 1.0);
   private static final int PLAINS = BiomeIndex.of("test:plains");
   private static final int NORTH = BiomeIndex.of("test:north");

   private static BiomeSky sky(boolean skyLight, boolean own, int sea) {
      LookColours look = new LookColours(new LookColours.Dimension(0x112233, LookColours.NONE, LookColours.NONE, LookColours.NONE, LookColours.NONE, 0.0, skyLight, own, -64, sea, CloudSky.HEIGHT), Map.of());
      return new BiomeSky(look, 63, Map.of(PLAINS, new BiomeSky.Biome(true, 0.8F, false, 0, 0.0, 0.0), NORTH, new BiomeSky.Biome(true, 0.0F, false, 0x445566, 0.5, 0.0)));
   }

   private static Weather.Shown shown(Style s, Weather.On on, Weather.Now now, BiomeSky sky, double hour, boolean under, double pixels) {
      return Weather.shown(s, on, now, sky, hour, under, false, pixels);
   }

   @Test
   void fairWeatherByDayShowsNothingOnLand() {
      Style s = Style.shipped("vanilla-game");
      Weather.Shown fair = shown(s, ALL, new Weather.Now(0.0, 0.0, 1234L, 0.0), sky(true, false, 63), 12.0, false, 4.0);
      assertFalse(fair.over(1), "where there is no lava and nothing floats");
      assertEquals(Weather.Shown.NOTHING, shown(s, Weather.On.NOTHING, STORM, sky(true, false, 63), 6.0, false, 2.0), "all off");
      Weather.Shown close = shown(s, Weather.On.NOTHING, STORM, sky(true, false, 63), 6.0, false, 4.0);
      assertFalse(close.any(), "all off, close up");
      assertEquals(0.0, close.flash() + close.dark() + close.puddles(), "all off, close up");
      Style none = s;
      for (Style.Key k : new Style.Key[]{Style.RAIN, Style.SNOWFALL, Style.RAIN_DARK, Style.OVERCAST, Style.GUSTS, Style.PUDDLES, Style.THUNDER, Style.END_FLASH, Style.FOG, Style.LAVA_GLOW, Style.PARTICLES, Style.FIREFLIES}) {
         none = none.with(k, 0.0);
      }

      for (long t = 0L; t < 2000L; t++) {
         assertFalse(shown(none, ALL, new Weather.Now(1.0, 1.0, t, 1.0), sky(false, true, 63), 6.0, false, 4.0).any(), "a look with 0 for all of it");
      }
   }

   @Test
   void eachHasItsSwitch() {
      Style s = Style.shipped("vanilla-game");
      BiomeSky open = sky(true, false, 63);
      Weather.Shown rain = shown(s, new Weather.On(true, false, false, false, false, false, false), STORM, open, 12.0, false, 4.0);
      assertTrue(rain.rain() > 0.0 && rain.snow() > 0.0 && rain.fog() == 0.0 && rain.lightning() == 0.0 && rain.lava() == 0.0 && rain.particles() == 0.0);
      assertTrue(shown(s, new Weather.On(false, false, false, true, false, false, false), STORM, open, 6.0, false, 4.0).fog() > 0.0);
      assertEquals(0.0, shown(s, ALL, new Weather.Now(0.0, 0.0, 0L, 0.0), open, 12.0, false, 4.0).fog(), "no fog by day");
      assertEquals(0.0, shown(s, ALL, STORM, open, 12.0, true, 4.0).rain(), "none under the ground");
      assertTrue(shown(s, ALL, Weather.Now.NOTHING, sky(false, false, 32), 12.0, true, 4.0).fog() > 0.0, "where no sun is, at any hour");
      long light = 0L;
      long bolts = 0L;
      long alone = 0L;
      for (long t = 0L; t < 12000L; t++) {
         Weather.Shown l = shown(s, new Weather.On(false, true, false, false, false, false, false), new Weather.Now(1.0, 1.0, t, 1.0), open, 12.0, false, 4.0);
         light += l.lightning() > 0.0 ? 1 : 0;
         bolts += l.bolt() > 0L ? 1 : 0;
         alone += l.lightning() > 0.0 && l.bolt() == 0L ? 1 : 0;
         assertEquals(0.0, Weather.shown(s, ALL, new Weather.Now(1.0, 1.0, t, 1.0), open, 12.0, false, true, 4.0).lightning(), "who hides flashes");
      }

      assertTrue(light > 200L && light < 600L, "ticks with lightning: " + light);
      assertTrue(bolts > 50L && alone > 50L, "with a bolt: " + bolts + ", and with lightning alone: " + alone);
   }

   @Test
   void cloudsTakeTheSunsLight() {
      BiomeSky open = sky(true, false, 63);
      for (String id : new String[]{"golden", "vanilla-game", "vanilla", "storybook"}) {
         Style s = Style.shipped(id);
         Style painted = LandPictures.lit(s.still(), 0);
         int[] fair = LiveNumbers.still(s, painted, null, true, 12.5, 0.0, 0.0, 0);
         assertArrayEquals(new double[]{0.0, 0.0}, Weather.overcast(s, ALL, new Weather.Now(0.0, 0.0, 0L, 1.0), open, false), "fair");
         assertArrayEquals(new double[]{0.0, 0.0}, Weather.overcast(s.with(Style.OVERCAST, 0.0), ALL, STORM, open, false), "a look with 0 for it");
         assertArrayEquals(new double[]{0.0, 0.0}, Weather.overcast(s, ALL, STORM, open, true), "under the ground");
         assertArrayEquals(new double[]{0.0, 0.0}, Weather.overcast(s, ALL, STORM, sky(false, false, 32), false), "where no sun is");
         assertArrayEquals(fair, LiveNumbers.overcast(fair, 0.0, 0.0), id);
         double before = 1.0;
         for (double[] o : new double[][]{{0.5, 0.0}, {1.0, 0.0}, {1.0, 1.0}}) {
            int[] now = LiveNumbers.overcast(fair, o[0], o[1]);
            double left = brightness(now, fair);
            assertTrue(left < before && left > 0.2, id + " " + left + " after " + before);
            before = left;
            for (int i : new int[]{0, 1, 2, 23, 44, 49, 50, 52, 53, 54, 55}) {
               assertEquals(fair[i], now[i], "shadows fall where they did");
            }

            if (painted.isOwnBare()) {
               assertEquals(fair[47], now[47], "what moonlight does to water");
            }
         }
      }
   }

   private static double brightness(int[] now, int[] fair) {
      double left = LiveNumbers.unpack(now[5]) / LiveNumbers.unpack(fair[5]);
      return LiveNumbers.unpack(now[49]) > 0.5 ? left * (1.0 - LiveNumbers.unpack(now[43]) % 1.0) : left;
   }

   @Test
   void itHasTheGridAndTheColumnsOfTheLight() {
      for (String id : Style.SHIPPED) {
         Style s = Style.shipped(id);
         Style painted = LandPictures.lit(s.still(), 0);
         for (double zoom : new double[]{0.25, 1.0, 4.0}) {
            LiveNumbers.Features f = LiveNumbers.Features.of(s, 192.0, zoom * 2.0, zoom);
            int[] light = LiveNumbers.with(LiveNumbers.still(s, painted, null, true, 12.5, 0.0, 0.0, 0), f, 0.0);
            int[] weather = Weather.of(s, painted, Weather.Shown.NOTHING, null, null, f, 0.0, 1.0, 0.0, 0.0);
            for (int i : new int[]{49, 52, 53}) {
               assertEquals(light[i], weather[i], id + " at " + zoom + ", number " + i);
            }
         }
      }
   }

   @Test
   void theGroundGetsWetAndDriesSlowly() {
      double wet = 0.0;
      for (int i = 0; i < 100; i++) {
         double then = Weather.wet(wet, 1.0, 0.1, false);
         assertTrue(then > wet);
         wet = then;
      }

      assertEquals(0.5, wet, 1.0E-9, "after 10 seconds");
      assertEquals(1.0, Weather.wet(wet, 1.0, 1000.0, false));
      assertEquals(0.5, Weather.wet(wet, 0.5, 5.0, false), "no wetter than the rain makes it");
      assertTrue(Weather.wet(1.0, 0.0, 20.0, false) > 0.8, "still wet");
      assertEquals(0.0, Weather.wet(1.0, 0.0, 1000.0, false));
      Weather.Shown after = shown(Style.shipped("golden"), ALL, new Weather.Now(0.0, 0.0, 0L, 0.5), sky(true, false, 63), 12.0, false, 4.0);
      assertTrue(after.puddles() > 0.0 && after.wet() > 0.0 && after.rain() == 0.0 && after.gusts() == 0.0 && after.over(1), "puddles stay for a while");
   }

   @Test
   void theGroundStaysAsWetAsItIsWhileTheGameIsPaused() {
      assertEquals(0.6, Weather.wet(0.6, 0.0, 1000.0, true), "it doesn't dry");
      assertEquals(0.6, Weather.wet(0.6, 1.0, 1000.0, true), "nor get wetter");
      assertTrue(Weather.wet(0.6, 0.0, 1.0, false) < 0.6);
   }

   @Test
   void itThinsOutFarAway() {
      Style s = Style.shipped("vanilla-game");
      double before = 2.0;
      for (double pixels : new double[]{1.0, 0.7, 0.5, 0.3}) {
         double rain = shown(s, ALL, STORM, sky(true, false, 63), 12.0, false, pixels).rain();
         assertTrue(rain > 0.0 && rain < before, pixels + ": " + rain);
         before = rain;
      }

      Weather.Shown wide = shown(s, ALL, STORM, sky(true, false, 63), 6.0, false, 0.25);
      assertTrue(wide.gusts() > 0.0, "gusts are seen from further away");
      assertTrue(wide.rain() == 0.0 && wide.snow() == 0.0 && wide.fog() == 0.0 && wide.puddles() == 0.0 && wide.bolt() == 0L);
      assertFalse(shown(s, ALL, STORM, sky(true, false, 63), 6.0, false, 0.1).any());
   }

   @Test
   void anEndFlashHasItsTimeAndWay() {
      EndFlash f = EndFlash.at(1500L);
      assertEquals(2L, f.number());
      assertEquals(0.0F, f.strength(1200L + f.offset() - 1L));
      assertEquals(0.0F, f.strength(1200L + f.offset() + f.lasts() + 1L));
      assertEquals(1.0, f.strength(1200L + f.offset() + f.lasts() / 2), 0.01);
      for (long t = 600L; t < 60000L; t += 600L) {
         double[] to = EndFlash.at(t).sun();
         assertEquals(1.0, Math.sqrt(to[0] * to[0] + to[1] * to[1] + to[2] * to[2]), 1.0E-6);
         assertTrue(to[1] >= 0.3 - 1.0E-9);
      }

      double most = 0.0;
      for (long t = 1200L; t < 1800L; t++) {
         most = Math.max(most, shown(Style.shipped("golden"), ALL, new Weather.Now(0.0, 0.0, t, 0.0), sky(true, true, -64), 12.0, false, 0.05).flash());
         assertEquals(0.0, shown(Style.shipped("golden"), ALL, new Weather.Now(0.0, 0.0, t, 0.0), sky(true, false, 63), 12.0, false, 1.0).flash(), "under a sky with a sun");
      }

      assertEquals(Style.shipped("golden").get(Style.END_FLASH), most, 0.01, "however far away");
   }

   @Test
   void squaresAreKeptWithTheNamesOfTheirBiomes() {
      int[] squares = {PLAINS, NORTH | 0x8001 << 16, LiveLand.NO_BIOME, PLAINS};
      LiveLand l = new LiveLand(new int[16], new int[0], 640, 0, new int[2], squares, new int[0]);
      LiveLand read = LiveLand.read(l.write(), 16);
      assertEquals(l, read);
      assertArrayEquals(squares, read.squares);
      assertEquals(-1, LiveLand.biome(read.squares[2]));
      assertEquals(7, sky(true, false, 63).kinds(squares));
      assertEquals(1, sky(true, false, 63).kinds(new int[]{PLAINS, PLAINS}));
      int[] picture = sky(true, false, 63).picture(squares, 2, 0, 0);
      assertEquals(0xFF332211, picture[0], "the fog, red in the lowest byte");
      assertTrue((picture[1] >>> 16) > 300, "snow only far up");
      assertEquals(0x8001 | 1 << 16, picture[4], "lava, and always snow");
      assertEquals(0x80665544, picture[5], "what floats");
      assertEquals(0, picture[7], "nothing falls where the biome isn't known");
   }

   @Test
   void onlyTheBushHasFireflies() {
      assertEquals(Look.FIREFLIES, Look.fireflies("minecraft:firefly_bush"));
      assertEquals(0L, Look.fireflies("minecraft:bush"));
      assertEquals(0L, Look.fireflies("minecraft:azalea"));
   }

   @Test
   void firefliesAreRoundBushesAndNowhereElse() {
      BiomeSky sky = sky(true, false, 63);
      int[] squares = new int[128 * 128];
      java.util.Arrays.fill(squares, PLAINS);
      for (byte b : sky.fireflies(squares, 128, 0, 0)) {
         assertEquals(0, b, "no bush");
      }

      squares[50 * 128 + 40] |= LiveLand.FIREFLIES;
      byte[] many = sky.fireflies(squares, 128, 0, 0);
      for (int i = 0; i < many.length; i++) {
         boolean near = Math.abs(i % 128 - 40) <= 1 && Math.abs(i / 128 - 50) <= 1;
         assertEquals(near, many[i] > 0, i % 128 + ", " + i / 128);
      }

      assertTrue(many[50 * 128 + 40] > many[50 * 128 + 41]);
      assertTrue((sky.kinds(squares) & 8) != 0);
   }

   @Test
   void swampsWithoutBushesHaveAFew() {
      int swamp = BiomeIndex.of("test:swamp");
      LookColours look = new LookColours(new LookColours.Dimension(0x112233, LookColours.NONE, LookColours.NONE, LookColours.NONE, LookColours.NONE, 0.0, true, false, -64, 63, CloudSky.HEIGHT), Map.of());
      BiomeSky sky = new BiomeSky(look, 63, Map.of(PLAINS, new BiomeSky.Biome(true, 0.8F, false, 0, 0.0, 0.0), swamp, new BiomeSky.Biome(true, 0.8F, false, 0, 0.0, 0.45)));
      int[] squares = new int[128 * 128];
      for (int i = 0; i < squares.length; i++) {
         squares[i] = i % 128 < 64 ? swamp : PLAINS;
      }

      byte[] many = sky.fireflies(squares, 128, 3, -2);
      int chunks = 0;
      for (int c = 0; c < 1024; c++) {
         boolean some = false;
         for (int s = 0; s < 16; s++) {
            int x = c % 32 * 4 + s % 4;
            byte b = many[(c / 32 * 4 + s / 4) * 128 + x];
            some |= b >= 48;
            assertTrue(x <= 64 || b == 0, "none over plains");
         }

         chunks += some ? 1 : 0;
      }

      assertTrue(chunks > 512 * 0.35 && chunks < 512 * 0.75, "of 512 chunks of swamp: " + chunks);
      org.junit.jupiter.api.Assertions.assertArrayEquals(many, sky.fireflies(squares, 128, 3, -2), "always the same");
   }

   @Test
   void firefliesAreOutAtNightAndInRainAndCloseUp() {
      BiomeSky open = sky(true, false, 63);
      Style s = Style.shipped("golden");
      Weather.Now fair = new Weather.Now(0.0, 0.0, 0L, 0.0);
      assertEquals(0.0, shown(s, ALL, fair, open, 12.0, false, 4.0).fireflies(), "noon");
      assertEquals(1.0, shown(s, ALL, fair, open, 0.0, false, 4.0).fireflies(), "midnight");
      assertTrue(shown(s, ALL, new Weather.Now(1.0, 0.0, 0L, 1.0), open, 12.0, false, 4.0).fireflies() > 0.0, "noon in rain");
      assertEquals(0.0, shown(s, ALL, fair, open, 0.0, false, 0.5).fireflies(), "from far");
      assertEquals(0.0, shown(s.with(Style.FIREFLIES, 0.0), ALL, fair, open, 0.0, false, 4.0).fireflies(), "a look with 0");
      assertEquals(0.0, shown(s, Weather.On.NOTHING, fair, open, 0.0, false, 4.0).fireflies(), "off");
   }

   @Test
   void theVeilOfGustsIsApartFromTheirDrops() {
      Style s = Style.shipped("golden").with(Style.GUST_VEIL, 0.5);
      Weather.Shown rain = shown(s, ALL, STORM, sky(true, false, 63), 12.0, false, 2.0);
      double[] v = new double[LiveNumbers.MANY];
      int[] n = Weather.of(s, s, rain, sky(true, false, 63), null, LiveNumbers.Features.NONE, 0.0, 1.0, 0.0, 0.0);
      for (int i = 0; i < v.length; i++) {
         v[i] = LiveNumbers.unpack(n[i]);
      }

      assertEquals(s.get(Style.GUSTS), v[24], 1.0E-3);
      assertEquals(rain.gusts() * 0.5, v[25], 1.0E-3);
      assertEquals(rain.rain(), v[8], 1.0E-3);
   }

   private static Weather.Shown storm(long time, boolean hideFlashes) {
      return Weather.shown(Style.shipped("golden"), ALL, new Weather.Now(1.0, 1.0, time, 1.0), sky(true, false, 63), 12.0, false, hideFlashes, 2.0);
   }

   @Test
   void aBoltComesDownFlashesThreeTimesAndGoesOut() {
      int seen = 0;
      for (long t = 1L; t < 16000L; t++) {
         if (storm(t, false).bolt() == 0L || storm(t - 1L, false).bolt() != 0L) {
            continue;
         }

         seen++;
         int flashes = 0;
         double down = 0.0;
         double before = 0.0;
         for (int i = 0; i < 16; i++) {
            Weather.Shown s = storm(t + i, false);
            assertEquals(storm(t, false).bolt(), s.bolt(), "16 ticks of one bolt");
            assertTrue(s.stroke().down() >= down, "it only comes down");
            assertEquals(i < 4, s.stroke().branches());
            down = s.stroke().down();
            if (down < 1.0) {
               assertEquals(0.0, s.lightning() + s.stroke().ground(), "no light before it strikes");
            }

            flashes += s.lightning() > before + 0.2 ? 1 : 0;
            before = s.lightning();
         }

         assertEquals(3, flashes);
         assertEquals(0L, storm(t + 16L, false).bolt());
      }

      assertTrue(seen > 20, "bolts in 100 turns: " + seen);
   }

   @Test
   void whoHidesFlashesSeesOneQuietBolt() {
      int seen = 0;
      for (long t = 1L; t < 16000L; t++) {
         Weather.Shown s = storm(t, true);
         assertEquals(0.0, s.lightning() + s.stroke().ground() + s.stroke().sparks() + s.stroke().shape());
         assertEquals(storm(t, false).bolt(), s.bolt(), "at the same times");
         if (s.bolt() != 0L && s.bolt() == storm(t - 1L, true).bolt()) {
            assertTrue(s.stroke().bright() <= storm(t - 1L, true).stroke().bright(), "it never gets brighter again");
            seen++;
         }
      }

      assertTrue(seen > 300);
   }
}
