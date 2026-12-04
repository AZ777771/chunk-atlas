package dev.chunkatlas.minimap.map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.Style;
import org.junit.jupiter.api.Test;

class HourRepaintTest {
   @Test
   void theGamesLightWithoutASunPaintsTheSameAtEveryHour() {
      Style game = Style.shipped("vanilla-game");
      assertTrue(game.get(Style.LIVE_LIGHT) > 0.0);
      assertFalse(MapCache.steady(game, true));
      assertTrue(MapCache.steady(game, false));
   }

   @Test
   void aLookWithoutHoursIsSteadyWhereverItIs() {
      Style plain = Style.shipped("vanilla-game").with(Style.LIVE_LIGHT, 0.0);
      assertTrue(MapCache.steady(plain, true));
      assertTrue(MapCache.steady(plain, false));
   }
}
