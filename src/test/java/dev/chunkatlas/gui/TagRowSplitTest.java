package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TagRowSplitTest {
   private static final int H = RuleList.H;

   private static void check(int w, int fieldW, int opW, boolean hasValue) {
      int[] p = RuleList.tagRow(w, fieldW, opW, hasValue);
      String what = "w=" + w + " field=" + fieldW + " op=" + opW + " value=" + hasValue;
      int pathX = p[0];
      int pathW = p[1];
      int pathLine = p[2];
      assertTrue(pathW >= RuleList.TAG_PATH_MIN, "path too narrow, " + what);
      assertTrue(pathX >= 0 && pathX + pathW <= w, "path outside, " + what);
      int[][] boxes = new int[4][];
      boxes[0] = new int[]{0, 0, fieldW};
      boxes[1] = new int[]{0, fieldW + 3, opW};
      boxes[2] = new int[]{pathLine, pathX, pathW};
      boxes[3] = new int[]{0, w - H, H};
      int count = 4;
      if (hasValue) {
         assertTrue(p[4] >= RuleList.TAG_VALUE_MIN, "value too narrow, " + what);
         assertTrue(p[3] >= 0 && p[3] + p[4] <= w, "value outside, " + what);
         boxes = java.util.Arrays.copyOf(boxes, 5);
         boxes[4] = new int[]{p[5], p[3], p[4]};
         count = 5;
      }

      for (int a = 0; a < count; a++) {
         for (int b = a + 1; b < count; b++) {
            boolean overlap = boxes[a][0] == boxes[b][0] && boxes[a][1] < boxes[b][1] + boxes[b][2] && boxes[b][1] < boxes[a][1] + boxes[a][2];
            assertTrue(!overlap, "boxes " + a + " and " + b + " overlap, " + what);
         }
      }

      assertEquals(boxes[0][0], 0);
      int lastLine = 0;
      for (int a = 0; a < count; a++) {
         lastLine = Math.max(lastLine, boxes[a][0]);
      }

      assertEquals(lastLine + 1, p[6], what);
   }

   @Test
   void tagRowFitsAtTheWidthsOfA427By240Screen() {
      for (int w : new int[]{162, 152}) {
         for (int fieldW : new int[]{56, 58}) {
            for (int opW = 22; opW <= 64; opW++) {
               check(w, fieldW, opW, true);
               check(w, fieldW, opW, false);
            }
         }
      }
   }

   @Test
   void tagRowFitsAtWiderListsAndKeepsOneLineWhenThereIsRoom() {
      for (int w = 150; w <= 500; w += 7) {
         check(w, Math.max(56, Math.min(84, w * 36 / 100)), 30, true);
         check(w, Math.max(56, Math.min(84, w * 36 / 100)), 45, false);
      }

      assertEquals(1, RuleList.tagRow(400, 84, 30, true)[6]);
      assertEquals(2, RuleList.tagRow(162, 58, 42, true)[6]);
   }
}
