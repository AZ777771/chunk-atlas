package dev.chunkatlas.engine;

import dev.chunkatlas.engine.TopLayout.Box;
import java.util.ArrayList;
import java.util.List;

public final class WaypointEditorLayout {
   public static final int SET = 0;
   public static final int MOVE = 1;
   public static final int TICK = 2;
   public static final int TICKS = 4;
   public static final int TELEPORT = TICK + TICKS;
   public static final int SHARE = TELEPORT + 1;
   public static final int DELETE = SHARE + 1;

   private static final int[][] TIERS = {{20, 8, 14, 16}, {20, 4, 12, 13}, {16, 4, 12, 13}, {16, 4, 10, 11}};
   private static final int GAP = 4;
   private static final int TICK_H = 8;

   private WaypointEditorLayout() {
   }

   public record Item(int id, Box box) {
   }

   public record Result(List<Item> items, int overflow) {
      public Box of(int id) {
         for (Item i : this.items) {
            if (i.id() == id) {
               return i.box();
            }
         }

         return null;
      }
   }

   public static Result layout(int x, int w, int top, int bottom, int moveW, int[] tickW, int scroll) {
      int[] rowOf = new int[TICKS];
      int rows = 0;
      for (int i = 0; i < TICKS; i++) {
         boolean pair = i > 0 && rowOf[i - 1] == rows - 1 && (i == 1 || rowOf[i - 2] != rows - 1) && tickW[i - 1] + GAP + tickW[i] + 8 <= w;
         if (pair) {
            rowOf[i] = rows - 1;
         } else {
            rowOf[i] = rows++;
         }
      }

      int room = bottom - top;
      int[] tier = TIERS[TIERS.length - 1];
      for (int[] t : TIERS) {
         if (height(t, rows) <= room) {
            tier = t;
            break;
         }
      }

      int ctl = tier[0];
      int need = height(tier, rows);
      int overflow = Math.max(0, need - room);
      int off = Math.max(0, Math.min(overflow, scroll));
      List<Item> items = new ArrayList<>();
      int y = top - off;
      int setW = moveW > 0 ? w - GAP - moveW : w;
      add(items, SET, x, y, setW, ctl, top, bottom);
      if (moveW > 0) {
         add(items, MOVE, x + w - moveW, y, moveW, ctl, top, bottom);
      }

      y += ctl + tier[1];
      for (int i = 0; i < TICKS; i++) {
         int tx = i > 0 && rowOf[i] == rowOf[i - 1] ? x + tickW[i - 1] + GAP + 8 : x;
         if (i > 0 && rowOf[i] != rowOf[i - 1]) {
            y += tier[2];
         }

         add(items, TICK + i, tx, y, tickW[i], TICK_H, top, bottom);
      }

      y += tier[3];
      int bw = (w - 8) / 3;
      add(items, TELEPORT, x, y, bw, ctl, top, bottom);
      add(items, SHARE, x + bw + 4, y, bw, ctl, top, bottom);
      add(items, DELETE, x + 2 * (bw + 4), y, w - 2 * (bw + 4), ctl, top, bottom);
      return new Result(items, overflow);
   }

   private static int height(int[] tier, int rows) {
      return tier[0] + tier[1] + (rows - 1) * tier[2] + tier[3] + tier[0];
   }

   private static void add(List<Item> items, int id, int x, int y, int w, int h, int top, int bottom) {
      if (y >= top && y + h <= bottom) {
         items.add(new Item(id, new Box(x, y, w, h)));
      }
   }
}
