package dev.chunkatlas;

import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.TileRenderer;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import net.minecraft.client.Minecraft;

public final class StillLight {
   public static final double NOON = 12.5;

   private StillLight() {
   }

   public static double hour(Minecraft mc, int look, boolean under) {
      if (!Double.isNaN(MapStyles.held())) {
         return MapStyles.held();
      } else if ((look & TileRenderer.NIGHT) != 0) {
         return 0.0;
      } else if (under) {
         return NOON;
      }

      double hour = Settings.liveTime() == Settings.OWN_TIME ? MapStyles.live().get(dev.chunkatlas.engine.Style.LIVE_TIME) : Settings.liveTime() / 10.0;
      return hour >= 0.0 ? hour : mc.level == null ? NOON : (Game.dayTime(mc.level) % 24000L / 1000.0 + 6.0) % 24.0;
   }

   public static Tex land(String label, int[] abgr, int[] pixels, int[] air, int side) {
      int rows = side * 2 + (air.length + side - 1) / side;
      Tex t = Tex.create(label, side, rows);
      int[] both = Arrays.copyOf(abgr, side * rows);
      System.arraycopy(pixels, 0, both, side * side, side * side);
      System.arraycopy(air, 0, both, side * side * 2, air.length);
      t.putAbgr(both);
      t.upload();
      return t;
   }

   public static Tex heights(LiveLand land) {
      if (land.heights.length == 0) {
         return null;
      }

      Tex t = Tex.create("Chunk Atlas map heights", land.wide, land.rows());
      t.putAbgr(land.heights);
      t.upload();
      return t;
   }

   public static void draw(CardPicture to, CardPicture sun, Tex land, Tex heights, int from, Tex numbers, int place) {
      if (heights == null) {
         sun.fill(1.0F, 0.0F, 0.5F, 1.0F);
      } else {
         Gfx.sunlight(sun, land, heights, numbers, from);
      }

      Gfx.lit(to, land, sun, numbers, place);
   }
}
