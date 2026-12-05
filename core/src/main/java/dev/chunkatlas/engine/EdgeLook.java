package dev.chunkatlas.engine;

import dev.chunkatlas.theme.Edge;
import java.util.ArrayList;
import java.util.List;

public final class EdgeLook {
   public static final int MANY = 72;
   private static final int NUMBERS = 20;
   private static final int PAINT = 4;
   private static final int BEYOND = 0;
   private static final int FRAY = 1;
   private static final int LINE = 2;
   private static final int SHADOW = LINE + Edge.MOST_LINES;
   private static final int BAND = SHADOW + Edge.MOST_SHADOWS;
   private static final int LIGHT = BAND + Edge.MOST_BANDS;

   private EdgeLook() {
   }

   public static int pixel(Edge e, double blockPixels) {
      int out = e.pixel;
      while (out * blockPixels < 0.75 && out < 512) {
         out *= 2;
      }

      return out;
   }

   public static double reach(Edge e, int grid) {
      return e.reach() + grid;
   }

   public static int hole(Edge e) {
      return e.smallHoles ? 0 : EdgeField.HOLE;
   }

   public static final class Sheet {
      public final EdgeField field;
      public final Edge edge;
      public final int grid;
      public final int colour;
      public final int wide;
      public final int tall;
      public final int[] pixels;
      private final int[][] at = new int[BAND + Edge.MOST_BANDS][];

      public Sheet(EdgeField f, Edge e, int grid, int chosen, int air) {
         this.field = f;
         this.edge = e;
         this.grid = grid;
         this.colour = chosen >= 0 ? chosen : e.air ? air : -1;
         int across = f.wide * (32 >> f.level);
         int down = f.cells.length / across;
         List<Edge.Picture> pictures = new ArrayList<>();
         Edge.Picture[] of = new Edge.Picture[this.at.length];
         of[BEYOND] = e.beyond.picture();
         of[FRAY] = e.fray;
         for (int i = 0; i < e.bands.size(); i++) {
            of[BAND + i] = e.bands.get(i).paint().picture();
         }

         int widest = Math.max(across, MANY);
         int rows = down + 1;
         List<int[]> places = new ArrayList<>();
         List<Edge.Picture> drawn = new ArrayList<>();
         for (int i = 0; i < of.length; i++) {
            if (of[i] == null) {
               continue;
            }

            int same = -1;
            for (int k = 0; k < pictures.size(); k++) {
               same = pictures.get(k) == of[i] || pictures.get(k).equals(of[i]) ? k : same;
            }

            if (same < 0) {
               same = pictures.size();
               pictures.add(of[i]);
               Edge.Picture small = smaller(of[i], grid / e.pixel, i == FRAY);
               small = this.colour >= 0 && i != FRAY ? grey(small) : small;
               drawn.add(small);
               places.add(new int[]{0, rows, small.wide(), small.tall()});
               rows += small.tall();
               widest = Math.max(widest, small.wide());
            }

            this.at[i] = places.get(same);
         }

         this.wide = widest;
         this.tall = rows;
         this.pixels = new int[this.wide * this.tall];
         for (int z = 0; z < down; z++) {
            System.arraycopy(f.cells, z * across, this.pixels, (z + 1) * this.wide, across);
         }

         for (int k = 0; k < drawn.size(); k++) {
            Edge.Picture p = drawn.get(k);
            for (int i = 0; i < p.argb().length; i++) {
               int c = p.argb()[i];
               this.pixels[(places.get(k)[1] + i / p.wide()) * this.wide + i % p.wide()] = c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16;
            }
         }
      }
   }

   private static Edge.Picture grey(Edge.Picture p) {
      double most = lightest(p);
      int[] out = new int[p.argb().length];
      for (int i = 0; i < out.length; i++) {
         int c = p.argb()[i];
         out[i] = c & 0xFF000000 | (int)Math.round(Math.min(1.0, Edge.bright(c) / most) * 255.0) * 0x10101;
      }

      return new Edge.Picture(p.wide(), p.tall(), out);
   }

   private static double lightest(Edge.Picture p) {
      double most = 0.01;
      for (int c : p.argb()) {
         most = Math.max(most, Edge.bright(c));
      }

      return most;
   }

   private static Edge.Picture smaller(Edge.Picture p, int times, boolean one) {
      if (times <= 1) {
         return p;
      }

      int w = Math.max(1, p.wide() / times);
      int h = Math.max(1, p.tall() / times);
      int[] out = new int[w * h];
      for (int i = 0; i < out.length; i++) {
         int x0 = i % w * p.wide() / w;
         int z0 = i / w * p.tall() / h;
         if (one) {
            out[i] = p.argb()[z0 * p.wide() + x0];
            continue;
         }

         double[] sum = new double[4];
         int many = 0;
         for (int z = z0; z < (i / w + 1) * p.tall() / h; z++) {
            for (int x = x0; x < (i % w + 1) * p.wide() / w; x++) {
               int c = p.argb()[z * p.wide() + x];
               int a = c >>> 24;
               sum[3] += a;
               for (int k = 0; k < 3; k++) {
                  sum[k] += (double)(c >> k * 8 & 255) * a;
               }

               many++;
            }
         }

         for (int k = 0; k < 3 && sum[3] > 0.0; k++) {
            out[i] |= (int)Math.round(sum[k] / sum[3]) << k * 8;
         }

         out[i] |= (int)Math.round(sum[3] / many) << 24;
      }

      return new Edge.Picture(w, h, out);
   }

   public static double[] light(Style s, boolean own, boolean sky, double hour) {
      double[] out = {1.0, 1.0, 1.0};
      if (own) {
         for (int k = 0; k < 3; k++) {
            out[k] += s.get(Style.NIGHT) * (part(s.rgb(Style.MOON_COLOUR), k) - 1.0);
         }

         return out;
      } else if (!sky) {
         return out;
      }

      double[] now = s.light(hour);
      double[] day = s.light(12.5);
      boolean game = s.get(Style.GAME_LIGHT) > 0.0;
      double most = Math.max(now[Hours.SKY_LIGHT.at()], Math.max(now[Hours.SKY_LIGHT.at() + 1], now[Hours.SKY_LIGHT.at() + 2]));
      for (int k = 0; k < 3; k++) {
         if (game) {
            out[k] = now[Hours.SKY_LIGHT.at() + k] * (0.5 + 0.5 * (1.0 - Math.pow(1.0 - most, 4.0)) / Math.max(0.001, most));
         } else {
            double top = now[Hours.SHADE_LIGHT.at() + k] * 1.1 + now[Hours.SUN_LIGHT.at() + k] * 0.62;
            double noon = day[Hours.SHADE_LIGHT.at() + k] * 1.1 + day[Hours.SUN_LIGHT.at() + k] * 0.62;
            out[k] = Math.sqrt(top / Math.max(0.001, noon));
         }

         out[k] = Math.max(0.0, Math.min(1.0, out[k]));
      }

      return out;
   }

   public record Now(double lean, double rain, double[] light, double seconds, boolean bedsOnly, boolean sky) {
   }

   public static int[] numbers(Sheet s, Now now) {
      Edge e = s.edge;
      EdgeField f = s.field;
      double[] v = new double[NUMBERS];
      v[0] = 16 << f.level;
      v[1] = s.grid;
      v[2] = now.lean;
      v[3] = (e.above ? 1 : 0) + (now.bedsOnly ? 2 : 0) + (now.lean > 0.0 && now.sky ? 4 : 0);
      v[4] = reach(e, s.grid);
      v[5] = e.lines.isEmpty() ? 0.0 : Math.max(e.lines.get(0).width(), s.grid);
      v[15] = v[5] + (e.lines.size() < 2 ? 0.0 : Math.max(e.lines.get(1).width(), s.grid));
      v[6] = e.frayWidth;
      v[7] = f.cells.length / (f.wide * (32 >> f.level));
      double to = 0.0;
      for (int i = 0; i < Edge.MOST_BANDS; i++) {
         to += i < e.bands.size() ? e.bands.get(i).width() : 0.0;
         v[8 + i] = to;
      }

      v[14] = f.wide * (32 >> f.level);
      for (int i = 0; i < e.shadows.size(); i++) {
         v[16 + i * 2] = whole(e.shadows.get(i).x(), s.grid);
         v[17 + i * 2] = whole(e.shadows.get(i).z(), s.grid);
      }

      int[] out = new int[MANY];
      for (int i = 0; i < NUMBERS; i++) {
         out[i] = LiveNumbers.pack(v[i]);
      }

      int moveX = (int)Math.floorMod((long)Math.floor(now.seconds * e.movesX / s.grid), 1L << 30);
      int moveZ = (int)Math.floorMod((long)Math.floor(now.seconds * e.movesZ / s.grid), 1L << 30);
      paint(out, s, now, BEYOND, e.beyond.strength() == 0.0 && s.colour >= 0 ? new Edge.Paint(0xFFFFFF, null, 1.0, Edge.Land.COVER) : e.beyond, true, moveX, moveZ);
      paint(out, s, now, FRAY, new Edge.Paint(0xFFFFFF, e.fray, 1.0, Edge.Land.COVER), false, moveX, moveZ);
      for (int i = 0; i < e.lines.size(); i++) {
         paint(out, s, now, LINE + i, new Edge.Paint(e.lines.get(i).rgb(), null, 1.0, Edge.Land.COVER), false, 0, 0);
      }

      for (int i = 0; i < e.shadows.size(); i++) {
         Edge.Shadow d = e.shadows.get(i);
         paint(out, s, now, SHADOW + i, new Edge.Paint(d.rgb(), null, d.strength(), Edge.Land.COVER), d.strength() == 1.0, 0, 0);
      }

      for (int i = 0; i < e.bands.size(); i++) {
         paint(out, s, now, BAND + i, e.bands.get(i).paint(), true, moveX, moveZ);
      }

      out[NUMBERS + LIGHT * PAINT] = 0xFF000000;
      for (int k = 0; k < 3; k++) {
         out[NUMBERS + LIGHT * PAINT] |= (int)Math.round(Math.max(0.0, Math.min(1.0, now.light[k])) * 255.0) << k * 8;
      }

      return out;
   }

   private static void paint(int[] out, Sheet s, Now now, int which, Edge.Paint p, boolean follows, int moveX, int moveZ) {
      int at = NUMBERS + which * PAINT;
      int rgb = which == FRAY ? p.rgb() : now(p, follows && s.colour >= 0, s, now);
      out[at] = rgb >> 16 & 255 | rgb & 0xFF00 | (rgb & 255) << 16 | (int)Math.round(p.strength() * 255.0) << 24;
      int[] place = s.at[which];
      out[at + 1] = p.land().ordinal() | (place == null ? 0 : 1 << 8 | place[2] - 1 << 16 | place[3] - 1 << 24);
      if (place != null) {
         int x = Math.floorMod(s.field.rx * 512 / s.grid - moveX, place[2]);
         int z = Math.floorMod(s.field.rz * 512 / s.grid - moveZ, place[3]);
         out[at + 2] = place[0] | place[1] << 16;
         out[at + 3] = x | z << 8;
      }
   }

   private static int now(Edge.Paint p, boolean other, Sheet s, Now now) {
      Edge e = s.edge;
      double times = 1.0;
      if (other) {
         double beyond = e.beyond.strength() == 0.0 ? 1.0 : Math.max(0.01, Edge.bright(e.ground()));
         double most = Math.max(s.colour >> 16 & 255, Math.max(s.colour >> 8 & 255, s.colour & 255)) / 255.0;
         double light = Edge.bright(p.rgb());
         if (p.land() == Edge.Land.COVER) {
            times = light * (p.picture() == null ? 1.0 : lightest(p.picture())) / beyond;
         } else {
            double t = Math.max(0.0, Math.min(1.0, (light - beyond) / Math.max(0.05, 1.0 - beyond)));
            times = (most * (1.0 - t) + light * t) / Math.max(0.01, most);
         }
      }

      int out = 0;
      for (int k = 0; k < 3; k++) {
         double c = other ? part(s.colour, k) * times : part(p.rgb(), k);
         c *= 1.0 + now.rain * (part(e.rain, k) - 1.0);
         c *= e.night ? now.light[k] : 1.0;
         out = out << 8 | (int)Math.round(Math.max(0.0, Math.min(1.0, c)) * 255.0);
      }

      return out;
   }

   private static double whole(double blocks, int grid) {
      return blocks == 0.0 ? 0.0 : Math.signum(blocks) * Math.max(1.0, Math.rint(Math.abs(blocks) / grid)) * grid;
   }

   private static double part(int rgb, int k) {
      return (rgb >> 16 - k * 8 & 255) / 255.0;
   }
}
