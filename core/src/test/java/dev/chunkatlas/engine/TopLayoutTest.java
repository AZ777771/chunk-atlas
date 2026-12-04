package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.TopLayout.Box;
import dev.chunkatlas.engine.TopLayout.Plan;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TopLayoutTest {
   private static final int LEFT = 4;
   private static final int TOP = 24;
   private static final int TASKS_LEFT = 28;
   private static final int TASKS_W = 232;
   private static final int CAVE_W = 118;
   private static final int CAVE_H = 76;
   private static final int NOTE_W = 92;
   private static final int SERVER_W = 200;
   private static final int CHIP_MIN = 232;
   private static final int CHIP_WANT = 352;
   private static final int[][] SIZES = {{320, 240}, {427, 240}, {640, 360}, {854, 480}};

   private static Plan plan(int w, int h, boolean note, boolean chip, boolean cave, boolean server, boolean tasks) {
      int hi = w - 28;
      return TopLayout.edit(
         w / 2, LEFT, TOP, hi, h - 46, TASKS_LEFT, true, server ? SERVER_W : 0, note ? NOTE_W : 0,
         chip ? CHIP_MIN : 0, chip ? CHIP_WANT : 0, cave ? CAVE_W : 0, cave ? CAVE_H : 0, tasks ? TASKS_W : 0
      );
   }

   private static List<Box> boxes(Plan p) {
      List<Box> all = new ArrayList<>();
      for (Box b : new Box[]{p.server(), p.readout(), p.note(), p.chip(), p.cave(), p.tasks()}) {
         if (b != null) {
            all.add(b);
         }
      }

      return all;
   }

   private static void assertClear(Plan p, int w, String what) {
      List<Box> all = boxes(p);
      for (int a = 0; a < all.size(); a++) {
         Box b = all.get(a);
         assertTrue(b.x() >= LEFT && b.right() <= w - 28, what + ": outside the span " + b);
         assertTrue(b.y() >= TOP, what + ": above the top " + b);
         for (int c = a + 1; c < all.size(); c++) {
            assertFalse(b.overlaps(all.get(c)), what + ": " + b + " overlaps " + all.get(c));
         }
      }
   }

   @Test
   void changeWaitingWhileGeneratingAt427x240() {
      Plan p = plan(427, 240, true, true, false, false, false);
      assertFalse(p.note().overlaps(p.chip()), "note " + p.note() + " chip " + p.chip());
      assertFalse(p.note().overlaps(p.readout()));
      assertFalse(p.chip().overlaps(p.readout()));
   }

   @Test
   void everyMixAtEverySizeKeepsEveryBoxApart() {
      int mixes = 0;
      for (int[] s : SIZES) {
         for (int m = 0; m < 32; m++) {
            boolean note = (m & 1) != 0;
            boolean chip = (m & 2) != 0;
            boolean cave = (m & 4) != 0;
            boolean server = (m & 8) != 0;
            boolean tasks = (m & 16) != 0;
            Plan p = plan(s[0], s[1], note, chip, cave, server, tasks);
            String what = s[0] + "x" + s[1] + " note=" + note + " chip=" + chip + " cave=" + cave + " server=" + server + " tasks=" + tasks;
            assertClear(p, s[0], what);
            if (chip) {
               assertTrue(p.chip().w() >= CHIP_MIN && p.chip().w() <= CHIP_WANT, what + ": chip width " + p.chip().w());
            }

            assertTrue(p.readout().w() >= 80, what + ": read-out span " + p.readout().w());
            mixes++;
         }
      }

      assertEquals(128, mixes);
   }

   @Test
   void panelsStayOnTheMapAboveTheDock() {
      for (int[] s : SIZES) {
         Plan p = plan(s[0], s[1], true, true, true, true, true);
         assertTrue(p.tasks().bottom() <= s[1] - 46 && p.tasks().h() > 60, s[0] + ": tasks " + p.tasks());
         assertTrue(p.tasks().right() <= s[0] - 28, s[0] + ": tasks " + p.tasks());
      }
   }

   @Test
   void roomyScreenKeepsPanelsAtTheTop() {
      Plan p = plan(854, 480, true, true, true, false, true);
      assertEquals(TOP, p.cave().y());
      assertEquals(TOP, p.tasks().y());
      assertTrue(p.readout().x() >= p.tasks().right());
   }

   @Test
   void noteAndChipDoNotMoveTheLayoutWhenNothingIsShown() {
      Plan p = plan(427, 240, false, false, true, false, false);
      assertEquals(TOP, p.cave().y());
   }
}
