package dev.chunkatlas.engine;

import dev.chunkatlas.engine.TopLayout.Box;
import java.util.ArrayList;
import java.util.List;

public final class LabelPlacer {
   public static final int HEIGHT = 10;

   private LabelPlacer() {
   }

   public static boolean[] place(boolean[] wanted, int[] xs, int[] ys, int[] ws, int max) {
      boolean[] out = new boolean[wanted.length];
      List<Box> placed = new ArrayList<>();
      for (int i = 0; i < wanted.length && placed.size() < max; i++) {
         if (!wanted[i]) {
            continue;
         }

         Box box = new Box(xs[i] - ws[i] / 2, ys[i] - HEIGHT / 2, ws[i], HEIGHT);
         boolean free = true;
         for (Box other : placed) {
            if (box.overlaps(other)) {
               free = false;
               break;
            }
         }

         if (free) {
            placed.add(box);
            out[i] = true;
         }
      }

      return out;
   }
}
