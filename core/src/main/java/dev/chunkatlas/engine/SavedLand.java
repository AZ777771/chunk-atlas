package dev.chunkatlas.engine;

import java.io.IOException;
import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

final class SavedLand {
   private static final long MOST = Math.max(48L << 20, Math.min(192L << 20, Runtime.getRuntime().maxMemory() / 16L));
   private static final long PART = 8L;

   static final class Region {
      private final PackedChunk[] chunks;
      final Sides sides;
      private final long[] held;
      final RegionMarks marks;
      final RegionFacts facts;
      final int bad;
      final boolean whole;
      final long bytes;

      private Region(PackedChunk[] chunks, Sides sides, long[] held, RegionMarks marks) {
         this.chunks = chunks;
         this.sides = sides;
         this.held = held;
         this.marks = marks;
         this.facts = marks.facts;
         this.bad = marks.bad;
         this.whole = has(held, ALL);
         long n = RegionMarks.BYTES + sides.bytes();
         for (PackedChunk c : chunks) {
            n += c == null ? 0 : c.bytes();
         }

         this.bytes = n;
      }

      private Region border() {
         return this.only(BORDER);
      }

      private Region only(long[] wanted) {
         PackedChunk[] some = new PackedChunk[1024];
         Sides walls = new Sides(512);
         long[] held = new long[16];
         for (int i = 0; i < 1024; i++) {
            if (is(wanted, i) && is(this.held, i)) {
               some[i] = this.chunks[i];
               walls.put(i & 31, i >> 5, this.sides.chunk(i & 31, i >> 5));
               held[i >> 6] |= 1L << (i & 63);
            }
         }

         return new Region(some, walls, held, this.marks);
      }

      boolean has(long[] wanted) {
         return has(this.held, wanted);
      }

      private static boolean has(long[] held, long[] wanted) {
         for (int i = 0; i < 16; i++) {
            if ((wanted[i] & ~held[i]) != 0L) {
               return false;
            }
         }

         return true;
      }

      boolean chunk(int i, Surface to) {
         if (this.chunks[i] == null) {
            return false;
         }

         this.chunks[i].to(to);
         return true;
      }

      void put(Land to, int x, int z) {
         Surface one = new Surface(16);
         for (int i = 0; i < 1024; i++) {
            int cx = x + (i & 31) * 16;
            int cz = z + (i >> 5) * 16;
            if (this.chunks[i] != null && cx + 16 > to.x && cz + 16 > to.z && cx < to.x + to.wide && cz < to.z + to.deep) {
               this.chunks[i].to(one);
               to.put(one, null, cx, cz);
            }
         }

         to.put(this.sides, x, z);
      }
   }

   private static final long[] ALL = new long[16];
   private static final long[] BORDER = new long[16];

   static {
      Arrays.fill(ALL, -1L);
      for (int i = 0; i < 1024; i++) {
         int x = i & 31;
         int z = i >> 5;
         BORDER[i >> 6] |= x == 0 || x == 31 || z == 0 || z == 31 ? 1L << (i & 63) : 0L;
      }
   }

   private static boolean is(long[] bits, int i) {
      return (bits[i >> 6] >> (i & 63) & 1L) != 0L;
   }

   private static final class Kept {
      SoftReference<Region> region = new SoftReference<>(null);
      long bytes;
      boolean painted;
      long size;
      long modified;
   }

   private record Trouble(int bad, long tried, int looks, int waits) {
   }

   static final class Made {
      private static final long LATER_MS = 60_000L;
      final Surface surface;
      private final Sides sides;
      private final boolean south;
      private long at;
      private boolean inFile;
      private boolean newer;
      private long like;
      private int above;
      private int walls;

      private Made(Surface surface, Sides sides, boolean south, long at) {
         this.surface = surface;
         this.sides = sides;
         this.south = south;
         this.at = at;
      }

      Sides.Chunk sides() {
         return this.sides == null ? null : this.sides.chunk(0, 0);
      }

      synchronized long like() {
         if (this.like == 0L) {
            PackedChunk land = PackedChunk.of(this.surface);
            this.above = RegionMarks.above(land);
            this.walls = this.sides == null ? 0 : RegionMarks.walls(this.sides.chunk(0, 0));
            this.like = RegionMarks.like(land, this.surface, this.sides == null ? null : this.sides.chunk(0, 0));
         }

         return this.like;
      }

      private boolean in(RegionMarks file, int i) {
         return file.like[i] == this.like()
            || !this.south && file.facts.state[i] == RegionFacts.FULL && file.above[i] == this.above && (this.sides == null || file.walls[i] == this.walls);
      }

      synchronized boolean shown(RegionMarks file, int i) {
         this.newer = file.facts.state[i] == RegionFacts.FULL && (file.facts.savedAt[i] & 4294967295L) * 1000L - LATER_MS >= this.at;
         this.inFile = this.newer || this.in(file, i);
         return !this.inFile;
      }

      private synchronized boolean again(long at) {
         if (this.newer) {
            return false;
         }

         this.at = Math.max(this.at, at);
         return true;
      }
   }

   private volatile long madeFrom = System.currentTimeMillis();

   private static final class Reading {
      Region region;
      boolean done;
   }

   private record Key(java.nio.file.Path file, String colours, int caveY, int caveRoof) {
   }

   interface Store {
      RegionMarks marks(WorldLayout.RegionInfo r, int caveY);
   }

   private final BlockColours colours;
   private final SavedLand.Store store;
   private final boolean corner;
   final AtomicLong filesRead = new AtomicLong();
   final AtomicLong chunksRead = new AtomicLong();
   private final LinkedHashMap<Key, Kept> kept = new LinkedHashMap<>(32, 0.75F, true);
   private final Map<Key, Reading> reading = new java.util.HashMap<>();
   private long bytes;
   long limit = MOST;
   volatile long retryMillis = 10_000L;
   private final Map<Key, Trouble> troubles = new ConcurrentHashMap<>();
   volatile long waiting;
   volatile long painted;
   private final Map<String, Map<Long, Map<Integer, Made>>> made = new ConcurrentHashMap<>();
   private final Map<String, Map<Long, Long>> madeVersion = new ConcurrentHashMap<>();
   private final AtomicLong versions = new AtomicLong(System.currentTimeMillis() << 20);

   SavedLand(BlockColours colours) {
      this(colours, (r, caveY) -> null);
   }

   SavedLand(BlockColours colours, SavedLand.Store store) {
      this(colours, store, false);
   }

   private SavedLand(BlockColours colours, SavedLand.Store store, boolean corner) {
      this.colours = colours;
      this.store = store;
      this.corner = corner;
   }

   static SavedLand corner(BlockColours colours) {
      return new SavedLand(colours, (r, caveY) -> null, true);
   }

   Region region(WorldLayout.RegionInfo r, BooleanSupplier cancelled) {
      return this.region(r, Integer.MIN_VALUE, 0, cancelled);
   }

   Region region(WorldLayout.RegionInfo r, int caveY, int caveRoof, BooleanSupplier cancelled) {
      Region region = this.region(r, caveY, caveRoof, ALL, cancelled);
      synchronized (this.kept) {
         Kept k = this.kept.get(this.key(r, caveY, caveRoof));
         if (k != null) {
            k.painted = true;
         }
      }

      return region;
   }

   private Key key(WorldLayout.RegionInfo r, int caveY, int caveRoof) {
      return new Key(r.file(), this.colours.lookId(), caveY, caveRoof);
   }

   private Region have(Key key) {
      Kept k = this.kept.get(key);
      return k == null ? null : k.region.get();
   }

   private boolean fits(Key key, Region have, WorldLayout.RegionInfo r) {
      Kept k = this.kept.get(key);
      return of(have, r) || k != null && k.size == r.size() && k.modified == r.modified();
   }

   private static boolean of(Region region, WorldLayout.RegionInfo r) {
      return region.marks.size == r.size() && region.marks.modified == r.modified();
   }

   int looks(WorldLayout.RegionInfo r, int caveY, int caveRoof) {
      Trouble t = this.troubles.isEmpty() ? null : this.troubles.get(this.key(r, caveY, caveRoof));
      return t == null ? 0 : t.looks + (this.due(t) ? 1 : 0);
   }

   private boolean due(Trouble t) {
      return t.bad > 0 && System.currentTimeMillis() - t.tried >= this.retryMillis << Math.min(6, t.waits);
   }

   private void tried(Key key, int bad) {
      Trouble t = this.troubles.get(key);
      if (t == null && bad == 0) {
         return;
      }

      boolean due = t != null && this.due(t);
      this.troubles.put(key, new Trouble(bad, System.currentTimeMillis(), t == null ? 0 : t.looks + (due || bad != t.bad ? 1 : 0),
         t == null || bad > t.bad ? 0 : t.waits + (due ? 1 : 0)));
   }

   Region region(WorldLayout.RegionInfo r, int caveY, int caveRoof, long[] wanted, BooleanSupplier cancelled) {
      Key key = this.key(r, caveY, caveRoof);
      Reading mine;
      Region had;
      boolean again;
      synchronized (this.kept) {
         while (true) {
            had = this.have(key);
            again = false;
            if (had != null && this.fits(key, had, r) && had.has(wanted)) {
               Trouble t = this.troubles.get(key);
               again = had.bad > 0 && t != null && System.currentTimeMillis() - t.tried >= this.retryMillis;
               if (!again) {
                  return had;
               }
            }

            Reading other = this.reading.get(key);
            if (other == null) {
               mine = new Reading();
               this.reading.put(key, mine);
               break;
            }

            try {
               this.kept.wait(100L);
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
               return null;
            }

            if (other.done && other.region != null && other.region.has(wanted) && of(other.region, r)) {
               return other.region;
            }

            if (cancelled.getAsBoolean()) {
               return null;
            }
         }
      }

      boolean read = true;
      try {
         if (r.file().getFileName().toString().endsWith(".live")) {
            this.filesRead.incrementAndGet();
            mine.region = seen(r);
         } else {
            if (had == null) {
               RegionMarks known = this.store.marks(r, caveY == Integer.MIN_VALUE ? caveY : CaveRule.view(caveY, caveRoof));
               had = known == null ? null : new Region(new PackedChunk[1024], new Sides(512), new long[16], known);
               again = known != null && known.bad > 0;
            }

            read = had == null || !of(had, r) || !had.has(wanted) || again;
            mine.region = read ? this.read(r, caveY, caveRoof, had, wanted, cancelled) : had;
            if (again && mine.region != null && mine.region.bad == had.bad && mine.region.marks.size == had.marks.size && mine.region.marks.modified == had.marks.modified) {
               mine.region.marks.kept |= had.marks.kept;
            }
         }

         return mine.region;
      } finally {
         synchronized (this.kept) {
            mine.done = true;
            this.reading.remove(key);
            this.kept.notifyAll();
            if (mine.region != null) {
               this.keep(key, mine.region);
               Kept k = this.kept.get(key);
               k.size = r.size();
               k.modified = r.modified();
               if (read) {
                  this.tried(key, mine.region.bad);
               }
            }
         }
      }
   }

   private void set(Kept k, Region r) {
      k.region = new SoftReference<>(r);
      this.bytes += r.bytes - k.bytes;
      k.bytes = r.bytes;
   }

   private void keep(Key key, Region r) {
      Kept mine = this.kept.computeIfAbsent(key, k -> new Kept());
      this.set(mine, r);
      for (Iterator<Kept> it = this.kept.values().iterator(); it.hasNext();) {
         Kept k = it.next();
         if (k.region.refersTo(null)) {
            this.bytes -= k.bytes;
            it.remove();
         }
      }

      long most = this.most() - this.waiting - this.painted;
      if (!this.corner) {
         this.shrink(mine, most, true);
         this.shrink(mine, most, false);
      }

      for (Iterator<Kept> it = this.kept.values().iterator(); this.bytes > most && it.hasNext();) {
         Kept k = it.next();
         if (k != mine) {
            this.bytes -= k.bytes;
            it.remove();
         }
      }
   }

   long most() {
      synchronized (this.kept) {
         return Math.min(this.limit, (FreeMemory.now() + this.bytes + this.waiting + this.painted) / PART);
      }
   }

   private void shrink(Kept but, long most, boolean painted) {
      for (Iterator<Kept> it = this.kept.values().iterator(); this.bytes > most && it.hasNext();) {
         Kept k = it.next();
         Region had = k != but && (k.painted || !painted) ? k.region.get() : null;
         if (had != null && had.whole) {
            this.set(k, had.border());
         }
      }
   }

   private Region read(WorldLayout.RegionInfo r, int caveY, int caveRoof, Region had, long[] wanted, BooleanSupplier cancelled) {
      this.filesRead.incrementAndGet();
      return read(r, this.colours, caveY, caveRoof, this.corner, had, wanted, this.chunksRead, cancelled);
   }

   RegionFacts beside(WorldLayout.RegionInfo r, int caveY, int caveRoof, int[] around, Land to, BooleanSupplier cancelled) {
      return this.beside(r, caveY, caveRoof, in(around, r.rx(), r.rz()), to, cancelled);
   }

   RegionFacts beside(WorldLayout.RegionInfo r, int caveY, int caveRoof, long[] wanted, Land to, BooleanSupplier cancelled) {
      Region region = this.region(r, caveY, caveRoof, wanted, cancelled);
      if (region == null) {
         return null;
      }

      region.put(to, r.rx() * 512, r.rz() * 512);
      return region.facts;
   }

   static long[] in(int[] around, int rx, int rz) {
      long[] out = new long[16];
      int x0 = Math.max(0, (around[0] >> 4) - rx * 32);
      int x1 = Math.min(32, (around[0] + around[2] + 15 >> 4) - rx * 32);
      for (int z = Math.max(0, (around[1] >> 4) - rz * 32); z < Math.min(32, (around[1] + around[3] + 15 >> 4) - rz * 32); z++) {
         for (int x = x0; x < x1; x++) {
            out[z >> 1] |= 1L << ((z & 1) * 32 + x);
         }
      }

      return out;
   }

   private static Region seen(WorldLayout.RegionInfo r) {
      RegionMarks marks = new RegionMarks(r.size(), r.modified());
      RegionFacts facts = marks.facts;
      PackedChunk[] chunks = new PackedChunk[1024];
      try {
         LiveRegion live = LiveRegion.read(r.file(), r.rx(), r.rz());
         Surface surface = live.surface();
         for (int i = 0; i < 1024; i++) {
            Surface one = surface.part((i & 31) * 16, (i >> 5) * 16, 16);
            chunks[i] = PackedChunk.of(one);
            facts.state[i] = (live.known[i >> 6] & 1L << (i & 63)) != 0L ? RegionFacts.FULL : RegionFacts.ABSENT;
            marks.like[i] = chunks[i] == null ? 0L : RegionMarks.like(chunks[i], one, null);
         }
      } catch (IOException | RuntimeException e) {
         Arrays.fill(chunks, null);
         marks.bad = 1024;
      }

      return new Region(chunks, new Sides(512), ALL, marks);
   }

   static Region read(WorldLayout.RegionInfo r, BlockColours colours, int caveY, int caveRoof, long[] wanted, BooleanSupplier cancelled) {
      return read(r, colours, caveY, caveRoof, false, null, wanted == null ? ALL : wanted, null, cancelled);
   }

   private static Region read(
      WorldLayout.RegionInfo r, BlockColours colours, int caveY, int caveRoof, boolean corner, Region had, long[] wanted, AtomicLong count, BooleanSupplier cancelled
   ) {
      boolean all = had != null || count != null;
      RegionMarks marks = null;
      PackedChunk[] chunks = had == null ? new PackedChunk[1024] : had.chunks.clone();
      long[] held = new long[16];
      Surface one = new Surface(16);
      Sides sides = new Sides(512);
      ChunkDecoder decoder = new ChunkDecoder(colours);
      decoder.night = true;
      decoder.withSides = true;
      decoder.corner = corner;
      decoder.caveY = caveY;
      decoder.caveRoof = caveRoof;
      boolean[] other = new boolean[32];
      boolean otherEast = false;
      short[] height = new short[256];
      byte[] depth = new byte[256];
      try (RegionFile file = RegionFile.open(r.file())) {
         RegionFile.Header header = file.header();
         marks = had == null ? new RegionMarks(header.fileSize, header.modified) : had.marks.next(header.fileSize, header.modified);
         marks.west = corner && marks.west == null ? new short[1024 * 16] : marks.west;
         RegionFacts facts = marks.facts;
         for (int index = 1023; index >= 0; index--) {
            int cx = index & 31;
            int cz = index >> 5;
            if (cx == 31 && cancelled.getAsBoolean()) {
               return null;
            }

            boolean there = header.present(index) && (all || is(wanted, index));
            int mark = there && all ? file.mark(index) : 0;
            boolean same = had != null && mark == marks.file[index] && marks.facts.state[index] != RegionFacts.UNREADABLE;
            otherEast &= cx < 31;
            if (same && (!there || !other[cx] && !otherEast && (is(had.held, index) || !is(wanted, index)))) {
               other[cx] = false;
               otherEast = false;
               if (!there || is(had.held, index)) {
                  sides.put(cx, cz, had.sides.chunk(cx, cz));
                  held[index >> 6] |= 1L << (index & 63);
               }

               continue;
            }

            short[] before = marks.openOf(index);
            short[] beforeWest = corner ? marks.westOf(index) : null;
            decoder.openSouth = cz == 31 ? null : marks.openOf(index + 32);
            decoder.openEast = !corner || cx == 31 ? null : marks.westOf(index + 1);
            marks.file[index] = mark;
            marks.like[index] = 0L;
            marks.above[index] = 0;
            marks.walls[index] = 0;
            chunks[index] = null;
            facts.clear(index);
            held[index >> 6] |= 1L << (index & 63);
            if (there) {
               facts.savedAt[index] = header.timestamps[index];
               facts.kb[index] = (short)Math.min(32767, header.sectors(index) * 4);
               if (count != null) {
                  count.incrementAndGet();
               }

               try {
                  RegionFile.Chunk chunk = file.chunk(index);
                  if (!chunk.ok()) {
                     throw new IOException(chunk.problem());
                  }

                  Map<String, Object> root = Nbt.read(chunk.data(), ChunkDecoder.SKIP_BUT_BIOMES_AND_LIGHT, ChunkDecoder.COUNT);
                  ChunkDecoder.Facts f = ChunkDecoder.facts(root);
                  facts.set(index, f);
                  if (f.fullyGenerated()) {
                     boolean any = decoder.decode(root, f);
                     Sides.Chunk walls = decoder.sides();
                     sides.put(cx, cz, walls);
                     System.arraycopy(decoder.openNorth, 0, marks.open, index * 16, 16);
                     if (corner) {
                        System.arraycopy(decoder.openWest, 0, marks.west, index * 16, 16);
                     }

                     if (any) {
                        for (int i = 0; i < 256; i++) {
                           height[i] = (short)decoder.height[i];
                           depth[i] = (byte)decoder.water[i];
                        }

                        one.putChunk(0, 0, decoder.top, decoder.cover, height, depth, decoder.biome, decoder.light);
                        chunks[index] = PackedChunk.of(one);
                     }

                     if (all) {
                        marks.like[index] = RegionMarks.like(chunks[index], one, walls);
                        marks.above[index] = RegionMarks.above(chunks[index]);
                        marks.walls[index] = RegionMarks.walls(walls);
                     }
                  }
               } catch (IOException | RuntimeException e) {
                  facts.state[index] = RegionFacts.UNREADABLE;
                  marks.like[index] = RegionMarks.UNREADABLE;
               }
            }

            other[cx] = !Arrays.equals(before, marks.openOf(index));
            otherEast = corner && !Arrays.equals(beforeWest, marks.westOf(index));
         }

         for (int i = 0; i < 1024; i++) {
            marks.bad += facts.state[i] == RegionFacts.UNREADABLE ? 1 : 0;
         }
      } catch (IOException | RuntimeException e) {
         marks = new RegionMarks(r.size(), r.modified());
         Arrays.fill(marks.facts.state, RegionFacts.UNREADABLE);
         Arrays.fill(marks.like, RegionMarks.UNREADABLE);
         marks.bad = 1024;
         return new Region(new PackedChunk[1024], new Sides(512), ALL, marks);
      }

      return new Region(chunks, sides, held, marks);
   }

   long bytes() {
      synchronized (this.kept) {
         return this.bytes;
      }
   }

   void rest() {
      synchronized (this.kept) {
         this.kept.clear();
         this.bytes = 0L;
      }
   }

   void made(String dimension, int cx, int cz, Surface surface, Sides.Chunk sides, boolean south, long at) {
      if (at < this.madeFrom) {
         return;
      }

      this.made.computeIfAbsent(dimension, d -> new ConcurrentHashMap<>()).computeIfAbsent(WorldLayout.key(cx >> 5, cz >> 5), k -> new ConcurrentHashMap<>())
         .put((cz & 31) * 32 + (cx & 31), madeOf(surface, sides, south, at));
      this.changed(dimension, cx >> 5, cz >> 5);
   }

   private static Made madeOf(Surface surface, Sides.Chunk sides, boolean south, long at) {
      Sides one = null;
      if (sides != null) {
         one = new Sides(16);
         one.put(0, 0, sides);
      }

      return new Made(surface, one, south, at);
   }

   boolean changed(String dimension, int cx, int cz, Surface surface, Sides.Chunk sides, boolean south, long at) {
      Made had = this.madeIn(dimension, cx >> 5, cz >> 5).get((cz & 31) * 32 + (cx & 31));
      return had == null || had.south != south || had.like() != madeOf(surface, sides, south, at).like() || !had.again(at);
   }

   private Map<Integer, Made> madeIn(String dimension, int rx, int rz) {
      Map<Long, Map<Integer, Made>> regions = this.made.get(dimension);
      return regions == null ? Map.of() : regions.getOrDefault(WorldLayout.key(rx, rz), Map.of());
   }

   long[] inFile(String dimension, int rx, int rz) {
      long[] out = new long[16];
      this.madeIn(dimension, rx, rz).forEach((i, m) -> {
         synchronized (m) {
            out[i >> 6] |= m.inFile ? 1L << (i & 63) : 0L;
         }
      });
      return out;
   }

   void saved(String dimension, int rx, int rz, long[] chunks) {
      Map<Long, Map<Integer, Made>> regions = this.made.get(dimension);
      Map<Integer, Made> r = regions == null ? null : regions.get(WorldLayout.key(rx, rz));
      if (r != null && r.keySet().removeIf(i -> (chunks[i >> 6] & 1L << (i & 63)) != 0L)) {
         if (r.isEmpty()) {
            regions.remove(WorldLayout.key(rx, rz));
         }

         this.changed(dimension, rx, rz);
      }
   }

   void forgetMade() {
      this.madeFrom = System.currentTimeMillis();
      this.made.clear();
      this.madeVersion.clear();
   }

   private void changed(String dimension, int rx, int rz) {
      this.madeVersion.computeIfAbsent(dimension, d -> new ConcurrentHashMap<>()).put(WorldLayout.key(rx, rz), this.versions.incrementAndGet());
   }

   long madeVersion(String dimension, int rx, int rz) {
      Map<Long, Map<Integer, Made>> regions = this.made.get(dimension);
      if (regions == null || !regions.containsKey(WorldLayout.key(rx, rz))) {
         return 0L;
      }

      Map<Long, Long> v = this.madeVersion.get(dimension);
      return v == null ? 0L : v.getOrDefault(WorldLayout.key(rx, rz), 0L);
   }

   Map<Integer, Made> madeNow(String dimension, int rx, int rz, RegionMarks file) {
      Map<Integer, Made> out = new java.util.HashMap<>();
      this.madeIn(dimension, rx, rz).forEach((i, m) -> {
         if (file == null || m.shown(file, i)) {
            out.put(i, m);
         }
      });
      return out;
   }

   static void put(Map<Integer, Made> made, int rx, int rz, Land land) {
      made.forEach((i, m) -> land.put(m.surface, m.sides, rx * 512 + (i & 31) * 16, rz * 512 + (i >> 5) * 16));
   }

   static void put(Map<Integer, Made> made, long[] like) {
      made.forEach((i, m) -> like[i] = m.like());
   }
}
