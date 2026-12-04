package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.TopLayout.Box;
import dev.chunkatlas.engine.WaypointEditorLayout.Item;
import dev.chunkatlas.engine.WaypointEditorLayout.Result;
import org.junit.jupiter.api.Test;

class WaypointEditorLayoutTest {
   private static final int[][] SIZES = {{427, 240}, {640, 360}, {854, 480}};
   private static final int FOOTER = 30;
   private static final int[] TICK_W = {92, 102, 136, 64};

   private static Result at(int width, int height, boolean move, int scroll) {
      int w = Math.min(width - 16, 480);
      int h = Math.min(height - 16, 300);
      int x0 = (width - w) / 2;
      int y0 = (height - h) / 2;
      int inner = w - 20;
      int rightW = Math.max(150, Math.min(188, inner * 2 / 5));
      int rightX = x0 + 10 + inner - rightW;
      int top = y0 + 28 + 81;
      return WaypointEditorLayout.layout(rightX, rightW, top, y0 + h - FOOTER - 4, move ? 58 : 0, TICK_W, scroll);
   }

   @Test
   void noRowMeetsTheFooterOrLeavesThePanelAtEachSize() {
      for (int[] s : SIZES) {
         for (boolean move : new boolean[]{true, false}) {
            Result r = at(s[0], s[1], move, 0);
            int w = Math.min(s[0] - 16, 480);
            int h = Math.min(s[1] - 16, 300);
            int x0 = (s[0] - w) / 2;
            int y0 = (s[1] - h) / 2;
            assertEquals(0, r.overflow(), s[0] + "x" + s[1]);
            assertEquals(move ? 9 : 8, r.items().size(), s[0] + "x" + s[1]);
            Box footer = new Box(x0, y0 + h - FOOTER, w, FOOTER);
            Box panel = new Box(x0, y0, w, h);
            for (Item i : r.items()) {
               assertFalse(i.box().overlaps(footer), s[0] + "x" + s[1] + " id " + i.id());
               assertTrue(i.box().x() >= panel.x() && i.box().right() <= panel.right() && i.box().y() >= panel.y() && i.box().bottom() <= panel.bottom(), "id " + i.id());
            }
         }
      }
   }

   @Test
   void rowsInOneColumnNeverOverlapEachOther() {
      for (int[] s : SIZES) {
         Result r = at(s[0], s[1], true, 0);
         for (Item a : r.items()) {
            for (Item b : r.items()) {
               if (a.id() < b.id()) {
                  assertFalse(a.box().overlaps(b.box()), s[0] + "x" + s[1] + " " + a.id() + " " + b.id());
               }
            }
         }
      }
   }

   @Test
   void moveHereSharesTheSetRow() {
      Result r = at(427, 240, true, 0);
      assertEquals(r.of(WaypointEditorLayout.SET).y(), r.of(WaypointEditorLayout.MOVE).y());
      assertNull(at(427, 240, false, 0).of(WaypointEditorLayout.MOVE));
   }

   @Test
   void tooShortAColumnScrollsAndShowsOnlyWholeRows() {
      Result r = WaypointEditorLayout.layout(0, 160, 100, 140, 58, TICK_W, 0);
      assertTrue(r.overflow() > 0);
      assertNotNull(r.of(WaypointEditorLayout.SET));
      assertNull(r.of(WaypointEditorLayout.DELETE));
      Result end = WaypointEditorLayout.layout(0, 160, 100, 140, 58, TICK_W, 999);
      assertNotNull(end.of(WaypointEditorLayout.DELETE));
      assertNull(end.of(WaypointEditorLayout.SET));
      for (Item i : end.items()) {
         assertTrue(i.box().y() >= 100 && i.box().bottom() <= 140);
      }
   }
}
