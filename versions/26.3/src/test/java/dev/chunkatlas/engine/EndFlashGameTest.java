package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.renderer.EndFlashState;
import org.junit.jupiter.api.Test;

class EndFlashGameTest {
   @Test
   void theyAreTheGames() {
      int lit = 0;
      for (long time : new long[]{777L, 1500L, 2048L, 24000L, 36310L, 100250L, 987654L, 5000123L, 72000333L, 4000000300L}) {
         for (long t = time / 600L * 600L; t < time / 600L * 600L + 600L; t += 10L) {
            EndFlashState game = new EndFlashState();
            game.tick(t);
            EndFlash f = EndFlash.at(t);
            assertEquals(game.getIntensity(1.0F), f.strength(t), 1.0E-3, "strength at " + t);
            assertEquals(game.getXAngle(), f.height(), 1.0E-4, "height at " + t);
            assertEquals(game.getYAngle(), f.way(), 1.0E-4, "way at " + t);
            lit += f.strength(t) > 0.0F ? 1 : 0;
         }
      }

      assertTrue(lit > 100);
   }
}
