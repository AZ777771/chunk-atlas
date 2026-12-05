package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.chunkatlas.engine.InfoLines.Entry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class InfoLinesTest {
   private static List<String> ids(List<Entry> list) {
      List<String> out = new ArrayList<>();
      for (Entry e : list) {
         out.add(e.id() + (e.on() ? "+" : "-"));
      }

      return out;
   }

   @Test
   void defaultsShowOnlyCoordinatesInTodaysOrder() {
      assertEquals(List.of("coords+", "biome-", "light-", "time-", "angle-", "chunk-", "dimension-", "weather-", "real_time-", "facing-", "speed-"), ids(InfoLines.defaults()));
   }

   @Test
   void oldFlagsBecomeTheSameLinesInTodaysOrder() {
      List<Entry> list = InfoLines.fromFlags(false, true, true, false, true);
      assertEquals(List.of("coords-", "biome+", "light+", "time-", "angle+", "chunk-", "dimension-", "weather-", "real_time-", "facing-", "speed-"), ids(list));
   }

   @Test
   void unknownIdsAreDroppedAndMissingOnesAppendedOff() {
      List<Entry> read = List.of(new Entry("weather", true), new Entry("bogus", true), new Entry("coords", true), new Entry("weather", false), new Entry(null, true));
      assertEquals(List.of("weather+", "coords+", "biome-", "light-", "time-", "angle-", "chunk-", "dimension-", "real_time-", "facing-", "speed-"), ids(InfoLines.checked(read)));
   }

   @Test
   void aMissingListGivesTheDefaults() {
      assertEquals(InfoLines.defaults(), InfoLines.checked(null));
   }

   @Test
   void speedSettlesOnBlocksASecondAndLeavesOutTeleports() {
      double v = 0.0;
      for (int i = 0; i < 40; i++) {
         v = InfoLines.speed(v, 4.317 / 20.0);
      }

      assertEquals(4.317, v, 0.01);
      assertEquals(v, InfoLines.speed(v, 900.0));
      for (int i = 0; i < 40; i++) {
         v = InfoLines.speed(v, 0.0);
      }

      assertEquals(0.0, v);
   }

   @Test
   void movingDownAndUpSwapsWithTheNeighbour() {
      List<Entry> list = InfoLines.defaults();
      assertEquals("biome-", ids(InfoLines.move(list, 0, 1)).get(0));
      assertEquals("coords+", ids(InfoLines.move(list, 0, 1)).get(1));
      assertEquals("biome-", ids(InfoLines.move(list, 1, -1)).get(0));
   }

   @Test
   void movingPastEitherEndChangesNothing() {
      List<Entry> list = InfoLines.defaults();
      assertEquals(list, InfoLines.move(list, 0, -1));
      assertEquals(list, InfoLines.move(list, list.size() - 1, 1));
      assertEquals(list, InfoLines.move(list, 99, 1));
   }

   @Test
   void theClockReadsInTwentyFourHours() {
      assertEquals("00:00", InfoLines.clock(0, 0, true));
      assertEquals("12:00", InfoLines.clock(12, 0, true));
      assertEquals("23:59", InfoLines.clock(23, 59, true));
   }

   @Test
   void theClockReadsInTwelveHours() {
      assertEquals("12:00 AM", InfoLines.clock(0, 0, false));
      assertEquals("12:00 PM", InfoLines.clock(12, 0, false));
      assertEquals("11:59 PM", InfoLines.clock(23, 59, false));
      assertEquals("9:05 AM", InfoLines.clock(9, 5, false));
   }
}
