package dev.chunkatlas.engine;

import dev.chunkatlas.engine.TopLayout.Box;
import java.util.ArrayList;
import java.util.List;

public final class BottomLayout {
   private static final int MARGIN = 4;
   private static final int GAP = 4;
   private static final int ZOOM_H = 9;
   private static final int SCALE_H = 16;
   private static final int LEGEND_H = 16;
   private static final int KEY_H = 22;

   private BottomLayout() {
   }

   public record Plan(Box zoom, Box scale, Box legend, Box key, Box bar) {
   }

   public static Plan plan(int w, int h, boolean editing, int dockTop, int dockW, int zoomW, int scaleW, int legendW, int keyW, int barW, int barH) {
      Box zoom = zoomW > 0 ? new Box((w - zoomW) / 2, h - MARGIN - ZOOM_H, zoomW, ZOOM_H) : null;
      Box bar = barW > 0 ? new Box(w - MARGIN - barW, h - MARGIN - barH, barW, barH) : null;
      List<Box> placed = new ArrayList<>();
      for (Box b : new Box[]{zoom, bar, editing ? new Box((w - dockW) / 2, dockTop, dockW, Math.max(0, h - dockTop)) : null}) {
         if (b != null) {
            placed.add(b);
         }
      }

      Box scale = scaleW > 0 ? put(placed, w, MARGIN + 4, h - MARGIN - 2, scaleW, SCALE_H, true) : null;
      int legendFloor = editing ? dockTop - 8 - 12 : h - MARGIN;
      Box legend = legendW > 0 ? put(placed, w, MARGIN, legendFloor, legendW, LEGEND_H, true) : null;
      Box key = keyW > 0 ? put(placed, w, (w - keyW) / 2, h - MARGIN - ZOOM_H - 4, keyW, KEY_H, false) : null;
      return new Plan(zoom, scale, legend, key, bar);
   }

   private static Box put(List<Box> placed, int w, int x, int floor, int bw, int bh, boolean slide) {
      int y = floor - bh;
      int at = x;
      for (int guard = 0; guard < 256; guard++) {
         Box b = new Box(at, y, bw, bh);
         int top = Integer.MAX_VALUE;
         int right = 0;
         for (Box o : placed) {
            if (b.overlaps(o)) {
               top = Math.min(top, o.y());
               right = Math.max(right, o.right());
            }
         }

         if (top == Integer.MAX_VALUE || y <= 0) {
            placed.add(b);
            return b;
         }

         if (slide && right + GAP + bw <= w - MARGIN) {
            at = right + GAP;
         } else {
            y = Math.max(0, top - GAP - bh);
            at = x;
         }
      }

      Box b = new Box(at, y, bw, bh);
      placed.add(b);
      return b;
   }
}
