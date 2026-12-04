package dev.chunkatlas.gui;

import dev.chunkatlas.LiveChunks;
import dev.chunkatlas.engine.LiveHands;
import dev.chunkatlas.engine.RefreshMarks;
import dev.chunkatlas.engine.TurnOrder;
import dev.chunkatlas.engine.WorldMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;

final class LiveTiles {
   private static final int MAX_CHUNKS = 16384;
   private static final long TAKE_NS = 2_500_000L;
   private static final long REREAD_MS = 5_000L;
   private static final int REREAD_REGIONS = 64;
   private static final long SAVED_MS = 10_000L;
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private final Map<Long, Region> regions = new LinkedHashMap<>();
   private final Set<Long> fresh = new HashSet<>();
   private final RefreshMarks marks = new RefreshMarks();
   private Set<Long> shown = new HashSet<>();
   private final Set<Long> notQueued = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private final TurnOrder queueTurns = new TurnOrder();
   private final TurnOrder readTurns = new TurnOrder();
   private int[] viewKey;
   private Set<Long> viewSet = new HashSet<>();
   private int chunks;
   private long rereadAt;
   private final Set<Long> drawn = new HashSet<>();
   private String started;
   private int taken;
   private int evicted;

   private static final class Region {
      final int rx;
      final int rz;
      final long[] at = new long[1024];
      int count;

      Region(int rx, int rz) {
         this.rx = rx;
         this.rz = rz;
      }
   }

   LiveTiles(MapScreen map) {
      this.map = map;
      this.hands = new LiveHands(System::currentTimeMillis, (dim, where) -> map.paints() != null && map.paints().painting(dim, where));
   }

   private static long key(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   void frame() {
      this.drawn.clear();
      String dim = this.map.seedDimension();
      if (this.map.live() == null || dim == null || this.map.paints() == null || this.map.liveCave()) {
         return;
      }

      boolean missed = LiveChunks.watch(dim);
      if (missed) {
         this.clear();
      }

      if (missed || !dim.equals(this.started)) {
         this.started = dim;
         LiveChunks.queueLoaded(dim, (int)Math.floor(this.map.seedCx() / 16.0), (int)Math.floor(this.map.seedCz() / 16.0));
      }

      this.take(dim);
      this.refresh(dim);
      this.reread(dim);
      this.drawn.addAll(this.regions.keySet());
   }

   Set<Long> drawnRegions() {
      return this.drawn;
   }

   long[] drawnBits(long region) {
      Region r = this.drawn.contains(region) ? this.regions.get(region) : null;
      if (r == null) {
         return null;
      }

      long[] out = new long[16];
      for (int i = 0; i < 1024; i++) {
         if (r.at[i] != 0L) {
            out[i >> 6] |= 1L << (i & 63);
         }
      }

      return out;
   }

   private void take(String dim) {
      long start = System.nanoTime();
      WorldMap painting = this.map.paints();
      LiveChunks.Columns c;
      while (System.nanoTime() - start < TAKE_NS && (c = LiveChunks.poll()) != null) {
         if (!c.dimension().equals(dim)) {
            continue;
         }

         long k = key(c.cx() >> 5, c.cz() >> 5);
         int rx = c.cx() >> 5;
         int rz = c.cz() >> 5;
         Region r = this.regions.computeIfAbsent(k, x -> new Region(rx, rz));
         int i = (c.cz() & 31) * 32 + (c.cx() & 31);
         boolean held = r.at[i] != 0L;
         r.at[i] = c.at();
         this.taken++;
         if (held && !this.waiting.containsKey(key(c.cx(), c.cz()))
            && !painting.changed(dim, c.cx(), c.cz(), c.surface(), c.sides(), c.south(), c.at())) {
            continue;
         }

         if (!held) {
            r.count++;
            this.chunks++;
         }

         this.waiting.put(key(c.cx(), c.cz()), c);
         this.fresh.add(k);
      }

      if (this.hands.due() && !this.waiting.isEmpty()) {
         Set<Long> where = new HashSet<>();
         for (LiveChunks.Columns w : this.waiting.values()) {
            painting.made(w.dimension(), w.cx(), w.cz(), w.surface(), w.sides(), w.south(), w.at());
            where.add(key(w.cx() >> 5, w.cz() >> 5));
         }

         this.hands.handed(dim, where);
         this.waiting.clear();
      }

      while (this.chunks > MAX_CHUNKS && !this.regions.isEmpty()) {
         int[] view = this.viewRegions();
         double vx = this.map.seedCx() / 512.0;
         double vz = this.map.seedCz() / 512.0;
         Region far = null;
         double farRank = -1.0;
         for (Region r : this.regions.values()) {
            boolean seen = r.rx >= view[0] && r.rx <= view[2] && r.rz >= view[1] && r.rz <= view[3];
            double d = (r.rx + 0.5 - vx) * (r.rx + 0.5 - vx) + (r.rz + 0.5 - vz) * (r.rz + 0.5 - vz);
            double rank = seen ? d : d + 1.0e12;
            if (rank > farRank) {
               far = r;
               farRank = rank;
            }
         }

         if (far.rx >= view[0] && far.rx <= view[2] && far.rz >= view[1] && far.rz <= view[3]) {
            this.marks.drop(key(far.rx, far.rz), System.currentTimeMillis());
         }

         this.gone(far, dim, null);
         this.chunks -= far.count;
         this.evicted += far.count;
         this.regions.remove(key(far.rx, far.rz));
      }
   }

   private final Map<Long, LiveChunks.Columns> waiting = new LinkedHashMap<>();
   private final LiveHands hands;

   void asked() {
      this.hands.asked();
   }

   private void gone(Region r, String dim, long[] chunks) {
      this.waiting.values().removeIf(c -> c.cx() >> 5 == r.rx && c.cz() >> 5 == r.rz && (chunks == null || (chunks[(c.cz() & 31) >> 1] & 1L << ((c.cz() & 1) * 32 + (c.cx() & 31))) != 0L));
      WorldMap painting = this.map.paints();
      if (painting != null) {
         long[] all = chunks;
         if (all == null) {
            all = new long[16];
            java.util.Arrays.fill(all, -1L);
         }

         painting.madeSaved(dim, r.rx, r.rz, all);
      }
   }

   Set<Long> regionKeys() {
      return this.regions.keySet();
   }

   private int[] viewRegions() {
      double zoom = this.map.seedZoom();
      double halfW = this.map.width / 2.0 / zoom;
      double halfH = (this.map.seedBottom() - this.map.seedTop()) / 2.0 / zoom;
      return new int[]{Math.floorDiv((int)Math.floor(this.map.seedCx() - halfW), 512), Math.floorDiv((int)Math.floor(this.map.seedCz() - halfH), 512),
         Math.floorDiv((int)Math.floor(this.map.seedCx() + halfW), 512), Math.floorDiv((int)Math.floor(this.map.seedCz() + halfH), 512)};
   }

   private Set<Long> inView() {
      int[] v = this.viewRegions();
      if (!java.util.Arrays.equals(v, this.viewKey)) {
         Set<Long> set = new HashSet<>();
         for (int z = v[1]; z <= v[3]; z++) {
            for (int x = v[0]; x <= v[2]; x++) {
               set.add(key(x, z));
            }
         }

         this.viewKey = v;
         this.viewSet = set;
      }

      return this.viewSet;
   }

   private void refresh(String dim) {
      Set<Long> view = this.inView();
      this.marks.keepOnly(view);
      long now = System.currentTimeMillis();
      for (long k : LiveChunks.takeDropped(dim)) {
         if (view.contains(k)) {
            this.marks.drop(k, now);
         }
      }

      Set<Long> back = new HashSet<>();
      for (Iterator<Long> it = this.notQueued.iterator(); it.hasNext();) {
         back.add(it.next());
         it.remove();
      }

      this.shown.removeAll(back);
      Set<Long> waiting = new HashSet<>();
      for (long k : view) {
         if (!this.shown.contains(k) && LiveChunks.reaches(k)) {
            waiting.add(k);
         }
      }

      Set<Long> entering = new HashSet<>(this.queueTurns.pick(waiting, this.map.seedCx() / 512.0, this.map.seedCz() / 512.0, REREAD_REGIONS));
      this.shown.retainAll(view);
      this.shown.addAll(entering);
      LiveChunks.queueRegions(dim, entering, left -> this.notQueued.addAll(left));
   }

   private void reread(String dim) {
      long now = System.currentTimeMillis();
      if (now - this.rereadAt < REREAD_MS) {
         return;
      }

      this.release(dim, now);
      double vx = this.map.seedCx() / 512.0;
      double vz = this.map.seedCz() / 512.0;
      List<Long> due = this.marks.due(now, this.inView(), vx, vz, Integer.MAX_VALUE);
      Set<Long> want = new HashSet<>(this.fresh);
      want.addAll(due);
      if (want.isEmpty()) {
         return;
      }

      Set<Long> batch = new HashSet<>(this.readTurns.pick(want, vx, vz, REREAD_REGIONS));
      this.rereadAt = now;
      if (this.map.reread(batch)) {
         this.fresh.removeAll(batch);
         for (Region r : this.regions.values()) {
            long k = key(r.rx, r.rz);
            if (batch.contains(k)) {
               this.fresh.add(k);
            }
         }

         List<Long> refreshed = new ArrayList<>(due);
         refreshed.retainAll(batch);
         this.marks.done(refreshed, now);
         LiveChunks.queueRegions(dim, new HashSet<>(refreshed), left -> { });
      }
   }

   void again(Set<Long> regions) {
      this.fresh.addAll(regions);
   }

   private void release(String dim, long now) {
      for (Iterator<Region> it = this.regions.values().iterator(); it.hasNext();) {
         Region r = it.next();
         long[] left = this.map.paints().madeInFile(dim, r.rx, r.rz);
         boolean any = false;
         for (int i = 0; i < 1024; i++) {
            long bit = 1L << (i & 63);
            if ((left[i >> 6] & bit) == 0L) {
               continue;
            }

            if (r.at[i] == 0L || now - r.at[i] < SAVED_MS || this.waiting.containsKey(key(r.rx * 32 + (i & 31), r.rz * 32 + (i >> 5)))) {
               left[i >> 6] &= ~bit;
               continue;
            }

            any = true;
            r.at[i] = 0L;
            r.count--;
            this.chunks--;
         }

         if (any) {
            this.gone(r, dim, left);
         }

         if (r.count == 0) {
            it.remove();
         }
      }
   }

   int[] bounds() {
      if (this.regions.isEmpty()) {
         return null;
      }

      int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
      for (Region r : this.regions.values()) {
         b[0] = Math.min(b[0], r.rx);
         b[1] = Math.min(b[1], r.rz);
         b[2] = Math.max(b[2], r.rx);
         b[3] = Math.max(b[3], r.rz);
      }

      return b;
   }

   void clear() {
      this.regions.clear();
      this.waiting.clear();
      if (this.map.paints() != null) {
         this.map.paints().forgetMade();
      }

      this.fresh.clear();
      this.marks.clear();
      this.shown.clear();
      this.queueTurns.clear();
      this.readTurns.clear();
      this.viewKey = null;
      this.viewSet = new HashSet<>();
      this.chunks = 0;
      this.started = null;
   }

   String tourSummary() {
      List<String> where = new ArrayList<>();
      for (Region r : this.regions.values()) {
         if (where.size() < 6) {
            where.add(r.rx + "," + r.rz + " (" + r.count + ")");
         }
      }

      return LiveChunks.tourCounts() + "; " + this.taken + " chunks taken live, " + this.chunks + " held in " + this.regions.size() + " regions " + where;
   }

   int[] tourLive(java.util.function.Function<Long, int[][]> rects, java.util.function.BiPredicate<Integer, Integer> explored) {
      int drawn = 0;
      int has = 0;
      for (Region r : this.regions.values()) {
         for (int[] c : rects.apply(key(r.rx, r.rz))) {
            for (int z = c[1]; z < c[1] + c[3]; z++) {
               for (int x = c[0]; x < c[0] + c[2]; x++) {
                  drawn += r.at[z * 32 + x] == 0L ? 0 : 1;
               }
            }
         }

         for (int i = 0; i < 1024; i++) {
            has += r.at[i] != 0L && explored.test(r.rx * 32 + (i & 31), r.rz * 32 + (i >> 5)) ? 1 : 0;
         }
      }

      return new int[]{this.chunks, drawn, has};
   }

   int tourHeld() {
      return this.chunks;
   }

   int tourRefreshing() {
      return this.marks.size();
   }

   int tourEvicted() {
      return this.evicted;
   }

   boolean tourPainted(int cx, int cz) {
      Region r = this.regions.get(key(cx >> 5, cz >> 5));
      return r != null && r.at[(cz & 31) * 32 + (cx & 31)] != 0L && !this.waiting.containsKey(key(cx, cz));
   }

   boolean tourHas(int cx, int cz) {
      Region r = this.regions.get(key(cx >> 5, cz >> 5));
      return r != null && r.at[(cz & 31) * 32 + (cx & 31)] != 0L;
   }
}
