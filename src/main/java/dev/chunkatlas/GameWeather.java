package dev.chunkatlas;

import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Weather;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;

public final class GameWeather {
   public static Weather.Now tour;
   public static double tourHour = -1.0;

   private GameWeather() {
   }

   public static Weather.On on() {
      return !Settings.motion() || Settings.liveLight() == 0 || !Gfx.weathers() ? Weather.On.NOTHING
         : new Weather.On(Settings.rain(), Settings.thunder(), Settings.flashes(), Settings.fog(), Settings.lava(), Settings.particles(), Settings.fireflies());
   }

   public static Weather.Now now(Minecraft mc, String dimension) {
      if (tour != null) {
         return tour;
      } else if (mc.level == null || !Ids.of(mc.level.dimension()).equals(dimension)) {
         return Weather.Now.NOTHING;
      }

      float rain = mc.level.getRainLevel(1.0F);
      return new Weather.Now(rain, rain <= 0.0F ? 0.0 : mc.level.getThunderLevel(1.0F) / rain, Game.flashTime(mc.level), wet(mc, rain));
   }

   private static WeakReference<Object> wetIn = new WeakReference<>(null);
   private static long wetAt;
   private static double wet;

   private static double wet(Minecraft mc, double rain) {
      long now = System.nanoTime();
      if (wetIn.get() != mc.level) {
         wetIn = new WeakReference<>(mc.level);
         wet = rain;
      } else {
         wet = Weather.wet(wet, rain, (now - wetAt) / 1.0E9, mc.isPaused());
      }

      wetAt = now;
      return wet;
   }

   public static double hour(Minecraft mc, Style painted, int look, boolean under) {
      if (tourHour >= 0.0) {
         return tourHour;
      }

      return painted.isOwnBare() && mc.level != null && !under ? (Game.dayTime(mc.level) % 24000L / 1000.0 + 6.0) % 24.0 : StillLight.hour(mc, look, under);
   }

   public static boolean hidesFlashes(Minecraft mc) {
      return mc.options.hideLightningFlash().get();
   }
}
