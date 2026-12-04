package dev.chunkatlas.port;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ServerNet {
   private ServerNet() {
   }

   public interface Handler<T> {
      void handle(MinecraftServer server, ServerPlayer player, T message);
   }

   public static <T extends Msg> void receive(Msg.Type<T> type, Handler<T> got) {
      ServerPlayNetworking.registerGlobalReceiver(type, (message, ctx) -> got.handle(ctx.server(), ctx.player(), message));
   }

   public static boolean canSend(ServerPlayer player, Msg.Type<?> type) {
      return ServerPlayNetworking.canSend(player, type);
   }

   public static void send(ServerPlayer player, Msg message) {
      ServerPlayNetworking.send(player, message);
   }
}
