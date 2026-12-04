package dev.chunkatlas.seed;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class SeedCache implements AutoCloseable {
   private static final java.util.Set<String> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

   private static final long MAX_PIXELS = 4L << 20;
   private static final int MAX_PICTURES = 20000;
   private static final int MAX_STRUCTURES = 3000;
   public static final int SHEET = 16;
   private final SeedSampler world;
   private final List<Thread> threads = new ArrayList<>();
   private final Object lock = new Object();
   private List<Job> queue = new ArrayList<>();
   private Set<Job> wanted = new HashSet<>();
   private final Set<Job> running = new HashSet<>();
   private final Map<Job, SeedSampler.Terrain> biomes = new LinkedHashMap<>(256, 0.75F, true);
   private final Map<Job, List<SeedSampler.Found>> structures = new LinkedHashMap<>(256, 0.75F, true);
   private final AtomicInteger changes = new AtomicInteger();
   private long pixels;
   private volatile boolean closed;
   private volatile long busyNanos;
   private volatile int jobsDone;
   private final java.util.concurrent.atomic.AtomicLongArray typeNanos = new java.util.concurrent.atomic.AtomicLongArray(Type.values().length);
   private final java.util.concurrent.atomic.AtomicIntegerArray typeDone = new java.util.concurrent.atomic.AtomicIntegerArray(Type.values().length);

   public SeedCache(SeedSampler world) {
      this.world = world;
      int n = Math.max(1, Math.min(6, dev.chunkatlas.engine.Background.cores() - 1));
      for (int i = 0; i < n; i++) {
         int index = i;
         Thread t = new Thread(() -> this.work(index), "Chunk Atlas seed map " + (i + 1));
         t.setDaemon(true);
         t.setPriority(Thread.MIN_PRIORITY);
         this.threads.add(t);
         t.start();
      }

      Thread rings = new Thread(() -> {
         try {
            world.rings();
            this.changes.incrementAndGet();
         } catch (RuntimeException ignored) {
         }
      }, "Chunk Atlas seed map rings");
      rings.setDaemon(true);
      rings.setPriority(Thread.MIN_PRIORITY);
      rings.start();
   }

   private volatile int most = 6;

   public void makeWay(boolean on) {
      this.most = on ? 2 : 6;
   }

   public SeedSampler world() {
      return this.world;
   }

   public int changes() {
      return this.changes.get();
   }

   public void want(List<Job> jobs) {
      synchronized (this.lock) {
         List<Job> next = new ArrayList<>(jobs.size());
         for (Job j : jobs) {
            if (!this.has(j) && !this.running.contains(j)) {
               next.add(j);
            }
         }

         this.queue = next;
         this.wanted = new HashSet<>(jobs);
         this.lock.notifyAll();
      }
   }

   public boolean idle() {
      synchronized (this.lock) {
         return this.queue.isEmpty() && this.running.isEmpty();
      }
   }

   public int waiting() {
      synchronized (this.lock) {
         return this.queue.size() + this.running.size();
      }
   }

   public String stats() {
      StringBuilder b = new StringBuilder().append(this.jobsDone).append(" tiles in ").append(this.busyNanos / 1000000L).append(" ms of background work (");
      for (Type t : Type.values()) {
         b.append(t.ordinal() == 0 ? "" : ", ").append(t.name().toLowerCase(java.util.Locale.ROOT)).append(' ')
            .append(this.typeDone.get(t.ordinal())).append(" in ").append(this.typeNanos.get(t.ordinal()) / 1000000L).append(" ms");
      }

      return b.append(')').toString();
   }

   private boolean has(Job j) {
      return j.type() == Type.DETAIL ? false : j.type().picture() ? this.biomes.containsKey(j) || this.failed.contains(j) : this.structures.containsKey(j);
   }

   private final Set<Job> failed = new java.util.LinkedHashSet<>();

   public boolean failed(Job job) {
      synchronized (this.lock) {
         return this.failed.contains(job);
      }
   }

   private volatile Job tourFail;

   public void tourFail(Type type, int n) {
      this.tourFail = new Job(type, 0, 0, n);
   }

   private void tourFailHere(Job job) {
      Job f = this.tourFail;
      if (f != null && f.type() == job.type() && f.n() == job.n()) {
         this.tourFail = null;
         throw new IllegalStateException("dev tour: a picture job made to fail");
      }
   }

   private static final int MAX_DETAILS = 12;
   private static final int APRON = 6;
   private static final int BLOCK = 8;
   private final Map<Job, Detail> details = new LinkedHashMap<>(16, 0.75F, true);
   private volatile int[] view = new int[]{0, 0, -1, -1, 0, 0};
   private final Map<Long, long[]> explored = new java.util.concurrent.ConcurrentHashMap<>();

   private static final class Detail {
      final dev.chunkatlas.engine.Surface surface = new dev.chunkatlas.engine.Surface(512 + 2 * APRON);
      final long[] done = new long[16];
      final java.util.Set<Integer> making = new java.util.HashSet<>();
      volatile SeedSampler.Terrain shown;
      long[] inShown = new long[16];
   }

   public void view(int[] chunks) {
      this.view = chunks.clone();
   }

   public void explored(int rx, int rz, long[] mask) {
      long key = (long)rx << 32 | rz & 0xFFFFFFFFL;
      if (mask == null) {
         this.explored.remove(key);
      } else {
         this.explored.put(key, mask);
      }
   }

   public SeedSampler.Terrain detail(int rx, int rz, int caveY) {
      synchronized (this.lock) {
         Detail d = this.details.get(new Job(Type.DETAIL, rx, rz, 0, caveY));
         return d == null ? null : d.shown;
      }
   }

   private static final int[] BESIDE = {128, 64, 32};

   public int[] pixels(Job key, SeedSampler.Terrain made, dev.chunkatlas.engine.Style style, int look) {
      if (!dev.chunkatlas.engine.LandPictures.farSighted(style)) {
         return made.pixels(style, look, this.world.dimension());
      }

      List<dev.chunkatlas.engine.LandPictures.Beside> beside = new ArrayList<>();
      for (int i = 0; i < 9 && key.y() == SeedSampler.NO_CAVE; i++) {
         for (int n : BESIDE) {
            SeedSampler.Terrain t = this.terrain(key.rx() + i % 3 - 1, key.rz() + i / 3 - 1, n);
            if (t != null && !t.slim()) {
               beside.add(new dev.chunkatlas.engine.LandPictures.Beside(t.detail(), SeedSampler.apron(512 / n), 512 / n, (i % 3 - 1) * 512, (i / 3 - 1) * 512));
               break;
            }
         }
      }

      for (int i = 0; i < 9; i++) {
         SeedSampler.Terrain t = i == 4 ? null : this.detail(key.rx() + i % 3 - 1, key.rz() + i / 3 - 1, key.y());
         if (t != null) {
            beside.add(new dev.chunkatlas.engine.LandPictures.Beside(t.detail(), APRON, 1, (i % 3 - 1) * 512, (i / 3 - 1) * 512));
         }
      }

      return made.pixels(beside, APRON, style, look, this.world.dimension());
   }

   public int beside(Job key) {
      if (!this.idle()) {
         return 0;
      }

      int h = 1;
      for (int i = 0; i < 9; i++) {
         h = h * 31 + (i == 4 ? 0 : System.identityHashCode(this.detail(key.rx() + i % 3 - 1, key.rz() + i / 3 - 1, key.y())));
      }

      return h == 0 ? 1 : h;
   }

   public void dropDetails() {
      synchronized (this.lock) {
         this.details.clear();
      }
   }

   private final AtomicInteger tourFailures = new AtomicInteger();
   private volatile String tourFailure = "";

   private void tourFailed(Throwable e) {
      this.tourFailures.incrementAndGet();
      this.tourFailure = String.valueOf(e);
   }

   public String tourFailures() {
      return this.tourFailures.get() + (this.tourFailures.get() == 0 ? "" : " (last " + this.tourFailure + ")");
   }

   private final AtomicInteger fastChunks = new AtomicInteger();
   private final AtomicInteger oldChunks = new AtomicInteger();
   private final java.util.concurrent.atomic.AtomicLong fastNanos = new java.util.concurrent.atomic.AtomicLong();
   private final java.util.concurrent.atomic.AtomicLong oldNanos = new java.util.concurrent.atomic.AtomicLong();
   private volatile boolean tourFailFast;

   public String tourPaths() {
      int f = this.fastChunks.get();
      int o = this.oldChunks.get();
      return String.format(java.util.Locale.ROOT, "fast %d, fallback %d (%.1f and %.1f ms a chunk)", f, o, this.fastNanos.get() / 1e6 / Math.max(1, f), this.oldNanos.get() / 1e6 / Math.max(1, o));
   }

   public void tourFailFast() {
      this.tourFailFast = true;
   }

   public int detailJobs() {
      synchronized (this.lock) {
         int n = 0;
         for (Job j : this.queue) {
            n += j.type() == Type.DETAIL ? 1 : 0;
         }

         for (Job j : this.running) {
            n += j.type() == Type.DETAIL ? 1 : 0;
         }

         return n;
      }
   }

   private void makeChunks(Job job, java.util.function.BooleanSupplier cancelled) {
      Job key = new Job(Type.DETAIL, job.rx(), job.rz(), 0, job.y());
      Detail d;
      synchronized (this.lock) {
         d = this.details.computeIfAbsent(key, k -> new Detail());
         int[] v = this.view;
         var it = this.details.entrySet().iterator();
         while (this.details.size() > MAX_DETAILS && it.hasNext()) {
            var e = it.next();
            Job k = e.getKey();
            boolean inView = k.rx() * 32 + 31 >= v[0] && k.rx() * 32 <= v[2] && k.rz() * 32 + 31 >= v[1] && k.rz() * 32 <= v[3];
            if (e.getValue() != d && !inView) {
               it.remove();
            }
         }
      }

      int made = 0;
      long published = System.nanoTime();
      boolean can = true;
      while (can && !cancelled.getAsBoolean()) {
         int next = this.nextChunk(job, d);
         if (next < 0) {
            break;
         }

         Claim claim = this.claimBlock(job, d, next);
         int bx = claim.x();
         int bz = claim.z();
         int w = claim.w();
         long which = claim.which();
         boolean fast = false;
         boolean threw = false;
         long t0 = System.nanoTime();
         try {
            if (this.tourFailFast) {
               this.tourFailFast = false;
               throw new IllegalStateException("dev tour: a fast block made to fail");
            }

            fast = this.world.makeBlock(job.rx() * 32 + bx, job.rz() * 32 + bz, w, claim.h(), which, job.y(), d.surface, APRON + bx * 16, APRON + bz * 16, true);
         } catch (RuntimeException | LinkageError | StackOverflowError e) {
            threw = true;
            if (FAILED.add("block " + e.getClass().getName())) {
               org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("Seed map close-ups: a block of chunks could not be made the fast way; it is made the whole way instead", e);
            }
         }

         if (fast) {
            this.fastChunks.addAndGet(Long.bitCount(which));
            this.fastNanos.addAndGet(System.nanoTime() - t0);
         } else if (!threw) {
            which = release(d, claim, next);
         }

         for (int i = 0; i < w * claim.h(); i++) {
            if ((which & 1L << i) == 0L) {
               continue;
            }

            int lx = bx + i % w;
            int lz = bz + i / w;
            int at = lz * 32 + lx;
            try {
               if (!fast && can) {
                  long t1 = System.nanoTime();
                  can = this.world.makeChunk(job.rx() * 32 + lx, job.rz() * 32 + lz, job.y(), d.surface, APRON + lx * 16, APRON + lz * 16, true);
                  this.oldChunks.addAndGet(can ? 1 : 0);
                  this.oldNanos.addAndGet(System.nanoTime() - t1);
               }
            } catch (RuntimeException | LinkageError | StackOverflowError e) {
               this.tourFailed(e);
               if (FAILED.add(e.getClass().getName())) {
                  org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("Seed map close-ups: a chunk could not be made in memory; it is left to the quick picture", e);
               }
            } finally {
               synchronized (d) {
                  d.making.remove(at);
                  d.done[at >> 6] |= 1L << (at & 63);
               }
            }

            made++;
         }

         if (System.nanoTime() - published > 300_000_000L) {
            this.publish(key, d);
            published = System.nanoTime();
         }
      }

      boolean behind;
      synchronized (d) {
         behind = !java.util.Arrays.equals(d.done, d.inShown);
      }

      if (made > 0 || behind) {
         this.publish(key, d);
      }
   }

   public boolean madeAll(int rx, int rz, int caveY) {
      Detail d;
      synchronized (this.lock) {
         d = this.details.get(new Job(Type.DETAIL, rx, rz, 0, caveY));
      }

      int[] v = this.view;
      long[] skip = this.explored.get((long)rx << 32 | rz & 0xFFFFFFFFL);
      int x0 = Math.max(0, v[0] - rx * 32);
      int z0 = Math.max(0, v[1] - rz * 32);
      int x1 = Math.min(31, v[2] - rx * 32);
      int z1 = Math.min(31, v[3] - rz * 32);
      long[] in = null;
      if (d != null) {
         synchronized (d) {
            in = d.inShown;
         }
      }

      for (int lz = z0; lz <= z1; lz++) {
         for (int lx = x0; lx <= x1; lx++) {
            int i = lz * 32 + lx;
            if ((skip == null || (skip[i >> 6] & 1L << (i & 63)) == 0L) && (in == null || (in[i >> 6] & 1L << (i & 63)) == 0L)) {
               return false;
            }
         }
      }

      return true;
   }

   private int nextChunk(Job job, Detail d) {
      int[] v = this.view;
      long[] skip = this.explored.get((long)job.rx() << 32 | job.rz() & 0xFFFFFFFFL);
      int best = -1;
      long bestD = Long.MAX_VALUE;
      synchronized (d) {
         int x0 = Math.max(0, v[0] - job.rx() * 32);
         int z0 = Math.max(0, v[1] - job.rz() * 32);
         int x1 = Math.min(31, v[2] - job.rx() * 32);
         int z1 = Math.min(31, v[3] - job.rz() * 32);
         for (int lz = z0; lz <= z1; lz++) {
            for (int lx = x0; lx <= x1; lx++) {
               int i = lz * 32 + lx;
               if ((d.done[i >> 6] & 1L << (i & 63)) != 0L || d.making.contains(i) || skip != null && (skip[i >> 6] & 1L << (i & 63)) != 0L) {
                  continue;
               }

               long dx = job.rx() * 32 + lx - v[4];
               long dz = job.rz() * 32 + lz - v[5];
               long dist = dx * dx + dz * dz;
               if (dist < bestD) {
                  bestD = dist;
                  best = i;
               }
            }
         }

         if (best >= 0) {
            d.making.add(best);
         }
      }

      return best;
   }

   private record Claim(int x, int z, int w, int h, long which) {
   }

   private volatile int[] sides = {4, 6, BLOCK};

   public void tourSides(int near, int reach, int far) {
      this.sides = new int[]{near, reach, far};
   }

   private Claim claimBlock(Job job, Detail d, int next) {
      long[] skip = this.explored.get((long)job.rx() << 32 | job.rz() & 0xFFFFFFFFL);
      int[] v = this.view;
      int[] sides = this.sides;
      int near = Math.max(Math.abs(job.rx() * 32 + (next & 31) - v[4]), Math.abs(job.rz() * 32 + (next >> 5) - v[5]));
      int n = near <= sides[1] ? sides[0] : sides[2];
      int bx = (next & 31) / n * n;
      int bz = (next >> 5) / n * n;
      long which = 0L;
      synchronized (d) {
         for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
               int i = (bz + z) * 32 + bx + x;
               boolean free = (d.done[i >> 6] & 1L << (i & 63)) == 0L && !d.making.contains(i) && (skip == null || (skip[i >> 6] & 1L << (i & 63)) == 0L);
               if (i == next || free) {
                  d.making.add(i);
                  which |= 1L << z * n + x;
               }
            }
         }
      }

      return new Claim(bx, bz, n, n, which);
   }

   private static long release(Detail d, Claim claim, int next) {
      synchronized (d) {
         for (int i = 0; i < claim.w() * claim.h(); i++) {
            int at = (claim.z() + i / claim.w()) * 32 + claim.x() + i % claim.w();
            if ((claim.which() & 1L << i) != 0L && at != next) {
               d.making.remove(at);
            }
         }
      }

      return 1L << ((next >> 5) - claim.z()) * claim.w() + (next & 31) - claim.x();
   }

   private void publish(Job key, Detail d) {
      dev.chunkatlas.engine.Surface copy;
      long[] in;
      synchronized (d) {
         copy = d.surface.copy();
         in = d.done.clone();
      }

      SeedSampler.Terrain shown = new SeedSampler.Terrain(null, 0, 0, copy, 1);
      synchronized (d) {
         if (count(in) >= count(d.inShown)) {
            d.shown = shown;
            d.inShown = in;
         }
      }

      this.changes.incrementAndGet();
   }

   private static int count(long[] bits) {
      int n = 0;
      for (long b : bits) {
         n += Long.bitCount(b);
      }

      return n;
   }

   public SeedSampler.Terrain terrain(int rx, int rz, int n) {
      synchronized (this.lock) {
         SeedSampler.Terrain t = this.biomes.get(new Job(Type.BIOMES, rx, rz, n));
         return t != null ? t : this.biomes.get(new Job(Type.BASE, rx, rz, n));
      }
   }

   public SeedSampler.Terrain picture(Job job) {
      synchronized (this.lock) {
         return this.biomes.get(job);
      }
   }

   public void again(Job job) {
      synchronized (this.lock) {
         SeedSampler.Terrain t = this.biomes.get(job);
         if (t != null && t.slim()) {
            this.biomes.remove(job);
         }
      }
   }

   public List<SeedSampler.Found> structures(int rx, int rz) {
      synchronized (this.lock) {
         List<SeedSampler.Found> full = this.structures.get(new Job(Type.CHECKED, rx, rz, 0));
         return full != null ? full : this.structures.get(new Job(Type.QUICK, rx, rz, 0));
      }
   }

   private void work(int index) {
      while (!this.closed) {
         Job job;
         synchronized (this.lock) {
            while (!this.closed && (this.queue.isEmpty() || index >= Math.min(this.most, dev.chunkatlas.engine.Background.threads(6)))) {
               try {
                  this.lock.wait(1000L);
               } catch (InterruptedException e) {
                  return;
               }
            }

            if (this.closed) {
               return;
            }

            job = this.queue.remove(0);
            this.running.add(job);
         }

         long start = System.nanoTime();
         try {
            Job j = job;
            java.util.function.BooleanSupplier cancelled = () -> this.closed || !this.stillWanted(j);
            if (job.type() == Type.DETAIL) {
               this.makeChunks(job, cancelled);
            } else if (job.type().picture()) {
               this.tourFailHere(job);
               SeedSampler.Terrain t = job.type() == Type.SHEET
                  ? this.world.sheet(job.rx(), job.rz(), SHEET, job.n(), job.y(), cancelled)
                  : this.world.terrain(job.rx(), job.rz(), job.n(), job.y(), job.type() == Type.BASE, cancelled);
               if (t != null) {
                  synchronized (this.lock) {
                     SeedSampler.Terrain old = this.biomes.put(job, t);
                     this.pixels += t.weight() - (old == null ? 0L : old.weight());
                     var it = this.biomes.entrySet().iterator();
                     while (this.pixels > MAX_PIXELS && it.hasNext()) {
                        var e = it.next();
                        SeedSampler.Terrain v = e.getValue();
                        if (v != t && !v.slim()) {
                           this.pixels -= v.weight();
                           e.setValue(v.slimmed());
                        }
                     }

                     it = this.biomes.entrySet().iterator();
                     while (this.biomes.size() > MAX_PICTURES && it.hasNext()) {
                        this.pixels -= it.next().getValue().weight();
                        it.remove();
                     }
                  }
               }
            } else {
               List<SeedSampler.Found> found = this.world.structures(job.rx(), job.rz(), job.type() == Type.CHECKED, cancelled);
               if (found != null) {
                  synchronized (this.lock) {
                     this.structures.put(job, List.copyOf(found));
                     trim(this.structures, MAX_STRUCTURES);
                  }
               }
            }
         } catch (RuntimeException e) {
            this.tourFailed(e);
            if (job.type().picture()) {
               synchronized (this.lock) {
                  this.failed.add(job);
                  trim(this.failed, MAX_PICTURES);
               }
            }

            if (FAILED.add(e.getClass().getName())) {
               org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("Seed map: a picture could not be worked out; it is left to the coarser one", e);
            }
         } finally {
            synchronized (this.lock) {
               this.running.remove(job);
            }

            long took = System.nanoTime() - start;
            this.busyNanos += took;
            this.jobsDone++;
            this.typeNanos.addAndGet(job.type().ordinal(), took);
            this.typeDone.incrementAndGet(job.type().ordinal());
            this.changes.incrementAndGet();
         }
      }
   }

   private boolean stillWanted(Job j) {
      synchronized (this.lock) {
         return this.wanted.contains(j);
      }
   }

   private static void trim(Set<Job> set, int max) {
      var it = set.iterator();
      while (set.size() > max && it.hasNext()) {
         it.next();
         it.remove();
      }
   }

   private static <V> void trim(Map<Job, V> map, int max) {
      var it = map.entrySet().iterator();
      while (map.size() > max && it.hasNext()) {
         it.next();
         it.remove();
      }
   }

   @Override
   public void close() {
      this.closed = true;
      synchronized (this.lock) {
         this.queue = new ArrayList<>();
         this.lock.notifyAll();
      }
   }

   public enum Type {
      BIOMES,
      BASE,
      SHEET,
      DETAIL,
      QUICK,
      CHECKED;

      boolean picture() {
         return this == BIOMES || this == BASE || this == SHEET;
      }
   }

   public record Job(Type type, int rx, int rz, int n, int y) {
      public Job(Type type, int rx, int rz, int n) {
         this(type, rx, rz, n, SeedSampler.NO_CAVE);
      }
   }
}
