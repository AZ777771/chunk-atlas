package dev.chunkatlas;

import dev.chunkatlas.engine.ExploredChunks;
import dev.chunkatlas.port.Events;
import dev.chunkatlas.port.Ids;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

public final class Explored {
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private static final long SAVE_MS = 30_000L;
   private static final int SWEEP_TICKS = 20;
   private static final int FRESH_MAX = 8192;

   private static String key;
   private static String dimension;
   private static ExploredChunks live;
   private static boolean dirty;
   private static long savedAt;
   private static int generation;
   private static boolean freshFull;
   private static final LongArrayList FRESH = new LongArrayList();
   private static int lastCx = Integer.MIN_VALUE;
   private static int lastCz = Integer.MIN_VALUE;
   private static int lastRange = -1;
   private static int ticks;
   private static String otherKey;
   private static String otherDimension;
   private static ExploredChunks other;
   private static final java.util.Set<Path> UNREADABLE = new java.util.HashSet<>();

   private Explored() {
   }

   static void register() {
      Events.clientTick(Explored::tick);
      Events.clientStopping(() -> save());
      Events.left(mc -> save());
   }

   public static int generation() {
      return generation;
   }

   public static ExploredChunks live() {
      return key == null ? null : live;
   }

   public static String worldKey() {
      return key;
   }

   public static String dimension() {
      return key == null ? null : dimension;
   }

   public static LongArrayList takeFresh() {
      freshFull = false;
      if (FRESH.isEmpty()) {
         return FRESH;
      }

      LongArrayList out = new LongArrayList(FRESH);
      FRESH.clear();
      return out;
   }

   public static ExploredChunks get(String worldKey, String dim) {
      if (worldKey.equals(key) && dim.equals(dimension)) {
         return live;
      }

      if (other == null || !worldKey.equals(otherKey) || !dim.equals(otherDimension)) {
         otherKey = worldKey;
         otherDimension = dim;
         other = read(file(worldKey, dim));
      }

      return other;
   }

   public static int mark(String worldKey, String dim, Map<Long, long[]> chunks) {
      ExploredChunks record = get(worldKey, dim);
      int before = record.count();
      record.merge(chunks);
      generation++;
      boolean written = write(file(worldKey, dim), record);
      if (record == live && written) {
         dirty = false;
      } else if (record == live) {
         dirty = true;
      }

      return written ? record.count() - before : -1;
   }

   public static void forget(String worldKey) {
      Path folder = ChunkAtlas.home().resolve("explored").resolve(worldKey);
      if (Files.isDirectory(folder)) {
         try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.filter(p -> p.getFileName().toString().endsWith(".bin")).toList()) {
               Files.deleteIfExists(f);
            }
         } catch (IOException e) {
            LOG.warn("Could not forget explored chunks: {}", e.toString());
         }
      }

      UNREADABLE.removeIf(p -> p.startsWith(folder));
      if (worldKey.equals(key)) {
         live = new ExploredChunks();
         dirty = false;
      }

      if (worldKey.equals(otherKey)) {
         other = null;
      }

      FRESH.clear();
      generation++;
   }

   private static void tick(Minecraft mc) {
      String k = null;
      if (mc.level != null && mc.player != null) {
         IntegratedServer server = mc.getSingleplayerServer();
         if (server != null) {
            k = Footsteps.key(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString(), false);
         } else if (LiveMap.folder() != null) {
            k = Footsteps.key(LiveMap.folder().getFileName().toString(), true);
         }
      }

      String dim = mc.level == null ? null : Ids.of(mc.level.dimension());
      if (!java.util.Objects.equals(k, key) || !java.util.Objects.equals(dim, dimension)) {
         save();
         key = k;
         dimension = dim;
         live = null;
         if (k != null && dim != null) {
            otherKey = null;
            other = null;
            live = read(file(k, dim));
         }

         dirty = false;
         savedAt = System.currentTimeMillis();
         lastCx = Integer.MIN_VALUE;
         FRESH.clear();
         generation++;
      }

      if (k == null || dim == null || live == null) {
         return;
      }

      int cx = mc.player.getBlockX() >> 4;
      int cz = mc.player.getBlockZ() >> 4;
      int range = Settings.exploreRange();
      if (cx != lastCx || cz != lastCz || range != lastRange || ++ticks >= SWEEP_TICKS) {
         ticks = 0;
         lastCx = cx;
         lastCz = cz;
         lastRange = range;
         int r = range == 0 ? mc.options.getEffectiveRenderDistance() : range;
         var chunks = mc.level.getChunkSource();
         for (int z = cz - r; z <= cz + r; z++) {
            for (int x = cx - r; x <= cx + r; x++) {
               if (!live.has(x, z) && chunks.hasChunk(x, z) && live.add(x, z)) {
                  dirty = true;
                  if (FRESH.size() < FRESH_MAX) {
                     FRESH.add((long)x << 32 | z & 0xFFFFFFFFL);
                  } else if (!freshFull) {
                     freshFull = true;
                     generation++;
                  }
               }
            }
         }
      }

      if (dirty && System.currentTimeMillis() - savedAt > SAVE_MS) {
         save();
      }
   }

   private static void save() {
      savedAt = System.currentTimeMillis();
      if (!dirty || key == null || dimension == null || live == null) {
         return;
      }

      dirty = false;
      write(file(key, dimension), live);
   }

   private static boolean write(Path f, ExploredChunks record) {
      if (UNREADABLE.contains(f)) {
         return false;
      }

      try {
         Files.createDirectories(f.getParent());
         Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
         Files.write(tmp, record.toBytes());
         Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
         return true;
      } catch (IOException e) {
         LOG.warn("Could not save explored chunks {}: {}", f.getFileName(), e.toString());
         return false;
      }
   }

   private static ExploredChunks read(Path f) {
      if (!Files.isRegularFile(f)) {
         return new ExploredChunks();
      }

      byte[] data;
      try {
         data = Files.readAllBytes(f);
      } catch (IOException e) {
         if (UNREADABLE.add(f)) {
            LOG.warn("Could not read explored chunks {}, leaving the file alone: {}", f.getFileName(), e.toString());
         }

         return new ExploredChunks();
      }

      try {
         return ExploredChunks.fromBytes(data);
      } catch (IOException | RuntimeException e) {
         try {
            Path aside = f.resolveSibling(f.getFileName() + ".broken");
            Files.move(f, aside, StandardCopyOption.REPLACE_EXISTING);
            LOG.warn("Explored chunks {} could not be read; kept as {}", f.getFileName(), aside.getFileName());
         } catch (IOException moved) {
            LOG.warn("Explored chunks {} could not be read: {}", f.getFileName(), e.toString());
         }

         return new ExploredChunks();
      }
   }

   private static Path file(String worldKey, String dim) {
      return ChunkAtlas.home().resolve("explored").resolve(worldKey).resolve(dim.replace(':', '@').replace('/', '+') + ".bin");
   }
}
