package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SmartZoomTest {
   @Test
   void theRuleRows() {
      assertEquals(1.5, SmartZoom.target(true, true, true, 2.0));
      assertEquals(1.5, SmartZoom.target(true, false, false, 0.0));
      assertEquals(0.25, SmartZoom.target(false, true, false, 1.3));
      assertEquals(0.5, SmartZoom.target(false, true, false, 1.2));
      assertEquals(0.5, SmartZoom.target(false, true, true, 0.1));
      assertEquals(0.5, SmartZoom.target(false, false, true, 0.5));
      assertEquals(1.0, SmartZoom.target(false, false, true, 0.45));
      assertEquals(1.0, SmartZoom.target(false, false, false, 5.0));
   }

   @Test
   void sprintingOnFootStaysNormal() {
      assertEquals(1.0, SmartZoom.target(false, false, false, 0.28));
      SmartZoom z = new SmartZoom();
      for (long t = 0; t < 5000; t += 16) {
         assertEquals(1.0, z.update(false, false, false, 0.28, t));
      }
   }

   @Test
   void aNewTargetWaitsOneSecond() {
      SmartZoom z = new SmartZoom();
      for (long t = 0; t <= 900; t += 100) {
         z.update(true, false, false, 0, t);
      }

      assertEquals(1.0, z.scale());
      for (long t = 1000; t <= 3000; t += 100) {
         z.update(true, false, false, 0, t);
      }

      assertEquals(1.5, z.scale());
   }

   @Test
   void aTargetThatFlipsEvery500msNeverChangesTheScale() {
      SmartZoom z = new SmartZoom();
      for (long t = 0; t < 20000; t += 10) {
         boolean caves = (t / 500) % 2 == 0;
         assertEquals(1.0, z.update(caves, false, false, 0, t));
      }
   }

   @Test
   void easingDoesNotDependOnTheFrameRate() {
      assertEquals(run(30), run(240), 0.02);
   }

   private static double run(int fps) {
      SmartZoom z = new SmartZoom();
      long step = 1000L / fps;
      z.update(true, false, false, 0, 0);
      long t = 0;
      while (t < 1000) {
         t += step;
         z.update(true, false, false, 0, t);
      }

      long start = t;
      while (t - start < 600) {
         t += step;
         z.update(true, false, false, 0, t);
      }

      return z.scale();
   }

   @Test
   void resetForgetsWhatWasHeld() {
      SmartZoom zoom = new SmartZoom();
      long t = 0L;
      for (; t <= 3000L; t += 50L) {
         zoom.update(true, false, false, 0.0, t);
      }

      assertEquals(1.5, zoom.scale(), 0.02);
      zoom.reset();
      assertEquals(1.0, zoom.scale(), 0.0);
      assertEquals(1.0, zoom.update(false, false, false, 0.0, t + 60000L), 0.0);
      assertEquals(1.0, zoom.update(true, false, false, 0.0, t + 60500L), 0.0);
   }
}
