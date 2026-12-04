package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WaypointRulesTest {
   @Test
   void distanceShowsKilometresFromAThousand() {
      assertEquals("850 m", WaypointRules.distance(850.2, true, "%s m", "%s km"));
      assertEquals("1.0 km", WaypointRules.distance(999.6, true, "%s m", "%s km"));
      assertEquals("1.2 km", WaypointRules.distance(1234, true, "%s m", "%s km"));
      assertEquals("12.3 km", WaypointRules.distance(12_345, true, "%s m", "%s km"));
   }

   @Test
   void distanceInBlocksOnlyNeverSwitchesUnit() {
      assertEquals("1,234 m", WaypointRules.distance(1234, false, "%s m", "%s km"));
      assertEquals("0 m", WaypointRules.distance(0.2, false, "%s m", "%s km"));
   }

   @Test
   void deathsKeepTheNewestAndDropTheOldestFirst() {
      List<Long> times = List.of(30L, 10L, 20L, 40L);
      assertEquals(List.of(10L, 20L, 30L), WaypointRules.oldestToRemove(times, t -> t, 1));
      assertEquals(List.of(10L), WaypointRules.oldestToRemove(times, t -> t, 3));
      assertEquals(List.of(), WaypointRules.oldestToRemove(times, t -> t, 5));
      assertEquals(List.of(), WaypointRules.oldestToRemove(times, t -> t, 0));
   }

   @Test
   void deathsAlreadyWithinTheLimitStay() {
      List<Long> times = List.of(1L, 2L, 3L);
      assertEquals(List.of(), WaypointRules.oldestToRemove(times, t -> t, 3));
      assertEquals(List.of(1L, 2L), WaypointRules.oldestToRemove(times, t -> t, 1));
   }

   @Test
   void reachedIsWithinTheRadiusInThreeDimensions() {
      assertTrue(WaypointRules.reached(3, 0, 2.5, 4));
      assertTrue(WaypointRules.reached(0, 4, 0, 4));
      assertFalse(WaypointRules.reached(3, 3, 3, 4));
      assertFalse(WaypointRules.reached(4.1, 0, 0, 4));
   }

   @Test
   void lookedAtPicksTheNearestToTheCrosshairWithinTheLimit() {
      assertEquals(1, WaypointRules.lookedAt(new double[]{30, 4, 9}, 10));
      assertEquals(-1, WaypointRules.lookedAt(new double[]{30, 12}, 10));
      assertEquals(-1, WaypointRules.lookedAt(new double[]{}, 10));
      assertEquals(0, WaypointRules.lookedAt(new double[]{10, 10}, 10));
   }

   @Test
   void angleBetweenTwoDirections() {
      assertEquals(0.0, WaypointRules.angle(0, 0, 1, 0, 0, 5), 1e-9);
      assertEquals(90.0, WaypointRules.angle(0, 0, 1, 3, 0, 0), 1e-9);
      assertEquals(180.0, WaypointRules.angle(0, 0, 1, 0, 0, -2), 1e-9);
      assertEquals(180.0, WaypointRules.angle(0, 0, 1, 0, 0, 0), 1e-9);
   }

   @Test
   void commandFillsEveryPlaceholderWithTheBlockCentre() {
      String template = "/execute in {dimension} run tp @s {x} {y} {z}";
      assertEquals("execute in minecraft:the_nether run tp @s -2.5 70 100.5", WaypointRules.command(template, -3, 70, 100, "minecraft:the_nether", "Home"));
      assertEquals("say Home 0.5 0.5", WaypointRules.command("say {name} {x} {z}", 0, 0, 0, "minecraft:overworld", "Home"));
   }

   @Test
   void commandTemplateNeedsXAndZ() {
      assertTrue(WaypointRules.valid("tp @s {x} 64 {z}"));
      assertFalse(WaypointRules.valid("tp @s 1 2 3"));
      assertFalse(WaypointRules.valid("tp @s {x} 64 3"));
      assertFalse(WaypointRules.valid(""));
      assertFalse(WaypointRules.valid(null));
   }

   @Test
   void anInvalidTemplateFallsBackToTheDefault() {
      assertEquals("execute in minecraft:overworld run tp @s 1.5 64 2.5", WaypointRules.command("tp @s 1 2 3", 1, 64, 2, "minecraft:overworld", "A"));
   }

   @Test
   void aNameCannotBreakTheCommandIntoTwo() {
      assertEquals("say ab 0.5 0.5", WaypointRules.command("say {name} {x} {z}", 0, 0, 0, "minecraft:overworld", "a\nb"));
   }

   @Test
   void aNameLosesEveryControlCharacterAndTheSectionSign() {
      assertEquals("say AbC 0.5 0.5", WaypointRules.command("say {name} {x} {z}", 0, 0, 0, "minecraft:overworld", "A\tb\u0000\u007f§C"));
      assertEquals("Home", WaypointRules.cleanName("\r\u00a7Ho\tme\n"));
      assertEquals("", WaypointRules.cleanName(null));
   }

   @Test
   void coordinatesAreWrittenAsPlainDecimals() {
      String t = "tp @s {x} {y} {z}";
      assertEquals("tp @s 10000000.5 64 -19999999.5", WaypointRules.command(t, 10_000_000, 64, -20_000_000, "minecraft:overworld", ""));
      assertEquals("tp @s 29999984.5 -64 -29999983.5", WaypointRules.command(t, 29_999_984, -64, -29_999_984, "minecraft:overworld", ""));
      assertEquals("tp @s -29999983.5 0 29999984.5", WaypointRules.command(t, -29_999_984, 0, 29_999_984, "minecraft:overworld", ""));
      assertEquals("tp @s 0.5 0 0.5", WaypointRules.command(t, 0, 0, 0, "minecraft:overworld", ""));
   }

   @Test
   void rangeHidesNearAndFarWhenSet() {
      assertTrue(WaypointRules.inRange(2, 0, 0));
      assertFalse(WaypointRules.inRange(3, 4, 0));
      assertTrue(WaypointRules.inRange(4, 4, 0));
      assertFalse(WaypointRules.inRange(300, 0, 256));
      assertTrue(WaypointRules.inRange(256, 0, 256));
      assertFalse(WaypointRules.inRange(10, 16, 256));
   }

   @Test
   void setFilterShowsTheShownSetOrEverySet() {
      assertTrue(WaypointRules.inSet("Base", "base"));
      assertFalse(WaypointRules.inSet("Mines", "Base"));
      assertTrue(WaypointRules.inSet("Mines", null));
      assertTrue(WaypointRules.inSet(null, null));
      assertFalse(WaypointRules.inSet(null, "Base"));
   }

   @Test
   void aSingleKeptDeathIsJustDeath() {
      assertEquals("Death", WaypointRules.deathName(List.of(), "Death", "Death %s", 1));
      assertEquals("Death", WaypointRules.deathName(List.of("Death"), "Death", "Death %s", 1));
   }

   @Test
   void severalKeptDeathsCountUp() {
      assertEquals("Death 1", WaypointRules.deathName(List.of(), "Death", "Death %s", 3));
      assertEquals("Death 2", WaypointRules.deathName(List.of("Death 1"), "Death", "Death %s", 3));
      assertEquals("Death 4", WaypointRules.deathName(List.of("Death 1", "Death 2", "Death 3"), "Death", "Death %s", 3));
      assertEquals("Death 5", WaypointRules.deathName(List.of("Death 3", "Death 4", "Waypoint 9"), "Death", "Death %s", 3));
      assertEquals("Death 2", WaypointRules.deathName(List.of("Death"), "Death", "Death %s", 0));
      assertEquals("Death 1", WaypointRules.deathName(List.of("Home", "Death x"), "Death", "Death %s", 5));
   }

   @Test
   void twoDeathsAtOnceGetDifferentNames() {
      List<String> names = new java.util.ArrayList<>();
      for (int i = 0; i < 3; i++) {
         names.add(WaypointRules.deathName(names, "Death", "Death %s", 5));
      }

      assertEquals(List.of("Death 1", "Death 2", "Death 3"), names);
   }

   @Test
   void unknownSavedValuesGiveTheDefault() {
      assertEquals(5, WaypointRules.oneOf(new int[]{1, 3, 5}, 5, 1));
      assertEquals(1, WaypointRules.oneOf(new int[]{1, 3, 5}, 2, 1));
      assertEquals(0, WaypointRules.oneOf(new int[]{0, 4, 8, 16}, 7, 0));
   }

   @Test
   void aNumberlessDeathPatternGetsTheNumberAfterASpace() {
      assertEquals("Tod 1", WaypointRules.deathName(List.of(), "Tod", "Tod", 3));
      assertEquals("Tod 3", WaypointRules.deathName(List.of("Tod 2"), "Tod", "Tod", 3));
   }

   @Test
   void everyNameCountsForTheNextDeathNumber() {
      assertEquals("Death 3", WaypointRules.deathName(List.of("Death 2", "Home"), "Death", "Death %s", 3));
   }
}
