package dev.chunkatlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.theme.BlockSide;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockSidesTest {
   @BeforeAll
   static void blocks() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void aBlockThatIsNoFullCubeCountsAsTheNormalOne() {
      for (String id : new String[]{"minecraft:acacia_door", "minecraft:stone_button", "minecraft:oak_slab", "minecraft:air", "minecraft:nothing"}) {
         assertFalse(BlockSides.cube(id), id);
         assertEquals(Config.FRAME_BLOCK, BlockSide.orNormal(id, Config.FRAME_BLOCK, found -> BlockSides.cube(found) ? found : null, line -> {
         }), id);
      }

      assertTrue(BlockSides.cube("minecraft:stone"));
      assertTrue(BlockSides.cube(Config.FRAME_BLOCK));
   }

   @Test
   void everyBlockOnTheCardIsInThisVersionOfTheGame() {
      assertEquals(24, BlockSides.CHOICES.size());
      assertEquals(BlockSides.CHOICES.size(), BlockSides.choices().size(), BlockSides.choices().toString());
   }

   @Test
   void withNothingTypedEveryFullBlockIsThereTheCardsOwnFirst() {
      java.util.List<String> cubes = BlockSides.cubes();
      java.util.List<String> shown = BlockSides.matching("", cubes);
      assertEquals(BlockSides.choices(), shown.subList(0, 24));
      assertEquals(new java.util.HashSet<>(cubes), new java.util.HashSet<>(shown));
      assertEquals(cubes.size(), shown.size());
   }
}
