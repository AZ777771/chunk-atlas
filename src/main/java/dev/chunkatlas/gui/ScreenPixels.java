package dev.chunkatlas.gui;

import dev.chunkatlas.engine.ScreenGrid;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import net.minecraft.client.Minecraft;

final class ScreenPixels {
   private ScreenPixels() {
   }

   private static double scale() {
      return Minecraft.getInstance().getWindow().getGuiScale();
   }

   static int at(double gui) {
      return ScreenGrid.at(gui, scale());
   }

   static int begin(Gfx g) {
      double scale = scale();
      g.push();
      g.scale((float)(1.0 / scale), (float)(1.0 / scale));
      return (int)Math.round(scale);
   }

   static void mark(Gfx g, double x, double y, int wholeX, int wholeY) {
      double scale = scale();
      g.push();
      g.translate(ScreenGrid.rest(x, wholeX, scale), ScreenGrid.rest(y, wholeY, scale));
   }

   static void outline(Gfx g, int x0, int y0, int x1, int y1, int one, int colour) {
      g.fill(x0, y0, x1, y0 + one, colour);
      g.fill(x0, y1 - one, x1, y1, colour);
      g.fill(x0, y0 + one, x0 + one, y1 - one, colour);
      g.fill(x1 - one, y0 + one, x1, y1 - one, colour);
   }

   static void pattern(Gfx g, Tex tex, int side, int every, int down, int x0, int y0, int x1, int y1, int one) {
      int room = (side - 2 * every) * one;
      for (int y = y0; y < y1; y += room) {
         int yEnd = Math.min(y1, y + room);
         for (int x = x0; x < x1; x += room) {
            int xEnd = Math.min(x1, x + room);
            int from = Math.floorDiv(x, one);
            int top = Math.floorDiv(y, one);
            float u0 = (Math.floorMod(from + down * top, every) + (float)(x - from * one) / one) / side;
            float v0 = ((down == 0 ? Math.floorMod(top, every) : 0) + (float)(y - top * one) / one) / side;
            float u1 = u0 + (float)(xEnd - x) / one / side;
            float v1 = v0 + (float)(yEnd - y) / one / side;
            g.quads(tex, new float[]{x, y, u0, v0, x, yEnd, u0, v1, xEnd, yEnd, u1, v1, xEnd, y, u1, v0}, 1, -1, false);
         }
      }
   }
}
