package dev.chunkatlas.gui;

import dev.chunkatlas.TaskClient;
import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Pos;
import dev.chunkatlas.port.Tex;

public final class TaskLayer {
   private static final int HATCH = 6;
   private static final int HATCH_TEX = 256;
   private static final int FLYING_FROM = 4;
   private static Tex hatch;

   private static int accent(int alpha) {
      return alpha << 24 | MapInk.SELECTED;
   }

   private TaskLayer() {
   }

   record View(double ox, double oy, double zoom, int left, int top, int right, int bottom) {
      double sx(double x) {
         return this.ox + x * this.zoom;
      }

      double sy(double z) {
         return this.oy + z * this.zoom;
      }

      View fine(int one) {
         return new View(this.ox * one, this.oy * one, this.zoom * one, this.left * one, this.top * one, this.right * one, this.bottom * one);
      }
   }

   static void draw(Gfx g, View v, String dimension, ChunkTest shown, boolean files, Area preview, int held) {
      if (dimension == null) {
         return;
      }

      g.scissor(v.left, v.top, v.right, v.bottom);
      int one = ScreenPixels.begin(g);
      v = v.fine(one);
      for (ChunkTasks.View t : TaskClient.tasks()) {
         if (!dimension.equals(t.dimension()) || t.state().ended() && t.state() != TaskBook.State.DONE) {
            continue;
         }

         if (t.area() != null) {
            ChunkSelection dealt = files ? null : TaskClient.dealt(t.id());
            Area a = t.area();
            cells(g, v, a.chunkBounds(), (x, z) -> a.containsChunk(x, z) && !shown.in(x, z) && (dealt == null || !dealt.contains(x, z)), true, one);
            dashed(g, v, a.outline(), MapInk.FOUND, one);
         }

         for (long p : t.flying()) {
            int cx = Pos.cx(Pos.unpack(p));
            int cz = Pos.cz(Pos.unpack(p));
            int x0 = at(v.sx(cx * 16.0));
            int y0 = at(v.sy(cz * 16.0));
            int x1 = Math.max(x0 + one, at(v.sx(cx * 16.0 + 16.0)));
            int y1 = Math.max(y0 + one, at(v.sy(cz * 16.0 + 16.0)));
            if (x1 - x0 >= FLYING_FROM * one) {
               ScreenPixels.outline(g, x0, y0, x1, y1, one, accent(0xB0));
            }
         }
      }

      if (preview != null) {
         cells(g, v, preview.chunkBounds(), preview::containsChunk, false, one);
         dashed(g, v, preview.outline(), MapInk.FOUND, one);
         handles(g, v, preview.bounds(), held, one);
      }

      BorderBook.Border b = TaskClient.border(dimension);
      if (b != null) {
         border(g, v, b.area(), one);
      }

      g.pop();
      g.unscissor();
   }

   private static int at(double v) {
      return (int)Math.floor(v + 0.5);
   }

   private static void handles(Gfx g, View v, double[] b, int held, int one) {
      for (int i = 0; i < 4; i++) {
         int x = at(v.sx(i == 1 || i == 2 ? b[2] : b[0]));
         int y = at(v.sy(i >= 2 ? b[3] : b[1]));
         int r = (i == held ? 3 : 2) * one;
         g.fill(x - r, y - r, x + r + 2 * one, y + r + 2 * one, Glass.SHADOW);
         g.fill(x - r, y - r, x + r + one, y + r + one, i == held ? Ui.WHITE : MapInk.FOUND);
      }
   }

   static void border(Gfx g, View v, Area area) {
      int one = ScreenPixels.begin(g);
      border(g, v.fine(one), area, one);
      g.pop();
   }

   private static void border(Gfx g, View v, Area area, int one) {
      double midX = ((v.left + v.right) / 2.0 - v.ox) / v.zoom;
      double midZ = ((v.top + v.bottom) / 2.0 - v.oy) / v.zoom;
      BorderLine.draw(
         g, area, new BorderLine.View(v.ox, v.oy, v.zoom, 0.0, 0.0, v.zoom), midX, midZ, ((v.right - v.left) / 2.0 + 2.0 * one) / v.zoom,
         ((v.bottom - v.top) / 2.0 + 2.0 * one) / v.zoom, null, one
      );
   }

   interface ChunkTest {
      boolean in(int chunkX, int chunkZ);
   }

   private static void cells(Gfx g, View v, int[] bounds, ChunkTest test, boolean hatched, int one) {
      double chunkPx = 16.0 * v.zoom / one;
      int k = 1;
      while (chunkPx * k < 4.0 && k < 1 << 16) {
         k <<= 1;
      }

      int minX = Math.max(bounds[0], (int)Math.floor((v.left - v.ox) / v.zoom / 16.0) - 1);
      int maxX = Math.min(bounds[2], (int)Math.ceil((v.right - v.ox) / v.zoom / 16.0) + 1);
      int minZ = Math.max(bounds[1], (int)Math.floor((v.top - v.oy) / v.zoom / 16.0) - 1);
      int maxZ = Math.min(bounds[3], (int)Math.ceil((v.bottom - v.oy) / v.zoom / 16.0) + 1);
      if (minX > maxX || minZ > maxZ) {
         return;
      }

      minX = Math.floorDiv(minX, k) * k;
      minZ = Math.floorDiv(minZ, k) * k;
      Tex tex = hatched ? hatch() : null;
      for (int z = minZ; z <= maxZ; z += k) {
         int y0 = at(v.sy(z * 16.0));
         int y1 = at(v.sy((z + k) * 16.0));
         int runFrom = Integer.MIN_VALUE;
         for (int x = minX; x <= maxX + k; x += k) {
            boolean in = x <= maxX && test.in(x + k / 2, z + k / 2);
            if (in && runFrom == Integer.MIN_VALUE) {
               runFrom = x;
            } else if (!in && runFrom != Integer.MIN_VALUE) {
               int x0 = at(v.sx(runFrom * 16.0));
               int x1 = at(v.sx(x * 16.0));
               if (tex != null) {
                  ScreenPixels.pattern(g, tex, HATCH_TEX, HATCH, -1, Math.max(x0, v.left), Math.max(y0, v.top), Math.min(x1, v.right), Math.min(y1, v.bottom), one);
               } else {
                  g.fill(x0, y0, x1, y1, accent(0x1A));
               }

               runFrom = Integer.MIN_VALUE;
            }
         }
      }
   }

   private static Tex hatch() {
      if (hatch == null || hatch.closed()) {
         if (hatch != null && !hatch.closed()) {
            hatch.close();
         }
         hatch = Tex.create("chunkatlas_hatch", HATCH_TEX, HATCH_TEX);
         for (int y = 0; y < HATCH_TEX; y++) {
            for (int x = 0; x < HATCH_TEX; x++) {
               hatch.set(x, y, Math.floorMod(x - y, HATCH) == 0 ? accent(0x66) : accent(0x0F));
            }
         }

         hatch.upload();
      }

      return hatch;
   }

   static void dashed(Gfx g, View v, double[] p, int colour, int one) {
      int n = p.length / 2;
      double along = 0.0;
      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         along = line(g, v, v.sx(p[2 * i]), v.sy(p[2 * i + 1]), v.sx(p[2 * j]), v.sy(p[2 * j + 1]), colour, along, one);
      }
   }

   private static double line(Gfx g, View v, double x0, double y0, double x1, double y1, int colour, double along, int one) {
      double len = Math.hypot(x1 - x0, y1 - y0);
      if (len < 1.0E-6) {
         return along;
      }

      double[] t = clip(x0, y0, x1, y1, v.left - one, v.top - one, v.right + one, v.bottom + one);
      if (t == null) {
         return along + len;
      }

      double from = t[0] * len;
      double to = t[1] * len;
      for (double s = Math.floor(from / one) * one; s <= to; s += one) {
         if ((along + s) % (7.0 * one) >= 4.0 * one) {
            continue;
         }

         int x = at(x0 + (x1 - x0) * s / len);
         int y = at(y0 + (y1 - y0) * s / len);
         g.fill(x, y, x + one, y + one, colour);
      }

      return along + len;
   }

   private static double[] clip(double x0, double y0, double x1, double y1, double minX, double minY, double maxX, double maxY) {
      double t0 = 0.0;
      double t1 = 1.0;
      double dx = x1 - x0;
      double dy = y1 - y0;
      double[] p = {-dx, dx, -dy, dy};
      double[] q = {x0 - minX, maxX - x0, y0 - minY, maxY - y0};
      for (int i = 0; i < 4; i++) {
         if (p[i] == 0.0) {
            if (q[i] < 0.0) {
               return null;
            }
         } else {
            double r = q[i] / p[i];
            if (p[i] < 0.0) {
               t0 = Math.max(t0, r);
            } else {
               t1 = Math.min(t1, r);
            }
         }
      }

      return t0 > t1 ? null : new double[]{t0, t1};
   }

   static final int ICON = 14;

   private static final int[][] ICONS = {
      {0x0000, 0x1FFE, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1FFE, 0x0000},
      {0x0000, 0x03F0, 0x0408, 0x0804, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x0804, 0x0408, 0x03F0, 0x0000},
      {0x0000, 0x00C0, 0x0120, 0x0210, 0x0408, 0x0804, 0x1002, 0x1002, 0x0804, 0x0408, 0x0210, 0x0120, 0x00C0, 0x0000},
      {0x0000, 0x0000, 0x00C0, 0x00C0, 0x0120, 0x0210, 0x0210, 0x0408, 0x0408, 0x0804, 0x0804, 0x1002, 0x1FFE, 0x0000},
      {0x0000, 0x00C0, 0x0330, 0x0408, 0x0804, 0x1002, 0x1002, 0x1002, 0x0804, 0x0804, 0x0804, 0x0408, 0x07F8, 0x0000},
      {0x0000, 0x01E0, 0x0618, 0x0804, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x1002, 0x0804, 0x0618, 0x01E0, 0x0000},
      {0x0000, 0x0000, 0x0000, 0x00C0, 0x00C0, 0x1F3E, 0x0C0C, 0x0210, 0x0210, 0x02D0, 0x0330, 0x0210, 0x0000, 0x0000},
      {0x0000, 0x1CCE, 0x1002, 0x1002, 0x0000, 0x0000, 0x1002, 0x1002, 0x0000, 0x0000, 0x1002, 0x1002, 0x1CCE, 0x0000},
      {0x0000, 0x1FFE, 0x1002, 0x1442, 0x1222, 0x1112, 0x108A, 0x1442, 0x1222, 0x1112, 0x108A, 0x1002, 0x1FFE, 0x0000}
   };

   static void icon(Gfx g, int icon, int x, int y, int colour) {
      int[] rows = ICONS[icon];
      for (int r = 0; r < ICON; r++) {
         int bits = rows[r];
         int c = 0;
         while (c < ICON) {
            if ((bits & 1 << c) == 0) {
               c++;
               continue;
            }

            int from = c;
            while (c < ICON && (bits & 1 << c) != 0) {
               c++;
            }

            g.fill(x + from, y + r, x + c, y + r + 1, colour);
         }
      }
   }
}
