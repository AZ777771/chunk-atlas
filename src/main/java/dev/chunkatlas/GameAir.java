package dev.chunkatlas;

import dev.chunkatlas.engine.BiomeIndex;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.port.DimensionLook;
import dev.chunkatlas.port.Ids;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;

public final class GameAir {
   private record Known(LookColours look, boolean seen) {
   }

   private record Read(Object registries, Map<String, Known> dimensions) {
   }

   private volatile Read read = new Read(null, Map.of());

   LookColours of(String dimension) {
      Known known = this.known(dimension);
      return known == null ? null : known.look();
   }

   boolean seen(String dimension) {
      Known known = this.known(dimension);
      return known != null && known.seen();
   }

   private Known known(String dimension) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || dimension == null) {
         return null;
      }

      ClientLevel level = mc.level;
      HolderLookup.Provider registries = level == null ? GameColours.vanilla() : level.registryAccess();
      if (registries == null) {
         return null;
      }

      Read r = this.read;
      if (r.registries() != registries) {
         synchronized (this) {
            r = this.read;
            if (r.registries() != registries) {
               r = new Read(registries, new ConcurrentHashMap<>());
               this.read = r;
            }
         }
      }

      Known known = r.dimensions().get(dimension);
      if (known == null || !known.seen() && level != null && Ids.of(level.dimension()).equals(dimension)) {
         known = read(mc, level, registries, dimension);
         r.dimensions().put(dimension, known);
      }

      return known;
   }

   private static Known read(Minecraft mc, ClientLevel level, HolderLookup.Provider registries, String dimension) {
      DimensionType type = null;
      int sea = DimensionLook.UNKNOWN_SEA;
      boolean seen = level != null && Ids.of(level.dimension()).equals(dimension);
      if (seen) {
         type = level.dimensionType();
         sea = DimensionLook.sea(level);
      }

      ResourceKey<Level> key = Ids.dimension(dimension);
      IntegratedServer server = level == null ? null : mc.getSingleplayerServer();
      ServerLevel own = server == null || key == null ? null : server.getLevel(key);
      if (own != null) {
         type = own.dimensionType();
         sea = own.getChunkSource().getGenerator().getSeaLevel();
         seen = true;
      }

      try {
         ResourceKey<DimensionType> named = Ids.key(Registries.DIMENSION_TYPE, dimension);
         if (type == null && named != null) {
            type = registries.lookupOrThrow(Registries.DIMENSION_TYPE).get(named).map(h -> h.value()).orElse(null);
         }

         return new Known(type == null ? null : look(type, sea, registries), seen);
      } catch (RuntimeException | LinkageError e) {
         return new Known(null, seen);
      }
   }

   public static LookColours look(DimensionType type, int sea, HolderLookup.Provider registries) {
      int height = sea != DimensionLook.UNKNOWN_SEA ? sea : type.hasCeiling() ? type.minY() + 32 : DimensionLook.ownSkybox(type) ? type.minY() : 63;
      Map<Integer, LookColours.Biome> biomes = new HashMap<>();
      registries.lookupOrThrow(Registries.BIOME).listElements().forEach(h -> {
         int n = BiomeIndex.of(Ids.of(h.key()));
         if (n >= 0) {
            biomes.put(n, DimensionLook.biome(type, (Biome)h.value()));
         }
      });
      return new LookColours(DimensionLook.dimension(type, height), biomes);
   }
}
