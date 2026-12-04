package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.MinimapRules.Corner;
import dev.chunkatlas.engine.MinimapRules.Screen;
import org.junit.jupiter.api.Test;

class MinimapRulesTest {
   @Test
   void theOldZoomOutTickFoldsIntoFullyOut() {
      assertEquals(MinimapRules.FULLY_OUT, MinimapRules.enlargedOut(false, 1, true));
      assertEquals(1, MinimapRules.enlargedOut(false, 1, false));
      assertEquals(1, MinimapRules.enlargedOut(false, 1, null));
   }

   @Test
   void aSavedEnlargedZoomWinsOverTheOldTick() {
      assertEquals(4, MinimapRules.enlargedOut(true, 4, true));
      assertEquals(1, MinimapRules.enlargedOut(true, 1, true));
      assertEquals(2, MinimapRules.enlargedOut(true, 2, null));
   }

   @Test
   void anOddSavedFactorReadsAsSame() {
      assertEquals(1, MinimapRules.enlargedOut(true, 3, null));
      assertEquals(1, MinimapRules.enlargedOut(true, -1, null));
      assertEquals(MinimapRules.FULLY_OUT, MinimapRules.enlargedOut(true, MinimapRules.FULLY_OUT, null));
   }

   @Test
   void enlargedScaleDividesAndFloors() {
      assertEquals(0.25, MinimapRules.enlargedScale(1.0, MinimapRules.FULLY_OUT, 0.25));
      assertEquals(0.25, MinimapRules.enlargedScale(6.0, MinimapRules.FULLY_OUT, 0.25));
      assertEquals(3.0, MinimapRules.enlargedScale(6.0, 2, 0.25));
      assertEquals(0.25, MinimapRules.enlargedScale(0.5, 4, 0.25));
      assertEquals(2.0, MinimapRules.enlargedScale(2.0, 1, 0.25));
   }

   @Test
   void onlyTheBossBarsTheGameDrawsCount() {
      assertEquals(0, MinimapRules.bossBarsDrawn(0, 240));
      assertEquals(1, MinimapRules.bossBarsDrawn(1, 240));
      assertEquals(2, MinimapRules.bossBarsDrawn(2, 240));
      assertEquals(4, MinimapRules.bossBarsDrawn(9, 240));
      assertEquals(1, MinimapRules.bossBarsDrawn(5, 30));
   }

   @Test
   void withNothingTickedTheMinimapAlwaysShows() {
      for (Screen s : Screen.values()) {
         assertTrue(MinimapRules.shown(false, false, false, s, true, false, false));
         assertTrue(MinimapRules.shown(false, false, false, s, false, false, false));
      }
   }

   @Test
   void eachHideTickHidesOnlyItsOwnCase() {
      assertFalse(MinimapRules.shown(true, false, false, Screen.OTHER, false, false, false));
      assertTrue(MinimapRules.shown(true, false, false, Screen.CHAT, false, false, false));
      assertTrue(MinimapRules.shown(true, false, false, Screen.NONE, true, false, false));
      assertFalse(MinimapRules.shown(false, true, false, Screen.NONE, true, false, false));
      assertTrue(MinimapRules.shown(false, true, false, Screen.NONE, false, false, false));
      assertFalse(MinimapRules.shown(false, false, true, Screen.CHAT, false, false, false));
      assertTrue(MinimapRules.shown(false, false, true, Screen.OTHER, false, false, false));
   }

   @Test
   void neededItemMustBeCarried() {
      assertFalse(MinimapRules.shown(false, false, false, Screen.NONE, false, true, false));
      assertTrue(MinimapRules.shown(false, false, false, Screen.NONE, false, true, true));
      assertTrue(MinimapRules.shown(false, false, false, Screen.NONE, false, false, false));
   }

   @Test
   void effectIconsPushATopRightMapDown() {
      assertEquals(21, MinimapRules.shift(6, 1, 0, Corner.TOP_RIGHT));
      assertEquals(47, MinimapRules.shift(6, 2, 0, Corner.TOP_RIGHT));
      assertEquals(0, MinimapRules.shift(6, 0, 0, Corner.TOP_RIGHT));
      assertEquals(0, MinimapRules.shift(60, 2, 0, Corner.TOP_RIGHT));
   }

   @Test
   void effectsOnlyMatterAtTheTopRight() {
      assertEquals(0, MinimapRules.shift(6, 2, 0, Corner.TOP_LEFT));
      assertEquals(0, MinimapRules.shift(6, 2, 0, Corner.BOTTOM_RIGHT));
      assertEquals(0, MinimapRules.shift(6, 2, 0, Corner.BOTTOM_LEFT));
   }

   @Test
   void bossBarsPushTopMapsDownAndBottomOnesNot() {
      assertEquals(13, MinimapRules.shift(6, 0, 1, Corner.TOP_LEFT));
      assertEquals(32, MinimapRules.shift(6, 0, 2, Corner.TOP_RIGHT));
      assertEquals(0, MinimapRules.shift(6, 0, 3, Corner.BOTTOM_LEFT));
   }

   @Test
   void theLowerOfEffectsAndBarsDecides() {
      assertEquals(47, MinimapRules.shift(6, 2, 1, Corner.TOP_RIGHT));
      assertEquals(51, MinimapRules.shift(6, 1, 3, Corner.TOP_RIGHT));
   }
}
