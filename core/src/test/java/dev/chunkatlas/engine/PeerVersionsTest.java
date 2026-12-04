package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PeerVersionsTest {
   private static final UUID A = new UUID(1L, 1L);

   @Test
   void aPeerThatSaidNothingIsTreatedAsHavingNoMod() {
      assertFalse(new PeerVersions(4).agrees(A));
   }

   @Test
   void onlyTheSameVersionAgrees() {
      PeerVersions p = new PeerVersions(4);
      p.heard(A, 3);
      assertFalse(p.agrees(A));
      p.heard(A, 5);
      assertFalse(p.agrees(A));
      p.heard(A, 4);
      assertTrue(p.agrees(A));
   }

   @Test
   void aPeerThatLeavesIsForgotten() {
      PeerVersions p = new PeerVersions(4);
      p.heard(A, 4);
      p.forget(A);
      assertFalse(p.agrees(A));
      assertEquals(0, p.size());
   }

   @Test
   void theClientSideCheckIsTheSameRule() {
      assertTrue(PeerVersions.same(4, 4));
      assertFalse(PeerVersions.same(4, 3));
   }
}
