package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.GameAir;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.DimensionLook;
import dev.chunkatlas.port.Ids;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GameSkyTest {
   private static HolderLookup.Provider registries;

   @BeforeAll
   static void game() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      registries = BlockLooks.vanilla();
   }

   private static BiomeSky sky(String type, int sea) {
      return GameAir.sky(GameAir.look(registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Ids.key(Registries.DIMENSION_TYPE, type)).value(), sea, registries), sea, registries);
   }

   @Test
   void rainAndSnowFallWhereTheGameSays() {
      BiomeSky sky = sky("minecraft:overworld", 63);
      Random r = new Random(5L);
      Set<String> mixed = new HashSet<>();
      int[] many = new int[3];
      registries.lookupOrThrow(Registries.BIOME).listElements().forEach(h -> {
         String id = Ids.of(h.key());
         Set<Integer> seen = new HashSet<>();
         for (int i = 0; i < 600; i++) {
            int x = r.nextInt(60000) - 30000;
            int z = r.nextInt(60000) - 30000;
            int y = r.nextInt(384) - 64;
            int want = !((Biome)h.value()).hasPrecipitation() ? 0 : DimensionLook.cold((Biome)h.value(), new BlockPos(x, y, z)) ? 2 : 1;
            assertEquals(want, sky.falls(BiomeIndex.of(id), x, y, z), id + " at " + x + " " + y + " " + z);
            seen.add(want);
            many[want]++;
         }

         if (seen.size() > 1) {
            mixed.add(id);
         }
      });
      assertTrue(many[0] > 5000 && many[1] > 5000 && many[2] > 5000);
      assertTrue(mixed.contains("minecraft:taiga") && mixed.contains("minecraft:frozen_ocean"), mixed.toString());
   }

   @Test
   void theSnowLineGoesByHeightAndBiome() {
      BiomeSky sky = sky("minecraft:overworld", 63);
      assertEquals(1, sky.falls(BiomeIndex.of("minecraft:taiga"), 0, 100, 0));
      assertEquals(2, sky.falls(BiomeIndex.of("minecraft:taiga"), 0, 200, 0));
      assertEquals(2, sky.falls(BiomeIndex.of("minecraft:snowy_plains"), 0, 64, 0));
      assertEquals(0, sky.falls(BiomeIndex.of("minecraft:desert"), 0, 300, 0));
      assertEquals(0, sky.falls(-1, 0, 64, 0), "a biome not known");
   }

   @Test
   void whatFloatsIsTheGames() {
      BiomeSky sky = sky("minecraft:the_nether", 32);
      Set<String> floats = new HashSet<>();
      registries.lookupOrThrow(Registries.BIOME).listElements().forEach(h -> {
         if (sky.biome(BiomeIndex.of(Ids.of(h.key()))).much() > 0.0) {
            floats.add(Ids.of(h.key()));
         }
      });
      assertEquals(Set.of("minecraft:basalt_deltas", "minecraft:crimson_forest", "minecraft:soul_sand_valley", "minecraft:warped_forest"), floats);
      assertFalse(sky.open() || sky.ownSky());
      assertEquals(32, sky.low());
      assertTrue(sky("minecraft:overworld", 63).open());
      assertTrue(sky("minecraft:the_end", DimensionLook.UNKNOWN_SEA).ownSky());
      assertEquals(Integer.MIN_VALUE, sky("minecraft:the_end", DimensionLook.UNKNOWN_SEA).low(), "no low land");
   }
}
