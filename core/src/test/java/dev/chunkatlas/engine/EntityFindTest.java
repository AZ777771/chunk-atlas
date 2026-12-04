package dev.chunkatlas.engine;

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

class EntityFindTest {
   @TempDir
   Path dir;

   private static Map<String, Object> entity(String id) {
      Map<String, Object> e = new LinkedHashMap<>();
      e.put("id", id);
      return e;
   }

   private static List<Object> entities(String... ids) {
      List<Object> list = new ArrayList<>();
      for (String id : ids) {
         list.add(entity(id));
      }

      return list;
   }

   private static Map<String, Object> terrain(int cx, int cz) {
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
      return root;
   }

   private static byte[] packed(Map<String, Object> root) throws Exception {
      return ClipArchive.deflate(Nbt.write(root));
   }

   private static byte[] entitiesChunk(int cx, int cz, String... ids) throws Exception {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("Position", new int[]{cx, cz});
      root.put("Entities", entities(ids));
      return packed(root);
   }

   private static ChunkFilter.Search search(ChunkFilter.Op op, long n, String id) {
      ChunkFilter f = new ChunkFilter(List.of(new ChunkFilter.Condition(ChunkFilter.Field.MOBS, op, n, id)), true);
      return f.toSearch(new ChunkFilter.Context(null, null, null, null, 4000, 0L));
   }

   private ChunkSelection find(WorldMap map, ChunkFilter.Search search) {
      WorldMap.Index index = map.index("minecraft:overworld");
      WorldMap.Found found = map.find(index, search, new WorldMap.Progress() {
         @Override
         public void stage(boolean reading, int total) {
         }

         @Override
         public void done(int n) {
         }
      }, () -> false);
      return found.chunks();
   }

   @Test
   void villagersOnlyInTheEntitiesFileAreFoundInTheirOwnChunk() throws Exception {
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      Files.createDirectories(world.resolve("entities"));
      Map<Integer, byte[]> terrain = new LinkedHashMap<>();
      for (int cx = 0; cx < 3; cx++) {
         terrain.put(ChunkSelection.index(cx, 0), packed(terrain(cx, 0)));
      }

      RegionWriter.write(world.resolve("region").resolve("r.0.0.mca"), terrain, 1);
      Map<Integer, byte[]> mobs = new LinkedHashMap<>();
      mobs.put(ChunkSelection.index(0, 0), entitiesChunk(0, 0, "minecraft:villager", "minecraft:villager"));
      mobs.put(ChunkSelection.index(1, 0), entitiesChunk(1, 0, "minecraft:cow"));
      RegionWriter.write(world.resolve("entities").resolve("r.0.0.mca"), mobs, 1);

      WorldMap map = WorldMap.open(world, this.dir.resolve("home"), BlockColours.builtIn());
      try {
         ChunkSelection villagers = this.find(map, search(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:villager"));
         assertTrue(villagers.contains(0, 0));
         assertFalse(villagers.contains(1, 0));
         assertFalse(villagers.contains(2, 0));
         assertEquals(1, villagers.size());

         ChunkSelection cows = this.find(map, search(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:cow"));
         assertTrue(cows.contains(1, 0));
         assertEquals(1, cows.size());

         assertEquals(1, this.find(map, search(ChunkFilter.Op.AT_LEAST, 2L, "minecraft:villager")).size());
         assertEquals(0, this.find(map, search(ChunkFilter.Op.AT_LEAST, 3L, "minecraft:villager")).size());
         ChunkSelection lacks = this.find(map, search(ChunkFilter.Op.AT_MOST, 0L, "minecraft:villager"));
         assertTrue(lacks.contains(1, 0));
         assertTrue(lacks.contains(2, 0));
         assertFalse(lacks.contains(0, 0));
      } finally {
         map.close();
      }
   }

   @Test
   void aChunkSavedBeforeTheEntitiesFilesListsItsOwnEntitiesInsideLevel() throws Exception {
      Map<String, Object> level = new LinkedHashMap<>();
      level.put("xPos", 0);
      level.put("zPos", 0);
      level.put("Status", "full");
      level.put("Entities", entities("minecraft:villager", "minecraft:villager"));
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 2586);
      root.put("Level", level);
      byte[] saved = Nbt.write(root);

      ChunkFilter.Search wanted = search(ChunkFilter.Op.AT_LEAST, 2L, "minecraft:villager");
      ChunkContents read = ChunkContents.read(saved, wanted.need().skip());
      assertFalse(read.tooOld());
      assertTrue(wanted.matches(read, 0, 0, null, 0));
      assertFalse(search(ChunkFilter.Op.AT_LEAST, 3L, "minecraft:villager").matches(read, 0, 0, null, 0));
      ChunkContents skipped = ChunkContents.read(saved, new ChunkContents.Need(true, true, true, false).skip());
      assertFalse(wanted.matches(skipped, 0, 0, null, 0));
   }

   @Test
   void aChunkWhoseEntitiesCannotBeReadMatchesNeitherHasNorLacks() throws Exception {
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      Files.createDirectories(world.resolve("entities"));
      Map<Integer, byte[]> terrain = new LinkedHashMap<>();
      for (int cx = 0; cx < 2; cx++) {
         terrain.put(ChunkSelection.index(cx, 0), packed(terrain(cx, 0)));
      }

      RegionWriter.write(world.resolve("region").resolve("r.0.0.mca"), terrain, 1);
      Map<Integer, byte[]> mobs = new LinkedHashMap<>();
      mobs.put(ChunkSelection.index(0, 0), entitiesChunk(0, 0, "minecraft:villager"));
      mobs.put(ChunkSelection.index(1, 0), new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
      RegionWriter.write(world.resolve("entities").resolve("r.0.0.mca"), mobs, 1);

      WorldMap map = WorldMap.open(world, this.dir.resolve("home"), BlockColours.builtIn());
      try {
         ChunkSelection has = this.find(map, search(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:villager"));
         assertTrue(has.contains(0, 0));
         assertFalse(has.contains(1, 0));
         ChunkSelection lacks = this.find(map, search(ChunkFilter.Op.AT_MOST, 0L, "minecraft:villager"));
         assertFalse(lacks.contains(0, 0));
         assertFalse(lacks.contains(1, 0));
         ChunkSelection under = this.find(map, search(ChunkFilter.Op.LESS, 5L, "minecraft:villager"));
         assertFalse(under.contains(1, 0));
      } finally {
         map.close();
      }
   }
}
