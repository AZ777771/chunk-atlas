package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ColourMathTest {
   private static void assertNear(int expected, int actual) {
      for (int shift = 0; shift <= 16; shift += 8) {
         int a = expected >> shift & 0xFF;
         int b = actual >> shift & 0xFF;
         assertTrue(Math.abs(a - b) <= 1, String.format("%06X became %06X", expected, actual));
      }
   }

   private static int roundTrip(int rgb) {
      double[] hsv = ColourMath.toHsv(rgb);
      return ColourMath.fromHsv(hsv[0], hsv[1], hsv[2]);
   }

   @Test
   void blackWhiteAndGreysComeBackAsTheyWere() {
      assertEquals(0x000000, roundTrip(0x000000));
      assertEquals(0xFFFFFF, roundTrip(0xFFFFFF));
      for (int g = 0; g < 256; g += 5) {
         assertEquals(g * 0x010101, roundTrip(g * 0x010101));
      }
   }

   @Test
   void theSixPrimariesComeBackAsTheyWere() {
      for (int rgb : new int[]{0xFF0000, 0xFFFF00, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF}) {
         assertEquals(rgb, roundTrip(rgb));
      }
   }

   @Test
   void primariesSitAtTheirHues() {
      assertEquals(0.0, ColourMath.toHsv(0xFF0000)[0], 1e-9);
      assertEquals(1.0 / 3.0, ColourMath.toHsv(0x00FF00)[0], 1e-9);
      assertEquals(2.0 / 3.0, ColourMath.toHsv(0x0000FF)[0], 1e-9);
      assertEquals(0.0, ColourMath.toHsv(0x808080)[1], 1e-9);
      assertEquals(1.0, ColourMath.toHsv(0xFF0000)[2], 1e-9);
   }

   @Test
   void aThousandRandomColoursComeBackWithinOne() {
      Random random = new Random(20261127L);
      for (int i = 0; i < 1000; i++) {
         int rgb = random.nextInt(0x1000000);
         assertNear(rgb, roundTrip(rgb));
      }
   }

   @Test
   void hueWrapsAroundAndSaturationAndBrightnessClamp() {
      assertEquals(ColourMath.fromHsv(0.25, 1, 1), ColourMath.fromHsv(1.25, 1, 1));
      assertEquals(0xFFFFFF, ColourMath.fromHsv(0.5, -1, 2));
      assertEquals(0x000000, ColourMath.fromHsv(0.5, 0.5, -1));
   }

   @Test
   void hexReadsSixAndThreeDigitsWithOrWithoutAHash() {
      assertEquals(0x1A2B3C, ColourMath.parseHex("#1A2B3C"));
      assertEquals(0x1A2B3C, ColourMath.parseHex("1a2b3c"));
      assertEquals(0x1A2B3C, ColourMath.parseHex("  #1a2B3c "));
      assertEquals(0xAABBCC, ColourMath.parseHex("#abc"));
      assertEquals(0x00FF00, ColourMath.parseHex("0F0"));
      assertEquals(0x000000, ColourMath.parseHex("#000000"));
   }

   @Test
   void badHexIsRefused() {
      for (String text : new String[]{"", "#", "#12", "#1234", "#12345", "#1234567", "#GGGGGG", "12 456", "##123456", "#-12345", "+12345", "0x1234", null}) {
         assertEquals(ColourMath.INVALID, ColourMath.parseHex(text), String.valueOf(text));
      }
   }

   @Test
   void hexIsHashAndSixCapitalDigits() {
      assertEquals("#000000", ColourMath.hex(0));
      assertEquals("#00FF0A", ColourMath.hex(0x00FF0A));
      assertEquals("#FFFFFF", ColourMath.hex(0xFFFFFFFF));
      assertEquals(0x123456, ColourMath.parseHex(ColourMath.hex(0x123456)));
   }

   @Test
   void theRingStartsAtTheTopAndRunsClockwise() {
      assertEquals(0.0, ColourMath.ringHue(0, -20), 1e-9);
      assertEquals(0.25, ColourMath.ringHue(20, 0), 1e-9);
      assertEquals(0.5, ColourMath.ringHue(0, 20), 1e-9);
      assertEquals(0.75, ColourMath.ringHue(-20, 0), 1e-9);
      assertTrue(ColourMath.ringHue(-0.001, -20) > 0.99);
   }

   @Test
   void hitsOnTheRingItsEdgesTheSquareAndOutsideBoth() {
      double outer = 36;
      double inner = 28;
      int square = 38;
      assertEquals(ColourMath.Part.RING, ColourMath.partAt(36, 0, outer, inner, square));
      assertEquals(ColourMath.Part.RING, ColourMath.partAt(0, -28, outer, inner, square));
      assertEquals(ColourMath.Part.RING, ColourMath.partAt(32, 0, outer, inner, square));
      assertEquals(ColourMath.Part.NONE, ColourMath.partAt(36.01, 0, outer, inner, square));
      assertEquals(ColourMath.Part.NONE, ColourMath.partAt(0, 27.9, outer, inner, square));
      assertEquals(ColourMath.Part.SQUARE, ColourMath.partAt(0, 0, outer, inner, square));
      assertEquals(ColourMath.Part.SQUARE, ColourMath.partAt(-18.9, 18.9, outer, inner, square));
      assertEquals(ColourMath.Part.NONE, ColourMath.partAt(19.1, 0, outer, inner, square));
      assertEquals(ColourMath.Part.NONE, ColourMath.partAt(100, 100, outer, inner, square));
      assertEquals(ColourMath.Part.NONE, ColourMath.partAt(-26, -26, outer, inner, square));
   }

   @Test
   void theSquareMapsCornersAndClampsOutside() {
      double[] topLeft = ColourMath.squareSv(0, 0, 38);
      assertEquals(0.0, topLeft[0], 1e-9);
      assertEquals(1.0, topLeft[1], 1e-9);
      double[] bottomRight = ColourMath.squareSv(37, 37, 38);
      assertEquals(1.0, bottomRight[0], 1e-9);
      assertEquals(0.0, bottomRight[1], 1e-9);
      double[] far = ColourMath.squareSv(500, -500, 38);
      assertEquals(1.0, far[0], 1e-9);
      assertEquals(1.0, far[1], 1e-9);
      double[] middle = ColourMath.squareSv(18.5, 18.5, 38);
      assertEquals(0.5, middle[0], 1e-9);
      assertEquals(0.5, middle[1], 1e-9);
   }
}
