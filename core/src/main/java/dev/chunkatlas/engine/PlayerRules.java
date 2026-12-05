package dev.chunkatlas.engine;

import java.util.UUID;

public final class PlayerRules {
   private PlayerRules() {
   }

   public static boolean npc(int uuidVersion, boolean inList, int listSize) {
      return uuidVersion == 2 || !inList && listSize > 1;
   }

   public static int version(UUID id) {
      return id.version();
   }

   public static int version(String id) {
      try {
         return UUID.fromString(id).version();
      } catch (IllegalArgumentException e) {
         return 0;
      }
   }
}
