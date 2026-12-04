package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class StyleTest {
   @Test
   void styleSurvivesWritingAndReading() {
      for (String name : Style.SHIPPED) {
         Style s = Style.shipped(name).with(Style.LEAN, 0.375).with(Style.INK_COLOUR, 0x00102F);
         assertEquals(s, Style.read(s.write()), name);
      }
   }

   @Test
   void everyShippedStyleIsThere() {
      assertEquals(Style.classic(), Style.shipped("classic"));
      for (String name : Style.SHIPPED) {
         if (!name.equals("classic")) {
            assertNotEquals(Style.classic(), Style.shipped(name), name);
         }
      }

      assertEquals(Style.classic(), Style.shipped("no such style"));
   }

   @Test
   void straightDownIsTheSameStyleWithAnotherSun() {
      for (String name : Style.SHIPPED) {
         Style s = Style.shipped(name);
         assertEquals(0.5, s.get(Style.LEAN), name);
         assertEquals(s.with(Style.LEAN, 0.0).with(Style.SUN_SOUTH, -0.4), s.flat(), name);
      }

      assertEquals(0.25, Style.classic().with(Style.FLAT_SUN_SOUTH, 0.25).flat().get(Style.SUN_SOUTH));
   }

   @Test
   void everyLookButClassicMoves() {
      for (String name : Style.SHIPPED) {
         Style s = Style.shipped(name);
         assertEquals(name.equals("classic") ? 0.0 : 1.0, s.get(Style.MOTION_WATER), name);
         assertEquals(1.0, s.get(Style.MOTION_WATER_SPEED), name);
         assertEquals(s.still(), s.still().still(), name);
         assertEquals(0.0, s.still().get(Style.MOTION_WATER), name);
         assertEquals(s.writeStill(), s.still().writeStill(), name);
         assertEquals(s.writeStill(), s.with(Style.MOTION_WATER, 1.7).with(Style.MOTION_WATER_SPEED, 0.2).writeStill(), name);
      }
   }

   @Test
   void badTextGivesClassic() {
      for (String text : new String[]{"", "{", "nonsense", "[1, 2]", "{\"lean\" 1}", "{\"lean\": 0.2", "{\"lean\": \"", "\u0000", "{\"a\": [[[}"}) {
         assertEquals(Style.classic(), Style.read(text), text);
      }
   }

   @Test
   void unknownIsSkippedAndTheRestRead() {
      Style s = Style.read("{\"new\": {\"lean\": 1, \"x\": [1, \"}\"]}, \"other\": true, \"shadows\": null, \"walls\": \"dark\", \"ink-colour\": 7, \"lean\": 0.25}");
      assertEquals(Style.classic().with(Style.LEAN, 0.25).with(Style.INK_COLOUR, 7), s);
   }

   @Test
   void numbersAreKeptWithinTheirLimits() {
      Style s = Style.read("{\"lean\": 900, \"sun-up\": -4, \"brightness\": NaN, \"ink-drop\": 1e999}");
      assertEquals(1.0, s.get(Style.LEAN));
      assertEquals(0.2, s.get(Style.SUN_UP));
      assertEquals(Style.BRIGHTNESS.normal, s.get(Style.BRIGHTNESS));
      assertEquals(Style.INK_DROP.most, s.get(Style.INK_DROP));
      assertEquals(0.0, Style.classic().with(Style.SHADOWS, -1.0).get(Style.SHADOWS));
   }
}
