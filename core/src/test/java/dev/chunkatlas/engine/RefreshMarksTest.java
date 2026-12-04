package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RefreshMarksTest {
   private static long key(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   private static Set<Long> view(long... keys) {
      Set<Long> out = new LinkedHashSet<>();
      for (long k : keys) {
         out.add(k);
      }

      return out;
   }

   @Test
   void aMarkIsDueAtFiveFifteenAndFortyFiveSecondsThenGone() {
      RefreshMarks marks = new RefreshMarks();
      long a = key(0, 0);
      Set<Long> in = view(a);
      marks.drop(a, 1000L);
      assertTrue(marks.due(5999L, in, 0, 0, 64).isEmpty());
      assertEquals(List.of(a), marks.due(6000L, in, 0, 0, 64));
      marks.done(List.of(a), 6000L);
      assertTrue(marks.due(15999L, in, 0, 0, 64).isEmpty());
      assertEquals(List.of(a), marks.due(16000L, in, 0, 0, 64));
      marks.done(List.of(a), 16000L);
      assertTrue(marks.due(45999L, in, 0, 0, 64).isEmpty());
      assertEquals(List.of(a), marks.due(46000L, in, 0, 0, 64));
      marks.done(List.of(a), 46000L);
      assertEquals(0, marks.size());
      assertTrue(marks.due(1_000_000L, in, 0, 0, 64).isEmpty());
   }

   @Test
   void aLateRefreshDoesNotMakeTheNextOneDueAtOnce() {
      RefreshMarks marks = new RefreshMarks();
      long a = key(0, 0);
      Set<Long> in = view(a);
      marks.drop(a, 0L);
      assertEquals(List.of(a), marks.due(20_000L, in, 0, 0, 64));
      marks.done(List.of(a), 20_000L);
      assertTrue(marks.due(29_999L, in, 0, 0, 64).isEmpty());
      assertEquals(List.of(a), marks.due(30_000L, in, 0, 0, 64));
      marks.done(List.of(a), 31_000L);
      assertTrue(marks.due(60_999L, in, 0, 0, 64).isEmpty());
      assertEquals(List.of(a), marks.due(61_000L, in, 0, 0, 64));
   }

   @Test
   void aRegionLeavingTheViewDropsItsMark() {
      RefreshMarks marks = new RefreshMarks();
      long a = key(0, 0);
      long b = key(1, 0);
      marks.drop(a, 0L);
      marks.drop(b, 0L);
      marks.keepOnly(view(b));
      assertEquals(1, marks.size());
      assertEquals(List.of(b), marks.due(6000L, view(b), 0, 0, 64));
      assertTrue(marks.due(6000L, view(a), 0, 0, 64).isEmpty());
      assertEquals(0, marks.size());
   }

   @Test
   void aRegionOutOfViewIsNeverDueAndIsForgotten() {
      RefreshMarks marks = new RefreshMarks();
      marks.drop(key(9, 9), 0L);
      assertTrue(marks.due(6000L, view(key(0, 0)), 0, 0, 64).isEmpty());
      assertEquals(0, marks.size());
   }

   @Test
   void aSecondDropWhileMarkedRestartsTheSchedule() {
      RefreshMarks marks = new RefreshMarks();
      long a = key(2, 2);
      Set<Long> in = view(a);
      marks.drop(a, 0L);
      marks.done(List.of(a), 5000L);
      marks.done(List.of(a), 15000L);
      marks.drop(a, 40_000L);
      assertEquals(1, marks.size());
      assertTrue(marks.due(44_999L, in, 2, 2, 64).isEmpty());
      assertEquals(List.of(a), marks.due(45_000L, in, 2, 2, 64));
      marks.done(List.of(a), 45_000L);
      assertEquals(List.of(a), marks.due(55_000L, in, 2, 2, 64));
   }

   @Test
   void neverMoreThanTheRegionsInViewAndSixtyFourNearestFirst() {
      RefreshMarks marks = new RefreshMarks();
      Set<Long> in = new LinkedHashSet<>();
      for (int x = 0; x < 100; x++) {
         in.add(key(x, 0));
         marks.drop(key(x, 0), 0L);
      }

      for (int x = 100; x < 200; x++) {
         marks.drop(key(x, 0), 0L);
      }

      assertEquals(200, marks.size());
      marks.keepOnly(in);
      assertEquals(100, marks.size());
      List<Long> picked = marks.due(10_000L, in, 50.5, 0.5, 64);
      assertEquals(64, picked.size());
      assertEquals(key(50, 0), (long)picked.get(0));
      for (long k : picked) {
         assertTrue(Math.abs((int)(k >> 32) - 50) <= 32);
      }

      marks.done(picked, 10_000L);
      assertEquals(100, marks.size());
      assertEquals(36, marks.due(10_000L, in, 50.5, 0.5, 64).size());
   }
}
