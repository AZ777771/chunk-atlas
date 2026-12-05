package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerRulesTest {
   @Test
   void aVersionTwoIdIsAServerCharacter() {
      assertTrue(PlayerRules.npc(2, true, 40));
      assertTrue(PlayerRules.npc(2, false, 1));
   }

   @Test
   void aRealPlayerInTheListIsKept() {
      assertFalse(PlayerRules.npc(4, true, 40));
      assertFalse(PlayerRules.npc(3, true, 2));
   }

   @Test
   void oneNotInTheListIsACharacterWhenTheListHoldsOthers() {
      assertTrue(PlayerRules.npc(4, false, 40));
      assertTrue(PlayerRules.npc(4, false, 2));
   }

   @Test
   void whenTheListHoldsNobodyButYouOnlyTheIdCounts() {
      assertFalse(PlayerRules.npc(4, false, 1));
      assertFalse(PlayerRules.npc(4, false, 0));
   }

   @Test
   void theVersionComesFromTheId() {
      assertEquals(4, PlayerRules.version(UUID.fromString("123e4567-e89b-42d3-a456-426614174000")));
      assertEquals(2, PlayerRules.version(UUID.fromString("123e4567-e89b-22d3-a456-426614174000")));
   }

   @Test
   void theVersionOfATextIdAndOfAnUnreadableOne() {
      assertEquals(2, PlayerRules.version("123e4567-e89b-22d3-a456-426614174000"));
      assertEquals(0, PlayerRules.version("not an id"));
   }
}
