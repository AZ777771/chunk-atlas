package dev.chunkatlas.gui;

import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

public final class MapMarkers {
   public static final int GOLD = MapInk.STAR;
   public static final int DEATH = MapInk.DEATH;
   public static final String DEATH_GLYPH = "\u2620";

   private MapMarkers() {
   }

   static void shadow(Gfx g, int x0, int y0, int[][] rects, int alpha) {
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxY = Integer.MIN_VALUE;
      for (int[] r : rects) {
         minX = Math.min(minX, r[0]);
         minY = Math.min(minY, r[1]);
         maxX = Math.max(maxX, r[0] + r[2]);
         maxY = Math.max(maxY, r[1] + r[3]);
      }

      int w = maxX - minX;
      boolean[] on = new boolean[w * (maxY - minY)];
      for (int[] r : rects) {
         for (int y = r[1]; y < r[1] + r[3]; y++) {
            for (int x = r[0]; x < r[0] + r[2]; x++) {
               on[(y - minY) * w + x - minX] = true;
            }
         }
      }

      int colour = ((Glass.SHADOW >>> 24) * alpha / 0xFF) << 24;
      for (int y = minY; y < maxY; y++) {
         int x = minX;
         while (x < maxX) {
            if (!on[(y - minY) * w + x - minX]) {
               x++;
               continue;
            }

            int start = x;
            while (x < maxX && on[(y - minY) * w + x - minX]) {
               x++;
            }

            g.fill(x0 + start + 1, y0 + y + 1, x0 + x + 1, y0 + y + 2, colour);
         }
      }
   }

   public static Skin skin(Minecraft mc, String id) {
      return Skin.of(mc, id);
   }

   public static void you(Gfx g, int x, int y, float yaw, Skin skin, int face, int rgb) {
      float facing = Float.isNaN(yaw) ? 180.0F : yaw;
      float angle = (float)Math.toRadians(facing + 90.0F);
      int half = face / 2 + 1;
      int ink = 0xFF000000 | rgb;
      int from = half + (face < 8 ? 3 : 4);
      arrowHead(g, x + 1, y + 1, angle, Glass.SHADOW, from);
      shadow(g, x, y, new int[][]{{-half, -half, 2 * half, 2 * half}}, 0xFF);
      arrowHead(g, x, y, angle, ink, from);
      g.fill(x - half, y - half, x + half, y + half, ink);
      g.face(skin, x - face / 2, y - face / 2, face);
   }

   private static void arrowHead(Gfx g, int x, int y, float angle, int colour, int from) {
      g.push();
      g.translate(x, y);
      g.rotate(angle);
      g.fill(from, -2, from + 1, 3, colour);
      g.fill(from + 1, -1, from + 2, 2, colour);
      g.fill(from + 2, 0, from + 3, 1, colour);
      g.pop();
   }

   public static void face(Gfx g, int x, int y, Skin skin) {
      face(g, x, y, skin, 0xFF);
   }

   public static void face(Gfx g, int x, int y, Skin skin, int alpha) {
      shadow(g, x, y, new int[][]{{-4, -4, 8, 8}}, alpha);
      g.face(skin, x - 4, y - 4, 8, alpha << 24 | 0xFFFFFF);
   }

   public static void edgeArrow(Gfx g, int x, int y, double angle) {
      g.push();
      g.translate(x, y);
      g.rotate((float)angle);
      shadow(g, 0, 0, new int[][]{{7, -2, 1, 5}, {8, -1, 1, 3}, {9, 0, 1, 1}}, 0xFF);
      g.fill(7, -2, 8, 3, MapInk.ARROW);
      g.fill(8, -1, 9, 2, MapInk.ARROW);
      g.fill(9, 0, 10, 1, MapInk.ARROW);
      g.pop();
   }

   public static void star(Gfx g, int x, int y) {
      star(g, x, y, 0xFF);
   }

   public static void star(Gfx g, int x, int y, int alpha) {
      int l = x - 5;
      int t = y - 5;
      int gold = alpha << 24 | GOLD & 0xFFFFFF;
      shadow(g, l, t, new int[][]{{4, 1, 2, 8}, {1, 4, 8, 2}, {3, 3, 4, 4}}, alpha);
      g.fill(l + 4, t + 1, l + 6, t + 9, gold);
      g.fill(l + 1, t + 4, l + 9, t + 6, gold);
      g.fill(l + 3, t + 3, l + 7, t + 7, gold);
      g.fill(l + 4, t + 4, l + 6, t + 6, alpha << 24 | MapInk.STAR_LIGHT);
   }

   public static final int PIN_H = 14;
   public static final int PIN_W = 6;

   public static void pin(Gfx g, Font font, int x, int y, int colour, String letter) {
      pin(g, font, x, y, colour, letter, 0xFF);
   }

   public static void pin(Gfx g, Font font, int x, int y, int colour, String letter, int alpha) {
      int l = x - 5;
      int t = y - PIN_H;
      int inside = alpha << 24 | colour & 0xFFFFFF;
      int[][] fill = {{2, 1, 7}, {1, 2, 9}, {1, 3, 9}, {1, 4, 9}, {1, 5, 9}, {1, 6, 9}, {1, 7, 9}, {1, 8, 9}, {2, 9, 7}, {3, 10, 5}, {4, 11, 3}, {5, 12, 1}};
      int[][] rows = new int[fill.length][];
      for (int i = 0; i < fill.length; i++) {
         rows[i] = new int[]{fill[i][0], fill[i][1], fill[i][2], 1};
      }

      shadow(g, l, t, rows, alpha);
      for (int[] r : fill) {
         g.fill(l + r[0], t + r[1], l + r[0] + r[2], t + r[1] + 1, inside);
      }

      int lum = ((colour >> 16 & 0xFF) * 299 + (colour >> 8 & 0xFF) * 587 + (colour & 0xFF) * 114) / 1000;
      g.text(font, letter, x + 1 - font.width(letter) / 2, t + 2, alpha << 24 | (lum > 160 ? 0 : 0xFFFFFF), true);
   }

   public static void pin(Gfx g, Font font, int x, int y, dev.chunkatlas.minimap.waypoint.Waypoint w, int alpha) {
      if (w.death) {
         pin(g, font, x, y, DEATH, DEATH_GLYPH, alpha);
      } else {
         pin(g, font, x, y, 0xFF000000 | w.rgb(), w.label(), alpha);
      }
   }

   public static void mapPin(Gfx g, Font font, int x, int y, dev.chunkatlas.minimap.waypoint.Waypoint w, int alpha) {
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      int a = Math.round(alpha * cfg.waypointOpacity);
      float scale = cfg.waypointSize.scale;
      if (scale == 1.0F) {
         pin(g, font, x, y, w, a);
         return;
      }

      g.push();
      g.translate(x, y);
      g.scale(scale, scale);
      pin(g, font, 0, 0, w, a);
      g.pop();
   }

   public static boolean onPin(int mx, int my, int x, int y) {
      float scale = dev.chunkatlas.minimap.Config.get().waypointSize.scale;
      return mx >= x - 6 * scale && mx <= x + 6 * scale && my >= y - 15 * scale && my <= y + scale;
   }

   public static void mapName(Gfx g, Font font, String text, int x, int y, int colour) {
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      float scale = cfg.waypointSize.scale;
      g.push();
      g.translate(x, y);
      g.scale(scale, scale);
      tagCentred(g, font, text, 0, 0, Math.round((colour >>> 24) * cfg.waypointOpacity) << 24 | colour & 0xFFFFFF);
      g.pop();
   }

   public static void ring(Gfx g, int cx, int cy, int r, int colour) {
      int x = r;
      int y = 0;
      int d = 1 - r;
      while (x >= y) {
         g.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, colour);
         g.fill(cx + y, cy + x, cx + y + 1, cy + x + 1, colour);
         g.fill(cx - y, cy + x, cx - y + 1, cy + x + 1, colour);
         g.fill(cx - x, cy + y, cx - x + 1, cy + y + 1, colour);
         g.fill(cx - x, cy - y, cx - x + 1, cy - y + 1, colour);
         g.fill(cx - y, cy - x, cx - y + 1, cy - x + 1, colour);
         g.fill(cx + y, cy - x, cx + y + 1, cy - x + 1, colour);
         g.fill(cx + x, cy - y, cx + x + 1, cy - y + 1, colour);
         y++;
         if (d < 0) {
            d += 2 * y + 1;
         } else {
            x--;
            d += 2 * (y - x) + 1;
         }
      }
   }

   public static void tag(Gfx g, Font font, String text, int x, int y, int colour) {
      int w = font.width(text);
      g.fill(x, y - 5, x + w + 4, y + 5, Glass.TAG);
      g.text(font, text, x + 2, y - 4, colour, true);
   }

   public static void tagCentred(Gfx g, Font font, String text, int x, int y, int colour) {
      tag(g, font, text, x - (font.width(text) + 4) / 2, y, colour);
   }
}
