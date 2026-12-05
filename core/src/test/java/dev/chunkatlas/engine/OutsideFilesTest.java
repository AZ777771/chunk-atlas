package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutsideFilesTest {
   private static final int VERSION = 3465;
   @TempDir
   Path dir;
   private Path home;

   @BeforeEach
   void real() throws Exception {
      this.dir = this.dir.toRealPath();
      this.home = this.dir.resolve("home");
      Files.createDirectories(this.home);
   }

   private static byte[] chunk(int cx, int cz) throws Exception {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", VERSION);
      root.put("xPos", cx);
      root.put("zPos", cz);
      root.put("yPos", 0);
      root.put("InhabitedTime", 5L);
      root.put("Status", "minecraft:full");
      Map<String, Object> s = new LinkedHashMap<>();
      s.put("Y", (byte)0);
      s.put("block_states", new LinkedHashMap<>(Map.of("palette", new ArrayList<Object>(List.of(new LinkedHashMap<>(Map.of("Name", "minecraft:stone")))))));
      s.put("biomes", new LinkedHashMap<>(Map.of("palette", new ArrayList<Object>(List.of("minecraft:plains")))));
      root.put("sections", new ArrayList<Object>(List.of(s)));
      return ClipArchive.deflate(Nbt.write(root));
   }

   private static void region(Path folder, int rx, int rz, int chunks) throws Exception {
      Map<Integer, byte[]> all = new LinkedHashMap<>();
      for (int i = 0; i < chunks; i++) {
         all.put(i, chunk(rx * 32 + (i & 31), rz * 32 + (i >> 5)));
      }

      RegionWriter.write(folder.resolve(RegionFile.name(rx, rz)), all, 1_700_000_000);
   }

   private Path world(String name) throws Exception {
      Path w = this.dir.resolve(name);
      region(w.resolve("region"), 0, 0, 5);
      region(w.resolve("region"), 1, 0, 4);
      region(w.resolve("region"), -1, 0, 3);
      region(w.resolve("DIM-1/region"), 0, 0, 2);
      region(w.resolve("entities"), 0, 0, 1);
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("LevelName", "Old Server");
      data.put("DataVersion", VERSION);
      data.put("Version", new LinkedHashMap<>(Map.of("Name", "1.20.1", "Id", VERSION)));
      try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(w.resolve("level.dat")))) {
         out.write(Nbt.write(new LinkedHashMap<>(Map.of("Data", data))));
      }

      Files.write(w.resolve("session.lock"), new byte[]{(byte)0xE2, (byte)0x98, (byte)0x83});
      return w;
   }

   private OutsideFiles read(Path... paths) throws Exception {
      return OutsideFiles.read(DroppedFiles.look(List.of(paths)), this.home, p -> {
      }, () -> false);
   }

   private static String why(Path... paths) {
      DroppedFiles d = DroppedFiles.look(List.of(paths));
      assertEquals(DroppedFiles.Kind.NOTHING, d.kind());
      return d.problem().key();
   }

   @Test
   void worldFolderAndItsLevelDatAreTheWorld() throws Exception {
      Path w = this.world("old");
      for (Path p : List.of(w, w.resolve("level.dat"))) {
         DroppedFiles d = DroppedFiles.look(List.of(p));
         assertEquals(DroppedFiles.Kind.WORLD, d.kind());
         assertEquals(w, d.path());
      }

      OutsideFiles f = this.read(w);
      assertTrue(f.world());
      assertEquals("Old Server", f.name());
      assertEquals(VERSION, f.version());
      assertEquals(2, f.layout().dimensions().size());
      assertEquals(14, f.chunks(() -> false));
      assertNull(f.noNewWorld());
   }

   @Test
   void regionFolderIsItsRegionFiles() throws Exception {
      Path w = this.world("old");
      OutsideFiles f = this.read(w.resolve("region"));
      assertFalse(f.world());
      assertEquals(3, f.regionFiles());
      assertEquals(VERSION, f.version());
      assertEquals(12, f.chunks(() -> false));
      assertTrue(f.layout().dimensions().get(0).entities().isPresent(), "the mobs beside it come along");
      assertNotNull(f.noNewWorld());
      assertEquals("minecraft:the_nether", this.read(w.resolve("DIM-1/region")).layout().dimensions().get(0).id());
      assertEquals("minecraft:the_nether", this.read(w.resolve("DIM-1")).layout().dimensions().get(0).id());
      assertEquals("a_mod:deep/down", OutsideFiles.dimension(Path.of("/w/dimensions/a_mod/deep/down/region")));
      assertEquals("minecraft:overworld", OutsideFiles.dimension(Path.of("/w/region")));
   }

   @Test
   void onlyThePickedRegionFilesCount() throws Exception {
      Path r = this.world("old").resolve("region");
      DroppedFiles d = DroppedFiles.look(List.of(r.resolve("r.1.0.mca"), r.resolve("r.0.0.mca")));
      assertEquals(DroppedFiles.Kind.REGIONS, d.kind());
      assertEquals(List.of("r.1.0.mca", "r.0.0.mca"), d.files());
      OutsideFiles f = this.read(r.resolve("r.1.0.mca"), r.resolve("r.0.0.mca"));
      assertEquals(2, f.regionFiles());
      assertEquals("r.0.0.mca", f.name());
      assertEquals(9, f.chunks(() -> false));
      try (WorldMap map = WorldMap.open(f, this.home, BlockColours.builtIn())) {
         WorldMap.Index i = map.index("minecraft:overworld");
         assertEquals(9, i.chunks());
         assertFalse(i.has(-32, 0), "r.-1.0.mca was not picked");
         assertEquals(VERSION, map.markers().dataVersion());
      }
   }

   @Test
   void whatCantBeOpenedSaysWhy() throws Exception {
      Path w = this.world("old");
      Path text = Files.writeString(this.dir.resolve("notes.txt"), "x");
      assertEquals("chunkatlas.open.what", why(text));
      assertEquals("chunkatlas.open.what", why(Files.createDirectories(this.dir.resolve("empty"))));
      assertEquals("chunkatlas.open.what", why(w.resolve("region/r.0.0.mca"), text));
      assertEquals("chunkatlas.open.what", why(w.resolve("entities/r.0.0.mca")), "there is no land in it");
      assertEquals("chunkatlas.open.what", why(w.resolve("entities")));
      assertEquals("chunkatlas.open.what", why());
      assertEquals("chunkatlas.open.gone", why(this.dir.resolve("nowhere")));
      assertEquals("chunkatlas.open.one_folder", why(w.resolve("region/r.0.0.mca"), w.resolve("DIM-1/region/r.0.0.mca")));

      Path alpha = this.dir.resolve("alpha");
      Files.createDirectories(alpha.resolve("region"));
      Files.write(alpha.resolve("region/r.0.0.mcr"), new byte[8192]);
      Files.write(alpha.resolve("level.dat"), new byte[1]);
      assertEquals("chunkatlas.layout.too_old", why(alpha));
      assertEquals("chunkatlas.layout.too_old", why(alpha.resolve("region")));
      assertEquals("chunkatlas.layout.too_old", why(alpha.resolve("region/r.0.0.mcr")));

      Path bedrock = this.dir.resolve("bedrock");
      Files.createDirectories(bedrock.resolve("db"));
      Files.write(bedrock.resolve("db/CURRENT"), new byte[1]);
      Files.write(bedrock.resolve("level.dat"), new byte[1]);
      assertEquals("chunkatlas.open.bedrock", why(bedrock));
      assertEquals("chunkatlas.open.bedrock", why(Files.write(this.dir.resolve("a.mcworld"), new byte[1])));

      Path fresh = Files.createDirectories(this.dir.resolve("fresh"));
      Files.write(fresh.resolve("level.dat"), new byte[1]);
      assertEquals("chunkatlas.layout.no_terrain", why(fresh));
   }

   @Test
   void aWorldInTheSavesFolderIsThePlayersOwn() throws Exception {
      Path own = this.world("saves/mine");
      assertTrue(DroppedFiles.look(List.of(own)).isIn(this.dir.resolve("saves")));
      assertFalse(DroppedFiles.look(List.of(own.resolve("region"))).isIn(this.dir.resolve("saves")));
      assertFalse(DroppedFiles.look(List.of(this.world("old"))).isIn(this.dir.resolve("saves")));
   }

   private Path zip(String name, Map<String, byte[]> files) throws Exception {
      Path zip = this.dir.resolve(name);
      try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
         for (Map.Entry<String, byte[]> e : files.entrySet()) {
            out.putNextEntry(new ZipEntry(e.getKey()));
            out.write(e.getValue());
            out.closeEntry();
         }
      }

      return zip;
   }

   private Map<String, byte[]> packed(Path world, String folder) throws Exception {
      Map<String, byte[]> out = new TreeMap<>();
      try (var walk = Files.walk(world)) {
         for (Path p : walk.filter(Files::isRegularFile).toList()) {
            out.put(folder + world.relativize(p).toString().replace('\\', '/'), Files.readAllBytes(p));
         }
      }

      return out;
   }

   private long unpacked() throws Exception {
      Path d = WorldZip.dir(this.home);
      if (!Files.isDirectory(d)) {
         return 0L;
      }

      try (var list = Files.list(d)) {
         return list.count();
      }
   }

   private String refused(Path zip, long limit) {
      return assertThrows(Refused.class, () -> OutsideFiles.read(DroppedFiles.look(List.of(zip)), this.home, limit, p -> {
      }, () -> false)).why().key();
   }

   @Test
   void aZipIsUnpackedInTheModsFolderAndClearedWhenClosed() throws Exception {
      Path w = this.world("old");
      Path z = this.zip("Old Server backup.zip", this.packed(w, "backups/old/"));
      assertEquals(DroppedFiles.Kind.ZIP, DroppedFiles.look(List.of(z)).kind());
      OutsideFiles f = this.read(z);
      assertTrue(f.world());
      assertEquals("Old Server", f.name());
      assertEquals(z, f.from());
      assertTrue(f.folder().startsWith(this.home));
      assertEquals(14, f.chunks(() -> false));
      assertFalse(Files.exists(f.folder().resolve("session.lock")));
      assertTrue(f.close(this.home));
      assertEquals(0L, this.unpacked());
      assertTrue(Files.exists(z));

      Map<String, byte[]> loose = new TreeMap<>();
      this.packed(w.resolve("region"), "region\\").forEach(loose::put);
      OutsideFiles r = this.read(this.zip("land.zip", loose));
      assertEquals(12, r.chunks(() -> false));
      assertTrue(r.close(this.home));
   }

   @Test
   void aZipWithPathsThatLeadOutIsRefused() throws Exception {
      Map<String, byte[]> good = this.packed(this.world("old"), "old/");
      for (String bad : List.of("../evil.txt", "old/../../evil.txt", "/evil.txt", "C:/evil.txt", "old\\..\\..\\evil.txt", "old//evil.txt")) {
         Map<String, byte[]> files = new TreeMap<>(good);
         files.put(bad, new byte[]{1});
         assertEquals("chunkatlas.open.zip.paths", this.refused(this.zip("bad.zip", files), WorldZip.LIMIT), bad);
         assertEquals(0L, this.unpacked(), bad);
      }

      try (var walk = Files.walk(this.dir)) {
         assertTrue(walk.noneMatch(p -> p.getFileName().toString().equals("evil.txt")));
      }
   }

   @Test
   void aZipOverTheLimitIsRefused() throws Exception {
      Map<String, byte[]> files = this.packed(this.world("old"), "old/");
      files.put("old/data/big.dat", new byte[1 << 20]);
      Path z = this.zip("big.zip", files);
      assertEquals("chunkatlas.open.zip.big", this.refused(z, 1 << 20));
      assertEquals(0L, this.unpacked());
      assertNotNull(OutsideFiles.read(DroppedFiles.look(List.of(z)), this.home, 4 << 20, p -> {
      }, () -> false));
   }

   @Test
   void aZipThatSaysLessThanItHoldsIsRefused() throws Exception {
      Map<String, byte[]> files = this.packed(this.world("old"), "old/");
      files.put("old/data/big.dat", new byte[1 << 20]);
      Path z = this.zip("liar.zip", files);
      byte[] b = Files.readAllBytes(z);
      byte[] name = "old/data/big.dat".getBytes();
      int changed = 0;
      for (int i = 0; i + 46 + name.length <= b.length; i++) {
         if (b[i] == 'P' && b[i + 1] == 'K' && b[i + 2] == 1 && b[i + 3] == 2 && Arrays.equals(Arrays.copyOfRange(b, i + 46, i + 46 + name.length), name)) {
            b[i + 24] = 9;
            b[i + 25] = 0;
            b[i + 26] = 0;
            b[i + 27] = 0;
            changed++;
         }
      }

      assertEquals(1, changed);
      Files.write(z, b);
      String why = this.refused(z, 300_000L);
      assertTrue(why.equals("chunkatlas.open.zip.big") || why.equals("chunkatlas.open.zip.broken"), why);
      assertEquals(0L, this.unpacked());
   }

   @Test
   void otherZipsAndBrokenOnesSayWhy() throws Exception {
      assertEquals("chunkatlas.open.what", this.refused(this.zip("other.zip", Map.of("a.txt", new byte[]{1})), WorldZip.LIMIT));
      assertEquals("chunkatlas.open.zip.broken", this.refused(Files.write(this.dir.resolve("broken.zip"), new byte[100]), WorldZip.LIMIT));
      Path z = this.zip("stop.zip", this.packed(this.world("old"), ""));
      assertNull(OutsideFiles.read(DroppedFiles.look(List.of(z)), this.home, p -> {
      }, () -> true));
      assertEquals(0L, this.unpacked());
   }

   private static Map<String, String> state(Path root) throws Exception {
      Map<String, String> out = new TreeMap<>();
      try (var walk = Files.walk(root)) {
         for (Path p : walk.toList()) {
            String what = Files.isRegularFile(p) ? Arrays.hashCode(Files.readAllBytes(p)) + " " + Files.size(p) : "folder";
            out.put(root.relativize(p).toString(), what + " " + Files.getLastModifiedTime(p).toMillis());
         }
      }

      return out;
   }

   @Test
   void openingFindingCopyingAndExportingLeaveTheFilesAsTheyWere() throws Exception {
      Path beside = this.dir.resolve("outside");
      Path w = this.world("outside/old");
      try (var walk = Files.walk(beside)) {
         for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
            Files.setLastModifiedTime(p, FileTime.fromMillis(1_600_000_000_000L));
         }
      }

      Map<String, String> before = state(beside);
      Path saves = Files.createDirectories(this.dir.resolve("saves"));
      for (Path drop : List.of(w, w.resolve("region"), w.resolve("region/r.0.0.mca"))) {
         OutsideFiles f = this.read(drop);
         try (WorldMap map = WorldMap.open(f, this.home, BlockColours.builtIn())) {
            WorldMap.Index i = map.index("minecraft:overworld");
            assertNotNull(map.tileNow(i, WorldLayout.key(0, 0), 0));
            ChunkSelection found = map.select(i, ChunkRule.inhabitedAtMost(10L), n -> {
            }, () -> false);
            assertEquals(i.chunks(), found.size());
            Path clip = ChunkClips.newClipboard(this.home);
            this.copy(f, i.dimension(), found, clip, ChunkClips.dimension(clip));
            assertEquals(found.size(), ChunkClips.chunks(clip).size());
            if (f.noNewWorld() == null) {
               Path made = ChunkClips.newWorld(saves, f.folder(), "Copy");
               this.copy(f, i.dimension(), found, made, ChunkClips.sameDimensionIn(made, f.folder(), i.dimension()));
               assertTrue(Files.exists(made.resolve("region/r.0.0.mca")));
            }
         }

         assertTrue(f.close(this.home));
         assertEquals(before, state(beside), drop.toString());
      }
   }

   private void copy(OutsideFiles f, WorldLayout.Dimension from, ChunkSelection chunks, Path to, WorldLayout.Dimension into) throws Exception {
      ChunkEdits.Plan plan = ChunkCopy.plan(new ChunkCopy.Request(f.folder(), f.name(), from, chunks, to, "x", into, 0, 0, new ChunkSelection(), f.version(), f.version()));
      assertNull(plan.copy().refused());
      assertTrue(ChunkEdits.apply(plan, new ChunkEdits.Context(this.home, () -> true, () -> true), null, false).ok());
   }

   @Test
   void copyingFromTheClipboardReadsItBeforeItGoes() throws Exception {
      Path clipboard = ChunkClips.clipboard(this.home);
      Path link = this.dir.resolve("link");
      for (String drop : List.of("region", "region/r.0.0.mca", "link")) {
         region(clipboard.resolve("region"), 0, 0, 5);
         ChunkClips.describe(clipboard, "Clipboard", "x", "minecraft:overworld", 5, VERSION);
         if (drop.equals("link")) {
            Files.createSymbolicLink(link, clipboard);
         }

         OutsideFiles f = this.read(drop.equals("link") ? link.resolve("region") : clipboard.resolve(drop));
         Map<String, String> before = state(clipboard);
         ChunkSelection two = new ChunkSelection();
         two.add(0, 0);
         two.add(1, 0);
         Path made = ChunkClips.newClipboard(this.home);
         assertEquals(before, state(clipboard), "still there to be read: " + drop);
         this.copy(f, f.layout().dimensions().get(0), two, made, ChunkClips.dimension(made));
         assertEquals(before, state(clipboard), drop);
         ChunkClips.useClipboard(this.home, made);
         assertEquals(2, ChunkClips.chunks(clipboard).size(), drop);
         try (var list = Files.list(ChunkClips.dir(this.home))) {
            assertEquals(List.of(clipboard), list.toList());
         }
      }
   }

   @Test
   void aZippedNetherOrEndIsClearedWhenClosed() throws Exception {
      Path w = this.world("old");
      region(w.resolve("DIM1/region"), 0, 0, 2);
      for (String name : List.of("DIM-1", "DIM1")) {
         OutsideFiles f = this.read(this.zip(name + ".zip", this.packed(w.resolve(name), name + "/")));
         assertEquals(2, f.chunks(() -> false));
         assertEquals(1L, this.unpacked());
         assertTrue(f.close(this.home), name);
         assertEquals(0L, this.unpacked(), name);
      }
   }

   static final class SecondGame {
      public static void main(String[] args) throws Exception {
         Path home = Path.of(args[0]);
         if (args.length > 1) {
            WorldZip.unpack(Path.of(args[1]), home, WorldZip.LIMIT, p -> {
            }, () -> false);
            EditSnapshots.fresh(home);
            Runtime.getRuntime().halt(0);
         }

         WorldZip.clearOld(home);
         EditSnapshots.clearOld(home);
      }
   }

   private void secondGame(Path... args) throws Exception {
      List<String> run = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", System.getProperty("java.class.path"), SecondGame.class.getName()));
      for (Path a : args) {
         run.add(a.toString());
      }

      assertEquals(0, new ProcessBuilder(run).inheritIO().start().waitFor());
   }

   @Test
   void aSecondGameLeavesWhatTheFirstHasOpen() throws Exception {
      Path z = this.zip("z.zip", this.packed(this.world("old"), ""));
      this.secondGame(this.home, z);
      assertEquals(1L, this.unpacked());
      assertEquals(1L, EditSnapshots.count(this.home));
      OutsideFiles f = this.read(z);
      Path aside = EditSnapshots.fresh(this.home);
      EditSnapshots.empty(aside);
      region(aside.resolve("region"), 0, 0, 2);

      this.secondGame(this.home);
      assertEquals(14, f.chunks(() -> false), "the map that is open");
      assertEquals(2, ChunkClips.chunks(aside).size(), "the edit that waits");
      assertEquals(1L, this.unpacked());
      assertEquals(1L, EditSnapshots.count(this.home));

      assertTrue(f.close(this.home));
      EditSnapshots.drop(this.home, aside);
      assertEquals(0L, this.unpacked());
      assertEquals(0L, EditSnapshots.count(this.home));
   }

   @Test
   void recentFilesComeBackAsTheyWereDropped() throws Exception {
      Path w = this.world("old");
      RecentFiles.remember(this.home, this.read(w));
      RecentFiles.remember(this.home, this.read(w.resolve("region/r.1.0.mca"), w.resolve("region/r.0.0.mca")));
      RecentFiles.remember(this.home, this.read(w));
      List<RecentFiles.Entry> list = RecentFiles.load(this.home);
      assertEquals(2, list.size());
      assertEquals("Old Server", list.get(0).name());
      assertEquals(Optional.of(VERSION), Optional.of(list.get(0).version()));
      assertEquals(2, list.get(1).count());
      assertEquals(DroppedFiles.Kind.REGIONS, DroppedFiles.look(list.get(1).paths()).kind());
      RecentFiles.forget(this.home, list.get(0));
      assertEquals(1, RecentFiles.load(this.home).size());
      assertEquals(List.of(), RecentFiles.parse("nonsense\nworld\tx\t1\ta\tb\t\n"));
   }
}
