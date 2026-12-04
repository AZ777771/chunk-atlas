package dev.chunkatlas.port;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClientNet {
   private ClientNet() {
   }

   public static <T extends Msg> void receive(Msg.Type<T> type, Consumer<T> got) {
      ClientPlayNetworking.registerGlobalReceiver(type, (message, ctx) -> got.accept(message));
   }

   public static boolean canSend(Msg.Type<?> type) {
      return ClientPlayNetworking.canSend(type);
   }

   public static void send(Msg message) {
      ClientPlayNetworking.send(message);
   }
}
