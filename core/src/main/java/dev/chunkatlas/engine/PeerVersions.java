package dev.chunkatlas.engine;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PeerVersions {
   private final int mine;
   private final Map<UUID, Integer> said = new ConcurrentHashMap<>();

   public PeerVersions(int mine) {
      this.mine = mine;
   }

   public static boolean same(int mine, int theirs) {
      return mine == theirs;
   }

   public void heard(UUID player, int version) {
      this.said.put(player, version);
   }

   public void forget(UUID player) {
      this.said.remove(player);
   }

   public boolean agrees(UUID player) {
      Integer v = this.said.get(player);
      return v != null && same(this.mine, v);
   }

   public int size() {
      return this.said.size();
   }
}
