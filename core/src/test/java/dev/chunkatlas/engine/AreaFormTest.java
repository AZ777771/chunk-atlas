package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AreaFormTest {
   @Test
   void theFirstNumberSetsBothUntilTheSecondIsTyped() {
      AreaForm f = new AreaForm(Area.Shape.STAR, 0, 0, 200);
      f.width(1000);
      assertEquals(new Area(Area.Shape.STAR, 0, 0, 500, 500), f.area());
      f.length(600);
      assertEquals(new Area(Area.Shape.STAR, 0, 0, 500, 300), f.area());
      f.width(800);
      assertEquals(new Area(Area.Shape.STAR, 0, 0, 400, 300), f.area());
   }

   @Test
   void draggingTheMiddleKeepsTheSize() {
      AreaForm f = new AreaForm(Area.Shape.CIRCLE, 10, -20, 300);
      f.move(123.4, -7.6);
      assertEquals(new Area(Area.Shape.CIRCLE, 123, -8, 150, 150), f.area());
   }

   @Test
   void draggingACornerKeepsTheOneAcross() {
      for (int corner = 0; corner < 4; corner++) {
         AreaForm f = new AreaForm(Area.Shape.DIAMOND, 100, 100, 200);
         double[] across = f.corner((corner + 2) % 4);
         double[] at = f.corner(corner);
         double ox = Math.signum(at[0] - 100);
         double oz = Math.signum(at[1] - 100);
         f.stretch(across[0], across[1], at[0] + ox * 60.2, at[1] + oz * 300.7);
         assertEquals(260, f.width(), "corner " + corner);
         assertEquals(500, f.length(), "corner " + corner);
         assertArrayEquals(across, f.corner((corner + 2) % 4), "corner " + corner);
         f.width(100);
         assertEquals(500, f.length());
      }
   }

   @Test
   void aCornerDraggedWithShiftKeepsTheShapeOfTheBox() {
      for (int corner = 0; corner < 4; corner++) {
         for (double ratio : new double[]{1.0, 0.5}) {
            AreaForm f = new AreaForm(Area.Shape.CIRCLE, 100, 100, 200);
            f.length(200 * ratio);
            double[] across = f.corner((corner + 2) % 4);
            double[] at = f.corner(corner);
            f.stretch(across[0], across[1], at[0] + Math.signum(at[0] - 100) * 60, at[1] + Math.signum(at[1] - 100) * 300, ratio);
            assertEquals(ratio == 1.0 ? 500 : 800, f.width(), "corner " + corner);
            assertEquals(f.width() * ratio, f.length(), "corner " + corner);
            assertArrayEquals(across, f.corner((corner + 2) % 4), "corner " + corner);
            f.stretch(across[0], across[1], across[0] + Math.signum(across[0] - at[0]) * 40, across[1], ratio);
            assertEquals(40, f.width());
            assertEquals(40 * ratio, f.length());
         }
      }
   }

   @Test
   void aCornerDraggedPastTheOneAcrossTurnsTheBoxOver() {
      AreaForm f = new AreaForm(Area.Shape.SQUARE, 0, 0, 100);
      f.stretch(-50, -50, -150, -90);
      assertArrayEquals(new double[]{-150, -90, -50, -50}, f.area().bounds());
      f.stretch(-50, -50, -50, -50);
      assertTrue(f.width() >= 1 && f.length() >= 1);
   }

   @Test
   void anAreaTakenIsTheSameArea() {
      AreaForm f = new AreaForm(Area.Shape.CIRCLE, 0, 0, 100);
      Area star = Area.read("star 12.5 -900 1234 1234");
      f.take(star);
      assertEquals(star, f.area());
      f.shape(Area.Shape.CIRCLE);
      assertArrayEquals(star.bounds(), f.area().bounds(), 1.0E-6);
   }

   @Test
   void nothingTypedIsNoArea() {
      AreaForm f = new AreaForm(Area.Shape.CIRCLE, 0, 0, 100);
      f.width(0);
      assertFalse(f.complete());
      f.width(60_000_001);
      assertFalse(f.complete());
      f.width(60_000_000);
      assertTrue(f.complete());
   }

   @Test
   void theFirstSizeIsARoundOneThatFits() {
      assertEquals(200, AreaForm.fits(290));
      assertEquals(1000, AreaForm.fits(1000));
      assertEquals(500, AreaForm.fits(999));
      assertEquals(20_000, AreaForm.fits(43_000));
      assertEquals(20, AreaForm.fits(3));
   }

   @Test
   void theGamesBorderInsideTheNewOneIsInItsWay() {
      Area star = Area.of(Area.Shape.STAR, 0, 0, 500);
      assertTrue(star.holds(0, 0, 900));
      assertTrue(star.holds(400, 400, 100));
      assertFalse(star.holds(0, 0, 1000));
      assertFalse(star.holds(0, 0, 60_000_000));
      assertFalse(star.holds(480, 0, 100));
      assertFalse(star.holds(5000, 0, 100));
   }
}
