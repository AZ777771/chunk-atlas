package dev.chunkatlas.minimap.map;

import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.engine.ChunkLand;
import dev.chunkatlas.engine.LandPictures;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.Painter;
import dev.chunkatlas.engine.Repaint;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Surface;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongConsumer;

final class TilePainter {
   private static final int CHUNKS = 8;
   private static final int SIDE = CHUNKS * 16;
   private static final int AT_ONCE = 4;
   private static final long AGAIN_MS = 500L;
   private static final long NEW_MS = 2000L;
   private static final long MISSING_MS = 3000L;
   private static final long FAILED_MS = 16_000L;
   private static final int STEP = 1000;
   private static final int NEAR = 8;
   private static final int MOST = 1000;
   private static final int TRIES = 16;
   private static final ExecutorService PAINTING = Executors.newSingleThreadExecutor(Background.named("Chunk Atlas minimap"));

   private record Part(int x, int z, int side, LandPictures.Picture picture) {
   }

   private static final class Square {
      final int run;
      final int cx;
      final int cz;
      final boolean[] known;
      List<Part> parts;
      Style in;
      volatile boolean done;

      Square(int run, int cx, int cz, boolean[] known) {
         this.run = run;
         this.cx = cx;
         this.cz = cz;
         this.known = known;
      }
   }

   private final LandPictures pictures;
   private final ArrayDeque<Square> flying = new ArrayDeque<>();
   private final Long2LongOpenHashMap due = new Long2LongOpenHashMap();
   private final Long2LongOpenHashMap paintedAt = new Long2LongOpenHashMap();
   private Style style;
   private int look;
   private String dimension;
   private final int[] reach = new int[4];
   private final Long2ObjectOpenHashMap<long[]> was = new Long2ObjectOpenHashMap<>();
   private int wasRun;
   private int run;
   private int failed;
   private long[] all = {};
   private int nextOf;

   TilePainter(BlockColours colours) {
      this.pictures = new LandPictures(colours);
   }

   void look(Style style, int look, String dimension) {
      this.dimension = dimension;
      this.style = LandPictures.lit(this.pictures.in(style, dimension), look);
      this.look = look;
      int[] around = Painter.around(this.style, 0, 0, SIDE);
      this.reach[0] = -around[0] >> 4;
      this.reach[1] = -around[1] >> 4;
      this.reach[2] = around[0] + around[2] - SIDE >> 4;
      this.reach[3] = around[1] + around[3] - SIDE >> 4;
   }

   boolean hasSun(String dimension) {
      return this.pictures.hasSun(dimension);
   }

   double cloudsAt(String dimension) {
      return this.pictures.cloudsAt(dimension);
   }

   Style painted() {
      return this.style;
   }

   LookColours air() {
      return this.pictures.air(this.dimension, this.style);
   }

   void clear() {
      this.run++;
      this.due.clear();
      this.paintedAt.clear();
      this.all = new long[0];
      this.nextOf = 0;
   }

   void again(Long2ObjectOpenHashMap<Tile> tiles, int layer, int pcx, int pcz) {
      this.clear();
      for (int cz = pcz - NEAR; cz <= pcz + NEAR; cz++) {
         for (int cx = pcx - NEAR; cx <= pcx + NEAR; cx++) {
            this.again(tiles.get(Tile.key(cx, cz)), layer);
         }
      }

      this.all = tiles.keySet().toLongArray();
   }

   private void again(Tile t, int layer) {
      if (t != null && t.layer == layer) {
         for (int sz = this.first(t.cz, 3); sz <= this.last(t.cz, 1); sz++) {
            for (int sx = this.first(t.cx, 2); sx <= this.last(t.cx, 0); sx++) {
               this.due.put(Tile.key(sx, sz), 0L);
            }
         }
      }
   }

   private int first(int c, int side) {
      return Math.floorDiv(c - this.reach[side], CHUNKS);
   }

   private int last(int c, int side) {
      return Math.floorDiv(c + this.reach[side], CHUNKS);
   }

   void changed(Long2ObjectOpenHashMap<Tile> tiles, int layer, int cx, int cz) {
      long now = System.currentTimeMillis();
      Tile t = tiles.get(Tile.key(cx, cz));
      boolean fresh = t == null || t.land == null;
      for (int sz = this.first(cz, 3); sz <= this.last(cz, 1); sz++) {
         for (int sx = this.first(cx, 2); sx <= this.last(cx, 0); sx++) {
            long key = Tile.key(sx, sz);
            int x = cx - sx * CHUNKS;
            int z = cz - sz * CHUNKS;
            long from = this.due.containsKey(key) ? this.due.get(key) : Long.MAX_VALUE;
            if (from <= now) {
               continue;
            }

            boolean own = x >= 0 && z >= 0 && x < CHUNKS && z < CHUNKS;
            boolean last = x >= -1 && z >= -1 && x <= CHUNKS && z <= CHUNKS && !missing(tiles, layer, sx * CHUNKS, sz * CHUNKS);
            this.due.put(key, !fresh || last ? 0L : Math.min(from, now + (own ? NEW_MS : MISSING_MS)));
         }
      }
   }

   private static boolean missing(Long2ObjectOpenHashMap<Tile> tiles, int layer, int cx, int cz) {
      for (int z = cz - 1; z <= cz + CHUNKS; z++) {
         for (int x = cx - 1; x <= cx + CHUNKS; x++) {
            Tile t = tiles.get(Tile.key(x, z));
            if (t == null || t.layer != layer) {
               return true;
            }
         }
      }

      return false;
   }

   int take(Long2ObjectOpenHashMap<Tile> tiles, int layer, LongConsumer drawn) {
      int n = 0;
      int failures = Math.min(5, this.failed + 1);
      Square p;
      while ((p = this.flying.peek()) != null && p.done) {
         this.flying.poll();
         if (p.run != this.run) {
            continue;
         }

         if (p.parts == null) {
            long square = Tile.key(p.cx / CHUNKS, p.cz / CHUNKS);
            this.failed = failures;
            this.due.put(square, 0L);
            this.paintedAt.put(square, System.currentTimeMillis() - AGAIN_MS + Math.min(FAILED_MS, AGAIN_MS << this.failed));
            continue;
         }

         this.failed = 0;
         for (int i = 0; i < CHUNKS * CHUNKS; i++) {
            int cx = p.cx + i % CHUNKS;
            int cz = p.cz + i / CHUNKS;
            Tile t = tiles.get(Tile.key(cx, cz));
            if (t == null || t.layer != layer) {
               continue;
            }

            for (Part part : p.parts) {
               int x = cx * 16 - part.x();
               int z = cz * 16 - part.z();
               if (!p.known[i] || x < 0 || z < 0 || x >= part.side() || z >= part.side()) {
                  continue;
               }

               ChunkLand land = ChunkLand.of(part.picture().argb(), part.picture().live(), part.side(), part.side(), x, z, p.in);
               if (!land.same(t.land)) {
                  t.land = land;
                  drawn.accept(Tile.key(cx, cz));
                  n++;
               }
            }
         }
      }

      return n;
   }

   void ask(Long2ObjectOpenHashMap<Tile> tiles, int layer, int pcx, int pcz) {
      int end = Math.min(this.all.length, this.nextOf + STEP);
      while (this.nextOf < end) {
         this.again(tiles.get(this.all[this.nextOf++]), layer);
      }

      long now = System.currentTimeMillis();
      for (int tries = 0; tries < TRIES && this.flying.size() < AT_ONCE && !this.due.isEmpty(); tries++) {
         long best = 0L;
         long least = Long.MAX_VALUE;
         for (var it = this.due.long2LongEntrySet().fastIterator(); it.hasNext();) {
            var e = it.next();
            long key = e.getLongKey();
            long dx = (int)(key >> 32) * CHUNKS + CHUNKS / 2 - pcx;
            long dz = (int)key * CHUNKS + CHUNKS / 2 - pcz;
            if (dx * dx + dz * dz < least && now >= e.getLongValue() && now - this.paintedAt.get(key) >= AGAIN_MS) {
               least = dx * dx + dz * dz;
               best = key;
            }
         }

         if (least == Long.MAX_VALUE) {
            return;
         }

         this.due.remove(best);
         if (this.start(tiles, layer, (int)(best >> 32) * CHUNKS, (int)best * CHUNKS)) {
            this.paintedAt.put(best, now);
         }
      }
   }

   private boolean start(Long2ObjectOpenHashMap<Tile> tiles, int layer, int cx, int cz) {
      int x0 = cx - this.reach[0];
      int z0 = cz - this.reach[1];
      int wide = this.reach[0] + CHUNKS + this.reach[2];
      Tile[] of = new Tile[wide * (this.reach[1] + CHUNKS + this.reach[3])];
      Surface[] land = new Surface[of.length];
      for (int i = 0; i < land.length; i++) {
         Tile t = tiles.get(Tile.key(x0 + i % wide, z0 + i / wide));
         if (t != null && t.layer == layer) {
            of[i] = t;
            land[i] = t.columns;
         }
      }

      boolean[] known = new boolean[CHUNKS * CHUNKS];
      boolean[] painted = new boolean[known.length];
      boolean any = false;
      for (int i = 0; i < known.length; i++) {
         Tile t = of[(this.reach[1] + i / CHUNKS) * wide + this.reach[0] + i % CHUNKS];
         any |= known[i] = t != null;
         painted[i] = t != null && t.land != null;
      }

      if (!any) {
         return false;
      }

      Square square = new Square(this.run, cx, cz, known);
      int own = this.reach[1] * wide + this.reach[0];
      Style s = this.style;
      int bits = this.look;
      String in = this.dimension;
      square.in = s;
      this.flying.add(square);
      PAINTING.execute(() -> {
         try {
            LookColours air = this.pictures.air(in, s);
            List<Part> parts = new ArrayList<>();
            for (int[] part : this.changed(square, of, land, wide, own, painted, s, air != null)) {
               parts.add(new Part(part[0], part[1], part[2], this.pictures.paint((around, to) -> {
                  for (int i = 0; i < land.length; i++) {
                     if (land[i] != null) {
                        to.put(land[i], null, (x0 + i % wide) * 16, (z0 + i / wide) * 16);
                        to.there((x0 + i % wide) * 16, (z0 + i / wide) * 16);
                     }
                  }

                  return true;
               }, part[0], part[1], part[2], 1, s, bits, air)));
            }

            square.parts = parts;
         } catch (OutOfMemoryError e) {
         } finally {
            if (square.parts == null) {
               this.was.remove(Tile.key(cx, cz));
            }

            square.done = true;
         }
      });
      return true;
   }

   private List<int[]> changed(Square square, Tile[] of, Surface[] land, int wide, int own, boolean[] painted, Style s, boolean airy) {
      if (this.wasRun != square.run || this.was.size() > MOST) {
         this.was.clear();
         this.wasRun = square.run;
      }

      long[] now = new long[land.length];
      for (int i = 0; i < now.length; i++) {
         if (land[i] != null) {
            if (of[i].likeOf != land[i]) {
               of[i].like = Repaint.like(land[i]);
               of[i].likeOf = land[i];
            }

            now[i] = of[i].like;
         }
      }

      int x = square.cx * 16;
      int z = square.cz * 16;
      long[] before = this.was.put(Tile.key(square.cx, square.cz), now);
      if (before == null) {
         return List.of(new int[]{x, z, SIDE});
      }

      for (int i = 0; i < painted.length; i++) {
         if (!painted[i]) {
            before[own + i / CHUNKS * wide + i % CHUNKS] = 0L;
         }
      }

      int[] around = Painter.around(s, x, z, SIDE);
      return Repaint.squares(s, airy, x, z, SIDE, around, before, now);
   }
}
