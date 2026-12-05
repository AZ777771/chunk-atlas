package dev.chunkatlas.engine;

import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Players;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

public final class Borders {
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private static final double JUMP = 12.0;
   private static final double MARGIN = 1.5;
   private static final String COLOURED = "minecraft:dust";
   private static final int MESSAGE_EVERY = 40;
   private static final int CHAT_MESSAGE_EVERY = 200;
   private static final int NO_SPOT_WAIT = 20;
   private static volatile Borders current;

   public record Options(
      String message, String sound, String effect, boolean edge, String edgeParticle, boolean opsCross, boolean chat, int edgeRange, int edgeColour, boolean mobsOutside
   ) {
      public static final Options DEFAULT = new Options(
         "", "", "", false, "minecraft:end_rod", false, false, 16, -1, true
      );

      public Options with(boolean operators, boolean mobs) {
         return new Options(this.message, this.sound, this.effect, this.edge, this.edgeParticle, operators, this.chat, this.edgeRange, this.edgeColour, mobs);
      }

      public int range() {
         return this.edgeRange <= 8 ? 8 : this.edgeRange >= 32 ? 32 : 16;
      }
   }

   public static boolean takesColour(String particle) {
      return particle != null && particle.strip().equals(COLOURED);
   }

   private record Spot(String dimension, double x, double y, double z) {
   }

   private static volatile Options options = Options.DEFAULT;
   private final MinecraftServer server;
   private final Path file;
   private BorderBook book;
   private volatile Map<String, BorderBook.Border> shown = Map.of();
   private final Map<UUID, Spot> lastInside = new HashMap<>();
   private final Map<UUID, Integer> toldAt = new HashMap<>();
   private final Map<UUID, Integer> noSpotUntil = new HashMap<>();
   private int ticks;
   private volatile int version;

   private Borders(MinecraftServer server, Path file, BorderBook book) {
      this.server = server;
      this.file = file;
      this.book = book;
      this.shown = Map.copyOf(book.borders);
   }

   public static void options(Options set) {
      options = set == null ? Options.DEFAULT : set;
   }

   public static Options options() {
      return options;
   }

   public static Borders started(MinecraftServer server) {
      Path file = server.getWorldPath(LevelResource.ROOT).resolve("chunkatlas").resolve("borders.txt");
      BorderBook book;
      try {
         book = BorderBook.read(Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null);
      } catch (IOException e) {
         LOG.warn("Chunk Atlas: couldn't read the borders: {}", e.toString());
         book = new BorderBook();
      }

      Borders b = new Borders(server, file, book);
      current = b;
      return b;
   }

   public static Borders of(MinecraftServer server) {
      Borders now = current;
      return now != null && now.server == server ? now : null;
   }

   public static boolean blocksSpawn(ServerLevel level, BlockPos pos) {
      Borders now = current;
      if (options.mobsOutside() || now == null || now.server != level.getServer()) {
         return false;
      }

      BorderBook.Border b = now.shown.get(Ids.of(level.dimension()));
      return b != null && !b.area().contains(pos.getX() + 0.5, pos.getZ() + 0.5);
   }

   public static void stopping(MinecraftServer server) {
      if (of(server) != null) {
         current = null;
      }
   }

   public Map<String, BorderBook.Border> all() {
      return this.shown;
   }

   public int version() {
      return this.version;
   }

   public void set(String dimension, BorderBook.Border border) {
      if (border == null) {
         this.book.borders.remove(dimension);
      } else {
         this.book.borders.put(dimension, border);
         this.clear(dimension, border.area());
      }

      this.shown = Map.copyOf(this.book.borders);
      this.version++;
      LOG.info("Chunk Atlas: border in {}: {}", dimension, border == null ? "none" : border.area().write() + (border.wrap() ? " wrap" : ""));
      try {
         Files.createDirectories(this.file.getParent());
         Path tmp = this.file.resolveSibling("borders.txt.tmp");
         Files.writeString(tmp, this.book.write(), StandardCharsets.UTF_8);
         Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException e) {
         LOG.warn("Chunk Atlas: couldn't save the borders: {}", e.toString());
      }
   }

   private void clear(String dimension, Area area) {
      for (ServerLevel level : this.server.getAllLevels()) {
         WorldBorder own = level.getWorldBorder();
         if (Ids.of(level.dimension()).equals(dimension) && area.holds(own.getCenterX(), own.getCenterZ(), own.getSize())) {
            LOG.info("Chunk Atlas: the game's border in {} lay inside the new one ({} blocks), taken away", dimension, own.getSize());
            own.setSize(WorldBorder.MAX_SIZE);
         }
      }
   }

   public void tick() {
      this.ticks++;
      if (this.book.borders.isEmpty()) {
         this.lastInside.clear();
         return;
      }

      Options o = options;
      for (ServerPlayer p : this.server.getPlayerList().getPlayers()) {
         try {
            this.keep(p, o);
         } catch (RuntimeException e) {
            LOG.warn("Chunk Atlas: border check failed: {}", e.toString());
         }
      }

      if (this.ticks % 200 == 0) {
         this.lastInside.keySet().removeIf(id -> this.server.getPlayerList().getPlayer(id) == null);
         this.toldAt.keySet().removeIf(id -> this.server.getPlayerList().getPlayer(id) == null);
         this.noSpotUntil.keySet().removeIf(id -> this.server.getPlayerList().getPlayer(id) == null);
      }
   }

   private void keep(ServerPlayer p, Options o) {
      ServerLevel level = (ServerLevel)p.level();
      String dim = Ids.of(level.dimension());
      BorderBook.Border b = this.book.get(dim);
      UUID id = p.getUUID();
      if (b == null || p.isSpectator() || o.opsCross() && Players.isOp(p)) {
         this.lastInside.remove(id);
         return;
      }

      double x = p.getX();
      double z = p.getZ();
      Area area = b.area();
      if (area.contains(x, z)) {
         this.lastInside.put(id, new Spot(dim, x, p.getY(), z));
         if (o.edge() && this.ticks % 10 == 0 && area.edgeDistance(x, z) < o.range()) {
            this.edge(level, p, area, o);
         }

         return;
      }

      Spot was = this.lastInside.get(id);
      boolean jumped = was == null || !was.dimension().equals(dim) || Math.hypot(was.x() - x, was.z() - z) > JUMP;
      Integer waitUntil = this.noSpotUntil.get(id);
      double[] land = b.wrap() && !jumped && (waitUntil == null || this.ticks >= waitUntil) ? landing(level, area, p) : null;
      if (b.wrap() && !jumped && land == null && (waitUntil == null || this.ticks >= waitUntil)) {
         this.noSpotUntil.put(id, this.ticks + NO_SPOT_WAIT);
      }

      if (p.isPassenger() && land == null) {
         p.stopRiding();
      }

      if (land != null) {
         if (p.isPassenger()) {
            Players.teleportWithVehicle(p, level, land[0], land[1], land[2]);
         } else {
            Players.teleport(p, level, land[0], land[1], land[2]);
         }

         p.resetFallDistance();
         Players.sound(level, p, o.sound());
      } else if (jumped) {
         double[] to = area.nearestInside(x, z, MARGIN);
         Players.teleport(p, level, to[0], ground(level, to[0], to[1], p.getY()), to[1]);
         p.resetFallDistance();
         this.tell(p, o);
      } else {
         p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
         Players.teleport(p, level, was.x(), was.y(), was.z());
         p.resetFallDistance();
         if (this.tell(p, o)) {
            Players.sound(level, p, o.sound());
            Players.particles(level, p, o.effect(), was.x(), was.y() + 1.0, was.z(), 24, 0.4);
         }
      }

      Spot now = new Spot(dim, p.getX(), p.getY(), p.getZ());
      if (area.contains(now.x(), now.z())) {
         this.lastInside.put(id, now);
      }
   }

   private boolean tell(ServerPlayer p, Options o) {
      Integer at = this.toldAt.get(p.getUUID());
      if (at != null && this.ticks - at < (o.chat() ? CHAT_MESSAGE_EVERY : MESSAGE_EVERY)) {
         return false;
      }

      this.toldAt.put(p.getUUID(), this.ticks);
      if (o.message() != null && !o.message().isBlank()) {
         p.sendSystemMessage(Component.literal(o.message()), !o.chat());
      }

      return true;
   }

   private void edge(ServerLevel level, ServerPlayer p, Area area, Options o) {
      double[] e = area.nearestEdge(p.getX(), p.getZ());
      double tx = -(e[1] - area.cz());
      double tz = e[0] - area.cx();
      double len = Math.hypot(tx, tz);
      if (len < 1.0E-6) {
         return;
      }

      tx /= len;
      tz /= len;
      for (int k = -12; k <= 12; k += 2) {
         double[] q = area.nearestEdge(e[0] + tx * k, e[1] + tz * k);
         for (int h = 0; h < 3; h++) {
            if (!Players.particles(level, p, o.edgeParticle(), takesColour(o.edgeParticle()) ? o.edgeColour() : -1, q[0], p.getY() + 0.3 + h, q[1], 1, 0.0)) {
               return;
            }
         }
      }
   }

   private static double[] landing(ServerLevel level, Area area, ServerPlayer p) {
      double[] to = area.wrap(p.getX(), p.getZ(), MARGIN + 1.0);
      int lo = dev.chunkatlas.port.Heights.min(level);
      int hi = dev.chunkatlas.port.Heights.maxInclusive(level);
      boolean keep = p.getAbilities().flying || p.isFallFlying();
      boolean roof = level.dimensionType().hasCeiling();
      byte[] column = new byte[hi - lo + 1];
      int top = roof ? Math.min(column.length, level.dimensionType().logicalHeight()) : column.length;
      for (int[] d : WrapSpot.offsets(WrapSpot.SEARCH)) {
         double px = to[0] + d[0];
         double pz = to[1] + d[1];
         if (!area.contains(px, pz) || area.edgeDistance(px, pz) < 1.0) {
            continue;
         }

         int bx = (int)Math.floor(px);
         int bz = (int)Math.floor(pz);
         level.getChunk(bx >> 4, bz >> 4);
         BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
         for (int i = 0; i < column.length; i++) {
            column[i] = kind(level, pos.set(bx, lo + i, bz));
         }

         int feet = WrapSpot.stand(column, (int)Math.floor(p.getY()) - lo, keep, roof, top);
         if (feet >= 0) {
            return new double[]{px, lo + feet, pz};
         }
      }

      return null;
   }

   private static final java.util.Set<net.minecraft.world.level.block.Block> HARMFUL = java.util.Set.of(
      net.minecraft.world.level.block.Blocks.MAGMA_BLOCK, net.minecraft.world.level.block.Blocks.CACTUS,
      net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH, net.minecraft.world.level.block.Blocks.WITHER_ROSE,
      net.minecraft.world.level.block.Blocks.POWDER_SNOW, net.minecraft.world.level.block.Blocks.NETHER_PORTAL,
      net.minecraft.world.level.block.Blocks.END_PORTAL, net.minecraft.world.level.block.Blocks.END_GATEWAY,
      net.minecraft.world.level.block.Blocks.POINTED_DRIPSTONE);

   private static byte kind(ServerLevel level, BlockPos pos) {
      net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
      if (state.is(net.minecraft.tags.BlockTags.FIRE) || state.is(net.minecraft.tags.BlockTags.CAMPFIRES) || state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || HARMFUL.contains(state.getBlock())) {
         return WrapSpot.DEADLY;
      }

      if (!state.getCollisionShape(level, pos).isEmpty()) {
         return WrapSpot.SOLID;
      }

      return state.getFluidState().isEmpty() ? WrapSpot.AIR : WrapSpot.WATER;
   }

   static double ground(ServerLevel level, double x, double z, double nearY) {
      int bx = (int)Math.floor(x);
      int bz = (int)Math.floor(z);
      level.getChunk(bx >> 4, bz >> 4);
      if (!level.dimensionType().hasCeiling()) {
         return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
      }

      int from = (int)Math.floor(nearY);
      int lo = dev.chunkatlas.port.Heights.min(level);
      int hi = dev.chunkatlas.port.Heights.maxInclusive(level);
      int top = lo + Math.min(hi - lo + 1, level.dimensionType().logicalHeight());
      for (int d = 0; d < 64; d++) {
         for (int y : new int[]{from - d, from + d}) {
            if (y > lo && y + 1 < top && free(level, bx, y, bz) && free(level, bx, y + 1, bz) && !free(level, bx, y - 1, bz)) {
               return y;
            }
         }
      }

      return nearY;
   }

   private static boolean free(ServerLevel level, int x, int y, int z) {
      return level.getBlockState(new BlockPos(x, y, z)).getCollisionShape(level, new BlockPos(x, y, z)).isEmpty();
   }
}
