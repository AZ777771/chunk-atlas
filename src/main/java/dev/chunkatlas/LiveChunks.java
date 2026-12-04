package dev.chunkatlas;

import dev.chunkatlas.engine.ChangedChunks;
import dev.chunkatlas.engine.ChunkDecoder;
import dev.chunkatlas.engine.LiveQueue;
import dev.chunkatlas.engine.Sides;
import dev.chunkatlas.engine.SouthEdges;
import dev.chunkatlas.engine.Surface;
import dev.chunkatlas.port.Events;
import dev.chunkatlas.port.Heights;
import dev.chunkatlas.port.Hooks;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Pos;
import dev.chunkatlas.port.Tickets;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

public final class LiveChunks {
   private static final long CLIENT_BUDGET = 3_000_000L;
   private static final long SERVER_BUDGET = 4_000_000L;
   private static final long SERVER_WINDOW = 50_000_000L;
   private static final int MAX_WAITING = 4096;
   private static final int MAX_READY = 2048;
   private static final long WATCH_MS = 1500L;

   public record Columns(String dimension, int cx, int cz, long at, Surface surface, Sides.Chunk sides, boolean south) {
   }

   private static volatile String watched;
   private static volatile long watchedAt;
   private static final Map<String, Set<Long>> DROPPED = new ConcurrentHashMap<>();
   private static final ConcurrentLinkedQueue<Columns> READY = new ConcurrentLinkedQueue<>();
   private static final AtomicInteger READY_COUNT = new AtomicInteger();
   private static volatile long readFrom;
   private static final SouthEdges EDGES = new SouthEdges();
   private static final LiveQueue<LevelChunk> clientWaiting = new LiveQueue<>(EDGES, false, MAX_WAITING, CLIENT_BUDGET, 0L);
   private static final ChangedChunks clientChanged = new ChangedChunks();
   private static final Reader clientReader = new Reader(clientChanged);
   private static final LiveQueue<LevelChunk> serverWaiting = new LiveQueue<>(EDGES, true, MAX_WAITING, SERVER_BUDGET, SERVER_WINDOW);
   private static final ChangedChunks serverChanged = new ChangedChunks();
   private static Reader serverReader;
   private static WeakReference<ServerLevel> serverLevel = new WeakReference<>(null);

   private static volatile int serverQueued;
   private static volatile boolean readAsked;
   private static volatile long readNs;
   private static volatile Level listening;
   private static final AtomicInteger seen = new AtomicInteger();
   private static final AtomicInteger read = new AtomicInteger();

   private LiveChunks() {
   }

   static void register() {
      Events.chunkLoaded(LiveChunks::clientLoaded);
      Events.clientTick(LiveChunks::clientTick);
      Hooks.serverChunkLoaded(LiveChunks::serverLoaded);
      Events.serverTick(LiveChunks::serverTick);
      Events.left(mc -> mc.execute(() -> {
         clientWaiting.clear();
         clientChanged.clear();
         watched = null;
         listening = null;
         READY.clear();
         READY_COUNT.set(0);
         DROPPED.clear();
         EDGES.clear();
      }));
   }

   public static boolean watch(String dimension) {
      boolean missed = dimension != null && !dimension.equals(watching());
      watched = dimension;
      watchedAt = System.currentTimeMillis();
      if (missed) {
         listen(Minecraft.getInstance());
         forget(dimension);
      }

      return missed;
   }

   private static void forget(String dimension) {
      readFrom = System.currentTimeMillis();
      for (Columns c = poll(); c != null; c = poll()) {
         if (c.dimension().equals(dimension)) {
            lose(dimension, c.cx(), c.cz());
         }
      }

      clientWaiting.clear();
      clientChanged.clear();
      MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
      if (server != null) {
         server.execute(() -> {
            serverWaiting.clear();
            serverChanged.clear();
            serverQueued = 0;
         });
      }
   }

   private static void listen(Minecraft mc) {
      String dim = watching();
      MinecraftServer server = mc.getSingleplayerServer();
      Level level = null;
      if (dim != null && server != null) {
         level = server.getLevel(Ids.dimension(dim));
      } else if (dim != null && mc.level != null && id(mc.level).equals(dim)) {
         level = mc.level;
      }

      listening = level;
   }

   public static void blockChanged(LevelChunk chunk) {
      Level level = listening;
      if (level != null && level == chunk.getLevel()) {
         changed(level, Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()));
      }
   }

   private static void changed(Level level, int cx, int cz) {
      if (level instanceof ServerLevel s) {
         if (s.getServer().isSameThread()) {
            use(s);
            serverChanged.add(cx, cz);
            serverQueued = serverWaiting.size() + serverChanged.size();
         }
      } else if (Minecraft.getInstance().isSameThread()) {
         clientChanged.add(cx, cz);
      }
   }

   public static Set<Long> takeDropped(String dimension) {
      Set<Long> dropped = DROPPED.get(dimension);
      Set<Long> out = new java.util.HashSet<>();
      if (dropped != null) {
         for (Iterator<Long> it = dropped.iterator(); it.hasNext(); ) {
            out.add(it.next());
            it.remove();
         }
      }

      return out;
   }

   public static void lose(String dimension, int cx, int cz) {
      DROPPED.computeIfAbsent(dimension, d -> ConcurrentHashMap.newKeySet()).add(key(cx >> 5, cz >> 5));
   }

   public static void queueRegions(String dim, Set<Long> regions, Consumer<Set<Long>> notDone) {
      if (regions.isEmpty()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      List<Long> order = new ArrayList<>(regions);
      Set<Long> skipped = new java.util.HashSet<>();
      List<Long> reachable = new ArrayList<>();
      for (long r : order) {
         if (reaches(r)) {
            reachable.add(r);
         } else {
            skipped.add(r);
         }
      }

      if (!skipped.isEmpty()) {
         notDone.accept(skipped);
      }

      if (reachable.isEmpty()) {
         return;
      }

      MinecraftServer server = mc.getSingleplayerServer();
      if (server != null) {
         server.execute(() -> {
            Set<Long> left = new java.util.HashSet<>();
            for (ServerLevel level : server.getAllLevels()) {
               if (!id(level).equals(dim) || !dim.equals(watched)) {
                  continue;
               }

               LiveQueue.Game<LevelChunk> game = onServer(level, dim);
               for (long r : reachable) {
                  boolean full = false;
                  for (int i = 0; i < 1024 && !full; i++) {
                     if (serverWaiting.size() >= MAX_WAITING / 2) {
                        full = true;
                        break;
                     }

                     int cx = ((int)(r >> 32) << 5) + (i & 31);
                     int cz = ((int)r << 5) + (i >> 5);
                     LevelChunk chunk = serverWaiting.waits(cx, cz) ? null : game.loaded(cx, cz);
                     if (chunk != null) {
                        serverWaiting.addOldest(cx, cz, chunk, game);
                        seen.incrementAndGet();
                     }
                  }

                  if (full) {
                     left.add(r);
                  }
               }

               serverQueued = serverWaiting.size();
            }

            if (!left.isEmpty()) {
               notDone.accept(left);
            }
         });
      } else {
         ClientLevel level = mc.level;
         if (level != null && id(level).equals(dim)) {
            Set<Long> left = new java.util.HashSet<>();
            LiveQueue.Game<LevelChunk> game = onClient(level, dim);
            for (long r : reachable) {
               boolean full = false;
               for (int i = 0; i < 1024 && !full; i++) {
                  if (clientWaiting.size() >= MAX_WAITING / 2) {
                     full = true;
                     break;
                  }

                  int cx = ((int)(r >> 32) << 5) + (i & 31);
                  int cz = ((int)r << 5) + (i >> 5);
                  if (level.getChunkSource().hasChunk(cx, cz)) {
                     clientWaiting.add(cx, cz, null, game);
                     seen.incrementAndGet();
                  }
               }

               if (full) {
                  left.add(r);
               }
            }

            if (!left.isEmpty()) {
               notDone.accept(left);
            }
         }
      }
   }

   public static boolean reaches(long region) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      int px = Math.floorDiv((int)Math.floor(mc.player.getX()), 16);
      int pz = Math.floorDiv((int)Math.floor(mc.player.getZ()), 16);
      return dev.chunkatlas.engine.RegionReach.within((int)(region >> 32), (int)region, px, pz, mc.options.getEffectiveRenderDistance());
   }

   private static String watching() {
      return System.currentTimeMillis() - watchedAt < WATCH_MS ? watched : null;
   }

   public static Columns poll() {
      Columns c = READY.poll();
      if (c != null) {
         READY_COUNT.decrementAndGet();
      }

      return c;
   }

   private static void hand(Columns c) {
      if (c.at() < readFrom) {
         return;
      }

      READY.add(c);
      if (READY_COUNT.incrementAndGet() > MAX_READY) {
         Columns dropped = poll();
         if (dropped != null) {
            lose(dropped.dimension(), dropped.cx(), dropped.cz());
         }
      }
   }

   private static String id(Level level) {
      return Ids.of(level.dimension());
   }

   private static long key(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   private static void clientLoaded(ClientLevel level, LevelChunk chunk) {
      if (Minecraft.getInstance().getSingleplayerServer() != null || !id(level).equals(watching())) {
         return;
      }

      clientWaiting.add(Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()), null, onClient(level, id(level)));
      seen.incrementAndGet();
   }

   private static LiveQueue.Game<LevelChunk> onClient(ClientLevel level, String dim) {
      return new Game(clientReader, level, dim) {
         @Override
         public LevelChunk loaded(int cx, int cz) {
            return level.getChunkSource().hasChunk(cx, cz) ? level.getChunk(cx, cz) : null;
         }

         @Override
         public LevelChunk letGo(int cx, int cz) {
            return null;
         }
      };
   }

   private static void clientTick(Minecraft mc) {
      boolean was = listening != null;
      listen(mc);
      if (was && listening == null) {
         forget(null);
      }

      askPausedServer(mc);
      if (clientWaiting.isEmpty() && clientChanged.size() == 0) {
         return;
      }

      ClientLevel level = mc.level;
      String dim = watching();
      if (level == null || dim == null || !dim.equals(id(level))) {
         clientWaiting.clear();
         clientChanged.clear();
         return;
      }

      EDGES.use(dim);
      LiveQueue.Game<LevelChunk> game = onClient(level, dim);
      clientChanged.due((cx, cz, block) -> again(clientWaiting, cx, cz, block, game));
      clientWaiting.read(game);
   }

   private static void again(LiveQueue<LevelChunk> waiting, int cx, int cz, boolean block, LiveQueue.Game<LevelChunk> game) {
      if (!waiting.waits(cx, cz) && (block || game.loaded(cx, cz) != null || game.letGo(cx, cz) != null)) {
         waiting.add(cx, cz, null, game);
      }
   }

   private static void serverLoaded(ServerLevel level, LevelChunk chunk) {
      String dim = watching();
      if (dim == null || level.getServer() != Minecraft.getInstance().getSingleplayerServer() || !dim.equals(id(level))) {
         return;
      }

      serverWaiting.add(Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()), chunk, onServer(level, dim));
      serverQueued = serverWaiting.size();
      seen.incrementAndGet();
   }

   private static void use(ServerLevel level) {
      if (serverLevel.get() != level) {
         serverWaiting.clear();
         serverChanged.clear();
         serverLevel = new WeakReference<>(level);
      }
   }

   private static LiveQueue.Game<LevelChunk> onServer(ServerLevel level, String dim) {
      use(level);
      if (serverReader == null) {
         serverReader = new Reader(serverChanged);
      }

      return new Game(serverReader, level, dim) {
         @Override
         public LevelChunk loaded(int cx, int cz) {
            return level.getChunkSource().getChunkNow(cx, cz);
         }

         @Override
         public LevelChunk letGo(int cx, int cz) {
            return Tickets.letGo(level, cx, cz);
         }
      };
   }

   public static void queueLoaded(String dim, int viewX, int viewZ) {
      Minecraft mc = Minecraft.getInstance();
      MinecraftServer server = mc.getSingleplayerServer();
      if (server != null) {
         server.execute(() -> {
            for (ServerLevel level : server.getAllLevels()) {
               if (id(level).equals(dim) && dim.equals(watched) && !level.players().isEmpty()) {
                  LiveQueue.Game<LevelChunk> game = onServer(level, dim);
                  int distance = server.getPlayerList().getViewDistance() + 1;
                  int px = Math.floorDiv((int)Math.floor(level.players().get(0).getX()), 16);
                  int pz = Math.floorDiv((int)Math.floor(level.players().get(0).getZ()), 16);
                  List<LevelChunk> unsaved = new ArrayList<>();
                  Tickets.unsaved(level, unsaved::add);
                  unsaved.sort(java.util.Comparator.comparingLong(c -> distance(c, viewX, viewZ)));
                  for (LevelChunk chunk : unsaved) {
                     serverWaiting.addOldest(Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()), chunk, game);
                     seen.incrementAndGet();
                  }

                  for (long[] at : around(px, pz, distance)) {
                     LevelChunk chunk = game.loaded((int)at[0], (int)at[1]);
                     if (chunk != null) {
                        serverWaiting.addOldest((int)at[0], (int)at[1], chunk, game);
                        seen.incrementAndGet();
                     }
                  }

                  serverQueued = serverWaiting.size();
               }
            }
         });
      } else if (mc.level != null && mc.player != null && id(mc.level).equals(dim)) {
         int px = Math.floorDiv((int)Math.floor(mc.player.getX()), 16);
         int pz = Math.floorDiv((int)Math.floor(mc.player.getZ()), 16);
         LiveQueue.Game<LevelChunk> game = onClient(mc.level, dim);
         for (long[] at : around(px, pz, mc.options.renderDistance().get() + 1)) {
            if (mc.level.getChunkSource().hasChunk((int)at[0], (int)at[1])) {
               clientWaiting.add((int)at[0], (int)at[1], null, game);
               seen.incrementAndGet();
            }
         }
      }
   }

   private static long distance(LevelChunk chunk, int cx, int cz) {
      long dx = Pos.cx(chunk.getPos()) - cx;
      long dz = Pos.cz(chunk.getPos()) - cz;
      return dx * dx + dz * dz;
   }

   private static List<long[]> around(int cx, int cz, int radius) {
      List<long[]> out = new ArrayList<>();
      for (int z = cz - radius; z <= cz + radius; z++) {
         for (int x = cx - radius; x <= cx + radius; x++) {
            out.add(new long[]{x, z});
         }
      }

      out.sort(java.util.Comparator.comparingLong(a -> (a[0] - cx) * (a[0] - cx) + (a[1] - cz) * (a[1] - cz)));
      return out;
   }

   private static void serverTick(MinecraftServer server) {
      if (!serverWaiting.isEmpty() || serverChanged.size() > 0) {
         readOnServer(server);
      }
   }

   private static void askPausedServer(Minecraft mc) {
      MinecraftServer server = mc.getSingleplayerServer();
      if (server != null && mc.isPaused() && serverQueued > 0 && !readAsked) {
         readAsked = true;
         server.execute(() -> {
            readAsked = false;
            readOnServer(server);
         });
      }
   }

   private static void readOnServer(MinecraftServer server) {
      String dim = watching();
      if (dim == null) {
         serverWaiting.clear();
         serverChanged.clear();
      } else {
         EDGES.use(dim);
         for (ServerLevel level : server.getAllLevels()) {
            if (id(level).equals(dim)) {
               LiveQueue.Game<LevelChunk> game = onServer(level, dim);
               serverChanged.due((cx, cz, block) -> again(serverWaiting, cx, cz, block, game));
               serverWaiting.read(game);
            }
         }
      }

      serverQueued = serverWaiting.size() + serverChanged.size();
   }

   public static String tourCounts() {
      int n = read.get();
      return seen.get() + " chunks finished while watched, " + n + " read (" + (n == 0 ? 0 : readNs / n / 1000) + " us each), " + serverQueued
         + " waiting";
   }

   public static long[] tourRead() {
      return new long[]{read.get(), readNs};
   }

   private abstract static class Game implements LiveQueue.Game<LevelChunk> {
      private final Reader reader;
      private final Level level;
      private final String dim;

      Game(Reader reader, Level level, String dim) {
         this.reader = reader;
         this.level = level;
         this.dim = dim;
      }

      @Override
      public boolean read(LevelChunk chunk) {
         long t0 = System.nanoTime();
         boolean again = this.reader.read(this.level, chunk, this.dim);
         readNs += System.nanoTime() - t0;
         read.incrementAndGet();
         int cx = Pos.cx(chunk.getPos());
         int cz = Pos.cz(chunk.getPos());
         ChangedChunks changed = this.reader.changed;
         changed.read(cx, cz);
         if (again && changed.justRead(cx, cz - 1)) {
            changed.southChanged(cx, cz - 1);
            return false;
         }

         return again;
      }

      @Override
      public void lost(int cx, int cz) {
         lose(this.dim, cx, cz);
      }
   }

   private static final class Reader {
      private final ChangedChunks changed;
      private final LiveColumns columns = new LiveColumns(true);
      private final int[] clearY = new int[256];
      private ChunkDecoder decoder;

      Reader(ChangedChunks changed) {
         this.changed = changed;
      }

      boolean read(Level level, LevelChunk chunk, String dim) {
         long at = System.currentTimeMillis();
         int minY = Heights.min(level);
         Surface s = new Surface(16);
         for (int i = 0; i < 256; i++) {
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4);
            this.columns.scan(level, chunk, i & 15, i >> 4, top, minY, i, s.top, s.cover, s.height, s.depth, s.biome, s.light);
            this.clearY[i] = this.columns.clearY;
         }

         SouthEdges.Result r = this.sides(chunk, s, minY, level);
         hand(new Columns(dim, Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()), at, s, r.sides(), r.south()));
         return r.northAgain();
      }

      private SouthEdges.Result sides(LevelChunk chunk, Surface s, int minY, Level level) {
         if (this.decoder == null) {
            this.decoder = new ChunkDecoder(null);
         }

         int x = Pos.cx(chunk.getPos()) * 16;
         int z = Pos.cz(chunk.getPos()) * 16;
         return EDGES.read(this.decoder, Pos.cx(chunk.getPos()), Pos.cz(chunk.getPos()), s, this.clearY,
            (column, y) -> this.columns.lookAt(chunk, x + (column & 15), y, z + (column >> 4)), minY, level.getHeight());
      }
   }
}
