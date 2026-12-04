package dev.chunkatlas.port;

import dev.chunkatlas.ChunkAtlas;
import net.fabricmc.api.ClientModInitializer;

public final class Entry implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      ChunkAtlas.start();
   }
}
