package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.BottomLayout.Plan;
import dev.chunkatlas.engine.TopLayout.Box;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BottomLayoutTest {
   private static final int[][] SIZES = {{427, 240}, {640, 360}, {854, 480}};
   private static final int ZOOM_W = 24;
   private static final int SCALE_W = 154;
   private static final int LEGEND_W = 232;
   private static final int TILE = 20;
   private static final int DOCK_W = 330;
   private static final int DOCK_H = 24;

   private static int keyW(int w) {
      return w - 8 - 48;
   }

   private static int barH(int n) {
      return n * TILE + (n - 1);
   }

   private static Plan map(int w, int h, boolean scale, boolean legend, boolean key, int tiles) {
      return BottomLayout.plan(w, h, false, h, 0, ZOOM_W, scale ? SCALE_W : 0, legend ? LEGEND_W : 0, key ? keyW(w) : 0, TILE, barH(tiles));
   }

   private static Plan edit(int w, int h, boolean legend) {
      return BottomLayout.plan(w, h, true, h - 4 - DOCK_H, DOCK_W, 0, 0, legend ? LEGEND_W : 0, 0, 0, 0);
   }

   private static void assertClear(Plan p, int w, int h, Box dock, String what) {
      List<Box> all = new ArrayList<>();
      for (Box b : new Box[]{p.zoom(), p.scale(), p.legend(), p.key(), p.bar(), dock}) {
         if (b != null) {
            all.add(b);
         }
      }

      for (int a = 0; a < all.size(); a++) {
         Box b = all.get(a);
         assertTrue(b.x() >= 0 && b.y() >= 0 && b.right() <= w && b.bottom() <= h, what + ": off the screen " + b);
         for (int c = a + 1; c < all.size(); c++) {
            assertFalse(b.overlaps(all.get(c)), what + ": " + b + " overlaps " + all.get(c));
         }
      }
   }

   @Test
   void legendChipAt640WideKeepsClearOfTheScaleBar() {
      Plan p = map(640, 360, true, true, false, 2);
      assertFalse(p.scale().overlaps(p.legend()), "scale " + p.scale() + " legend " + p.legend());
   }

   @Test
   void zoomButtonsWithTheLoadedKeyAt427x240() {
      Plan p = map(427, 240, false, false, true, 4);
      assertFalse(p.bar().overlaps(p.key()), "bar " + p.bar() + " key " + p.key());
      assertFalse(p.zoom().overlaps(p.key()), "zoom " + p.zoom() + " key " + p.key());
   }

   @Test
   void everyMixInMapModeKeepsEveryBoxApart() {
      int mixes = 0;
      for (int[] s : SIZES) {
         for (int m = 0; m < 8; m++) {
            for (int tiles = 1; tiles <= 4; tiles++) {
               boolean scale = (m & 1) != 0;
               boolean legend = (m & 2) != 0;
               boolean key = (m & 4) != 0;
               String what = s[0] + "x" + s[1] + " map scale=" + scale + " legend=" + legend + " key=" + key + " tiles=" + tiles;
               assertClear(map(s[0], s[1], scale, legend, key, tiles), s[0], s[1], null, what);
               mixes++;
            }
         }
      }

      assertTrue(mixes == 96, "mixes " + mixes);
   }

   @Test
   void legendChipAboveTheDockInEditMode() {
      for (int[] s : SIZES) {
         for (int on = 0; on < 2; on++) {
            Box dock = new Box((s[0] - DOCK_W) / 2, s[1] - 4 - DOCK_H, DOCK_W, DOCK_H);
            assertClear(edit(s[0], s[1], on == 1), s[0], s[1], dock, s[0] + "x" + s[1] + " edit legend=" + on);
         }
      }
   }
}
