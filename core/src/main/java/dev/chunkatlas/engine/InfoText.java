package dev.chunkatlas.engine;

import java.util.List;
import java.util.function.ToIntFunction;

public final class InfoText {
   public static final float[] STEPS = {0.5F, 0.75F, 1.0F, 1.5F};
   private static final int MARGIN = 2;

   private InfoText() {
   }

   public static float autoScale(int boxWidth, int longest) {
      int at = boxWidth < 64 ? 0 : boxWidth < 96 ? 1 : boxWidth < 170 ? 2 : 3;
      int room = boxWidth - 2 * MARGIN;
      while (at > 0 && Math.ceil(longest * STEPS[at]) > room) {
         at--;
      }

      return STEPS[at];
   }

   public static int lineHeight(float scale) {
      return Math.max(6, Math.round(10 * scale));
   }

   public static int boxHeight(int lines, float scale) {
      return lines == 0 ? 0 : 2 + lines * lineHeight(scale) + 3;
   }

   public static float fitScale(float wanted, int box, int screenH, java.util.function.ToIntFunction<Float> heightAt) {
      int at = 0;
      for (int i = 0; i < STEPS.length; i++) {
         if (STEPS[i] <= wanted + 0.001F) {
            at = i;
         }
      }

      while (at > 0 && box + heightAt.applyAsInt(STEPS[at]) > screenH) {
         at--;
      }

      return STEPS[at];
   }

   public static int fitBox(int box, int screenH, int height) {
      return Math.max(16, Math.min(box, screenH - height));
   }

   public static List<String> wrap(String line, int room, ToIntFunction<String> width) {
      if (width.applyAsInt(line) <= room) {
         return List.of(line);
      }

      int cut = -1;
      for (int i = 1; i < line.length(); i++) {
         if (line.charAt(i) == ' ') {
            if (width.applyAsInt(line.substring(0, i)) > room) {
               break;
            }

            cut = i;
         }
      }

      if (cut > 0) {
         String first = line.substring(0, cut);
         String second = line.substring(cut + 1).strip();
         if (first.endsWith(" ·")) {
            first = first.substring(0, first.length() - 2);
         } else if (second.startsWith("· ")) {
            second = second.substring(2);
         }

         return List.of(first, second);
      }

      int n = 1;
      while (n < line.length() - 1 && width.applyAsInt(line.substring(0, n + 1)) <= room) {
         n++;
      }

      return List.of(line.substring(0, n), line.substring(n));
   }
}
