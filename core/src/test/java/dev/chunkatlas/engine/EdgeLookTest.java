package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.theme.Edge;
import dev.chunkatlas.theme.Source;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class EdgeLookTest {
   private static final double[] DAY = {1.0, 1.0, 1.0};
   private static final EdgeLook.Now NOW = new EdgeLook.Now(0.5, 0.0, DAY, 0.0, true, true);

   private static Edge edge(String json) {
      return Edge.read("test", List.of(new Source() {
         @Override
         public String name() {
            return "test";
         }

         @Override
         public String text(String id) {
            return json;
         }

         @Override
         public boolean has(String id, String file) {
            return false;
         }

         @Override
         public String resource(String id, String file) {
            return null;
         }

         @Override
         public byte[] bytes(String id, String file) {
            return null;
         }
      }), line -> {
         throw new AssertionError(line);
      });
   }

   private static EdgeField field(int rx, int rz) {
      return EdgeField.of(rx, rz, 3, 3, 0, 16, k -> null);
   }

   private static int[] paint(int[] numbers, int which) {
      return Arrays.copyOfRange(numbers, 20 + which * 4, 24 + which * 4);
   }

   @Test
   void aLookNamesItsEdgeAndItsPicturesDontChangeWithIt() {
      Style s = Style.read("{\"edge\": \"my-edge\"}");
      assertEquals("my-edge", s.edge());
      assertEquals(s, Style.read(s.write()));
      assertEquals("my-edge", s.with(Style.SHADOWS, 0.5).flat().edge());
      assertEquals("", Style.classic().edge());
      assertEquals("", Style.read("{\"edge\": \"../away\"}").edge());
      assertEquals(Style.classic().still(), s.still());
      assertEquals(Style.classic().writeStill(), s.writeStill());
   }

   @Test
   void itsPixelsAreBlocksOrTheMapsPixels() {
      Edge fine = edge("{\"beyond\": \"#808080\"}");
      Edge big = edge("{\"beyond\": \"#808080\", \"pixel\": 4}");
      assertEquals(1, EdgeLook.pixel(fine, 8.0));
      assertEquals(1, EdgeLook.pixel(fine, 1.0));
      assertEquals(4, EdgeLook.pixel(fine, 0.25));
      assertEquals(4, EdgeLook.pixel(big, 2.0));
      assertEquals(16, EdgeLook.pixel(big, 24.0 / 512.0));
   }

   @Test
   void patternsAreFixedToTheWorld() {
      Edge e = edge("{\"beyond\": \"#808080\"}");
      int n = e.fray.wide();
      int[] one = paint(EdgeLook.numbers(new EdgeLook.Sheet(field(-3, 7), e, 1, -1, -1), NOW), 1);
      int[] other = paint(EdgeLook.numbers(new EdgeLook.Sheet(field(-2, 4), e, 1, -1, -1), NOW), 1);
      int x = 700 - 512 * -3;
      int z = 3000 - 512 * 7;
      assertEquals(Math.floorMod(x + (one[3] & 255), n), Math.floorMod(x - 512 + (other[3] & 255), n));
      assertEquals(Math.floorMod(z + (one[3] >> 8 & 255), n), Math.floorMod(z + 3 * 512 + (other[3] >> 8 & 255), n));
      assertEquals(0, one[3]);
   }

   @Test
   void itMovesAWholePixelAtATime() {
      Edge e = edge("{\"beyond\": \"#808080\", \"pixel\": 4, \"moves\": [2, 0]}");
      EdgeLook.Sheet s = new EdgeLook.Sheet(field(0, 0), e, 4, -1, -1);
      int[] at = new int[5];
      for (int i = 0; i < 5; i++) {
         at[i] = paint(EdgeLook.numbers(s, new EdgeLook.Now(0.0, 0.0, DAY, i + 0.01, false, true)), 1)[3] & 255;
      }

      assertArrayEquals(new int[]{0, 0, 31, 31, 30}, at);
   }

   @Test
   void theSheetHasTheFieldAndThePicturesBelowIt() {
      Edge e = edge("{\"beyond\": \"#808080\"}");
      EdgeField f = field(0, 0);
      EdgeLook.Sheet s = new EdgeLook.Sheet(f, e, 1, -1, -1);
      assertEquals(96, s.wide);
      assertEquals(1 + 96 + e.fray.tall(), s.tall);
      assertArrayEquals(Arrays.copyOfRange(f.cells, 96, 192), Arrays.copyOfRange(s.pixels, 2 * 96, 3 * 96));
      int[] told = paint(EdgeLook.numbers(s, NOW), 1);
      assertEquals(97, told[2] >> 16);
      assertEquals(e.fray.argb()[33], s.pixels[(97 + 1) * 96 + 1]);
      assertEquals(1 + 96 + e.fray.tall() / 4, new EdgeLook.Sheet(f, e, 4, -1, -1).tall);
   }

   @Test
   void rainNightAndAPickedColourChangeIt() {
      Edge e = edge("{\"beyond\": \"#808080\", \"night\": true, \"air\": true, \"rain\": \"#804020\", \"bands\": [{\"colour\": \"#404040\"}]}");
      EdgeLook.Sheet s = new EdgeLook.Sheet(field(0, 0), e, 1, -1, -1);
      assertEquals(0xFF808080, paint(EdgeLook.numbers(s, NOW), 0)[0]);
      int[] wet = paint(EdgeLook.numbers(s, new EdgeLook.Now(0.0, 1.0, DAY, 0.0, false, true)), 0);
      assertEquals(0xFF102040, wet[0]);
      int[] night = paint(EdgeLook.numbers(s, new EdgeLook.Now(0.0, 0.0, new double[]{0.25, 0.5, 1.0}, 0.0, false, true)), 0);
      assertEquals(0xFF804020, night[0]);
      EdgeLook.Sheet picked = new EdgeLook.Sheet(field(0, 0), e, 1, 0x806040, 0x112233);
      assertEquals(0xFF406080, paint(EdgeLook.numbers(picked, NOW), 0)[0]);
      assertEquals(0xFF203040, paint(EdgeLook.numbers(picked, NOW), 6)[0]);
      assertEquals(0xFF332211, paint(EdgeLook.numbers(new EdgeLook.Sheet(field(0, 0), e, 1, -1, 0x112233), NOW), 0)[0]);
      Edge none = edge("{}");
      assertEquals(0, paint(EdgeLook.numbers(new EdgeLook.Sheet(field(0, 0), none, 1, -1, -1), NOW), 0)[0] >>> 24);
      assertEquals(0xFF406080, paint(EdgeLook.numbers(new EdgeLook.Sheet(field(0, 0), none, 1, 0x806040, -1), NOW), 0)[0]);
   }

   @Test
   void itIsDarkerAtNight() {
      Style game = Style.shipped("vanilla-game");
      assertArrayEquals(DAY, EdgeLook.light(game, false, true, 12.5), 0.001);
      assertTrue(Arrays.stream(EdgeLook.light(game, false, true, 0.0)).allMatch(v -> v < 0.75));
      assertNotEquals(1.0, EdgeLook.light(Style.shipped("golden"), false, true, 0.0)[0], 0.3);
      assertTrue(EdgeLook.light(Style.shipped("moonlit"), true, true, 12.5)[0] < 0.8);
   }
}
