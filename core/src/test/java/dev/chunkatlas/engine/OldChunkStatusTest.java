package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OldChunkStatusTest {
   private static boolean full(String status, String before) {
      Map<String, Object> root = new HashMap<>();
      root.put("DataVersion", 3465);
      root.put("Status", status);
      if (before != null) {
         root.put("below_zero_retrogen", new HashMap<String, Object>(Map.of("target_status", before)));
      }

      return ChunkDecoder.facts(root).fullyGenerated();
   }

   @Test
   void goesByTheStatusItHad() {
      assertEquals(true, full("minecraft:structure_starts", "minecraft:spawn"));
      assertEquals(true, full("minecraft:biomes", "minecraft:full"));
      assertEquals(true, full("minecraft:initialize_light", "minecraft:heightmaps"));
      assertEquals(false, full("minecraft:structure_starts", "minecraft:carvers"));
      assertEquals(false, full("minecraft:structure_starts", null));
      assertEquals(true, full("minecraft:full", null));
   }

   @Test
   void deepenedButNotFinishedCounts() {
      Map<String, Object> root = new HashMap<>(Map.of("DataVersion", 3465, "Status", "minecraft:spawn"));
      assertEquals(false, ChunkDecoder.facts(root).fullyGenerated());
      root.put("blending_data", new HashMap<String, Object>());
      assertEquals(true, ChunkDecoder.facts(root).fullyGenerated());
   }

   @Test
   void theMarkIsRead() {
      assertEquals(false, ChunkDecoder.SKIP_BLOCKS.contains("below_zero_retrogen"));
      assertEquals(false, ChunkDecoder.SKIP_BUT_BIOMES_AND_LIGHT.contains("below_zero_retrogen"));
   }
}
