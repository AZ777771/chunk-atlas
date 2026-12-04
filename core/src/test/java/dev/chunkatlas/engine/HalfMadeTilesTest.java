package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HalfMadeTilesTest {
   @TempDir
   Path dir;

   private static byte[] chunk(int cx, int cz, String status) throws Exception {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("xPos", cx);
      root.put("zPos", cz);
      root.put("yPos", 0);
      root.put("Status", status);
      Map<String, Object> s = new LinkedHashMap<>();
      s.put("Y", (byte)0);
      Map<String, Object> states = new LinkedHashMap<>();
      Map<String, Object> air = new LinkedHashMap<>();
      air.put("Name", "minecraft:air");
      Map<String, Object> stone = new LinkedHashMap<>();
      stone.put("Name", "minecraft:stone");
      states.put("palette", new ArrayList<Object>(List.of(air, stone)));
      long[] data = new long[256];
      java.util.Arrays.fill(data, 0, 128, 0x1111111111111111L);
      states.put("data", data);
      s.put("block_states", states);
      root.put("sections", new ArrayList<Object>(List.of(s)));
      return ClipArchive.deflate(Nbt.write(root));
   }

   private void check(int caveY, int look) throws Exception {
      Map<Integer, byte[]> chunks = new LinkedHashMap<>();
      chunks.put(0, chunk(0, 0, "minecraft:full"));
      chunks.put(1, chunk(1, 0, "minecraft:features"));
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      RegionWriter.write(world.resolve("region/r.0.0.mca"), chunks, 1);
      for (String style : Style.SHIPPED) {
         WorldMap m = WorldMap.open(world, this.dir.resolve("home"), BlockColours.builtIn());
         m.style(look);
         m.cave(caveY);
         m.paint(Style.shipped(style).flat());
         Tile t = m.tileNow(m.index("minecraft:overworld"), 0L, 0);
         m.close();
         assertEquals(RegionFacts.PARTIAL, t.facts.state[1]);
         assertNotEquals(0, t.argb[3 * 512 + 3], style + ": the full chunk is drawn");
         assertEquals(0, t.argb[3 * 512 + 16 + 3], style + ": the half-made chunk is clear");
      }
   }

   @Test
   void theLand() throws Exception {
      this.check(Integer.MIN_VALUE, 0);
      this.check(Integer.MIN_VALUE, TileRenderer.NIGHT | TileRenderer.CONTOURS);
   }

   @Test
   void biomesOceanFloorHeightAndDepth() throws Exception {
      for (int view : new int[]{TileRenderer.BIOMES, TileRenderer.DRY | TileRenderer.CONTOURS, TileRenderer.HEIGHTMAP, TileRenderer.DEPTHMAP}) {
         this.check(Integer.MIN_VALUE, view);
      }
   }

   @Test
   void caveView() throws Exception {
      this.check(12, 0);
   }
}
