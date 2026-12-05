package dev.chunkatlas.gui;

import dev.chunkatlas.engine.Area;
import dev.chunkatlas.port.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.border.WorldBorder;

public final class BorderLine {
   private static final double NONE_FROM = 59_000_000.0;

   public record View(double x, double y, double xx, double xz, double yx, double yz) {
   }

   public interface On {
      boolean at(int x, int y);
   }

   private BorderLine() {
   }

   public static Area games(ClientLevel level) {
      WorldBorder b = level.getWorldBorder();
      return games(b.getCenterX(), b.getCenterZ(), b.getSize());
   }

   static Area games(double x, double z, double size) {
      return size >= NONE_FROM ? null : Area.of(Area.Shape.SQUARE, x, z, size / 2.0);
   }

   public static void draw(Gfx g, Area area, View v, double midX, double midZ, double reachX, double reachZ, On on) {
      draw(g, area, v, midX, midZ, reachX, reachZ, on, 1);
   }

   static void draw(Gfx g, Area area, View v, double midX, double midZ, double reachX, double reachZ, On on, int one) {
      double zoom = Math.hypot(v.xx, v.yx) / one;
      double[] p = area.edge().within(midX - reachX, midZ - reachZ, midX + reachX, midZ + reachZ, 0.25 / zoom);
      for (int pass = 0; pass < 2; pass++) {
         for (int i = 0; i < p.length; i += 6) {
            line(
               g, v.x + p[i] * v.xx + p[i + 1] * v.xz, v.y + p[i] * v.yx + p[i + 1] * v.yz, v.x + p[i + 3] * v.xx + p[i + 4] * v.xz,
               v.y + p[i + 3] * v.yx + p[i + 4] * v.yz, pass == 0, on, one
            );
         }
      }
   }

   private static void line(Gfx g, double x0, double y0, double x1, double y1, boolean dark, On on, int one) {
      boolean flat = Math.abs(x1 - x0) >= Math.abs(y1 - y0);
      double a0 = flat ? x0 : y0;
      double a1 = flat ? x1 : y1;
      double b0 = flat ? y0 : x0;
      double slope = a1 == a0 ? 0.0 : ((flat ? y1 : x1) - b0) / (a1 - a0);
      int way = a1 >= a0 ? 1 : -1;
      int beside = dark ? (flat ? -way : way) * one : 0;
      int colour = dark ? Glass.SHADOW : Glass.WORLD_BORDER;
      int end = (int)Math.floor(a1);
      int from = (int)Math.floor(a0);
      int row = 0;
      boolean open = false;
      for (int a = from; ; a += way) {
         boolean more = way > 0 ? a < end : a > end;
         int b = 0;
         boolean in = false;
         if (more) {
            double at = way > 0 ? Math.max(a0, a + 0.5) : Math.min(a0, a + 0.5);
            b = (int)Math.floor(b0 + (at - a0) * slope) + beside;
            in = on == null || (flat ? on.at(a, b) : on.at(b, a));
         }

         if (open && (!in || b != row)) {
            int lo = way > 0 ? from : a + 1;
            int hi = way > 0 ? a : from + 1;
            if (flat) {
               g.fill(lo, row, hi, row + one, colour);
            } else {
               g.fill(row, lo, row + one, hi, colour);
            }

            open = false;
         }

         if (!more) {
            return;
         }

         if (in && !open) {
            open = true;
            from = a;
            row = b;
         }
      }
   }
}
