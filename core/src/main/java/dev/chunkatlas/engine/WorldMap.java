package dev.chunkatlas.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.LongUnaryOperator;
import java.util.function.Supplier;

public final class WorldMap implements AutoCloseable {
   public static final int FACTS_TO_LEVEL = 3;
   private static volatile int workerLimit;
   private static volatile long cacheBudget = 384L << 20;

   public static void limits(int workers, long cacheBytes) {
      workerLimit = Math.max(0, Math.min(16, workers));
      cacheBudget = Math.max(64L << 20, cacheBytes);
   }

   public static long cacheBytes(Path home) {
      return TileCache.size(home);
   }

   public static long cacheBytes(Path home, Path world) {
      return TileCache.size(home, realOf(world));
   }

   public static void clearCache(Path home, Path world, Path open) {
      TileCache.deleteFiles(home, world == null ? null : realOf(world), open == null ? null : realOf(open));
   }

   public void dropCache() {
      this.forgetPaintings(true);
      this.cache.clear();
   }

   private static Path realOf(Path world) {
      try {
         return world.toRealPath();
      } catch (IOException e) {
         return world.toAbsolutePath().normalize();
      }
   }

   private final Path world;
   private final Path home;
   private final BlockColours colours;
   private final WorldLayout.Layout layout;
   private final LevelMarkers.Markers markers;
   private final TileCache cache;
   private final LandPictures pictures;
   final SavedLand land;
   private final Object lock = new Object();
   private final ArrayDeque<WorldMap.Job> queue = new ArrayDeque<>();
   private final Map<WorldMap.Key, WorldMap.Job> flying = new HashMap<>();
   private final ConcurrentLinkedQueue<Tile> ready = new ConcurrentLinkedQueue<>();
   private final List<Thread> workers = new ArrayList<>();
   private final AtomicBoolean pruned = new AtomicBoolean();
   private volatile boolean closed;

   private WorldMap(Path world, Path home, BlockColours colours, WorldLayout.Layout layout, LevelMarkers.Markers markers, Path real) {
      this.world = world;
      this.home = home;
      this.colours = colours;
      this.layout = layout;
      this.markers = markers;
      this.cache = new TileCache(home, real);
      this.pictures = new LandPictures(colours);
      this.land = new SavedLand(colours, this::marks);
   }

   public static WorldMap open(Path world, Path home, BlockColours colours) {
      if (LiveRegion.isLiveMap(world)) {
         return new WorldMap(world, home, colours, LiveRegion.layout(world), LevelMarkers.Markers.NONE, world.toAbsolutePath().normalize());
      }

      WorldLayout.Layout layout = WorldLayout.read(world);
      boolean there = Files.isDirectory(layout.world())
         && layout.note() != WorldLayout.Note.AWAY;
      LevelMarkers.Markers markers = there ? LevelMarkers.read(layout.world()) : LevelMarkers.Markers.NONE;
      GameVersions.learn(markers.versionName(), markers.dataVersion());
      layout.dimensions().forEach(d -> colours.air(d.id()));

      Path real;
      try {
         real = world.toRealPath();
      } catch (IOException e) {
         real = world.toAbsolutePath().normalize();
      }

      return new WorldMap(world, home, colours, layout, markers, real);
   }

   public static WorldMap open(OutsideFiles files, Path home, BlockColours colours) {
      LevelMarkers.Markers m = files.world() ? LevelMarkers.read(files.folder()) : LevelMarkers.Markers.NONE;
      if (m.dataVersion() <= 0) {
         m = new LevelMarkers.Markers(m.spawn(), m.player(), files.version(), m.versionName(), m.players(), m.commands());
      }

      GameVersions.learn(m.versionName(), m.dataVersion());
      files.layout().dimensions().forEach(d -> colours.air(d.id()));
      return new WorldMap(files.folder(), home, colours, files.layout(), m, files.folder());
   }

   public Path world() {
      return this.world;
   }

   public WorldLayout.Layout layout() {
      return this.layout;
   }

   public boolean fromLiveMap() {
      Boolean known = this.liveMap;
      if (known == null) {
         known = LiveRegion.isLiveMap(this.world);
         this.liveMap = known;
      }

      return known;
   }

   private volatile Boolean liveMap;
   private volatile int caveY = Integer.MIN_VALUE;
   private volatile int style;

   public void style(int bits) {
      synchronized (this.lock) {
         this.style = bits;
         this.forget();
         this.given.clear();
         for (WorldMap.Job job : this.flying.values()) {
            job.cancelled = true;
         }
      }

      this.clearReady();
   }

   public int style() {
      return this.style;
   }

   public void cave(int y) {
      synchronized (this.lock) {
         this.caveY = y;
         this.forget();
         this.given.clear();
         for (WorldMap.Job job : this.flying.values()) {
            job.cancelled = true;
         }
      }

      this.clearReady();
   }

   public int cave() {
      return this.caveY;
   }

   private record Paint(Style style, String id, Style from, boolean lit, int look, int cave) {
   }

   private volatile Style chosen = Style.classic().flat();
   private volatile boolean lit;
   private volatile WorldMap.Paint paint;
   private volatile WorldMap.Paint other;
   private static final long REST_MS = 10_000L;

   public void paint(Style style) {
      this.paint(style, false);
   }

   public void paint(Style style, boolean lit) {
      Style s = style.still();
      if (s.equals(this.chosen) && lit == this.lit) {
         return;
      }

      synchronized (this.lock) {
         this.chosen = s;
         this.lit = lit;
         this.forget();
         this.given.clear();
         for (WorldMap.Job job : this.flying.values()) {
            job.cancelled = true;
         }
      }

      this.clearReady();
   }

   static long hash(String text) {
      long h = 1L;
      for (int i = 0; i < text.length(); i++) {
         h = mix(h, text.charAt(i));
      }

      return h;
   }

   static long mix(long h, long v) {
      h = (h ^ v) * 0x9E3779B97F4A7C15L;
      return h ^ h >>> 32;
   }

   private WorldMap.Paint paintNow() {
      Style from = this.chosen;
      boolean lit = this.lit;
      int look = this.style;
      int cave = this.caveY;
      WorldMap.Paint p = this.paint;
      if (p == null || p.from() != from || p.lit() != lit || p.look() != look || p.cave() != cave) {
         p = this.paintOf(from, lit, look, cave);
         this.paint = p;
      }

      return p;
   }

   private WorldMap.Paint paintOf(Style from, boolean lit, int look, int cave) {
      Style s = LandPictures.style(from, look);
      s = cave != Integer.MIN_VALUE && s.get(Style.LEAN) > 0.0 ? s.flat() : s;
      s = lit ? LandPictures.lit(s, look) : s.get(Style.LEAN) > 0.0 ? s.bare() : s;
      String own = s.isOwnBare() ? "-l" + Long.toHexString(hash(s.own().writeStill())) : "";
      return new WorldMap.Paint(s, "-p" + LandPictures.VERSION + "-" + Long.toHexString(hash(s.writeStill())) + own, from, lit, look, cave);
   }

   public Style painted() {
      return this.paintNow().style();
   }

   public LookColours air(String dimension) {
      return this.air(dimension, this.painted());
   }

   public boolean finer() {
      return LandPictures.finer(this.painted());
   }

   public boolean hasSun(String dimension) {
      return this.pictures.hasSun(dimension);
   }

   public double cloudsAt(String dimension) {
      LookColours air = dimension == null ? null : this.knownAir(dimension);
      return air == null ? CloudSky.HEIGHT : air.clouds;
   }

   public Style in(Style style, String dimension) {
      return this.pictures.in(style, dimension);
   }

   public boolean moves() {
      return !LandPictures.isView(this.style);
   }

   private static int[] squares(Style style, int rx, int rz) {
      int[] a = Painter.around(style, rx * 512, rz * 512, 512, true);
      return new int[]{a[0] >> 9, a[1] >> 9, a[0] + a[2] - 1 >> 9, a[1] + a[3] - 1 >> 9};
   }

   public long landStamp(WorldMap.Index index, int rx, int rz) {
      WorldMap.Paint p = this.paintNow();
      return this.askedStamp(index.dimension().id(), index.regions(), p, this.air(index.dimension().id(), p.style()), rx, rz);
   }

   private long askedStamp(String dimension, Map<Long, WorldLayout.RegionInfo> regions, WorldMap.Paint paint, LookColours air, int rx, int rz) {
      long h = this.landStamp(dimension, regions, paint, air, rx, rz);
      int[] q = squares(paint.style(), rx, rz);
      int roof = CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0);
      for (int z = q[1]; z <= q[3]; z++) {
         for (int x = q[0]; x <= q[2]; x++) {
            WorldLayout.RegionInfo r = regions.get(WorldLayout.key(x, z));
            int looks = r == null || r.away() ? 0 : this.land.looks(r, paint.cave(), roof);
            h = looks == 0 ? h : mix(h, (long)looks << 32 | (z - q[1]) * 64L + x - q[0]);
         }
      }

      return h;
   }

   private long landStamp(String dimension, Map<Long, WorldLayout.RegionInfo> regions, WorldMap.Paint paint, LookColours air, int rx, int rz) {
      Style style = paint.style();
      int[] q = squares(style, rx, rz);
      long h = air == null ? 17L : mix(17L, air.id());
      for (int z = q[1]; z <= q[3]; z++) {
         for (int x = q[0]; x <= q[2]; x++) {
            WorldLayout.RegionInfo r = regions.get(WorldLayout.key(x, z));
            h = mix(h, r == null || r.away() ? 0L : r.size());
            h = mix(h, r == null || r.away() ? 0L : r.modified());
            h = mix(h, paint.cave() != Integer.MIN_VALUE ? 0L : this.land.madeVersion(dimension, x, z));
         }
      }

      return h;
   }

   public void made(String dimension, int cx, int cz, Surface surface, Sides.Chunk sides, boolean south, long at) {
      this.land.made(dimension, cx, cz, surface, sides, south, at);
   }

   public boolean changed(String dimension, int cx, int cz, Surface surface, Sides.Chunk sides, boolean south, long at) {
      return this.land.changed(dimension, cx, cz, surface, sides, south, at);
   }

   public long[] madeInFile(String dimension, int rx, int rz) {
      return this.land.inFile(dimension, rx, rz);
   }

   public void madeSaved(String dimension, int rx, int rz, long[] chunks) {
      this.land.saved(dimension, rx, rz, chunks);
   }

   public void forgetMade() {
      this.land.forgetMade();
   }

   public long[] counts() {
      return new long[]{this.land.filesRead.get(), this.land.chunksRead.get(), this.whole.get(), this.parts.get(), this.cache.written()};
   }

   public long landBytes() {
      return this.land.bytes();
   }

   public void restLand() {
      this.forgetPaintings(false);
      this.land.rest();
      this.pictures.rest(0);
   }

   private final Map<String, Optional<LookColours>> seenAir = new ConcurrentHashMap<>();

   private LookColours air(String dimension, Style style) {
      return dimension != null && Painter.airy(style) ? this.knownAir(dimension) : null;
   }

   private LookColours knownAir(String dimension) {
      LookColours now = this.colours.air(dimension);
      Optional<LookColours> kept = this.seenAir.get(dimension);
      if (now != null && this.colours.airKnown(dimension)) {
         if (kept == null || kept.isEmpty() || kept.get() != now) {
            this.seenAir.put(dimension, Optional.of(now));
            LookColours before = kept != null ? kept.orElse(null) : this.airOnDisk(dimension);
            if (before == null || before.id() != now.id() || Double.compare(before.clouds, now.clouds) != 0) {
               this.cache.store(dimension, 0, 0, AIR, now.write());
            }
         }

         return now;
      }

      if (kept == null) {
         kept = Optional.ofNullable(this.airOnDisk(dimension));
         this.seenAir.put(dimension, kept);
      }

      return kept.orElse(now);
   }

   static final String AIR = "air";

   private LookColours airOnDisk(String dimension) {
      byte[] b = this.cache.load(dimension, 0, 0, AIR);
      return b == null ? null : LookColours.read(b);
   }

   private static final class Painting {
      final WorldMap.Key key;
      final int rx;
      final int rz;
      final String id;
      final LandPictures.Picture picture;
      final boolean masked;
      final long[] like;
      final long air;
      final long content;
      final long[] drawn;
      final long stamp;
      final boolean kept;
      boolean keeping;
      final long at = System.currentTimeMillis();

      Painting(
         WorldMap.Key key, int rx, int rz, String id, LandPictures.Picture picture, boolean masked, long[] like, long air, long content, long[] drawn, long stamp, boolean kept
      ) {
         this.key = key;
         this.rx = rx;
         this.rz = rz;
         this.id = id;
         this.picture = picture;
         this.masked = masked;
         this.like = like;
         this.air = air;
         this.content = content;
         this.drawn = drawn;
         this.stamp = stamp;
         this.kept = kept;
      }

      long bytes() {
         LandPictures.Picture p = this.picture;
         return p.argb().length * 4L + (p.seen() == null ? 0L : p.argb().length * 2L) + (p.motion() == null ? 0L : p.motion().length * 4L)
            + (p.live() == null ? 0L : p.live().bytes()) + this.like.length * 8L;
      }
   }

   private record Given(long land, long content) {
   }

   private final LinkedHashMap<WorldMap.Key, WorldMap.Painting> paintings = new LinkedHashMap<>(16, 0.75F, true);
   private final Map<WorldMap.Key, WorldMap.Given> given = new ConcurrentHashMap<>();
   private static final long MOST_PAINTINGS = 96L << 20;
   private static final long SETTLED_MS = 5_000L;
   private final AtomicLong whole = new AtomicLong();
   private final AtomicLong parts = new AtomicLong();
   private int keeping;

   private void remember(WorldMap.Painting p) {
      WorldMap.Painting oldest = p;
      while (oldest != null) {
         oldest = null;
         synchronized (this.paintings) {
            if (p != null) {
               this.paintings.put(p.key, p);
               p = null;
            }

            long n = 0L;
            for (WorldMap.Painting each : this.paintings.values()) {
               n += each.bytes();
            }

            if (n > Math.min(MOST_PAINTINGS, this.land.most() / 2L)) {
               oldest = this.paintings.values().iterator().next();
               this.paintings.remove(oldest.key);
               n -= oldest.bytes();
            }

            this.land.painted = n;
         }

         if (oldest != null) {
            this.keep(oldest);
         }
      }
   }

   private void forgetPaintings(boolean all) {
      synchronized (this.paintings) {
         this.paintings.values().removeIf(p -> all || p.kept);
         long n = 0L;
         for (WorldMap.Painting p : this.paintings.values()) {
            n += p.bytes();
         }

         this.land.painted = n;
      }
   }

   private void keep(WorldMap.Painting p) {
      synchronized (this.paintings) {
         if (p.kept || p.keeping) {
            return;
         }

         p.keeping = true;
         this.keeping++;
      }

      boolean done = false;
      try {
         this.write(p);
         done = true;
      } finally {
         synchronized (this.paintings) {
            p.keeping = false;
            this.keeping--;
            if (done && this.paintings.get(p.key) == p) {
               this.paintings.put(p.key, new WorldMap.Painting(p.key, p.rx, p.rz, p.id, p.picture, p.masked, p.like, p.air, p.content, p.drawn, p.stamp, true));
            }

            this.paintings.notifyAll();
         }
      }
   }

   private void write(WorldMap.Painting p) {
      int[][] levels = new int[p.key.level() < 0 ? 1 : 5][];
      LiveLand[] lit = p.picture.live() == null ? null : new LiveLand[levels.length];
      WorldMap.Shown s = new WorldMap.Shown(p.picture.argb(), null, null, p.picture.live());
      for (int i = 0; i < levels.length; i++) {
         s = i == 0 ? s : s.half(512 >> i - 1);
         levels[i] = s.argb();
         if (lit != null) {
            lit[i] = s.live();
         }
      }

      String dimension = p.key.dimension();
      SeenColumns seen = p.picture.seen();
      this.cache.storePainted(dimension, p.rx, p.rz, p.stamp, p.content, p.air, p.id, levels, near(seen), p.key.level() < 0 ? null : far(seen), p.like);
      if (lit != null) {
         this.cache.storeLive(dimension, p.rx, p.rz, p.content, p.id, lit);
      }

      if (p.masked) {
         this.cache.storeMask(dimension, p.rx, p.rz, p.content, p.id, p.key.level(), p.picture.motion());
      }
   }

   private WorldMap.Painting unkept(boolean any) {
      synchronized (this.paintings) {
         for (WorldMap.Painting p : this.paintings.values()) {
            if (!p.kept && !p.keeping && (any || System.currentTimeMillis() - p.at >= SETTLED_MS)) {
               return p;
            }
         }
      }

      return null;
   }

   private static byte[] near(SeenColumns seen) {
      return seen == null ? null : seen.pack();
   }

   private static byte[] far(SeenColumns seen) {
      return seen == null ? null : seen.every(4).pack();
   }

   private RegionMarks marks(WorldLayout.RegionInfo r, int cave) {
      byte[] b = this.cache.load(this.fileOf(r), r.rx(), r.rz(), this.marksId(cave));
      try {
         return b == null ? null : RegionMarks.read(new DataInputStream(new ByteArrayInputStream(b)));
      } catch (IOException e) {
         return null;
      }
   }

   private void keepMarks(WorldLayout.RegionInfo r, RegionMarks marks, int cave) {
      if (marks.kept || marks.bad >= 1024) {
         return;
      }

      ByteArrayOutputStream out = new ByteArrayOutputStream(80_000);
      try {
         marks.write(new DataOutputStream(out));
      } catch (IOException e) {
         return;
      }

      marks.kept = this.cache.store(this.fileOf(r), r.rx(), r.rz(), this.marksId(cave), out.toByteArray());
   }

   private String marksId(int cave) {
      return "marks" + LandPictures.VERSION + this.colours.lookId() + (cave == Integer.MIN_VALUE ? "" : "-cave" + cave);
   }

   private String fileOf(WorldLayout.RegionInfo r) {
      return this.world.toAbsolutePath().relativize(r.file().getParent().toAbsolutePath()).toString().replace('|', '/');
   }

   private Tile load(WorldMap.Job job) {
      WorldMap.Paint paint = job.key.paint();
      Style style = paint.style();
      int cave = paint.cave();
      String dimension = job.key.dimension();
      int rx = job.region.rx();
      int rz = job.region.rz();
      int level = job.key.level();
      Map<Long, WorldLayout.RegionInfo> regions = new LinkedHashMap<>();
      boolean motion = job.key.motion();
      int[] q = squares(style, rx, rz);
      for (int z = q[1]; z <= q[3]; z++) {
         for (int x = q[0]; x <= q[2]; x++) {
            long key = WorldLayout.key(x, z);
            WorldLayout.RegionInfo listed = job.regions.get(key);
            WorldLayout.RegionInfo now = listed == null || listed.away() ? null : stat(listed);
            if (now != null) {
               regions.put(key, now);
            }
         }
      }

      long own = WorldLayout.key(rx, rz);
      if (job.region.away()) {
         return blank(job, (byte)4);
      }

      Optional<Path> entitiesFile = entitiesFile(job.entities);
      long entities = entitiesKey(entitiesFile);
      LookColours air = this.air(dimension, style);
      long land = this.landStamp(dimension, regions, paint, air, rx, rz);
      long stamp = mix(land, entities);
      long listedLand = this.askedStamp(dimension, job.regions, paint, air, rx, rz);
      String id = this.colours.lookId() + (cave == Integer.MIN_VALUE ? "" : "-cave" + cave) + "-s" + paint.look() + paint.id();
      WorldMap.Key as = new WorldMap.Key(dimension, job.key.region(), Math.min(0, level), paint, false);
      WorldMap.Painting had;
      synchronized (this.paintings) {
         had = this.paintings.get(as);
      }

      had = had == null || !had.id.equals(id) ? null : had;
      BooleanSupplier cancelled = () -> job.cancelled || this.closed;
      TileCache.Painted kept = had == null ? this.cache.loadPainted(dimension, rx, rz, stamp, id, level) : null;
      LiveLand keptLive = kept != null && style.isBare() ? this.cache.loadLive(dimension, rx, rz, kept.content(), id, level) : null;
      if (style.isBare() && keptLive == null) {
         kept = null;
      }

      TileCache.Mask mask = kept != null && motion ? this.cache.loadMask(dimension, rx, rz, kept.content(), id, level) : null;
      if (had == null ? kept != null && kept.current() && (!motion || mask != null) : had.stamp == stamp && (!motion || had.masked)) {
         WorldLayout.RegionInfo file = regions.get(own);
         SavedLand.Region region = file == null ? null : this.land.region(file, cave, CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0), NONE, () -> this.closed);
         if (file != null && region == null) {
            return null;
         }

         RegionMarks marks = region == null ? null : region.marks;
         RegionFacts f = facts(marks, entitiesFile, entities, cancelled);
         if (had != null) {
            return this.hand(job, file, had, f, had.drawn, listedLand);
         }

         WorldMap.Shown shown = new WorldMap.Shown(kept.argb(), kept.seen(), mask == null ? null : mask.motion(), keptLive);
         long[] drawn = bits(cave != Integer.MIN_VALUE ? Map.of() : this.land.madeNow(dimension, rx, rz, marks));
         return this.hand(job, file, kept.content(), () -> shown, f, drawn, listedLand);
      }

      List<Path> files = new ArrayList<>();
      for (WorldLayout.RegionInfo r : regions.values()) {
         files.add(r.file());
      }

      boolean gone = false;
      boolean[] away = files.isEmpty() ? new boolean[0] : Safe.away(files);
      if (away.length > 0) {
         int k = 0;
         for (java.util.Iterator<WorldLayout.RegionInfo> it = regions.values().iterator(); it.hasNext(); k++) {
            WorldLayout.RegionInfo r = it.next();
            if (away[k]) {
               if (WorldLayout.key(r.rx(), r.rz()) == own) {
                  return blank(job, (byte)4);
               }

               it.remove();
               gone = true;
            }
         }
      }

      if (kept != null && !job.cancelled && job.had == 0L) {
         Tile old = this.tile(job, regions.get(own), new WorldMap.Shown(kept.argb(), kept.seen(), null, keptLive), null, 0L);
         old.stale = true;
         old.drawn = null;
         this.show(old);
      }

      if (had == null && kept != null) {
         had = this.fromDisk(kept, as, id, stamp);
      }

      if (had != null && motion && !had.masked) {
         had = null;
      }

      boolean masked = motion || had != null && had.masked;
      int[] around = Painter.around(style, rx * 512, rz * 512, 512, masked);

      WorldMap.Known known = this.known(dimension, regions, paint, around, rx, rz);
      if (known == null) {
         return null;
      }

      long airId = air == null ? 0L : air.id();
      List<int[]> squares = had == null || had.air != airId ? List.of(new int[]{rx * 512, rz * 512, 512})
         : Repaint.squares(style, air != null, rx * 512, rz * 512, 512, around, had.like, known.like);
      RegionMarks marks = known.marks.get(own);
      RegionFacts f = facts(marks, entitiesFile, entities, cancelled);
      if (cancelled.getAsBoolean()) {
         return null;
      }

      int pixels = level < 0 ? 2 : 1;
      Patch patch = new Patch(had == null ? null : had.picture, rx * 512, rz * 512, 512, pixels);
      for (int[] s : squares) {
         LandPictures.Picture p = this.pictures.paint(
            (at, to) -> this.collect(dimension, regions, paint, known, at, to), s[0], s[1], s[2], pixels, style, paint.look(), air, masked
         );
         if (p == null || cancelled.getAsBoolean()) {
            return null;
         }

         patch.put(p, s[0], s[1], s[2]);
         if (s[2] == 512) {
            this.whole.incrementAndGet();
         } else {
            this.parts.addAndGet((long)s[2] * s[2]);
         }

         unreadable(patch.argb(), 512 * pixels, f, (s[0] - rx * 512) * pixels, (s[1] - rz * 512) * pixels, s[2] * pixels);
      }

      if (had != null && !this.heights(dimension, patch.wanted(style, around, had.like, known.like), regions, paint, known, patch)) {
         return null;
      }

      LandPictures.Picture picture = patch.picture();
      boolean still = !gone && known.bad < 1024;
      boolean settled = still && land == this.landStamp(dimension, again(regions), paint, air, rx, rz) && entities == entitiesKey(entitiesFile);
      boolean current = settled && known.sure();
      boolean same = had != null && picture == had.picture;
      WorldMap.Painting now = new WorldMap.Painting(as, rx, rz, id, picture, masked, known.like, airId, same ? had.content : ThreadLocalRandom.current().nextLong() | 1L,
         known.drawn, current ? stamp : 0L, same && had.kept);
      Tile out = this.hand(job, regions.get(own), now, f, known.drawn, listedLand);
      if (still) {
         if (job.waiting) {
            this.show(out);
            job.sent = true;
         }

         if (marks != null && settled) {
            this.keepMarks(regions.get(own), marks, cave == Integer.MIN_VALUE ? cave : CaveRule.view(cave, CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0)));
         }

         if (now.kept && current) {
            this.cache.restamp(dimension, rx, rz, id, as.level(), now.content, stamp);
         }

         this.remember(now);
         if (settled && had == null && known.made.isEmpty()) {
            this.keep(now);
         }
      }

      return out;
   }

   private static RegionFacts facts(RegionMarks marks, Optional<Path> entitiesFile, long entities, BooleanSupplier cancelled) {
      RegionFacts f = marks == null ? new RegionFacts() : marks.facts.copy();
      if (entitiesFile.isPresent() && marks != null && marks.bad < 1024) {
         RegionMarks.Mobs mobs = TileRenderer.countEntities(entitiesFile.get(), entities, marks.mobs, f, cancelled);
         marks.kept &= mobs == marks.mobs;
         marks.mobs = mobs;
      }

      return f;
   }

   private WorldMap.Painting fromDisk(TileCache.Painted kept, WorldMap.Key as, String id, long stamp) {
      int rx = (int)(as.region() >> 32);
      int rz = (int)as.region();
      Style style = as.paint().style();
      try {
         int side = as.level() < 0 ? 1024 : 512;
         TileCache.Painted p = kept.argb().length == side * side ? kept : this.cache.loadPainted(as.dimension(), rx, rz, stamp, id, as.level());
         if (p == null || p.content() != kept.content()) {
            return null;
         }

         TileCache.Mask mask = this.cache.loadMask(as.dimension(), rx, rz, p.content(), id, as.level());
         LiveLand live = style.isBare() ? this.cache.loadLive(as.dimension(), rx, rz, p.content(), id, as.level()) : null;
         int[] around = Painter.around(style, rx * 512, rz * 512, 512, mask != null);
         long[] like = p.like((around[2] >> 4) * (around[3] >> 4));
         SeenColumns seen = p.seen() == null ? null : SeenColumns.unpack(p.seen());
         return like == null || (seen == null) != (style.get(Style.LEAN) == 0.0) || style.isBare() && live == null ? null
            : new WorldMap.Painting(as, rx, rz, id, new LandPictures.Picture(p.argb(), seen, mask == null ? null : mask.motion(), live), mask != null, like, p.air(),
               p.content(), new long[16], 0L, true);
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static final class Known {
      final Map<Long, RegionMarks> marks = new HashMap<>();
      final Map<Long, Map<Integer, SavedLand.Made>> made = new HashMap<>();
      long[] like;
      long[] drawn;
      int bad;
      int[] around;

      void read(RegionMarks marks, int rx, int rz) {
         RegionMarks before = this.marks.get(WorldLayout.key(rx, rz));
         if (before == null || marks == before) {
            return;
         }

         Map<Integer, SavedLand.Made> over = this.made.getOrDefault(WorldLayout.key(rx, rz), Map.of());
         int wide = this.around[2] >> 4;
         for (int i = 0; i < 1024; i++) {
            int cx = rx * 32 + (i & 31) - (this.around[0] >> 4);
            int cz = rz * 32 + (i >> 5) - (this.around[1] >> 4);
            if (marks.like[i] != before.like[i] && cx >= 0 && cz >= 0 && cx < wide && cz < this.around[3] >> 4 && !over.containsKey(i)) {
               this.like[cz * wide + cx] = RegionMarks.mixed(this.like[cz * wide + cx], marks.like[i]);
            }
         }
      }

      boolean sure() {
         for (long l : this.like) {
            if (l == RegionMarks.UNREADABLE || RegionMarks.mixed(l)) {
               return false;
            }
         }

         return true;
      }
   }

   private WorldMap.Known known(String dimension, Map<Long, WorldLayout.RegionInfo> regions, WorldMap.Paint paint, int[] around, int rx, int rz) {
      WorldMap.Known out = new WorldMap.Known();
      out.around = around;
      int wide = around[2] >> 4;
      out.like = new long[wide * (around[3] >> 4)];
      int roof = CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0);
      for (int z = around[1] >> 9; z <= around[1] + around[3] - 1 >> 9; z++) {
         for (int x = around[0] >> 9; x <= around[0] + around[2] - 1 >> 9; x++) {
            long key = WorldLayout.key(x, z);
            WorldLayout.RegionInfo r = regions.get(key);
            RegionMarks marks = null;
            if (r != null) {
               SavedLand.Region land = this.land.region(r, paint.cave(), roof, NONE, () -> this.closed);
               if (land == null) {
                  return null;
               }

               marks = land.marks;
               out.marks.put(key, marks);
            }

            long[] like = marks == null ? new long[1024] : marks.like;
            Map<Integer, SavedLand.Made> made = paint.cave() != Integer.MIN_VALUE ? Map.of() : this.land.madeNow(dimension, x, z, marks);
            if (!made.isEmpty()) {
               out.made.put(key, made);
               like = like.clone();
               SavedLand.put(made, like);
            }

            for (int i = 0; i < 1024; i++) {
               int cx = x * 32 + (i & 31) - (around[0] >> 4);
               int cz = z * 32 + (i >> 5) - (around[1] >> 4);
               if (cx >= 0 && cz >= 0 && cx < wide && cz < around[3] >> 4) {
                  out.like[cz * wide + cx] = like[i];
               }
            }
         }
      }

      RegionMarks own = out.marks.get(WorldLayout.key(rx, rz));
      out.bad = own == null ? 0 : own.bad;
      out.drawn = bits(out.made.getOrDefault(WorldLayout.key(rx, rz), Map.of()));
      return out;
   }

   private static long[] bits(Map<Integer, SavedLand.Made> made) {
      long[] out = new long[16];
      made.keySet().forEach(i -> out[i >> 6] |= 1L << (i & 63));
      return out;
   }

   private static final long[] NONE = new long[16];

   private boolean collect(String dimension, Map<Long, WorldLayout.RegionInfo> regions, WorldMap.Paint paint, WorldMap.Known known, int[] around, Land to) {
      int roof = CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0);
      for (int z = around[1] >> 9; z <= around[1] + around[3] - 1 >> 9; z++) {
         for (int x = around[0] >> 9; x <= around[0] + around[2] - 1 >> 9; x++) {
            long key = WorldLayout.key(x, z);
            WorldLayout.RegionInfo r = regions.get(key);
            if (r != null) {
               SavedLand.Region land = this.land.region(r, paint.cave(), roof, SavedLand.in(around, x, z), () -> this.closed);
               if (land == null) {
                  return false;
               }

               land.put(to, x * 512, z * 512);
               known.read(land.marks, x, z);
            }

            SavedLand.put(known.made.getOrDefault(key, Map.of()), x, z, to);
         }
      }

      return true;
   }

   private boolean heights(String dimension, List<int[]> chunks, Map<Long, WorldLayout.RegionInfo> regions, WorldMap.Paint paint, WorldMap.Known known, Patch patch) {
      Map<Long, long[]> wanted = new HashMap<>();
      for (int[] c : chunks) {
         long key = WorldLayout.key(c[0] >> 5, c[1] >> 5);
         int i = ChunkSelection.index(c[0], c[1]);
         SavedLand.Made made = known.made.getOrDefault(key, Map.of()).get(i);
         patch.columns(c[0], c[1], made == null ? null : made.surface, made == null ? null : made.sides());
         if (made == null && regions.containsKey(key)) {
            wanted.computeIfAbsent(key, k -> new long[16])[i >> 6] |= 1L << (i & 63);
         }
      }

      Surface one = new Surface(16);
      int roof = CaveRule.roof(dimension, (paint.look() & TileRenderer.SLICE) != 0);
      for (Entry<Long, long[]> e : wanted.entrySet()) {
         WorldLayout.RegionInfo r = regions.get(e.getKey());
         SavedLand.Region land = this.land.region(r, paint.cave(), roof, e.getValue(), () -> this.closed);
         if (land == null) {
            return false;
         }

         for (int i = 0; i < 1024; i++) {
            if ((e.getValue()[i >> 6] & 1L << (i & 63)) != 0L && land.chunk(i, one)) {
               patch.columns(r.rx() * 32 + (i & 31), r.rz() * 32 + (i >> 5), one, land.sides.chunk(i & 31, i >> 5));
            }
         }

         known.read(land.marks, r.rx(), r.rz());
      }

      return true;
   }

   private record Shown(int[] argb, byte[] seen, int[] motion, LiveLand live) {
      WorldMap.Shown half(int size) {
         if (this.live == null) {
            return new WorldMap.Shown(Tile.half(this.argb, size), this.seen, this.motion, null);
         }

         int[] out = new int[this.argb.length / 4];
         LiveLand lit = this.live.half(this.argb, size, out);
         return new WorldMap.Shown(out, this.seen, this.motion, lit);
      }
   }

   private Tile hand(WorldMap.Job job, WorldLayout.RegionInfo own, WorldMap.Painting p, RegionFacts facts, long[] made, long land) {
      return this.hand(job, own, p.content, () -> {
         int level = job.key.level();
         SeenColumns seen = p.picture.seen();
         WorldMap.Shown s = new WorldMap.Shown(p.picture.argb(), level < 2 ? near(seen) : far(seen), job.key.motion() ? p.picture.motion() : null, p.picture.live());
         for (int lv = 0; lv < level; lv++) {
            s = s.half(512 >> lv);
         }

         return s;
      }, facts, made, land);
   }

   private Tile hand(WorldMap.Job job, WorldLayout.RegionInfo own, long content, Supplier<WorldMap.Shown> picture, RegionFacts facts, long[] made, long land) {
      WorldMap.Given had = job.waiting ? this.given.put(job.key, new WorldMap.Given(land, content)) : null;
      boolean same = had != null && job.had != 0L && had.land() == job.had && had.content() == content;
      WorldMap.Shown p = same ? null : picture.get();
      Tile t = this.tile(job, own, p, facts, land).moving(job.key.motion(), p == null ? null : p.motion());
      for (int i = 0; made != null && i < 16; i++) {
         t.drawn[i] |= made[i];
      }

      return t;
   }

   private static Map<Long, WorldLayout.RegionInfo> again(Map<Long, WorldLayout.RegionInfo> regions) {
      Map<Long, WorldLayout.RegionInfo> out = new HashMap<>();
      for (Entry<Long, WorldLayout.RegionInfo> e : regions.entrySet()) {
         WorldLayout.RegionInfo r = stat(e.getValue());
         if (r != null) {
            out.put(e.getKey(), r);
         }
      }

      return out;
   }

   private Tile tile(WorldMap.Job job, WorldLayout.RegionInfo own, WorldMap.Shown p, RegionFacts facts, long land) {
      int level = job.key.level();
      int[] argb = p == null ? null : p.argb();
      boolean empty = argb != null;
      for (int i = 0; empty && i < argb.length; i++) {
         empty = argb[i] == 0;
      }

      Tile t = new Tile(job.key.dimension(), job.region.rx(), job.region.rz(), level, empty ? new int[32 * 32] : argb, level <= 3 ? facts : null,
         own == null ? 0L : own.size(), own == null ? 0L : own.modified());
      t.cave = job.key.paint().cave();
      t.style = job.key.paint().look();
      t.paint = job.key.paint().style();
      t.land = land;
      if (p != null) {
         t.seen = empty ? null : p.seen();
         t.live = t.size < Tile.side(level) ? null : p.live();
      }

      t.drawn = new long[16];
      for (int i = 0; facts != null && i < 1024; i++) {
         if (facts.state[i] == RegionFacts.FULL || facts.state[i] == RegionFacts.UNREADABLE) {
            t.drawn[i >> 6] |= 1L << (i & 63);
         }
      }

      return t;
   }

   private static final int BAD_A = -8769488;
   private static final int BAD_B = -10738652;

   private static void unreadable(int[] argb, int side, RegionFacts facts, int x0, int z0, int n) {
      int per = side / 32;
      int px = side / 512;
      for (int i = 0; i < 1024; i++) {
         if (facts.state[i] == RegionFacts.UNREADABLE) {
            for (int z = Math.max(z0, (i >> 5) * per); z < Math.min(z0 + n, ((i >> 5) + 1) * per); z++) {
               for (int x = Math.max(x0, (i & 31) * per); x < Math.min(x0 + n, ((i & 31) + 1) * per); x++) {
                  if (argb[z * side + x] == 0) {
                     argb[z * side + x] = (x / px + z / px & 7) < 4 ? BAD_A : BAD_B;
                  }
               }
            }
         }
      }
   }

   public LevelMarkers.Markers markers() {
      return this.markers;
   }

   public WorldMap.Index index(String dimensionId) {
      WorldLayout.Dimension d = this.layout.dimension(dimensionId).orElse(null);
      if (d == null) {
         return null;
      }

      boolean live = this.fromLiveMap();
      Map<Long, WorldLayout.RegionInfo> regions = new java.util.LinkedHashMap<>();
      if (live) {
         for (WorldLayout.RegionInfo r : LiveRegion.list(d.region())) {
            regions.put(WorldLayout.key(r.rx(), r.rz()), r);
         }
      } else {
         regions = WorldLayout.regions(d);
      }

      Map<Long, WorldLayout.RegionInfo> entities = new HashMap<>();
      if (d.entities().isPresent()) {
         for (WorldLayout.RegionInfo r : WorldLayout.list(d.entities().get())) {
            entities.put(WorldLayout.key(r.rx(), r.rz()), r);
         }
      }

      Map<Long, long[]> present = new HashMap<>();
      int chunks = 0;
      int away = 0;
      int minX = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;

      for (Entry<Long, WorldLayout.RegionInfo> e : regions.entrySet()) {
         WorldLayout.RegionInfo r = e.getValue();
         minX = Math.min(minX, r.rx());
         maxX = Math.max(maxX, r.rx());
         minZ = Math.min(minZ, r.rz());
         maxZ = Math.max(maxZ, r.rz());
         if (live) {
            try {
               long[] bits = LiveRegion.known(r.file());
               int n = 0;
               for (long b : bits) {
                  n += Long.bitCount(b);
               }

               if (n > 0) {
                  present.put(e.getKey(), bits);
                  chunks += n;
               }
            } catch (IOException | RuntimeException ignored) {
            }
         } else if (r.away()) {
            away++;
         } else if (r.size() >= 8192L) {
            try {
               RegionFile.Header h = RegionFile.header(r.file());
               long[] bits = new long[16];
               int n = 0;

               for (int i = 0; i < 1024; i++) {
                  if (h.present(i)) {
                     bits[i >> 6] = bits[i >> 6] | 1L << (i & 63);
                     n++;
                  }
               }

               if (n > 0) {
                  present.put(e.getKey(), bits);
                  chunks += n;
               }
            } catch (IOException | RuntimeException ignored) {
            }
         }
      }

      if (regions.isEmpty()) {
         maxZ = 0;
         maxX = 0;
         minZ = 0;
         minX = 0;
      }

      return new WorldMap.Index(d, Map.copyOf(regions), present, chunks, minX, minZ, maxX, maxZ, Map.copyOf(entities), away);
   }

   static int workers() {
      return workerLimit > 0 ? workerLimit : autoWorkers();
   }

   public static int autoWorkers() {
      long heapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
      int byMemory = (int)Math.max(1L, heapMb / 384L);
      return Math.max(1, Math.min(Background.threads(8), byMemory));
   }

   public void request(WorldMap.Index index, int level, List<Long> nearestFirst) {
      this.request(index, level, nearestFirst, false);
   }

   public void request(WorldMap.Index index, int level, List<Long> nearestFirst, boolean motion) {
      this.request(index, level, nearestFirst, motion, region -> 0L);
   }

   public void request(WorldMap.Index index, int level, List<Long> nearestFirst, boolean motion, LongUnaryOperator has) {
      synchronized (this.lock) {
         if (!this.closed) {
            WorldMap.Paint paint = this.paintNow();
            int lv = Math.max(LandPictures.finer(paint.style()) ? -1 : 0, Math.min(4, level));
            Set<WorldMap.Key> wanted = new HashSet<>();
            Map<WorldMap.Key, WorldMap.Job> before = new HashMap<>();
            for (WorldMap.Job job = this.failed; job != null; job = job.next) {
               before.put(job.key, job);
            }

            this.forget();

            for (Long region : nearestFirst) {
               WorldLayout.RegionInfo info = index.regions().get(region);
               if (info == null) {
                  info = nothing(region);
               }

               WorldMap.Key key = new WorldMap.Key(index.dimension().id(), region, lv, paint, motion && lv <= 0 && this.moves());
               WorldMap.Job flying = this.flying.get(key);
               if (wanted.add(key) && (flying == null || flying.cancelled)) {
                  WorldMap.Job job = new WorldMap.Job(key, index, info, index.entities().get(region));
                  job.had = has.applyAsLong(region);
                  WorldMap.Job had = before.get(key);
                  if (had == null) {
                     this.queue.add(job);
                  } else {
                     job.tries = had.tries;
                     job.from = had.from;
                     job.next = this.failed;
                     this.failed = job;
                  }
               }
            }

            for (WorldMap.Job job : this.flying.values()) {
               if (!wanted.contains(job.key)) {
                  job.cancelled = true;
               }
            }

            if (!this.queue.isEmpty() && this.workers.isEmpty()) {
               int n = workers();

               for (int i = 0; i < n; i++) {
                  Thread t = new Thread(this::work, "World map " + (i + 1));
                  t.setDaemon(true);
                  t.setPriority(Thread.MIN_PRIORITY + 1);
                  this.workers.add(t);
                  t.start();
               }
            }

            this.lock.notifyAll();
         }
      }
   }

   private void forget() {
      this.queue.clear();
      this.failed = null;
   }

   private static WorldLayout.RegionInfo nothing(long region) {
      return new WorldLayout.RegionInfo((int)(region >> 32), (int)region, null, 0L, 0L, false);
   }

   public Tile poll() {
      Tile t = this.ready.poll();
      if (t != null) {
         this.waiting(-bytes(t));
      }

      return t;
   }

   private void show(Tile t) {
      this.ready.add(t);
      this.waiting(bytes(t));
   }

   private void clearReady() {
      while (this.poll() != null) {
      }
   }

   private synchronized void waiting(long more) {
      this.land.waiting += more;
   }

   private static long bytes(Tile t) {
      return (t.argb == null ? 0L : t.argb.length * 4L) + (t.motion == null ? 0L : t.motion.length * 4L) + (t.live == null ? 0L : t.live.bytes())
         + (t.seen == null ? 0 : t.seen.length) + (t.facts == null ? 0L : 27_000L);
   }

   public void ranOut() {
      synchronized (this.lock) {
         this.forget();
         for (WorldMap.Job job : this.flying.values()) {
            job.cancelled = true;
         }
      }

      this.clearReady();
      this.ranOut(null);
   }

   public int busy() {
      synchronized (this.lock) {
         int n = this.queue.size() + this.flying.size();
         for (WorldMap.Job job = this.failed; job != null; job = job.next) {
            n++;
         }

         return n;
      }
   }

   public boolean painting(String dimension, Set<Long> regions) {
      synchronized (this.lock) {
         WorldMap.Job next = this.queue.peek();
         boolean any = next != null && shows(next, dimension, regions);
         for (WorldMap.Job job : this.flying.values()) {
            any |= !job.cancelled && shows(job, dimension, regions);
         }

         for (WorldMap.Job job = this.failed; job != null && !any; job = job.next) {
            any = shows(job, dimension, regions);
         }

         return any;
      }
   }

   private static boolean shows(WorldMap.Job job, String dimension, Set<Long> regions) {
      if (!job.key.dimension().equals(dimension)) {
         return false;
      }

      int[] q = squares(job.key.paint().style(), job.region.rx(), job.region.rz());
      for (long r : regions) {
         int x = (int)(r >> 32);
         int z = (int)r;
         if (x >= q[0] && x <= q[2] && z >= q[1] && z <= q[3]) {
            return true;
         }
      }

      return false;
   }

   private long drawnAt;
   private static final long ROOM = 96L << 20;
   private static final long ROOM_FINER = 192L << 20;
   private static final long WAIT_MS = 8_000L;
   private WorldMap.Job failed;
   private int squeezed;
   private long drawFrom;
   private int drawing;

   private void work() {
      while (true) {
         WorldMap.Job job = null;
         try {
            job = this.next();
            if (job == null) {
               return;
            }

            if (job == IDLE) {
               WorldMap.Painting p = this.unkept(false);
               if (p != null) {
                  this.keep(p);
               }

               continue;
            }

            this.draw(job);
            if (this.pruned.compareAndSet(false, true)) {
               TileCache.prune(this.home, cacheBudget);
            }
         } catch (InterruptedException e) {
            return;
         } catch (OutOfMemoryError e) {
            this.ranOut(job == IDLE ? null : job);
         }
      }
   }

   private static final WorldMap.Job IDLE = new WorldMap.Job();

   private int atOnce() {
      return this.squeezed > 0 ? 1 : (int)Math.max(1L, Math.min(16L, FreeMemory.now() / (LandPictures.finer(this.painted()) ? ROOM_FINER : ROOM)));
   }

   private WorldMap.Job next() throws InterruptedException {
      synchronized (this.lock) {
         while (!this.closed) {
            long wait = REST_MS;
            boolean full = this.land.waiting > this.land.most() / 2L;
            if (full) {
               wait = 50L;
            } else if (!this.queue.isEmpty() || this.failed != null) {
               long now = System.currentTimeMillis();
               wait = this.drawFrom - now;
               if (wait <= 0L) {
                  wait = 100L;
                  int most = this.atOnce();
                  this.pictures.rest(most);
                  if (this.drawing < most) {
                     WorldMap.Job job = this.due(now);
                     if (job == null) {
                        job = this.queue.peek();
                     }

                     if (job != null) {
                        this.flying.put(job.key, job);
                        if (job == this.queue.peek()) {
                           this.queue.poll();
                        } else {
                           this.drop(job);
                        }

                        this.drawing++;
                        return job;
                     }
                  }
               }
            }

            if (this.queue.isEmpty() && this.failed == null && this.squeezed == 0) {
               if (this.unkept(false) != null) {
                  return IDLE;
               }

               wait = Math.min(wait, SETTLED_MS / 2L);
            }

            this.lock.wait(wait);
            if ((full || this.queue.isEmpty() && this.failed == null) && this.flying.isEmpty() && System.currentTimeMillis() - this.drawnAt >= REST_MS) {
               this.restLand();
            }
         }

         return null;
      }
   }

   private WorldMap.Job due(long now) {
      WorldMap.Job job = this.failed;
      while (job != null && job.from > now) {
         job = job.next;
      }

      return job;
   }

   private void drop(WorldMap.Job job) {
      if (this.failed == job) {
         this.failed = job.next;
      } else {
         WorldMap.Job before = this.failed;
         while (before.next != job) {
            before = before.next;
         }

         before.next = job.next;
      }

      job.next = null;
   }

   private void draw(WorldMap.Job job) {
      boolean done = false;
      try {
         Tile tile;
         try {
            job.waiting = true;
            tile = job.cancelled ? null : this.load(job);
         } catch (OutOfMemoryError e) {
            throw e;
         } catch (RuntimeException | Error e) {
            tile = this.blank(job, (byte)3);
         }

         if (tile != null && !job.cancelled && !job.sent) {
            this.show(tile);
         }

         done = tile != null;
      } finally {
         synchronized (this.lock) {
            this.flying.remove(job.key, job);
            this.drawing--;
            this.drawnAt = System.currentTimeMillis();
            if (done && this.squeezed > 0) {
               this.squeezed--;
            }
         }
      }
   }

   private void ranOut(WorldMap.Job job) {
      this.forgetPaintings(true);
      synchronized (this.lock) {
         long now = System.currentTimeMillis();
         if (now >= this.drawFrom) {
            this.squeezed = Math.min(8, this.squeezed + 1);
            this.drawFrom = now + Math.min(WAIT_MS, 125L << this.squeezed);
         }

         if (job != null && !job.cancelled && !job.sent && !this.closed) {
            job.tries = Math.min(8, job.tries + 1);
            job.from = now + Math.min(WAIT_MS, 125L << job.tries);
            job.next = this.failed;
            this.failed = job;
         }
      }

      this.restLand();
   }

   private Tile blank(WorldMap.Job job, byte state) {
      Tile t = blankOf(job, state);
      WorldMap.Paint p = job.key.paint();
      t.cave = p.cave();
      t.style = p.look();
      t.paint = p.style();
      t.drawn = new long[16];
      t.masked = true;
      t.land = this.askedStamp(job.key.dimension(), job.regions, p, this.air(job.key.dimension(), p.style()), job.region.rx(), job.region.rz());
      return t;
   }

   private static Tile blankOf(WorldMap.Job job, byte state) {
      int side = Tile.side(job.key.level());
      RegionFacts facts = new RegionFacts();
      int[] argb = new int[side * side];
      if (state == 3) {
         Arrays.fill(facts.state, state);
         Arrays.fill(argb, BAD_B);
      } else if (state == 4) {
         Arrays.fill(facts.state, state);
         int step = Math.max(1, side / 32);

         for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
               argb[y * side + x] = ((x + y) / step & 1) == 0 ? -14010812 : -14537672;
            }
         }
      }

      return new Tile(job.key.dimension(), job.region.rx(), job.region.rz(), job.key.level(), argb, facts, job.region.size(), job.region.modified());
   }

   private static WorldLayout.RegionInfo stat(WorldLayout.RegionInfo r) {
      try {
         BasicFileAttributes a = Files.readAttributes(r.file(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
         return a.isRegularFile() ? new WorldLayout.RegionInfo(r.rx(), r.rz(), r.file(), a.size(), a.lastModifiedTime().toMillis(), r.away()) : null;
      } catch (IOException e) {
         return null;
      }
   }

   private static boolean awayNow(WorldLayout.RegionInfo region, Optional<Path> entitiesFile) {
      List<Path> files = new ArrayList<>(2);
      files.add(region.file());
      entitiesFile.ifPresent(files::add);

      for (boolean away : Safe.away(files)) {
         if (away) {
            return true;
         }
      }

      return false;
   }

   private static Optional<Path> entitiesFile(WorldLayout.RegionInfo listed) {
      return listed != null && !listed.away() ? Optional.of(listed.file()) : Optional.empty();
   }

   private static long entitiesKey(Optional<Path> file) {
      if (file.isEmpty()) {
         return 0L;
      }

      try {
         BasicFileAttributes a = Files.readAttributes(file.get(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
         return a.isRegularFile() ? a.size() * 31L + a.lastModifiedTime().toMillis() : 0L;
      } catch (IOException e) {
         return 0L;
      }
   }

   public Tile tileNow(WorldMap.Index index, long region, int level) {
      return this.tileNow(index, region, level, this.paintNow());
   }

   public Tile tileNow(WorldMap.Index index, long region, int level, Style style) {
      Style from = style.still();
      WorldMap.Paint p = this.other;
      if (p == null || !p.from().equals(from) || p.lit() != this.lit || p.look() != this.style || p.cave() != this.caveY) {
         p = this.paintOf(from, this.lit, this.style, this.caveY);
         this.other = p;
      }

      return this.tileNow(index, region, level, p);
   }

   private Tile tileNow(WorldMap.Index index, long region, int level, WorldMap.Paint paint) {
      WorldLayout.RegionInfo info = index.regions().get(region);
      WorldMap.Job job = new WorldMap.Job(
         new WorldMap.Key(index.dimension().id(), region, Math.max(LandPictures.finer(paint.style()) ? -1 : 0, Math.min(4, level)), paint, false), index, info == null ? nothing(region) : info,
         index.entities().get(region)
      );
      try {
         return this.load(job);
      } catch (RuntimeException e) {
         return null;
      }
   }

   public ChunkSelection select(WorldMap.Index index, ChunkRule rule, IntConsumer regionsDone, BooleanSupplier cancelled) {
      ChunkSelection out = new ChunkSelection();
      List<Entry<Long, long[]>> regions = new ArrayList<>(index.present().entrySet());
      if (!rule.needsFacts()) {
         int done = 0;

         for (Entry<Long, long[]> e : regions) {
            out.add((int)(e.getKey() >> 32), (int)e.getKey().longValue(), pick(rule, e.getKey(), e.getValue(), null));
            regionsDone.accept(++done);
         }

         return out;
      } else {
         int threads = workers();
         ExecutorService pool = Executors.newFixedThreadPool(threads, Background.named("World map select"));

         try {
            List<Future<long[]>> results = new ArrayList<>();

            for (Entry<Long, long[]> e : regions) {
               results.add(pool.submit(() -> {
                  WorldLayout.RegionInfo listed = index.regions().get(e.getKey());
                  WorldLayout.RegionInfo now = listed == null ? null : stat(listed);
                  if (now != null && !now.away() && !cancelled.getAsBoolean()) {
                     Optional<Path> entitiesFile = entitiesFile(index.entities().get(e.getKey()));
                     if (awayNow(now, entitiesFile)) {
                        return null;
                     }

                     RegionFacts facts = TileRenderer.facts(now, entitiesFile, cancelled);
                     return facts == null ? null : pick(rule, e.getKey(), e.getValue(), facts);
                  } else {
                     return null;
                  }
               }));
            }

            for (int i = 0; i < results.size(); i++) {
               long[] mask;
               try {
                  mask = results.get(i).get();
               } catch (ExecutionException x) {
                  mask = null;
               } catch (InterruptedException x) {
                  Thread.currentThread().interrupt();
                  return null;
               }

               if (cancelled.getAsBoolean()) {
                  return null;
               }

               if (mask != null) {
                  long key = regions.get(i).getKey();
                  out.add((int)(key >> 32), (int)key, mask);
               }

               regionsDone.accept(i + 1);
            }

            return out;
         } finally {
            pool.shutdownNow();
         }
      }
   }

   public interface Progress {
      void stage(boolean reading, int total);

      void done(int n);
   }

   public record Found(ChunkSelection chunks, int tooOld) {
   }

   public WorldMap.Found find(WorldMap.Index index, ChunkFilter.Search search, WorldMap.Progress progress, BooleanSupplier cancelled) {
      Map<Long, RegionFacts> known = new ConcurrentHashMap<>();
      ChunkRule maybe = search.maybe();
      boolean needFacts = search.needsFacts();
      ChunkRule collect = new ChunkRule() {
         @Override
         public boolean matches(int x, int z, RegionFacts f, int i) {
            if (f != null) {
               known.putIfAbsent(WorldLayout.key(x >> 5, z >> 5), f);
            }

            return maybe.matches(x, z, f, i);
         }

         @Override
         public boolean needsFacts() {
            return needFacts;
         }
      };
      progress.stage(false, needFacts ? index.regions().size() : 0);
      ChunkSelection could = this.select(index, collect, progress::done, cancelled);
      if (could == null || cancelled.getAsBoolean()) {
         return null;
      }

      ChunkRule sure = search.sure();
      boolean deep = search.deep();
      ChunkSelection out = new ChunkSelection();
      Map<Long, long[]> toRead = new HashMap<>();
      int total = 0;
      for (Long key : could.regions()) {
         int rx = (int)(key >> 32);
         int rz = (int)key.longValue();
         long[] bits = could.bits(rx, rz);
         RegionFacts f = known.get(key);
         long[] taken = new long[16];
         long[] read = new long[16];
         boolean some = false;
         for (int i = 0; i < 1024; i++) {
            if ((bits[i >> 6] & 1L << (i & 63)) == 0L) {
               continue;
            }

            if (!deep || sure.matches((rx << 5) + (i & 31), (rz << 5) + (i >> 5), f, i)) {
               taken[i >> 6] |= 1L << (i & 63);
            } else {
               read[i >> 6] |= 1L << (i & 63);
               some = true;
               total++;
            }
         }

         out.add(rx, rz, taken);
         if (some) {
            toRead.put(key, read);
         }
      }

      if (toRead.isEmpty()) {
         return new WorldMap.Found(out, 0);
      }

      progress.stage(true, total);
      java.util.concurrent.atomic.AtomicInteger read = new java.util.concurrent.atomic.AtomicInteger();
      java.util.concurrent.atomic.AtomicInteger old = new java.util.concurrent.atomic.AtomicInteger();
      Set<String> skip = search.need().skip();
      List<Entry<Long, long[]>> regions = new ArrayList<>(toRead.entrySet());
      int threads = workers();
      ExecutorService pool = Executors.newFixedThreadPool(threads, Background.named("World map find"));

      try {
         List<Future<long[]>> results = new ArrayList<>();
         for (Entry<Long, long[]> e : regions) {
            results.add(pool.submit(() -> {
               long[] wanted = e.getValue();
               int count = 0;
               for (long w : wanted) {
                  count += Long.bitCount(w);
               }

               WorldLayout.RegionInfo listed = index.regions().get(e.getKey());
               WorldLayout.RegionInfo now = listed == null ? null : stat(listed);
               Optional<Path> entitiesPath = search.need().entities() ? entitiesFile(index.entities().get(e.getKey())) : Optional.empty();
               if (now == null || now.away() || cancelled.getAsBoolean() || awayNow(now, entitiesPath)) {
                  progress.done(read.addAndGet(count));
                  return null;
               }

               long[] mask = new long[16];
               RegionFacts facts = known.get(e.getKey());
               int rx = (int)(e.getKey() >> 32);
               int rz = (int)e.getKey().longValue();
               try (RegionFile file = RegionFile.open(now.file()); RegionFile entityFile = entitiesPath.isPresent() && Files.isRegularFile(entitiesPath.get(), LinkOption.NOFOLLOW_LINKS) ? RegionFile.open(entitiesPath.get()) : null) {
                  for (int i = 0; i < 1024; i++) {
                     if ((wanted[i >> 6] & 1L << (i & 63)) == 0L) {
                        continue;
                     }

                     if (cancelled.getAsBoolean()) {
                        return null;
                     }

                     RegionFile.Chunk chunk = file.chunk(i);
                     if (chunk.ok()) {
                        try {
                           ChunkContents c = ChunkContents.read(chunk.data(), skip);
                           if (entityFile != null && entityFile.header().present(i)) {
                              RegionFile.Chunk saved = entityFile.chunk(i);
                              if (saved.ok()) {
                                 c = c.withEntities(ChunkContents.readEntities(saved.data()));
                              } else {
                                 c = c.withUnreadableEntities();
                              }
                           }

                           if (c.tooOld()) {
                              old.incrementAndGet();
                           } else if (search.matches(c, (rx << 5) + (i & 31), (rz << 5) + (i >> 5), facts, i)) {
                              mask[i >> 6] |= 1L << (i & 63);
                           }
                        } catch (IOException | RuntimeException ignored) {
                        }
                     }

                     progress.done(read.incrementAndGet());
                     count--;
                  }
               } catch (IOException | RuntimeException ignored) {
                  progress.done(read.addAndGet(count));
               }

               return mask;
            }));
         }

         for (int i = 0; i < results.size(); i++) {
            long[] mask;
            try {
               mask = results.get(i).get();
            } catch (ExecutionException x) {
               mask = null;
            } catch (InterruptedException x) {
               Thread.currentThread().interrupt();
               return null;
            }

            if (cancelled.getAsBoolean()) {
               return null;
            }

            if (mask != null) {
               long key = regions.get(i).getKey();
               out.add((int)(key >> 32), (int)key, mask);
            }
         }

         return new WorldMap.Found(out, old.get());
      } finally {
         pool.shutdownNow();
      }
   }

   private static long[] pick(ChunkRule rule, long key, long[] present, RegionFacts facts) {
      int rx = (int)(key >> 32);
      int rz = (int)key;
      long[] mask = new long[16];

      for (int i = 0; i < 1024; i++) {
         if ((present[i >> 6] & 1L << (i & 63)) != 0L
            && (facts == null || facts.state[i] != 0 && (facts.state[i] != 3 || rule.includesUnreadable()))
            && rule.matches((rx << 5) + (i & 31), (rz << 5) + (i >> 5), facts, i)) {
            mask[i >> 6] = mask[i >> 6] | 1L << (i & 63);
         }
      }

      return mask;
   }

   @Override
   public void close() {
      synchronized (this.lock) {
         this.closed = true;
         this.forget();

         for (WorldMap.Job job : this.flying.values()) {
            job.cancelled = true;
         }

         this.lock.notifyAll();
      }

      this.clearReady();
      this.restLand();
      synchronized (this.paintings) {
         if (this.keeping == 0 && this.unkept(true) == null) {
            this.cache.close();
            return;
         }
      }

      this.cache.closing();
      Thread last = new Thread(() -> {
         try {
            WorldMap.Painting p;
            while ((p = this.unkept(true)) != null) {
               this.forgetPainting(p);
               this.keep(p);
            }

            synchronized (this.paintings) {
               while (this.keeping > 0) {
                  this.paintings.wait();
               }
            }
         } catch (InterruptedException | OutOfMemoryError e) {
         } finally {
            this.cache.close();
            this.forgetPaintings(true);
         }
      }, "World map last");
      last.setPriority(Thread.MIN_PRIORITY + 1);
      last.start();
   }

   private void forgetPainting(WorldMap.Painting p) {
      synchronized (this.paintings) {
         this.paintings.remove(p.key, p);
      }
   }

   public record Index(
      WorldLayout.Dimension dimension,
      Map<Long, WorldLayout.RegionInfo> regions,
      Map<Long, long[]> present,
      int chunks,
      int minRx,
      int minRz,
      int maxRx,
      int maxRz,
      Map<Long, WorldLayout.RegionInfo> entities,
      int away
   ) {
      public boolean isEmpty() {
         return this.regions.isEmpty();
      }

      public boolean has(int chunkX, int chunkZ) {
         long[] bits = this.present.get(WorldLayout.key(chunkX >> 5, chunkZ >> 5));
         int i = ChunkSelection.index(chunkX, chunkZ);
         return bits != null && (bits[i >> 6] & 1L << (i & 63)) != 0L;
      }
   }

   private static final class Job {
      final WorldMap.Key key;
      final Map<Long, WorldLayout.RegionInfo> regions;
      final WorldLayout.RegionInfo region;
      final WorldLayout.RegionInfo entities;
      volatile boolean cancelled;
      boolean waiting;
      boolean sent;
      long had;
      int tries;
      long from;
      WorldMap.Job next;

      private Job() {
         this.key = null;
         this.regions = Map.of();
         this.region = null;
         this.entities = null;
      }

      Job(WorldMap.Key key, WorldMap.Index index, WorldLayout.RegionInfo region, WorldLayout.RegionInfo entities) {
         this.key = key;
         this.regions = index.regions();
         this.region = region;
         this.entities = entities;
      }
   }

   private record Key(String dimension, long region, int level, WorldMap.Paint paint, boolean motion) {
   }
}
