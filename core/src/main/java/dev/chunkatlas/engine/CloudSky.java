package dev.chunkatlas.engine;

public final class CloudSky {
   public static final int SIDE = 1024;
   private static final double FADE_FROM = 3.0;
   private static final double FADE_TO = 4.0;
   private static final int STEPS = 4;
   private static final int BINS = 1 << 14;
   private static final double[][] PARTS = {{0.085, 0.0, 0.60}, {0.2, 9.0, 0.28}, {0.5, 0.0, 0.12}};

   private CloudSky() {
   }

   public static boolean needed(double drawn, double shadows) {
      return drawn > 0.0 || shadows > 0.0;
   }

   public static double fade(double blockPixels) {
      if (blockPixels >= FADE_TO) {
         return 0.0;
      }

      return blockPixels < FADE_FROM ? 1.0 : 1.0 - Math.floor((blockPixels - FADE_FROM) * STEPS / (FADE_TO - FADE_FROM)) / STEPS;
   }

   public record Shown(double drawn, double shadows) {
   }

   public static Shown shown(Style s, boolean on, double blockPixels) {
      double shadows = on ? s.get(Style.LIVE_CLOUDS) : 0.0;
      return new Shown(on && blockPixels >= 1.0 ? (1.0 - s.get(Style.CLOUD_THROUGH)) * fade(blockPixels) : 0.0, shadows);
   }

   private static double hash(double x, double y) {
      double px = fract(x * 0.1031);
      double py = fract(y * 0.1030);
      double d = px * (py + 33.33) + py * (px + 33.33);
      px += d;
      py += d;
      return fract((px + py) * px * 40.0);
   }

   private static double fract(double v) {
      return v - Math.floor(v);
   }

   private static double waves(double f) {
      return Math.floor(f * 1024.0 + 0.5) / 1024.0;
   }

   static double fieldAt(int x, int y) {
      double v = 0.0;
      for (double[] part : PARTS) {
         double f = waves(part[0]);
         double wide = f * SIDE;
         double px = x * f + part[1];
         double py = y * f + part[1];
         double ix = Math.floor(px);
         double iy = Math.floor(py);
         double fx = smooth(px - ix);
         double fy = smooth(py - iy);
         long ax = Math.floorMod((long)ix, (long)wide);
         long ay = Math.floorMod((long)iy, (long)wide);
         long bx = Math.floorMod((long)ix + 1, (long)wide);
         long by = Math.floorMod((long)iy + 1, (long)wide);
         double top = hash(ax, ay) + (hash(bx, ay) - hash(ax, ay)) * fx;
         double low = hash(ax, by) + (hash(bx, by) - hash(ax, by)) * fx;
         v += (top + (low - top) * fy) * part[2];
      }

      return v;
   }

   private static double smooth(double f) {
      return f * f * (3.0 - 2.0 * f);
   }

   static float[] field() {
      float[] out = new float[SIDE * SIDE];
      for (double[] part : PARTS) {
         double f = waves(part[0]);
         int wide = (int)(f * SIDE);
         double[] corners = new double[wide * wide];
         for (int y = 0; y < wide; y++) {
            for (int x = 0; x < wide; x++) {
               corners[y * wide + x] = hash(x, y);
            }
         }

         for (int y = 0; y < SIDE; y++) {
            double py = y * f + part[1];
            double iy = Math.floor(py);
            double fy = smooth(py - iy);
            int ay = Math.floorMod((long)iy, wide) * wide;
            int by = Math.floorMod((long)iy + 1, wide) * wide;
            for (int x = 0; x < SIDE; x++) {
               double px = x * f + part[1];
               double ix = Math.floor(px);
               double fx = smooth(px - ix);
               int ax = Math.floorMod((long)ix, wide);
               int bx = Math.floorMod((long)ix + 1, wide);
               double top = corners[ay + ax] + (corners[ay + bx] - corners[ay + ax]) * fx;
               double low = corners[by + ax] + (corners[by + bx] - corners[by + ax]) * fx;
               out[y * SIDE + x] += (float)((top + (low - top) * fy) * part[2]);
            }
         }
      }

      return out;
   }

   public static int[] picture(double cover) {
      float[] all = field();
      int[] count = new int[BINS];
      for (float v : all) {
         count[bin(v)]++;
      }

      long want = Math.round(Math.max(0.0, Math.min(1.0, cover)) * all.length);
      long have = 0;
      int from = BINS;
      while (from > 0 && have + count[from - 1] <= want) {
         have += count[--from];
      }

      int[] out = new int[all.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = bin(all[i]) >= from ? 0xFFFFFFFF : 0xFF000000;
      }

      return out;
   }

   private static int bin(float v) {
      return Math.max(0, Math.min(BINS - 1, (int)(v * BINS)));
   }
}
