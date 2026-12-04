package dev.chunkatlas.engine;

import java.util.Locale;

public final class ColourMath {
   public static final int INVALID = -1;

   public enum Part { NONE, RING, SQUARE }

   private ColourMath() {
   }

   public static double[] toHsv(int rgb) {
      double r = (rgb >> 16 & 0xFF) / 255.0;
      double g = (rgb >> 8 & 0xFF) / 255.0;
      double b = (rgb & 0xFF) / 255.0;
      double max = Math.max(r, Math.max(g, b));
      double min = Math.min(r, Math.min(g, b));
      double d = max - min;
      double h;
      if (d == 0.0) {
         h = 0.0;
      } else if (max == r) {
         h = ((g - b) / d + 6.0) % 6.0;
      } else if (max == g) {
         h = (b - r) / d + 2.0;
      } else {
         h = (r - g) / d + 4.0;
      }

      return new double[]{h / 6.0, max == 0.0 ? 0.0 : d / max, max};
   }

   public static int fromHsv(double hue, double saturation, double brightness) {
      double s = Clamp.clamp(saturation, 0.0, 1.0);
      double v = Clamp.clamp(brightness, 0.0, 1.0);
      double h = (hue - Math.floor(hue)) * 6.0;
      int sector = (int)h;
      double f = h - sector;
      double p = v * (1.0 - s);
      double q = v * (1.0 - s * f);
      double t = v * (1.0 - s * (1.0 - f));
      double[] c = switch (sector % 6) {
         case 0 -> new double[]{v, t, p};
         case 1 -> new double[]{q, v, p};
         case 2 -> new double[]{p, v, t};
         case 3 -> new double[]{p, q, v};
         case 4 -> new double[]{t, p, v};
         default -> new double[]{v, p, q};
      };
      return channel(c[0]) << 16 | channel(c[1]) << 8 | channel(c[2]);
   }

   private static int channel(double c) {
      return (int)Math.round(c * 255.0);
   }

   public static int parseHex(String text) {
      if (text == null) {
         return INVALID;
      }

      String t = text.trim();
      if (t.startsWith("#")) {
         t = t.substring(1);
      }

      if (t.length() != 3 && t.length() != 6) {
         return INVALID;
      }

      int rgb = 0;
      for (int i = 0; i < t.length(); i++) {
         int d = Character.digit(t.charAt(i), 16);
         if (d < 0 || t.charAt(i) > 'f') {
            return INVALID;
         }

         rgb = t.length() == 3 ? rgb << 8 | d << 4 | d : rgb << 4 | d;
      }

      return rgb;
   }

   public static String hex(int rgb) {
      return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
   }

   public static double ringHue(double dx, double dy) {
      double turn = Math.atan2(dx, -dy) / (2.0 * Math.PI);
      return turn - Math.floor(turn);
   }

   public static Part partAt(double dx, double dy, double outer, double inner, int square) {
      double d = Math.hypot(dx, dy);
      if (d >= inner && d <= outer) {
         return Part.RING;
      }

      double half = square / 2.0;
      return Math.abs(dx) <= half && Math.abs(dy) <= half ? Part.SQUARE : Part.NONE;
   }

   public static double[] squareSv(double x, double y, int side) {
      double last = Math.max(1, side - 1);
      return new double[]{Clamp.clamp(x / last, 0.0, 1.0), 1.0 - Clamp.clamp(y / last, 0.0, 1.0)};
   }
}
