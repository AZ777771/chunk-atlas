package dev.chunkatlas.theme;

import java.util.function.Consumer;
import java.util.function.Function;

public final class BlockSide {
   public static final int SIDE = 16;
   private static final double CONTRAST = 4.5;
   private static final double LIGHT = 1.35;
   private static final double SHADE = 0.6;

   private BlockSide() {
   }

   public static <T> T orNormal(String id, String normal, Function<String, T> find, Consumer<String> log) {
      T found = find.apply(id);
      if (found == null && !id.equals(normal)) {
         log.accept("The minimap's frame can't be made of " + id + " (no such block, or not a full one); using " + normal);
         found = find.apply(normal);
      }

      return found;
   }

   public static int[] of(int width, int height, int[] argb, int percent) {
      int[] out = square(width, height, argb);
      double by = 1.0 - Math.max(0, Math.min(90, percent)) / 100.0;
      int[] dark = times(out, by);
      while (by > 0.05 && contrast(dark) < CONTRAST) {
         by -= 0.03;
         dark = times(out, by);
      }

      return dark;
   }

   public static int[] square(int width, int height, int[] argb) {
      int side = Math.min(width, height);
      int[] out = new int[SIDE * SIDE];
      for (int i = 0; i < out.length; i++) {
         out[i] = box(width, side, argb, i % SIDE, i / SIDE);
      }

      return out;
   }

   public static double contrast(int[] argb) {
      double[] light = new double[argb.length];
      for (int i = 0; i < argb.length; i++) {
         light[i] = 0.2126 * linear(argb[i] >> 16 & 0xFF) + 0.7152 * linear(argb[i] >> 8 & 0xFF) + 0.0722 * linear(argb[i] & 0xFF);
      }

      java.util.Arrays.sort(light);
      return 1.05 / (light[light.length * 9 / 10] + 0.05);
   }

   public static int[] edged(int[] side) {
      int n = SIDE + 2;
      int[] out = new int[n * n];
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            int c = side[(y + SIDE - 1) % SIDE * SIDE + (x + SIDE - 1) % SIDE];
            out[y * n + x] = x == 0 || y == 0 ? lit(c, true) : x == n - 1 || y == n - 1 ? lit(c, false) : c;
         }
      }

      return out;
   }

   public static int lit(int argb, boolean light) {
      return light ? times(argb, LIGHT) : times(argb, SHADE);
   }

   private static double linear(int v) {
      double c = v / 255.0;
      return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
   }

   private static int[] times(int[] argb, double by) {
      int[] out = new int[argb.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = times(argb[i], by);
      }

      return out;
   }

   private static int times(int argb, double by) {
      int out = argb >>> 24;
      for (int s = 16; s >= 0; s -= 8) {
         out = out << 8 | Math.min(0xFF, (int)Math.round((argb >>> s & 0xFF) * by));
      }

      return out;
   }

   private static int box(int width, int side, int[] argb, int x, int y) {
      int x0 = x * side / SIDE;
      int y0 = y * side / SIDE;
      int x1 = Math.max(x0 + 1, (x + 1) * side / SIDE);
      int y1 = Math.max(y0 + 1, (y + 1) * side / SIDE);
      long[] sum = new long[3];
      for (int b = y0; b < y1; b++) {
         for (int a = x0; a < x1; a++) {
            int c = argb[b * width + a];
            for (int i = 0; i < 3; i++) {
               sum[i] += (c >> i * 8 & 0xFF) * (c >>> 24);
            }
         }
      }

      long all = 255L * (x1 - x0) * (y1 - y0);
      return 0xFF000000 | (int)(sum[2] / all) << 16 | (int)(sum[1] / all) << 8 | (int)(sum[0] / all);
   }
}
