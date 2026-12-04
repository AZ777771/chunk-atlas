package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PanStepTest {
   @Test
   void upAndRightMovesTheViewUpAndRight() {
      double[] d = PanStep.move(1, -1, 1, 1.0, 0.5F);
      assertEquals(480.0 * 0.5, d[0], 1e-9);
      assertEquals(-480.0 * 0.5, d[1], 1e-9);
   }

   @Test
   void theSameDistanceOnScreenAtAnyZoom() {
      double[] far = PanStep.move(1, 0, 1, 1.0, 0.1F);
      double[] near = PanStep.move(1, 0, 1, 64.0, 0.1F);
      assertEquals(far[0], near[0] * 64.0, 1e-9);
   }

   @Test
   void speedSettingPicksTheRate() {
      assertEquals(24.0, PanStep.move(1, 0, 0, 1.0, 0.1F)[0], 1e-4);
      assertEquals(48.0, PanStep.move(1, 0, 1, 1.0, 0.1F)[0], 1e-4);
      assertEquals(96.0, PanStep.move(1, 0, 2, 1.0, 0.1F)[0], 1e-4);
      assertEquals(96.0, PanStep.move(1, 0, 9, 1.0, 0.1F)[0], 1e-4);
   }

   @Test
   void noDirectionOrNoTimeMovesNothing() {
      assertArrayEquals(new double[]{0.0, 0.0}, PanStep.move(0, 0, 1, 1.0, 0.1F));
      assertArrayEquals(new double[]{0.0, 0.0}, PanStep.move(1, 1, 1, 1.0, 0.0F));
   }

   @Test
   void aSecondAtZoom64CoversSevenBlocksAndAHalf() {
      double sum = 0.0;
      for (int i = 0; i < 60; i++) {
         sum += PanStep.move(1, 0, 1, 64.0, 1.0F / 60.0F)[0];
      }
      assertEquals(7.5, sum, 1e-3);
   }
}
