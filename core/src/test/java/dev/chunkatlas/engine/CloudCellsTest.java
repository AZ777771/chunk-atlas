package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CloudCellsTest {
   private static final int SIDE = CloudSky.SIDE;

   private static int grey(int[] cells, int x, int y) {
      assertEquals(0xFF000000 | (cells[y * SIDE * 2 + x] & 255) * 0x010101, cells[y * SIDE * 2 + x]);
      return cells[y * SIDE * 2 + x] & 255;
   }

   @Test
   void aCellIsACloudWhereThePictureHasOne() {
      int[] picture = new int[SIDE * SIDE];
      for (int i = 0; i < picture.length; i++) {
         picture[i] = i % 5 == 0 ? 0xFFFFFFFF : i % 5 == 1 ? 0x09FFFFFF : 0;
      }

      int[] cells = CloudSky.cells(picture, SIDE, SIDE);
      for (int y = 0; y < SIDE; y += 3) {
         for (int x = 0; x < SIDE; x++) {
            assertEquals((y * SIDE + x) % 5 == 0 ? 255 : 0, grey(cells, x, y));
         }
      }
   }

   @Test
   void aPackMayHaveOneOfAnotherSize() {
      for (int[] size : new int[][]{{512, 512}, {128, 64}}) {
         int[] picture = new int[size[0] * size[1]];
         for (int i = 0; i < picture.length; i++) {
            picture[i] = i % size[0] < size[0] / 2 ? 0xFFFFFFFF : 0;
         }

         int[] cells = CloudSky.cells(picture, size[0], size[1]);
         for (int x = 0; x < SIDE; x++) {
            assertEquals(x < SIDE / 2 ? 255 : 0, grey(cells, x, 77));
         }
      }
   }

   @Test
   void fromFarOffACellIsAsGreyAsThoseItStandsFor() {
      int[] picture = new int[SIDE * SIDE];
      picture[0] = picture[1] = picture[SIDE] = 0xFFFFFFFF;
      int[] cells = CloudSky.cells(picture, SIDE, SIDE);
      assertEquals(191, grey(cells, SIDE, 0));
      assertEquals(0, grey(cells, SIDE + 1, 0));
      assertEquals(48, grey(cells, SIDE, SIDE / 2));
      assertEquals(12, grey(cells, SIDE, SIDE / 2 + SIDE / 4));
   }

   @Test
   void theSheetHasThemUnderTheNumbersAndThePatterns() {
      int[] picture = new int[SIDE * SIDE];
      picture[3] = 0xFFFFFFFF;
      int[] sheet = CloudSky.sheet(CloudSky.cells(picture, SIDE, SIDE));
      assertEquals(CloudSky.WIDE * CloudSky.ROWS, sheet.length);
      assertEquals(-1, sheet[CloudSky.WIDE * 513 + 3]);
      assertEquals(sheet.length, CloudSky.sheet(null).length);
   }

   @Test
   void theyDriftAsFastAsTheGamesAndComeRoundWithoutAJump() {
      assertEquals(0.0, CloudSky.went(0.0));
      assertEquals(60.0, CloudSky.went(100.0));
      double wide = SIDE * 12.0;
      for (double at : new double[]{wide / 0.6, 8192.0, 100_000.0}) {
         double step = CloudSky.went(at + 0.5) - CloudSky.went(at - 0.5);
         assertEquals(0.6, Math.floorMod((long)Math.round(step * 4.0), (long)wide * 4L) / 4.0, 0.26);
      }
   }

   @Test
   void theyAreAsHighAsTheDimensionSays() {
      for (double high : new double[]{192.0, 64.5, 300.0}) {
         LookColours.Dimension d = new LookColours.Dimension(1, 2, 3, 4, 5, 0.0, true, false, -64, 63, high);
         LookColours kept = LookColours.read(new LookColours(d, java.util.Map.of()).write());
         assertEquals(high, kept.clouds);
         for (String name : Style.OFFERED) {
            int[] n = LiveNumbers.with(new int[LiveNumbers.MANY], LiveNumbers.Features.of(Style.shipped(name), kept.clouds, 2.0, 2.0), 100.0);
            assertEquals(high, LiveNumbers.unpack(n[55]));
            assertEquals(60.0, LiveNumbers.unpack(n[19]));
         }
      }

      LookColours.Dimension none = new LookColours.Dimension(1, 2, 3, 4, 5, 0.0, false, false, 0, 31, Double.NaN);
      assertTrue(Double.isNaN(LookColours.read(new LookColours(none, java.util.Map.of()).write()).clouds));
   }

   @Test
   void oldColoursAreStillRead() {
      LookColours.Dimension d = new LookColours.Dimension(1, 2, 3, 4, 5, 48.0, true, false, -64, 63, 250.0);
      LookColours now = new LookColours(d, java.util.Map.of());
      byte[] all = now.write();
      LookColours old = LookColours.read(java.util.Arrays.copyOfRange(all, 12, all.length));
      assertEquals(CloudSky.HEIGHT, old.clouds);
      assertArrayEquals(java.util.Arrays.copyOfRange(all, 12, all.length), java.util.Arrays.copyOfRange(old.write(), 12, all.length));
      assertEquals(now.id(), old.id(), "no picture has clouds");
   }
}
