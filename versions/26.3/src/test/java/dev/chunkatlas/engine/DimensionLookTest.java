package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.GameAir;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.DimensionLook;
import dev.chunkatlas.port.Ids;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.timeline.Timeline;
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

   private static LookColours played(String type) {
      DimensionType t = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(Ids.key(Registries.DIMENSION_TYPE, type)).value();
      List<Holder.Reference<Timeline>> timelines = registries.lookupOrThrow(Registries.TIMELINE).listElements().toList();
      assertTrue(timelines.stream().anyMatch(h -> h.value().attributes().contains(EnvironmentAttributes.FOG_COLOR)));
      return GameAir.look(
         new DimensionType(t.hasFixedTime(), t.hasSkyLight(), t.hasCeiling(), t.hasEnderDragonFight(), t.coordinateScale(), t.minY(), t.height(), t.logicalHeight(),
            t.infiniburn(), t.ambientLight(), t.monsterSettings(), t.skybox(), t.cardinalLightType(), t.attributes(), HolderSet.direct(timelines), t.defaultClock()),
         DimensionLook.UNKNOWN_SEA, registries);
   }

   private static void same(String type, int lowest, int sea) throws Exception {
      same(type, lowest, sea, game(type));
      same(type, lowest, sea, played(type));
   }

   private static void same(String type, int lowest, int sea, LookColours game) throws Exception {
      LookColours files = files(type, lowest, sea);
      assertEquals(files.open, game.open);
      assertEquals(files.glow, game.glow);
      assertEquals(files.hazeTop, game.hazeTop);
      assertEquals(files.hazeDeep, game.hazeDeep);
      int[] biomes = registries.lookupOrThrow(Registries.BIOME).listElements().mapToInt(h -> BiomeIndex.of(Ids.of(h.key()))).toArray();
      assertTrue(biomes.length > 60);
      for (String name : Style.SHIPPED) {
         for (int b : biomes) {
            String what = type + ", " + name + ", " + BiomeIndex.name(b);
            assertEquals(Integer.toHexString(files.fog(b)), Integer.toHexString(game.fog(b)), what);
            assertEquals(Integer.toHexString(files.waterFog(b)), Integer.toHexString(game.waterFog(b)), what);
            assertEquals(files.haze(Style.shipped(name), b), game.haze(Style.shipped(name), b), what);
            assertArrayEquals(files.shade(Style.shipped(name), b), game.shade(Style.shipped(name), b), what);
         }
      }

      assertEquals(files.id(), game.id());
   }

   @Test
   void theOverworldIsAsInTheFiles() throws Exception {
      same("minecraft:overworld", -64, 63);
      assertEquals(0x232317, game("minecraft:overworld").waterFog(BiomeIndex.of("minecraft:swamp")));
      assertEquals(0x817770, game("minecraft:overworld").fog(BiomeIndex.of("minecraft:pale_garden")));
   }

   @Test
   void theNetherIsAsInTheFiles() throws Exception {
      same("minecraft:the_nether", 0, 32);
      assertEquals(0x330303, game("minecraft:the_nether").fog(BiomeIndex.of("minecraft:crimson_forest")));
   }

   @Test
   void theEndIsAsInTheFiles() throws Exception {
      same("minecraft:the_end", 0, 0);
      assertEquals(0xAC60CD, game("minecraft:the_end").glow);
   }

   @Test
   void cloudsAreWhereTheDimensionHasThem() {
      assertEquals(192.0, game("minecraft:overworld").clouds, 0.5);
      assertTrue(Double.isNaN(game("minecraft:the_nether").clouds));
      assertTrue(Double.isNaN(game("minecraft:the_end").clouds));
   }
}
