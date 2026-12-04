package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShrinkDimensionTest {
   @TempDir
   Path dir;

   private static byte[] chunk(int cx, int cz) throws Exception {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("xPos", cx);
      root.put("zPos", cz);
      root.put("yPos", 0);
      root.put("Status", "minecraft:full");
      Map<String, Object> s = new LinkedHashMap<>();
      s.put("Y", (byte)0);
      Map<String, Object> states = new LinkedHashMap<>();
      Map<String, Object> air = new LinkedHashMap<>();
      air.put("Name", "minecraft:air");
      states.put("palette", new ArrayList<Object>(List.of(air)));
      s.put("block_states", states);
      root.put("sections", new ArrayList<Object>(List.of(s)));
      return ClipArchive.deflate(Nbt.write(root));
   }

   private static void region(Path folder) throws Exception {
      Files.createDirectories(folder);
      Map<Integer, byte[]> chunks = new LinkedHashMap<>();
      chunks.put(ChunkSelection.index(0, 0), chunk(0, 0));
      chunks.put(ChunkSelection.index(1, 0), chunk(1, 0));
      RegionWriter.write(folder.resolve("r.0.0.mca"), chunks, 1);
   }

   private static boolean has(Path file, int cx, int cz) throws Exception {
      try (RegionFile f = RegionFile.open(file)) {
         return f.header().present(ChunkSelection.index(cx, cz));
      }
   }

   @Test
   void deletingInOneDimensionLeavesTheOtherAlone() throws Exception {
      Path world = this.dir.resolve("world");
      for (Path base : List.of(world, world.resolve("DIM-1"))) {
         region(base.resolve("region"));
         region(base.resolve("entities"));
         region(base.resolve("poi"));
      }

      Path nether = world.resolve("DIM-1").resolve("region").resolve("r.0.0.mca");
      List<Path> netherFiles = List.of(nether, world.resolve("DIM-1").resolve("entities").resolve("r.0.0.mca"), world.resolve("DIM-1").resolve("poi").resolve("r.0.0.mca"));
      List<byte[]> netherBefore = new ArrayList<>();
      for (Path f : netherFiles) {
         netherBefore.add(Files.readAllBytes(f));
      }

      WorldLayout.Layout layout = WorldLayout.read(world);
      WorldLayout.Dimension overworld = layout.dimensions().stream().filter(d -> d.id().equals("minecraft:overworld")).findFirst().orElseThrow();
      ChunkSelection picked = new ChunkSelection();
      picked.add(0, 0);
      ChunkEdits.Plan plan = ChunkEdits.planDelete(layout.world(), overworld, picked);
      assertEquals("minecraft:overworld", plan.dimension());
      assertEquals(1, plan.chunks());
      ChunkEdits.Context ctx = new ChunkEdits.Context(this.dir.resolve("home"), () -> true, () -> true);
      assertTrue(ChunkEdits.apply(plan, ctx, null, false).ok());

      Path over = layout.world().resolve("region").resolve("r.0.0.mca");
      assertFalse(has(over, 0, 0));
      assertTrue(has(over, 1, 0));
      for (int n = 0; n < netherFiles.size(); n++) {
         assertArrayEquals(netherBefore.get(n), Files.readAllBytes(netherFiles.get(n)));
      }

      assertTrue(has(nether, 0, 0));
   }
}
