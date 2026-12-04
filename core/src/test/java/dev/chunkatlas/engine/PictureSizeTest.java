package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PictureSizeTest {
   @Test
   void oneBlockAPixelIsTheAreaItself() {
      PictureSize s = PictureSize.of(0, 0, 1024, 512, 1);
      assertEquals(1024, s.width());
      assertEquals(512, s.height());
      assertTrue(s.fits());
   }

   @Test
   void startIsMovedBackToAWholePixel() {
      PictureSize s = PictureSize.of(-5, 3, 11, 20, 4);
      assertEquals(-8, s.x0());
      assertEquals(0, s.z0());
      assertEquals(5, s.width());
      assertEquals(5, s.height());
   }

   @Test
   void limitIsFourThousandAndNinetySixASide() {
      assertTrue(PictureSize.of(0, 0, 4096, 4096, 1).fits());
      assertFalse(PictureSize.of(0, 0, 4097, 10, 1).fits());
      assertFalse(PictureSize.of(0, 0, 10, 4097, 1).fits());
      assertTrue(PictureSize.of(0, 0, 8192, 8192, 2).fits());
   }

   @Test
   void autoPicksTheFinestScaleThatFits() {
      assertEquals(1, PictureSize.blocksPerPixel(0, 1024, 1024, 1.0));
      assertEquals(2, PictureSize.blocksPerPixel(0, 4097, 100, 1.0));
      assertEquals(8, PictureSize.blocksPerPixel(0, 30000, 100, 1.0));
   }

   @Test
   void asShownFollowsTheZoomAndNeverGoesBelowOne() {
      assertEquals(1, PictureSize.blocksPerPixel(1, 100, 100, 4.0));
      assertEquals(1, PictureSize.blocksPerPixel(1, 100, 100, 1.0));
      assertEquals(4, PictureSize.blocksPerPixel(1, 100, 100, 0.25));
      assertEquals(8, PictureSize.blocksPerPixel(1, 100, 100, 0.1));
   }

   @Test
   void chosenScalesAreOneTwoFourEight() {
      assertEquals(1, PictureSize.blocksPerPixel(2, 100, 100, 1.0));
      assertEquals(2, PictureSize.blocksPerPixel(3, 100, 100, 1.0));
      assertEquals(4, PictureSize.blocksPerPixel(4, 100, 100, 1.0));
      assertEquals(8, PictureSize.blocksPerPixel(5, 100, 100, 1.0));
   }

   @Test
   void fitStillFitsWhenTheStartMovesBack() {
      PictureSize a = PictureSize.forScale(0, 1, 0, 8193, 100, 1.0);
      assertTrue(a.fits());
      assertEquals(4, a.bpp());
      PictureSize b = PictureSize.forScale(0, 16, 0, 16 + 8192 * 16, 100, 1.0);
      assertTrue(b.fits());
      PictureSize c = PictureSize.forScale(0, 0, 1, 100, 8193, 1.0);
      assertTrue(c.fits());
   }

   @Test
   void hugeCoordinatesAreRefusedNotWrapped() {
      PictureSize s = PictureSize.of(-1_500_000_000, 0, 1_500_000_000, 10, 1);
      assertFalse(s.fits());
      assertFalse(PictureSize.forScale(2, -2_000_000_000, 0, 2_000_000_000, 10, 1.0).fits());
   }
}
