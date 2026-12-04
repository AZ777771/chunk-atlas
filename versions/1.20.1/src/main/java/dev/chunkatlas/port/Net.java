package dev.chunkatlas.port;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public final class Net {
   private static final Map<ResourceLocation, Codec<?>> CODECS = new HashMap<>();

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
      return new Msg.Type<>(new ResourceLocation("chunkatlas", path));
   }

   public static <T extends Msg> void c2s(Msg.Type<T> type, Codec<T> codec) {
      CODECS.put(type.id, codec);
   }

   public static <T extends Msg> void s2c(Msg.Type<T> type, Codec<T> codec) {
      CODECS.put(type.id, codec);
   }

   @SuppressWarnings("unchecked")
   static FriendlyByteBuf write(Msg message) {
      FriendlyByteBuf buf = PacketByteBufs.create();
      ((Codec<Msg>)CODECS.get(message.type().id)).write.accept(buf, message);
      return buf;
   }

   @SuppressWarnings("unchecked")
   static <T extends Msg> T read(Msg.Type<T> type, FriendlyByteBuf buf) {
      return ((Codec<T>)CODECS.get(type.id)).read.apply(buf);
   }
}
