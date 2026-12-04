package dev.chunkatlas.engine;

public final class TopLayout {
   private static final int GAP = 4;
   private static final int ROW_GAP = 2;
   private static final int MIN_ROOM = 80;
   private static final int TEXT_H = 9;
   private static final int NOTE_H = 12;
   private static final int CHIP_H = 16;

   private TopLayout() {
   }

   public record Box(int x, int y, int w, int h) {
      public int right() {
         return this.x + this.w;
      }

      public int bottom() {
         return this.y + this.h;
      }

      public boolean overlaps(Box o) {
         return this.x < o.right() && o.x < this.right() && this.y < o.bottom() && o.y < this.bottom();
      }
   }

   public record Plan(Box server, Box readout, Box note, Box chip, Box cave, Box tasks, int lo, int rowsBottom) {
   }

   public static Plan edit(
      int centre, int left, int top, int hi, int bottom, int tasksLeft, boolean readout, int serverW, int noteW, int chipMin, int chipWant, int caveW, int caveH, int tasksW
   ) {
      caveW = Math.min(caveW, Math.max(0, hi - left));
      int caveRight = caveW > 0 ? left + caveW : 0;
      int tasksX = tasksLeft;
      if (caveW > 0) {
         tasksX = Math.max(tasksX, caveRight + GAP);
      }

      tasksW = tasksW > 0 ? Math.min(tasksW, Math.max(1, hi - tasksX)) : 0;
      int panelsRight = Math.max(caveRight, tasksW > 0 ? tasksX + tasksW : 0);
      int besideLo = panelsRight > 0 ? panelsRight + GAP : left;
      int need = Math.max(Math.max(readout || serverW > 0 ? MIN_ROOM : 0, noteW > 0 ? Math.min(noteW, MIN_ROOM) : 0), chipWant > 0 ? chipMin : 0);
      boolean beside = hi - besideLo >= need;
      int lo = beside ? besideLo : left;
      int span = Math.max(0, hi - lo);
      int y = top;
      TopLayout.Box server = null;
      TopLayout.Box rd = null;
      TopLayout.Box note = null;
      TopLayout.Box chip = null;
      if (serverW > 0) {
         server = new Box(lo, y, Math.min(serverW, span), TEXT_H);
         y += TEXT_H + ROW_GAP;
      }

      if (readout) {
         rd = new Box(lo, y, span, TEXT_H);
         y += TEXT_H + ROW_GAP;
      }

      if (noteW > 0) {
         int w = Math.min(noteW, span);
         note = new Box(hi - w, y, w, NOTE_H);
         y += NOTE_H + ROW_GAP;
      }

      if (chipWant > 0) {
         int w = Math.max(chipMin, Math.min(chipWant, span));
         chip = new Box(Math.max(lo, Math.min(centre - w / 2, hi - w)), y, w, CHIP_H);
         y += CHIP_H + ROW_GAP;
      }

      int panelTop = beside ? top : y;
      Box cave = caveW > 0 ? new Box(left, panelTop, caveW, caveH) : null;
      Box tasks = tasksW > 0 ? new Box(tasksX, panelTop, tasksW, Math.max(0, bottom - panelTop)) : null;
      return new Plan(server, rd, note, chip, cave, tasks, lo, y);
   }
}
