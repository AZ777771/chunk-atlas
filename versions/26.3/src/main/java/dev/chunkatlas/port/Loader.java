package dev.chunkatlas.port;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class Loader {
   private Loader() {
   }

   public static Path gameDir() {
      return FabricLoader.getInstance().getGameDir();
   }

   public static Path configDir() {
      return FabricLoader.getInstance().getConfigDir();
   }

   public static boolean loaded(String id) {
      return FabricLoader.getInstance().isModLoaded(id);
   }
}
