package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.GameAir;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.DimensionLook;
import dev.chunkatlas.port.Ids;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DimensionLookTest {
   private static HolderLookup.Provider registries;
   private static String jar;

   @BeforeAll
   static void game() throws Exception {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      registries = BlockLooks.vanilla();
      jar = Path.of(DimensionType.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
   }

   private static LookColours game(String type) {
      return GameAir.look(registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Ids.key(Registries.DIMENSION_TYPE, type)).value(), DimensionLook.UNKNOWN_SEA, registries);
   }

   private static LookColours files(String type, int lowest, int sea) throws Exception {
      return LabLook.read(type + "," + lowest + "," + sea + "," + jar);
   }

   private static void sameBiomes(String type, int lowest, int sea, boolean fogToo) throws Exception {
      LookColours game = game(type);
      LookColours files = files(type, lowest, sea);
      assertEquals(files.open, game.open);
      assertEquals(files.hazeTop, game.hazeTop);
      assertEquals(files.hazeDeep, game.hazeDeep);
      int[] biomes = registries.lookupOrThrow(Registries.BIOME).listElements().mapToInt(h -> BiomeIndex.of(Ids.of(h.key()))).toArray();
      assertTrue(biomes.length > 60);
      for (int b : biomes) {
         String what = type + ", " + BiomeIndex.name(b);
         assertEquals(Integer.toHexString(files.waterFog(b)), Integer.toHexString(game.waterFog(b)), what);
         if (fogToo) {
            assertEquals(Integer.toHexString(files.fog(b)), Integer.toHexString(game.fog(b)), what);
            assertArrayEquals(files.shade(Style.shipped("storybook"), b), game.shade(Style.shipped("storybook"), b), what);
         }
      }
   }

   @Test
   void theOverworldIsAsInTheFiles() throws Exception {
      sameBiomes("minecraft:overworld", -64, 63, true);
      assertEquals(files("minecraft:overworld", -64, 63).id(), game("minecraft:overworld").id());
      assertEquals(0x232317, game("minecraft:overworld").waterFog(BiomeIndex.of("minecraft:swamp")));
   }

   @Test
   void theNetherHasThickFog() throws Exception {
      sameBiomes("minecraft:the_nether", 0, 32, true);
      Style s = Style.shipped("storybook");
      assertEquals(s.get(Style.HAZE_NEAR) / 96.0, game("minecraft:the_nether").haze(s, BiomeIndex.of("minecraft:crimson_forest")), 1e-9);
   }

   @Test
   void theEndsFogIsAsDarkAsTheGameMakesIt() throws Exception {
      sameBiomes("minecraft:the_end", 0, 0, false);
      int end = BiomeIndex.of("minecraft:the_end");
      assertEquals(0xA080A0, files("minecraft:the_end", 0, 0).fog(end));
      assertEquals(0x181318, game("minecraft:the_end").fog(end));
      assertEquals(0x1D2026, game("minecraft:the_end").fog(-1));
      assertEquals(LookColours.NONE, game("minecraft:the_end").glow);
   }

   @Test
   void cloudsAreWhereTheDimensionHasThem() {
      assertEquals(192.0, game("minecraft:overworld").clouds, 0.5);
      assertTrue(Double.isNaN(game("minecraft:the_nether").clouds));
      assertTrue(Double.isNaN(game("minecraft:the_end").clouds));
   }
}
