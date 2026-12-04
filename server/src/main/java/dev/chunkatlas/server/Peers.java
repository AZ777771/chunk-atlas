package dev.chunkatlas.server;

import dev.chunkatlas.engine.PeerVersions;
import dev.chunkatlas.net.AtlasNet;
import dev.chunkatlas.port.Msg;
import dev.chunkatlas.port.ServerNet;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

final class Peers {
   private static final PeerVersions said = new PeerVersions(AtlasNet.VERSION);

   private Peers() {
   }

   static void register() {
      ServerNet.receive(AtlasNet.ClientHello.TYPE, (server, player, hello) -> {
         said.heard(player.getUUID(), hello.version());
         Tasks.heardFrom(server, player);
      });
      ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> said.forget(handler.getPlayer().getUUID()));
   }

   static boolean canSend(ServerPlayer player, Msg.Type<?> type) {
      return said.agrees(player.getUUID()) && ServerNet.canSend(player, type);
   }
}
