package dev.chunkatlas.port;

import net.minecraft.resources.ResourceLocation;

public interface Msg {
   Type<? extends Msg> type();

   final class Type<T extends Msg> {
      final ResourceLocation id;

      Type(ResourceLocation id) {
         this.id = id;
      }
   }
}
