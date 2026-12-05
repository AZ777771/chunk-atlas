package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AreaTest {
   @Test
   void squareCountsWholeChunks() {
      Area a = Area.of(Area.Shape.SQUARE, 0, 0, 2000);
      assertEquals(250L * 250L, a.chunkCount());
      assertEquals(a.chunkCount(), a.chunks().size());
      assertTrue(a.containsChunk(0, 0));
      assertTrue(a.containsChunk(-125, 124));
      assertFalse(a.containsChunk(125, 0));
   }

   @Test
   void circleIsRoughlyPiRSquared() {
      Area a = Area.of(Area.Shape.CIRCLE, 0, 0, 3200);
      double expected = Math.PI * 200.0 * 200.0;
      assertEquals(expected, a.chunkCount(), expected * 0.002);
   }

   @Test
   void everyShapeCountsWhatItLists() {
      for (Area.Shape s : Area.Shape.values()) {
         Area a = new Area(s, 37.5, -260, 300, 180);
         ChunkSelection listed = a.chunks();
         assertEquals(a.chunkCount(), listed.size(), s.id());
         int[] b = a.chunkBounds();
         int in = 0;
         for (int z = b[1] - 1; z <= b[3] + 1; z++) {
            for (int x = b[0] - 1; x <= b[2] + 1; x++) {
               boolean has = a.containsChunk(x, z);
               assertEquals(has, listed.contains(x, z), s.id() + " " + x + "," + z);
               in += has ? 1 : 0;
            }
         }

         assertEquals(listed.size(), in, s.id());
      }
   }

   @Test
   void shapesNestInsideTheirSquare() {
      double r = 1000;
      long square = Area.of(Area.Shape.SQUARE, 0, 0, r).chunkCount();
      for (Area.Shape s : Area.Shape.values()) {
         assertTrue(s == Area.Shape.SQUARE || Area.of(s, 0, 0, r).chunkCount() < square, s.id());
      }

      assertTrue(Area.of(Area.Shape.STAR, 0, 0, r).chunkCount() < Area.of(Area.Shape.PENTAGON, 0, 0, r).chunkCount());
   }

   @Test
   void polygonsPointNorth() {
      Area tri = Area.of(Area.Shape.TRIANGLE, 0, 0, 100);
      assertTrue(tri.contains(0, -99));
      assertFalse(tri.contains(60, -60));
      Area star = Area.of(Area.Shape.STAR, 0, 0, 100);
      assertTrue(star.contains(0, -95));
      assertTrue(star.contains(0, 0));
      assertFalse(star.contains(60, -60));
   }

   @Test
   void everyShapeHasTwoSizes() {
      Area rect = new Area(Area.Shape.SQUARE, 0, 0, 160, 80);
      assertEquals(20L * 10L, rect.chunkCount());
      assertTrue(new Area(Area.Shape.CIRCLE, 0, 0, 300, 100).contains(290, 0));
      assertFalse(new Area(Area.Shape.CIRCLE, 0, 0, 300, 100).contains(0, 110));
   }

   @Test
   void nearestInsideIsInsideAndClose() {
      for (Area.Shape s : Area.Shape.values()) {
         Area a = new Area(s, 10, 20, 200, 120);
         double[][] tries = {{500, 20}, {10, -900}, {-300, 300}, {260, -140}, {10, 20}};
         for (double[] p : tries) {
            double[] q = a.nearestInside(p[0], p[1], 1.0);
            assertTrue(a.contains(q[0], q[1]), s.id() + " " + q[0] + "," + q[1]);
            if (!a.contains(p[0], p[1])) {
               double straight = Math.hypot(q[0] - p[0], q[1] - p[1]);
               assertTrue(straight <= a.edgeDistance(p[0], p[1]) + 6.0, s.id() + " moved " + straight);
            }
         }
      }
   }

   @Test
   void wrapComesInOnTheFarSide() {
      Area sq = Area.of(Area.Shape.SQUARE, 0, 0, 100);
      double[] w = sq.wrap(101, 30, 2.0);
      assertTrue(sq.contains(w[0], w[1]));
      assertTrue(w[0] < -90);
      assertEquals(30, w[1], 1.0E-9);
      Area circle = Area.of(Area.Shape.CIRCLE, 0, 0, 100);
      double[] c = circle.wrap(0, -101, 2.0);
      assertTrue(circle.contains(c[0], c[1]));
      assertTrue(c[1] > 90);
      for (Area.Shape s : Area.Shape.values()) {
         Area a = new Area(s, 0, 0, 150, 90);
         double[] q = a.wrap(400, 33, 2.0);
         assertTrue(a.contains(q[0], q[1]), s.id());
         assertTrue(q[0] < 0, s.id());
      }
   }

   private static final Area.Shape[] POLYGONS = {Area.Shape.DIAMOND, Area.Shape.TRIANGLE, Area.Shape.PENTAGON, Area.Shape.HEXAGON, Area.Shape.STAR};

   @Test
   void everyShapeFillsItsBox() {
      for (Area.Shape s : Area.Shape.values()) {
         for (double[] size : new double[][]{{500, 500}, {500, 120}, {37.5, 8_000}, {1_000_000, 999_999}}) {
            double[] b = new Area(s, 12.5, -40, size[0], size[1]).bounds();
            assertArrayEquals(new double[]{12.5 - size[0], -40 - size[1], 12.5 + size[0], -40 + size[1]}, b, 0.0, s.id());
         }
      }
   }

   private static double[] fromRadius(Area.Shape s, double cx, double cz, double r) {
      int n = switch (s) {
         case TRIANGLE -> 3;
         case DIAMOND -> 4;
         case HEXAGON -> 6;
         case STAR -> 10;
         default -> 5;
      };
      double[] out = new double[2 * n];
      for (int i = 0; i < n; i++) {
         double angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / n;
         double far = s == Area.Shape.STAR && i % 2 == 1 ? r * 0.3819660112501051 : r;
         out[2 * i] = cx + Math.cos(angle) * far;
         out[2 * i + 1] = cz + Math.sin(angle) * far;
      }

      return out;
   }

   @Test
   void whatWasSavedWithOneRadiusKeepsItsPlace() {
      for (Area.Shape s : POLYGONS) {
         for (double[] c : new double[][]{{0, 0, 1200}, {-523.25, 8_000.5, 48}, {3_000_000, -7, 1_000_000}}) {
            Area a = Area.read(s.id() + " " + c[0] + " " + c[1] + " " + c[2] + " " + c[2]);
            assertArrayEquals(fromRadius(s, c[0], c[1], c[2]), a.outline(), 0.01, s.id());
            assertArrayEquals(fromRadius(s, c[0], c[1], c[2]), asBefore(a.write()), 0.01, s.id());
            assertArrayEquals(a.outline(), Area.read(a.write()).outline(), 0.01, s.id());
         }
      }

      assertEquals(Area.of(Area.Shape.CIRCLE, 1, 2, 100), Area.read("circle 1 2 100 900"));
      assertEquals(Area.of(Area.Shape.SQUARE, 1, 2, 100), Area.read("square 1 2 100 900"));
      assertEquals(new Area(Area.Shape.SQUARE, 5, -5, 100, 60), Area.read("rectangle 5 -5 100 60"));
      assertEquals(new Area(Area.Shape.CIRCLE, 5, -5, 100, 60), Area.read("ellipse 5 -5 100 60"));
   }

   private static double[] asBefore(String line) {
      String[] p = line.split(" ");
      try {
         return fromRadius(Area.Shape.of(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
      } catch (NumberFormatException e) {
         return null;
      }
   }

   @Test
   void anOlderSideIsNeverTakenIn() {
      for (Area.Shape s : POLYGONS) {
         Area a = new Area(s, 10, 20, 500, 120);
         assertNull(asBefore(a.write()), a.write());
         assertEquals(a, Area.read(a.write()));
      }

      assertEquals("rectangle 0 0 100 60", new Area(Area.Shape.SQUARE, 0, 0, 100, 60).write());
      assertEquals("ellipse 0 0 100 60", new Area(Area.Shape.CIRCLE, 0, 0, 100, 60).write());
      assertEquals("square 0 0 100 100", Area.of(Area.Shape.SQUARE, 0, 0, 100).write());
      assertEquals("star 0 0 1200 1200", Area.read("star 0 0 1200 1200").write());
      for (String bad : new String[]{"star box", "star box 1 2 3", "star box 1 2 3 x", "star box 1 NaN 3 4", "blob box 1 2 3 4"}) {
         assertNull(Area.read(bad), bad);
      }
   }

   @Test
   void aPlayerComesBackWhereTheyDidBefore() {
      Area star = Area.read("star 0 0 1000 1000");
      double[] q = star.wrap(0, -1001, 2.0);
      assertEquals(0, q[0], 1.0E-6);
      assertTrue(q[1] > 360 && q[1] < 382, "came in at " + q[1]);
      double[] in = star.nearestInside(0, -5000, 2.0);
      assertEquals(0, in[0], 1.0E-6);
   }

   @Test
   void readsWhatItWrites() {
      Area a = new Area(Area.Shape.CIRCLE, -0.5, 1234, 300, 75.25);
      assertEquals(a, Area.read(a.write()));
      assertNull(Area.read("blob 1 2 3"));
      assertNull(Area.read("circle x 2 3"));
      assertNotNull(Area.read("circle 0 0 50"));
   }

   @Test
   void bordersRoundTrip() {
      BorderBook book = new BorderBook();
      book.borders.put("minecraft:overworld", new BorderBook.Border(Area.of(Area.Shape.CIRCLE, 0, 0, 2000), true));
      book.borders.put("minecraft:the_nether", new BorderBook.Border(new Area(Area.Shape.SQUARE, 5, -5, 100, 60), false));
      BorderBook back = BorderBook.read(book.write());
      assertEquals(book.borders, back.borders);
      assertTrue(BorderBook.read("nonsense\nminecraft:overworld star 0 0").borders.isEmpty());
   }

   @Test
   void defaultWorldBorderIsCountedAtOnceAndRefused() {
      Area a = new Area(Area.Shape.SQUARE, 0, 0, 29_999_984.0, 29_999_984.0);
      Area[] big = {a, Area.of(Area.Shape.CIRCLE, 0, 0, 29_999_984.0), Area.of(Area.Shape.STAR, 0, 0, 29_999_984.0), new Area(Area.Shape.CIRCLE, 0, 0, 29_999_984.0, 1_000_000.0)};
      for (Area x : big) {
         x.chunkCount();
      }

      long start = System.nanoTime();
      long n = 0L;
      for (Area x : big) {
         n += x.chunkCount();
      }

      long ms = (System.nanoTime() - start) / 1_000_000L;
      assertTrue(ms < 250L, "four counts took " + ms + " ms");
      double square = 59_999_968.0 * 59_999_968.0 / 256.0;
      assertEquals(square, a.chunkCount(), square * 1.0E-5);
      assertTrue(n > 0L);
      assertTrue(TaskBook.refused(a));
      assertTrue(TaskBook.refused(big[1]));
      assertFalse(TaskBook.refused(Area.of(Area.Shape.CIRCLE, 0, 0, 3200)));
   }

   @Test
   void bigAreasAreOverTheLimit() {
      Area a = Area.of(Area.Shape.CIRCLE, 0, 0, 100_000);
      assertTrue(a.chunkCount() > TaskBook.MAX_CHUNKS);
      assertTrue(TaskBook.refused(a));
   }

   private static long brute(Area a) {
      int[] b = a.chunkBounds();
      long n = 0L;
      for (int z = b[1] - 1; z <= b[3] + 1; z++) {
         for (int x = b[0] - 1; x <= b[2] + 1; x++) {
            n += a.containsChunk(x, z) ? 1L : 0L;
         }
      }

      return n;
   }

   @Test
   void aThinLongRectangleIsCountedExactlyOrRefused() {
      Area over = new Area(Area.Shape.SQUARE, 0, 0, 8, 29_999_984.0);
      assertTrue(over.chunkCount() > TaskBook.MAX_CHUNKS);
      assertTrue(TaskBook.refused(over));
      Area under = new Area(Area.Shape.SQUARE, 0, 0, 8, 40_000);
      assertEquals(brute(under), under.chunkCount());
      assertEquals(under.chunks().size(), under.chunkCount());
      assertFalse(TaskBook.refused(under));
      assertEquals(TaskBook.Task.of(1, "overworld", under, 1, false).total, under.chunkCount());
   }

   @Test
   void aRectangleOfExactlyTheLimitIsTaken() {
      Area a = new Area(Area.Shape.SQUARE, 0, 0, 4_096, 65_536);
      assertEquals(TaskBook.MAX_CHUNKS, a.chunkCount());
      assertFalse(TaskBook.refused(a));
      assertTrue(TaskBook.refused(new Area(Area.Shape.SQUARE, 0, 0, 4_104, 65_536)));
   }

   @Test
   void aOneBlockWideStripCountsWhatItLists() {
      for (double cx : new double[]{0, 8, 3, 100.5}) {
         Area a = new Area(Area.Shape.SQUARE, cx, 0, 1, 200_000);
         assertEquals(brute(a), a.chunkCount(), "cx " + cx);
         assertEquals(a.chunks().size(), a.chunkCount(), "cx " + cx);
      }
   }

   @Test
   void everyShapeCountsExactlyWhereItIsUnderTheLimit() {
      for (Area.Shape s : Area.Shape.values()) {
         for (double r : new double[]{500, 5_000, 18_000, 20_000}) {
            Area a = new Area(s, 13.5, -77, r, r * 0.6);
            long real = brute(a);
            if (real <= TaskBook.MAX_CHUNKS) {
               assertEquals(real, a.chunkCount(), s.id() + " " + r);
            } else {
               assertTrue(a.chunkCount() > TaskBook.MAX_CHUNKS, s.id() + " " + r);
            }
         }
      }
   }

   @Test
   void everyShapeAtTheDefaultBorderIsRefusedQuickly() {
      for (Area.Shape s : Area.Shape.values()) {
         Area a = new Area(s, 0, 0, 29_999_984.0, 29_999_984.0);
         long start = System.nanoTime();
         long n = a.chunkCount();
         long ms = (System.nanoTime() - start) / 1_000_000L;
         assertTrue(n > TaskBook.MAX_CHUNKS, s.id());
         assertTrue(ms < 250L, s.id() + " took " + ms + " ms");
         assertTrue(TaskBook.refused(a), s.id());
      }

      Area almost = new Area(Area.Shape.CIRCLE, 0, 0, 2_000, 160_000);
      assertEquals(brute(almost), almost.chunkCount());
      Area thin = new Area(Area.Shape.CIRCLE, 0, 0, 10, 29_999_984.0);
      long start = System.nanoTime();
      thin.chunkCount();
      assertTrue((System.nanoTime() - start) / 1_000_000L < 250L, "thin ellipse");
   }
}
