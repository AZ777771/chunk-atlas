package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CloudsOffTest {
   @Test
   void offTakesTheirShadowsToo() {
      for (String name : Style.SHIPPED) {
         Style s = Style.shipped(name);
         for (double pixels : new double[]{0.25, 1.0, 2.0, 5.0}) {
            assertEquals(new CloudSky.Shown(0.0, 0.0), CloudSky.shown(s, false, pixels), name);
            assertEquals(s.get(Style.LIVE_CLOUDS), CloudSky.shown(s, true, pixels).shadows(), name);
         }
      }

      Style golden = Style.shipped("golden");
      assertTrue(CloudSky.shown(golden, true, 2.0).drawn() > 0.0);
      assertEquals(0.0, CloudSky.shown(golden, true, 0.5).drawn(), "too small");
      assertEquals(0.0, CloudSky.shown(golden, true, 4.0).drawn(), "flown under");
   }
}
