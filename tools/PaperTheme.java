import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

public class PaperTheme {
   static final int INK = 0xFF1E1409;
   static final int PAPER = 0xFFDEC9A6;
   static final int PAPER_LIGHT = 0xFFECDCBD;
   static final int PAPER_DARK = 0xFFAA997F;
   static final int LIP_EDGE = 0xFF8A7A5C;
   static final int CREAM = 0xFFFFF3DA;
   static final int GREEN = 0xFF3C8527;
   static final int GREEN_DARK = 0xFF1F5212;
   static final int GREEN_LIGHT = 0xFF58A83D;
   static final int RED = 0xFFB5352C;
   static final int RED_DARK = 0xFF6B1813;
   static final int RED_LIGHT = 0xFFDC5A4C;
   static final int FIELD = 0xFFCDB68E;
   static final int TRACK = 0xFF8F7B5C;
   static final int TRACK_DARK = 0xFF78664A;
   static final int SCROLL = 0xFFC3AB82;
   static final int OFF = 0xFFCDB893;
   static final int SHADOW = 0x61281A0A;
   static final int UNIT = 16;
   static final int UNITS = 8;

   static File folder;

   public static void main(String[] args) throws IOException {
      folder = new File(args.length > 0 ? args[0] : "src/main/resources/assets/chunkatlas/chunkatlas/themes/paper");
      folder.mkdirs();
      save("sheet", slab(2, 16, 4, 21, true, true));
      save("slab", slab(1, 8, 4, 6, true, true));
      save("label", slab(1, 4, 2, 9, false, false));
      save("button", button(PAPER_LIGHT, CREAM, PAPER_DARK, INK));
      save("button-hover", button(CREAM, 0xFFFFFFFF, PAPER_DARK, GREEN));
      save("button-off", button(OFF, OFF, OFF, TRACK));
      save("button-green", button(GREEN, GREEN_LIGHT, GREEN_DARK, INK));
      save("button-green-hover", button(0xFF469A2E, 0xFF7CC75F, GREEN_DARK, CREAM));
      save("button-red", button(RED, RED_LIGHT, RED_DARK, INK));
      save("button-red-hover", button(0xFFC7453B, 0xFFF08A7E, RED_DARK, CREAM));
      save("pressed", pressed());
      save("field", sunk(FIELD, PAPER_DARK, INK));
      save("field-focus", sunk(PAPER_LIGHT, SCROLL, GREEN_DARK));
      save("track", sunk(TRACK, TRACK_DARK, INK));
      save("track-on", sunk(GREEN, GREEN_DARK, INK));
      save("knob", button(PAPER, CREAM, PAPER_DARK, INK));
      save("scroll", box(SCROLL, SCROLL, SCROLL));
      save("scroll-knob", box(TRACK, TRACK, INK));
      save("scroll-knob-hover", box(GREEN, GREEN_LIGHT, INK));
      save("check", check(FIELD, PAPER_DARK, INK, 0));
      save("check-on", check(GREEN, GREEN_DARK, INK, 0xFFFFFFFF));
      save("check-off", check(OFF, OFF, TRACK, 0));
      save("check-on-off", check(OFF, OFF, TRACK, TRACK));
      save("switch", toggle(TRACK, TRACK_DARK, INK, PAPER, CREAM, PAPER_DARK, false));
      save("switch-on", toggle(GREEN, GREEN_DARK, INK, PAPER, CREAM, PAPER_DARK, true));
      save("switch-off", toggle(OFF, OFF, TRACK, OFF, OFF, OFF, false));
      save("switch-on-off", toggle(OFF, OFF, TRACK, OFF, OFF, OFF, true));
      folder = new File(folder, "../../frames/paper");
      folder.mkdirs();
      save("square", frame());
      save("round", band());
      save("words", slab(1, 4, 2, 9, false, false));
   }

   static BufferedImage toggle(int face, int dark, int ink, int knob, int light, int lip, boolean on) {
      BufferedImage image = new BufferedImage(28, 14, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 2, 28, 10, ink);
      rect(image, 1, 3, 26, 8, face);
      rect(image, 1, 3, 26, 2, dark);
      int x = on ? 15 : 0;
      rect(image, x, 0, 13, 14, ink);
      rect(image, x + 1, 1, 11, 12, knob);
      rect(image, x + 1, 1, 11, 1, light);
      rect(image, x + 1, 10, 11, 3, lip);
      return image;
   }

   static BufferedImage band() {
      int n = 2 + UNIT * UNITS;
      BufferedImage image = new BufferedImage(n, 14, BufferedImage.TYPE_INT_ARGB);
      int[] torn = tears(8, UNIT * UNITS - 16, UNIT, 41, 1);
      for (int x = 0; x < n; x++) {
         int deep = Math.min(1, torn[Math.max(0, Math.min(torn.length - 1, x - 1))]);
         for (int y = 0; y < 6; y++) {
            int c = y < deep ? 0 : y == deep || y == 5 ? INK : y == deep + 1 ? PAPER_LIGHT : y == 4 ? PAPER_DARK : PAPER;
            image.setRGB(x, y, c);
            image.setRGB(x, 13 - y, c);
         }
      }

      return image;
   }

   static void save(String name, BufferedImage image) throws IOException {
      ImageIO.write(image, "png", new File(folder, name + ".png"));
   }

   static double hash(int x, int y) {
      int h = x * 374761393 + y * 668265263;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
   }

   static int[] tears(int corner, int mid, int unit, int seed, int k) {
      int[] out = new int[corner + mid + corner];
      for (int u = -1; u <= mid / unit; u++) {
         int from = u < 0 ? 0 : corner + u * unit;
         int len = u < 0 || u == mid / unit ? corner : unit;
         if (u == 0) {
            continue;
         }

         int i = 2;
         while (i < len - 2) {
            int run = 2 + (int)(hash(from + i + seed * 97, k + seed * 53) * 5);
            double v = hash(from + i + 3 + seed * 97, k + 7 + seed * 53);
            int depth = v < 0.45 ? 0 : v < 0.85 ? 1 : 2;
            for (int q = 0; q < run && i < len - 2; q++, i++) {
               out[from + i] = depth;
            }
         }
      }

      return out;
   }

   static BufferedImage slab(int t, int corner, int lip, int seed, boolean torn, boolean nicks) {
      int c = corner / t;
      int unit = UNIT / t;
      int mid = unit * UNITS;
      int n = 2 * c + mid;
      int[][] side = new int[4][];
      for (int k = 0; k < 4; k++) {
         side[k] = torn ? tears(c, mid, unit, seed, k + 1) : new int[n];
         if (!torn) {
            side[k][0] = 1;
            side[k][n - 1] = 1;
         }
      }

      boolean[][] in = new boolean[n + 2][n + 2];
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            in[y + 1][x + 1] = y >= side[0][x] && n - 1 - y >= side[1][x] && x >= side[2][y] && n - 1 - x >= side[3][y];
         }
      }

      BufferedImage image = new BufferedImage(n * t + 2 * t + 1, n * t + lip + 2 * t + 1, BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            if (in[y + 1][x + 1]) {
               fill(image, t + x * t + t + 1, t + y * t + lip + t + 1, t, SHADOW);
            }
         }
      }

      sheet(image, in, n, t, t, t + lip, PAPER_DARK, LIP_EDGE);
      sheet(image, in, n, t, t, t, PAPER, PAPER_LIGHT);
      if (nicks) {
         for (int k = 0; k < 4; k++) {
            for (int u = 1; u < UNITS; u += 2) {
               int at = c + u * unit + 3 + (int)(hash(u + seed, k + 90) * (unit - 6));
               int from = side[k][at] + 1;
               int len = 2 + (int)(hash(u + seed, k + 91) * 2);
               for (int q = 0; q < len && from + q < c; q++) {
                  int a = at + (q > 1 ? 1 : 0);
                  int d = from + q;
                  int x = k < 2 ? a : k == 2 ? d : n - 1 - d;
                  int y = k < 2 ? (k == 0 ? d : n - 1 - d) : a;
                  fill(image, t + x * t, t + y * t, t, PAPER_DARK);
               }
            }
         }
      }

      return image;
   }

   static void sheet(BufferedImage image, boolean[][] in, int n, int t, int ox, int oy, int fill, int edge) {
      for (int y = -1; y <= n; y++) {
         for (int x = -1; x <= n; x++) {
            boolean here = has(in, x, y, n);
            boolean all = has(in, x - 1, y, n) && has(in, x + 1, y, n) && has(in, x, y - 1, n) && has(in, x, y + 1, n);
            boolean any = has(in, x - 1, y, n) || has(in, x + 1, y, n) || has(in, x, y - 1, n) || has(in, x, y + 1, n);
            if (here || any) {
               fill(image, ox + x * t, oy + y * t, t, !here ? INK : all ? fill : edge);
            }
         }
      }
   }

   static boolean has(boolean[][] in, int x, int y, int n) {
      return x >= 0 && y >= 0 && x < n && y < n && in[y + 1][x + 1];
   }

   static void fill(BufferedImage image, int x, int y, int t, int argb) {
      for (int b = y; b < y + t; b++) {
         for (int a = x; a < x + t; a++) {
            if (a >= 0 && b >= 0 && a < image.getWidth() && b < image.getHeight()) {
               image.setRGB(a, b, argb);
            }
         }
      }
   }

   static void rect(BufferedImage image, int x, int y, int w, int h, int argb) {
      for (int b = y; b < y + h; b++) {
         for (int a = x; a < x + w; a++) {
            image.setRGB(a, b, argb);
         }
      }
   }

   static BufferedImage button(int face, int light, int lip, int ink) {
      BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 0, 16, 16, ink);
      rect(image, 1, 1, 14, 14, face);
      rect(image, 1, 1, 14, 1, light);
      rect(image, 1, 12, 14, 3, lip);
      return image;
   }

   static BufferedImage pressed() {
      BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 0, 16, 16, INK);
      rect(image, 1, 1, 14, 14, GREEN);
      rect(image, 1, 1, 14, 3, GREEN_DARK);
      rect(image, 1, 14, 14, 1, GREEN_LIGHT);
      return image;
   }

   static BufferedImage sunk(int face, int dark, int ink) {
      BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 0, 16, 16, ink);
      rect(image, 1, 1, 14, 14, face);
      rect(image, 1, 1, 14, 2, dark);
      return image;
   }

   static BufferedImage box(int face, int light, int ink) {
      BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 0, 8, 8, ink);
      rect(image, 1, 1, 6, 6, face);
      rect(image, 1, 1, 6, 1, light);
      return image;
   }

   static BufferedImage check(int face, int dark, int ink, int mark) {
      BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
      rect(image, 0, 0, 8, 8, ink);
      rect(image, 1, 1, 6, 6, face);
      rect(image, 1, 1, 6, 1, dark);
      if (mark != 0) {
         for (int[] p : new int[][]{{2, 4}, {3, 5}, {4, 4}, {5, 3}, {6, 2}, {2, 3}, {3, 4}, {4, 3}, {5, 2}}) {
            if (p[0] < 7) {
               image.setRGB(p[0], p[1], mark);
            }
         }
      }

      return image;
   }

   static BufferedImage frame() {
      BufferedImage image = slab(1, 8, 2, 33, true, false);
      int n = 2 * 8 + UNIT * UNITS;
      for (int i = 5; i < n - 5; i++) {
         image.setRGB(1 + i, 1 + 5, INK);
         image.setRGB(1 + i, 1 + n - 6, INK);
         image.setRGB(1 + 5, 1 + i, INK);
         image.setRGB(1 + n - 6, 1 + i, INK);
      }

      return image;
   }
}
