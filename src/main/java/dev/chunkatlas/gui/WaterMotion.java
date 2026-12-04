package dev.chunkatlas.gui;

import dev.chunkatlas.MapStyles;
import dev.chunkatlas.engine.Motion;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

final class WaterMotion {
   static int tourStep = -1;
   static long tourSpent;

   private static CompletableFuture<int[]> making;
   private static Tex patterns;
   private static int[] light;

   private WaterMotion() {
   }

   static boolean wanted(double block) {
      return block >= 1.0 && MapStyles.water() > 0.0 && Gfx.movesWater();
   }

   static boolean shown(Minecraft mc, double block) {
      return wanted(block) && (mc.isWindowActive() || tourStep >= 0);
   }

   static Tex patterns(Style style) {
      if (patterns == null) {
         if (making == null) {
            making = CompletableFuture.supplyAsync(() -> Motion.patterns(style));
         }

         if (!making.isDone()) {
            return null;
         }

         patterns = Tex.create("Chunk Atlas water", Motion.SIDE, Motion.SIDE + 1);
         patterns.putAbgr(making.join());
         patterns.upload();
         making = null;
         light = null;
      }

      int[] now = Motion.light(style);
      if (!Arrays.equals(now, light)) {
         light = now;
         for (int i = 0; i < now.length; i++) {
            patterns.set(i, Motion.SIDE, now[i] & 0xFF00FF00 | now[i] >> 16 & 255 | (now[i] & 255) << 16);
         }

         patterns.upload(0, Motion.SIDE, now.length, 1);
      }

      return patterns;
   }

   static int step() {
      return tourStep >= 0 ? tourStep : Motion.step(System.nanoTime(), MapStyles.waterSpeed());
   }

   static int how(int step, int rx, int rz) {
      return step << 16 | (int)Math.round(MapStyles.water() * 100.0) << 8 | Motion.place(rx, rz);
   }
}
