package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BorderWallTest {
   private static final double[][] CENTRES = {{0.0, 0.0}, {37.5, -12.0}, {1_000_000.0, -1_000_000.0}};
   private static final double[] SIZES = {3.0, 40.0, 777.0, 1_000_000.0};

   private interface Check {
      void on(Area area);
   }

   private static void everyArea(Check check) {
      for (Area.Shape shape : Area.Shape.values()) {
         for (double[] c : CENTRES) {
            for (double r : SIZES) {
               check.on(new Area(shape, c[0], c[1], r, r * 0.6));
            }
         }
      }
   }

   private static double[] truly(Area a, double part) {
      if (a.shape() == Area.Shape.CIRCLE) {
         return new double[]{a.cx() + a.rx() * Math.sin(part * 2.0 * Math.PI), a.cz() - a.rz() * Math.cos(part * 2.0 * Math.PI)};
      }

      double[] p = a.outline();
      int n = p.length / 2;
      int i = (int)(part * n) % n;
      int j = (i + 1) % n;
      double t = part * n - Math.floor(part * n);
      return new double[]{p[2 * i] + (p[2 * j] - p[2 * i]) * t, p[2 * i + 1] + (p[2 * j + 1] - p[2 * i + 1]) * t};
   }

   private static double away(float[] p, int i, double x, double z) {
      double dx = p[i + 3] - p[i];
      double dz = p[i + 4] - p[i + 1];
      double t = Math.max(0.0, Math.min(1.0, ((x - p[i]) * dx + (z - p[i + 1]) * dz) / Math.max(1.0E-12, dx * dx + dz * dz)));
      return Math.hypot(p[i] + dx * t - x, p[i + 1] + dz * t - z);
   }

   @Test
   void theWallStandsOnTheEdgeAllRoundIt() {
      everyArea(a -> {
         for (int k = 0; k < 24; k++) {
            double[] e = truly(a, k / 24.0 + 0.011);
            BorderWall w = new BorderWall(a);
            assertTrue(w.look(e[0] + 5.0, e[1] - 3.0, 128.0), a.toString());
            float[] p = w.pieces(e[0] + 5.0, e[1] - 3.0, 128.0);
            assertTrue(p.length > 0, a.toString());
            double best = Double.MAX_VALUE;
            for (int i = 0; i < p.length; i += 6) {
               best = Math.min(best, away(p, i, -5.0, 3.0));
               assertTrue(Math.abs(p[i]) <= 128.001 && Math.abs(p[i + 1]) <= 128.001 && Math.abs(p[i + 3]) <= 128.001 && Math.abs(p[i + 4]) <= 128.001, a.toString());
            }

            assertTrue(best <= 0.025, a + " is " + best + " off at " + k);
            assertTrue(w.distance(e[0], e[1]) <= 0.025, a.toString());
         }
      });
   }

   @Test
   void thePictureRunsOnWithoutASeam() {
      everyArea(a -> {
         if (a.rx() > 1000.0) {
            return;
         }

         AreaEdge e = a.edge();
         double[] all = e.within(a.cx() - 2000.0, a.cz() - 2000.0, a.cx() + 2000.0, a.cz() + 2000.0, 0.02);
         for (int i = 0; i < all.length; i += 6) {
            int j = (i + 6) % all.length;
            assertEquals(all[i + 3], all[j], 1.0E-6, a.toString());
            assertEquals(all[i + 4], all[j + 1], 1.0E-6, a.toString());
            assertEquals(j == 0 ? e.length() : all[j + 2], all[i + 5], 1.0E-6, a.toString());
            assertEquals(Math.hypot(all[i + 3] - all[i], all[i + 4] - all[i + 1]), all[i + 5] - all[i + 2], 0.02, a.toString());
         }

         BorderWall w = new BorderWall(a);
         w.look(a.cx(), a.cz(), 2000.0);
         float[] p = w.pieces(a.cx(), a.cz(), 2000.0);
         int meet = 0;
         for (int i = 0; i < p.length; i += 6) {
            for (int j = 0; j < p.length; j += 6) {
               if (i != j && Math.hypot(p[i + 3] - p[j], p[i + 4] - p[j + 1]) < 1.0E-3) {
                  double off = p[i + 5] - p[j + 2];
                  assertEquals(0.0, off - Math.rint(off), 2.0E-3, a.toString());
                  meet++;
               }
            }
         }

         assertEquals(p.length / 6, meet, a.toString());
      });
   }

   @Test
   void aPictureIsTwoBlocksWide() {
      everyArea(a -> {
         double[] e = truly(a, 0.3);
         BorderWall w = new BorderWall(a);
         w.look(e[0], e[1], 64.0);
         float[] p = w.pieces(e[0], e[1], 64.0);
         for (int i = 0; i < p.length; i += 6) {
            double len = Math.hypot(p[i + 3] - p[i], p[i + 4] - p[i + 1]);
            assertEquals(len / 2.0, p[i + 2] - p[i + 5], len * 1.1 / a.edge().length() + 0.005, a.toString());
         }
      });
   }

   @Test
   void aSquareIsTheGamesOwnWall() {
      for (double far : new double[]{0.0, 1_000_000.0}) {
         Area a = Area.of(Area.Shape.SQUARE, far, -far, 50.0);
         BorderWall w = new BorderWall(a);
         assertTrue(w.look(far + 3.25, -far + 7.5, 128.0));
         float[] p = w.pieces(far + 3.25, -far + 7.5, 128.0);
         assertEquals(24, p.length);
         for (int i = 0; i < p.length; i += 6) {
            for (int end = 0; end < 6; end += 3) {
               double x = p[i + end] + 3.25;
               double z = p[i + end + 1] + 7.5;
               boolean alongX = Math.abs(p[i + 1] - p[i + 4]) < 1.0E-6;
               double game = alongX ? (z > 0.0 ? x / 2.0 : -x / 2.0) : x < 0.0 ? z / 2.0 : -z / 2.0;
               double off = p[i + end + 2] - game;
               assertEquals(0.0, off - Math.rint(off), 1.0E-4);
               assertEquals(50.0, Math.max(Math.abs(x), Math.abs(z)), 1.0E-4);
            }
         }
      }
   }

   @Test
   void farOutIsAsExactAsNear() {
      for (Area.Shape shape : Area.Shape.values()) {
         float[][] got = new float[2][];
         for (int k = 0; k < 2; k++) {
            double far = k * 1_000_000.0;
            BorderWall w = new BorderWall(new Area(shape, far, far, 60.0, 40.0));
            w.look(far + 10.0, far + 20.0, 128.0);
            got[k] = w.pieces(far + 10.0, far + 20.0, 128.0);
         }

         assertEquals(got[0].length, got[1].length, shape.toString());
         for (int i = 0; i < got[0].length; i++) {
            double off = got[0][i] - got[1][i];
            assertEquals(0.0, i % 3 == 2 ? off - Math.rint(off) : off, 1.0E-4, shape + " " + i);
         }
      }
   }

   @Test
   void aCornerOutOfSightIsCutOff() {
      BorderWall w = new BorderWall(Area.of(Area.Shape.DIAMOND, 0.0, 0.0, 1000.0));
      assertTrue(w.look(480.0, 480.0, 100.0));
      float[] p = w.pieces(480.0, 480.0, 100.0);
      assertEquals(6, p.length);
      assertEquals(40.0F, p[0] + p[1], 1.0E-3F);
      assertEquals(40.0F, p[3] + p[4], 1.0E-3F);
      assertEquals(100.0F, Math.max(p[0], p[3]), 1.0E-3F);
      assertEquals(40.0 / Math.sqrt(2.0), w.distance(480.0, 480.0), 1.0E-6);
   }

   @Test
   void nothingIsWorkedOutWhileNoneIsNear() {
      BorderWall w = new BorderWall(Area.of(Area.Shape.CIRCLE, 0.0, 0.0, 5000.0));
      for (int i = 0; i < 16; i++) {
         assertFalse(w.look(i, -i, 128.0));
      }

      assertEquals(1, w.looks());
      assertEquals(0, w.pieces(0.0, 0.0, 128.0).length);
      assertTrue(w.look(4900.0, 0.0, 128.0));
      assertTrue(w.look(4910.0, 5.0, 128.0));
      assertEquals(2, w.looks());
      assertTrue(w.look(4910.0, 5.0, 256.0));
      assertEquals(3, w.looks());
   }

   @Test
   void itFadesAsTheGamesDoes() {
      BorderWall w = new BorderWall(Area.of(Area.Shape.SQUARE, 0.0, 0.0, 500.0));
      w.look(436.0, 0.0, 128.0);
      assertEquals(0.0625, w.fade(436.0, 0.0, 128.0), 1.0E-9);
      w.look(500.0, 0.0, 128.0);
      assertEquals(1.0, w.fade(500.0, 0.0, 128.0), 1.0E-9);
      w.look(540.0, 0.0, 128.0);
      assertEquals(1.0, w.fade(540.0, 0.0, 128.0), 1.0E-9);
      w.look(360.0, 0.0, 128.0);
      assertEquals(0.0, w.fade(360.0, 0.0, 128.0), 1.0E-9);
   }

   @Test
   void theNearestPieceComesFirst() {
      Area star = Area.of(Area.Shape.STAR, 0.0, 0.0, 60.0);
      BorderWall w = new BorderWall(star);
      w.look(0.0, -50.0, 128.0);
      float[] p = w.pieces(0.0, -50.0, 128.0);
      double last = 0.0;
      for (int i = 0; i < p.length; i += 6) {
         double d = away(p, i, 0.0, 0.0);
         assertTrue(d >= last - 1.0E-3);
         last = d;
      }

      assertEquals(60, p.length);
   }
}
