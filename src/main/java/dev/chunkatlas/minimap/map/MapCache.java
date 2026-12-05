package dev.chunkatlas.minimap.map;

import dev.chunkatlas.ChunkScanner;
import dev.chunkatlas.GameColours;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.SpawnLight;
import dev.chunkatlas.engine.MinimapMatch;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Surface;
import dev.chunkatlas.gui.MinimapLight;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Heights;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Reg;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

public final class MapCache implements ChunkScanner.Reader {
   private static final int KEEP = 12000;
   private static final long NEAR_REFRESH_MS = 1000L;
   private static final long FAR_REFRESH_MS = 8000L;
   private static final long BUDGET_NS = 3_000_000L;
   private static final int CAVE_DEPTH = 96;
   private static final int CAVE_ROOF = 6;

   private final Long2ObjectOpenHashMap<Tile> surface = new Long2ObjectOpenHashMap<>();
   private final Long2ObjectOpenHashMap<Tile> caves = new Long2ObjectOpenHashMap<>();
   private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
   private ResourceKey<Level> dimension;
   private ClientLevel level;
   private int layer = Tile.SURFACE;
   private int wantedRadius = 8;
   private int version;
   private int scannedLastTick;
   private int generation;
   private int radius = 8;
   private int pcx;
   private int pcz;
   private it.unimi.dsi.fastutil.longs.LongArrayList changed = new it.unimi.dsi.fastutil.longs.LongArrayList();
   private it.unimi.dsi.fastutil.longs.LongArrayList taken = new it.unimi.dsi.fastutil.longs.LongArrayList();
   private static final int MAX_CHANGED = 1 << 16;
   private final dev.chunkatlas.LiveColumns columns = new dev.chunkatlas.LiveColumns();
   private final TilePainter painter = new TilePainter(GameColours.get());
   private int look = -1;
   private Style style;
   private boolean dark;
   private final Map<Block, Boolean> open = new IdentityHashMap<>();
   private int openFor = -1;
   private final SeedTiles seed = new SeedTiles();
   private final FarTiles far = new FarTiles();
   private final SpawnLight spawns = new SpawnLight();
   private boolean spawnsOn;
   private int spawnLimit = -1;

   public int version() {
      return this.version;
   }

   public int layer() {
      return this.layer;
   }

   public Style painted() {
      return this.style == null ? null : this.painter.painted();
   }

   public MinimapLight.Land lit() {
      String in = this.dimension();
      return new MinimapLight.Land(this.painter.painted(), this.painter.air(), this.painter.hasSun(in), this.painter.cloudsAt(in), in, this.caves());
   }

   public String dimension() {
      return this.dimension == null ? null : Ids.of(this.dimension);
   }

   public int look() {
      return this.look == -1 || !this.dark || this.caves() ? this.look : this.look | dev.chunkatlas.engine.TileRenderer.NIGHT;
   }

   public FarTiles far() {
      return this.far;
   }

   public SeedTiles seed() {
      return this.seed;
   }

   public boolean caves() {
      return this.layer != Tile.SURFACE;
   }

   public int scannedLastTick() {
      return this.scannedLastTick;
   }

   public int size() {
      return this.surface.size() + this.caves.size();
   }

   public void want(int chunks) {
      this.wantedRadius = Math.max(2, chunks);
   }

   public Tile tile(int cx, int cz) {
      Tile t = this.current().get(Tile.key(cx, cz));
      return t == null || t.land == null ? null : t;
   }

   public boolean lacks(int c0x, int c0z, int c1x, int c1z) {
      for (int cz = c0z; cz <= c1z; cz++) {
         for (int cx = c0x; cx <= c1x; cx++) {
            if (this.tile(cx, cz) == null) {
               return true;
            }
         }
      }

      return false;
   }

   private Long2ObjectOpenHashMap<Tile> current() {
      return this.layer == Tile.SURFACE ? this.surface : this.caves;
   }

   public void clear() {
      this.surface.clear();
      this.caves.clear();
      this.painter.clear();
      this.changed.clear();
      this.version++;
      this.generation++;
      ChunkScanner.again(this);
   }

   public void rescan() {
      ChunkScanner.again(this);
   }

   @Override
   public boolean prepare(Minecraft mc, ClientLevel level, Entity viewer) {
      if (!Config.get().enabled) {
         this.level = null;
         return false;
      }

      if (level != this.level || level.dimension() != this.dimension) {
         this.level = level;
         this.dimension = level.dimension();
         this.clear();
         this.style = null;
      }

      int newLayer = this.chooseLayer(level, viewer);
      int bits = dev.chunkatlas.Settings.lookBits();
      this.dark = night(level);
      boolean moved = newLayer != this.layer;
      if (moved) {
         this.layer = newLayer;
         this.version++;
         this.generation++;
         ChunkScanner.again(this);
      }

      if (moved || bits != this.look || MapStyles.flat() != this.style) {
         this.look = bits;
         this.style = MapStyles.flat();
         this.painter.look(this.style, bits, Ids.of(this.dimension));
         this.painter.again(this.current(), this.layer, viewer.getBlockX() >> 4, viewer.getBlockZ() >> 4);
      }

      int limit = Config.get().lightLevel == Config.LightLevel.SEVEN ? 7 : -1;
      boolean overlay = MinimapMatch.layer(Settings.minimapMatch() && !this.caves(), Config.get().lightOverlay, Settings.spawnable());
      if (overlay != this.spawnsOn || overlay && limit != this.spawnLimit) {
         this.spawnsOn = overlay;
         this.spawnLimit = limit;
         this.spawns.blockLimit(limit);
         this.rescan();
      }

      this.pcx = viewer.getBlockX() >> 4;
      this.pcz = viewer.getBlockZ() >> 4;
      this.radius = Math.min(this.wantedRadius, mc.options.getEffectiveRenderDistance() + 1);
      this.scannedLastTick = 0;
      return true;
   }

   @Override
   public int radius() {
      return this.radius;
   }

   @Override
   public long nearMs() {
      return NEAR_REFRESH_MS;
   }

   @Override
   public long farMs() {
      return FAR_REFRESH_MS;
   }

   @Override
   public long budgetNs() {
      return BUDGET_NS;
   }

   @Override
   public boolean quickCheck() {
      return this.layer == Tile.SURFACE && !this.spawnsOn && !this.dark;
   }

   @Override
   public void read(ClientLevel level, LevelChunk chunk, ChunkScanner.Columns shared, long now) {
      Long2ObjectOpenHashMap<Tile> tiles = this.current();
      int cx = dev.chunkatlas.port.Pos.cx(chunk.getPos());
      int cz = dev.chunkatlas.port.Pos.cz(chunk.getPos());
      Tile t = tiles.computeIfAbsent(Tile.key(cx, cz), k -> new Tile(cx, cz));
      Surface columns = this.scan(level, chunk, t, shared);
      t.scanned = now;
      if (t.columns == null || t.layer != this.layer || !same(t.columns, columns)) {
         t.columns = columns;
         t.layer = this.layer;
         this.painter.changed(tiles, this.layer, cx, cz);
      } else if (this.spawnsOn) {
         this.changed(Tile.key(cx, cz));
         this.version++;
      }

      this.scannedLastTick++;
   }

   private static boolean same(Surface a, Surface b) {
      return Arrays.equals(a.top, b.top) && Arrays.equals(a.cover, b.cover) && Arrays.equals(a.height, b.height) && Arrays.equals(a.depth, b.depth)
         && Arrays.equals(a.biome, b.biome) && Arrays.equals(a.light, b.light);
   }

   @Override
   public int finish() {
      Long2ObjectOpenHashMap<Tile> tiles = this.current();
      int n = this.painter.take(tiles, this.layer, this::changed);
      if (n > 0) {
         this.version++;
      }

      this.painter.ask(tiles, this.layer, this.pcx, this.pcz);
      if (tiles.size() > KEEP) {
         this.trim(tiles, this.pcx, this.pcz);
      }

      return n;
   }

   private void changed(long key) {
      if (this.changed.size() >= MAX_CHANGED) {
         this.changed.clear();
         this.generation++;
      }

      this.changed.add(key);
   }

   public it.unimi.dsi.fastutil.longs.LongArrayList takeChanged() {
      this.taken.clear();
      it.unimi.dsi.fastutil.longs.LongArrayList had = this.changed;
      this.changed = this.taken;
      this.taken = had;
      return had;
   }

   public int generation() {
      return this.generation;
   }

   private int chooseLayer(ClientLevel level, Entity viewer) {
      Config.Cave mode = !dev.chunkatlas.Settings.undergroundCaves() ? Config.Cave.OFF : Config.get().cave == Config.Cave.ALWAYS ? Config.Cave.ALWAYS : Config.Cave.AUTO;
      if (mode == Config.Cave.OFF) {
         return Tile.SURFACE;
      }

      int head = (int)Math.floor(viewer.getEyeY());
      if (mode == Config.Cave.AUTO && !this.underRoof(level, viewer, head)) {
         return Tile.SURFACE;
      }

      return (int)Math.floor(viewer.getY()) + 2;
   }

   private boolean underRoof(ClientLevel level, Entity viewer, int head) {
      return underRoof(level, viewer.getBlockX(), viewer.getBlockZ(), head, Config.get().caveRoof);
   }

   public static boolean underRoof(ClientLevel level, int px, int pz, int head, int size) {
      int half = size / 2;
      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

      for (int dz = -half; dz <= size - 1 - half; dz++) {
         for (int dx = -half; dx <= size - 1 - half; dx++) {
            int top = topBelowLeaves(level, px + dx, pz + dz, head);
            if (top <= head || !level.getFluidState(at.set(px + dx, top, pz + dz)).isEmpty()) {
               return false;
            }
         }
      }

      return true;
   }

   public static int topBelowLeaves(ClientLevel level, int x, int z, int floor) {
      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
      int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;

      for (; y > floor; y--) {
         if (Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque().test(level.getBlockState(at.set(x, y, z)))) {
            return y;
         }
      }

      return floor;
   }

   private Surface scan(ClientLevel level, LevelChunk chunk, Tile t, ChunkScanner.Columns shared) {
      Surface s = new Surface(16);
      boolean surface = this.layer == Tile.SURFACE;
      if (surface) {
         ChunkScanner.Columns detail = shared.detail();
         s.putChunk(0, 0, detail.top, detail.cover, detail.height, detail.depth, detail.biome, detail.light);
      }

      int minY = Heights.min(level);
      int x0 = chunk.getPos().getMinBlockX();
      int z0 = chunk.getPos().getMinBlockZ();
      for (int i = 0; i < 256 && (!surface || this.spawnsOn); i++) {
         int lx = i & 15;
         int lz = i >> 4;
         int wx = x0 + lx;
         int wz = z0 + lz;
         boolean any;
         if (surface) {
            any = shared.detail().has[i];
         } else {
            int bottom = Math.max(minY, this.layer - CAVE_DEPTH);
            int y = this.layer;
            int roof = Math.max(bottom, this.layer - CAVE_ROOF);
            while (!this.open(chunk, wx, y, wz) && y > roof) {
               y--;
            }

            if (!this.open(chunk, wx, y, wz)) {
               y = bottom;
            }

            while (this.open(chunk, wx, y, wz) && y > bottom) {
               y--;
            }

            any = y > bottom && y < this.layer;
            if (any) {
               this.columns.scan(level, chunk, lx, lz, y, bottom, i, s.top, s.cover, s.height, s.depth, s.biome, s.light);
            }
         }

         t.spawn[i] = !this.spawnsOn || !any ? SpawnLight.NONE : surface
            ? this.spawns.column(level, chunk, wx, wz, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz), minY, true)
            : this.spawns.column(level, chunk, wx, wz, this.layer, Math.max(minY, this.layer - CAVE_DEPTH), false);
      }

      return s;
   }

   private boolean open(LevelChunk chunk, int x, int y, int z) {
      GameColours colours = GameColours.get();
      if (colours.generation() != this.openFor) {
         this.open.clear();
         this.openFor = colours.generation();
      }

      return this.open.computeIfAbsent(chunk.getBlockState(this.pos.set(x, y, z)).getBlock(), b -> colours.colour(Reg.blockId(b)) == 0);
   }

   private void trim(Long2ObjectOpenHashMap<Tile> tiles, int pcx, int pcz) {
      List<Long2ObjectMap.Entry<Tile>> all = new ArrayList<>(tiles.long2ObjectEntrySet());
      all.sort((a, b) -> Long.compare(far(b.getValue(), pcx, pcz), far(a.getValue(), pcx, pcz)));

      for (int n = 0; n < all.size() - KEEP * 3 / 4; n++) {
         long key = all.get(n).getLongKey();
         tiles.remove(key);
         this.changed(key);
      }
   }

   private static long far(Tile t, int pcx, int pcz) {
      long dx = t.cx - pcx;
      long dz = t.cz - pcz;
      return dx * dx + dz * dz;
   }

   private static boolean lastNight;

   private static boolean night(net.minecraft.world.level.Level level) {
      if (level.getRainLevel(1.0F) < 0.2F && level.getThunderLevel(1.0F) < 0.2F) {
         lastNight = Game.night(level);
      }

      return lastNight;
   }
}
