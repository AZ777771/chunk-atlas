package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Random;
import org.junit.jupiter.api.Test;

class WorldProjectionTest {
   private static final double[] AHEAD = {0, 0, 0, 1};
   private static final double FOV = 70.0;
   private static final int W = 400;
   private static final int H = 240;

   @Test
   void aPointStraightAheadStaysAtTheScreenCentreWhateverTheCameraHeight() {
      for (double eye : new double[]{64.0, 65.25, 70.0, 200.5}) {
         float[] at = WorldProjection.project(new double[]{10, eye, -40}, new double[]{10, eye, 0}, AHEAD, FOV, W, H);
         assertNotNull(at);
         assertEquals(W / 2.0F, at[0], 0.001F);
         assertEquals(H / 2.0F, at[1], 0.001F);
      }
   }

   @Test
   void aJumpMovesAPointOnlyByWhatPerspectiveSays() {
      double[] point = {0, 64, -100};
      float[] before = WorldProjection.project(point, new double[]{0, 64, 0}, AHEAD, FOV, W, H);
      float[] after = WorldProjection.project(point, new double[]{0, 65.25, 0}, AHEAD, FOV, W, H);
      assertNotNull(before);
      assertNotNull(after);
      double perspective = 1.25 / (100.0 * Math.tan(Math.toRadians(FOV) / 2.0)) * (H / 2.0);
      assertEquals(perspective, after[1] - before[1], 0.01);
      assertEquals(before[0], after[0], 0.001F);
   }

   @Test
   void theSamePointLandsOnTheSameSpotForTheCameraOfAnyPartialTick() {
      double[] point = {3, 70, -60};
      double[] last = {0, 64, 0};
      double[] now = {0, 65, 0};
      for (float partial : new float[]{0.0F, 0.5F, 1.0F}) {
         double[] camera = {0, last[1] + (now[1] - last[1]) * partial, 0};
         float[] at = WorldProjection.project(point, camera, AHEAD, FOV, W, H);
         assertNotNull(at);
         float[] raised = WorldProjection.project(new double[]{3, 70 - camera[1] + 64, -60}, last, AHEAD, FOV, W, H);
         assertNotNull(raised);
         assertEquals(raised[0], at[0], 0.001F);
         assertEquals(raised[1], at[1], 0.001F);
      }
   }

   @Test
   void theCameraTurnedAQuarterRoundSeesWhatLiesOnItsNewFront() {
      double half = Math.sqrt(0.5);
      double[] left = {0, half, 0, half};
      float[] at = WorldProjection.project(new double[]{-30, 64, 0}, new double[]{0, 64, 0}, left, FOV, W, H);
      assertNotNull(at);
      assertEquals(W / 2.0F, at[0], 0.01F);
      assertEquals(H / 2.0F, at[1], 0.01F);
   }

   @Test
   void aPointBehindTheCameraIsReportedAsBehind() {
      assertNull(WorldProjection.project(new double[]{0, 64, 30}, new double[]{0, 64, 0}, AHEAD, FOV, W, H));
      assertNull(WorldProjection.project(new double[]{0, 64, 0}, new double[]{0, 64, 0}, AHEAD, FOV, W, H));
   }

   private static double[] perspective(double fov) {
      double tan = Math.tan(Math.toRadians(fov) / 2.0);
      double[] m = new double[16];
      m[0] = 1.0 / (tan * W / H);
      m[5] = 1.0 / tan;
      m[10] = -1.0;
      m[11] = -1.0;
      m[14] = -0.1;
      return m;
   }

   private static double[] pitch(double angle) {
      double c = Math.cos(angle);
      double s = Math.sin(angle);
      double[] m = new double[16];
      m[0] = 1;
      m[5] = c;
      m[6] = s;
      m[9] = -s;
      m[10] = c;
      m[15] = 1;
      return m;
   }

   private static double[] inverseRotation(double[] q) {
      double x = -q[0];
      double y = -q[1];
      double z = -q[2];
      double w = q[3];
      double[] m = new double[16];
      m[0] = 1 - 2 * (y * y + z * z);
      m[1] = 2 * (x * y + z * w);
      m[2] = 2 * (x * z - y * w);
      m[4] = 2 * (x * y - z * w);
      m[5] = 1 - 2 * (x * x + z * z);
      m[6] = 2 * (y * z + x * w);
      m[8] = 2 * (x * z + y * w);
      m[9] = 2 * (y * z - x * w);
      m[10] = 1 - 2 * (x * x + y * y);
      m[15] = 1;
      return m;
   }

   private static double[] mul(double[] a, double[] b) {
      double[] m = new double[16];
      for (int col = 0; col < 4; col++) {
         for (int row = 0; row < 4; row++) {
            double sum = 0;
            for (int k = 0; k < 4; k++) {
               sum += a[k * 4 + row] * b[col * 4 + k];
            }

            m[col * 4 + row] = sum;
         }
      }

      return m;
   }

   @Test
   void aMatrixWithNoPoseGivesWhatTheCameraAloneGives() {
      Random random = new Random(7);
      for (int i = 0; i < 1000; i++) {
         double[] camera = {random.nextDouble() * 200 - 100, random.nextDouble() * 100, random.nextDouble() * 200 - 100};
         double[] q = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian()};
         double length = Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]);
         for (int k = 0; k < 4; k++) {
            q[k] /= length;
         }

         double[] world = {camera[0] + random.nextDouble() * 120 - 60, camera[1] + random.nextDouble() * 60 - 30, camera[2] + random.nextDouble() * 120 - 60};
         double[] clip = mul(perspective(FOV), inverseRotation(q));
         float[] old = WorldProjection.project(world, camera, q, FOV, W, H);
         float[] now = WorldProjection.project(world, camera, clip, W, H);
         if (old == null) {
            assertNull(now);
         } else {
            assertNotNull(now);
            assertEquals(old[0], now[0], 0.01F);
            assertEquals(old[1], now[1], 0.01F);
         }
      }
   }

   @Test
   void aHalfDegreeOfBobPitchMovesAPointAheadByTheExpectedPixels() {
      double angle = Math.toRadians(0.5);
      double[] clip = mul(perspective(FOV), pitch(angle));
      float[] at = WorldProjection.project(new double[]{0, 64, -100}, new double[]{0, 64, 0}, clip, W, H);
      assertNotNull(at);
      double expected = H / 2.0 - Math.tan(angle) / Math.tan(Math.toRadians(FOV) / 2.0) * H / 2.0;
      assertEquals(expected, at[1], 0.01);
      assertEquals(W / 2.0F, at[0], 0.001F);
      assertEquals(1.5, H / 2.0 - at[1], 0.2);
   }

   @Test
   void aPointBehindTheCameraIsBehindForAMatrixToo() {
      double[] clip = mul(perspective(FOV), pitch(Math.toRadians(0.5)));
      assertNull(WorldProjection.project(new double[]{0, 64, 30}, new double[]{0, 64, 0}, clip, W, H));
      assertNull(WorldProjection.project(new double[]{0, 64, 0}, new double[]{0, 64, 0}, clip, W, H));
   }
}
