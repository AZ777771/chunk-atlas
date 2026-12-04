package dev.chunkatlas.port;

import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public final class Net {
   private Net() {
   }

   public static final class Codec<T> {
      final BiConsumer<FriendlyByteBuf, T> write;
      final Function<FriendlyByteBuf, T> read;

      private Codec(BiConsumer<FriendlyByteBuf, T> write, Function<FriendlyByteBuf, T> read) {
         this.write = write;
         this.read = read;
      }
   }

   public static <T> Codec<T> codec(BiConsumer<FriendlyByteBuf, T> write, Function<FriendlyByteBuf, T> read) {
      return new Codec<>(write, read);
   }

   public static <T extends Msg> Msg.Type<T> type(String path) {
      return new Msg.Type<>(Identifier.fromNamespaceAndPath("chunkatlas", path));
   }

   private static <T> StreamCodec<RegistryFriendlyByteBuf, T> wire(Codec<T> codec) {
      return StreamCodec.of(codec.write::accept, codec.read::apply);
   }

   public static <T extends Msg> void c2s(Msg.Type<T> type, Codec<T> codec) {
      PayloadTypeRegistry.serverboundPlay().register(type, wire(codec));
   }

   public static <T extends Msg> void s2c(Msg.Type<T> type, Codec<T> codec) {
      PayloadTypeRegistry.clientboundPlay().register(type, wire(codec));
   }
}
