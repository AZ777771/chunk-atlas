package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public final class PasteTerrain {
   public static final long MAX_PIXELS = 4L << 20;
   public static final int MAX_PICTURE_CHUNKS = 40_000;
   private static final int GROUND_CHUNKS = 256;

   private PasteTerrain() {
   }

   public record Picture(int step, Map<Long, int[]> regions) {
      public int side() {
         return 512 / this.step;
      }
   }

   public interface SeedGround {
      double at(int blockX, int blockZ);
   }

   public record Lift(int dy, int pasted, int land, int min, int max) {
   }

   private static final int REGIONS = 9;

   public static PasteTerrain.Picture picture(WorldLayout.Dimension dimension, ChunkSelection chunks, BlockColours colours, Style style, int look, BooleanSupplier cancelled) {
      if (chunks.size() > MAX_PICTURE_CHUNKS) {
         return null;
      }

      int regions = chunks.regions().size();
      int step = 1;
      while (step < 16 && regions * (512L / step) * (512L / step) > MAX_PIXELS) {
         step *= 2;
      }

      Style flat = LandPictures.style(style, look).flat();
      LandPictures pictures = new LandPictures(colours);
      LookColours air = pictures.air(dimension.id(), flat);
      Map<Long, SavedLand.Region> read = new LinkedHashMap<>(16, 0.75F, true) {
         @Override
         protected boolean removeEldestEntry(Map.Entry<Long, SavedLand.Region> eldest) {
            return this.size() > REGIONS;
         }
      };
      Map<Long, int[]> out = new HashMap<>();
      for (long region : chunks.regions()) {
         int rx = (int)(region >> 32);
         int rz = (int)region;
         if (!Files.isRegularFile(dimension.region().resolve(RegionFile.name(rx, rz)), LinkOption.NOFOLLOW_LINKS)) {
            continue;
         }

         LandPictures.Picture p = pictures.paint((around, to) -> {
            for (int z = around[1] >> 9; z <= around[1] + around[3] - 1 >> 9; z++) {
               for (int x = around[0] >> 9; x <= around[0] + around[2] - 1 >> 9; x++) {
                  SavedLand.Region r = chunks(dimension, chunks, x, z, colours, read, cancelled);
                  if (cancelled.getAsBoolean()) {
                     return false;
                  } else if (r != null) {
                     r.put(to, x * 512, z * 512);
                  }
               }
            }

            return true;
         }, rx * 512, rz * 512, 512, 1, flat, look, air);
         if (p == null) {
            return null;
         }

         int[] painted = p.argb();
         int side = 512 / step;
         int[] px = new int[side * side];
         for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
               int bx = x * step;
               int bz = z * step;
               px[z * side + x] = painted[bz * 512 + bx];
            }
         }

         out.put(region, px);
      }

      return cancelled.getAsBoolean() ? null : new PasteTerrain.Picture(step, out);
   }

   private static SavedLand.Region chunks(
      WorldLayout.Dimension dimension, ChunkSelection chunks, int rx, int rz, BlockColours colours, Map<Long, SavedLand.Region> read, BooleanSupplier cancelled
   ) {
      long key = WorldLayout.key(rx, rz);
      long[] bits = chunks.bits(rx, rz);
      Path file = dimension.region().resolve(RegionFile.name(rx, rz));
      if (bits == null || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
         return null;
      }

      SavedLand.Region r = read.get(key);
      if (r == null) {
         r = SavedLand.read(new WorldLayout.RegionInfo(rx, rz, file, 0L, 0L, false), colours, Integer.MIN_VALUE, 0, bits, cancelled);
         if (r != null) {
            read.put(key, r);
         }
      }

      return r;
   }

   private static final int GROUND_ABOVE_BOTTOM = 16;

   public static PasteTerrain.Lift lift(
      WorldLayout.Dimension source, ChunkSelection chunks, WorldLayout.Dimension dest, BlendRing.Saved saved, int dx, int dz, int blend,
      PasteTerrain.SeedGround seed, BlockColours colours, BooleanSupplier cancelled
   ) {
      ChunkDecoder decoder = new ChunkDecoder(colours);
      List<int[]> edge = new ArrayList<>();
      List<int[]> inside = new ArrayList<>();
      chunks.forEach((x, z) -> {
         boolean onEdge = !chunks.contains(x - 1, z) || !chunks.contains(x + 1, z) || !chunks.contains(x, z - 1) || !chunks.contains(x, z + 1);
         (onEdge ? edge : inside).add(new int[]{x, z});
      });
      Columns pasted = new Columns();
      try (OpenRegions files = new OpenRegions(source.region())) {
         for (int[] c : spread(edge, GROUND_CHUNKS)) {
            if (cancelled.getAsBoolean()) {
               return null;
            }

            files.read(c[0], c[1], decoder, pasted, true);
         }

         Columns tops = new Columns();
         for (int[] c : spread(inside, GROUND_CHUNKS / 2)) {
            if (cancelled.getAsBoolean()) {
               return null;
            }

            files.read(c[0], c[1], decoder, tops, false);
         }

         pasted.top = Math.max(pasted.top, tops.top);
         pasted.low = Math.min(pasted.low, tops.low);
         pasted.minY = Math.min(pasted.minY, tops.minY);
         pasted.maxY = Math.max(pasted.maxY, tops.maxY);
      }

      ChunkSelection moved = new ChunkSelection();
      chunks.forEach((x, z) -> moved.add(x + dx, z + dz));
      int b = Math.min(Math.max(blend, 0), ChunkCopy.MAX_BLEND);
      List<int[]> round = new ArrayList<>();
      BlendRing.around(moved, b + 1, b + 1, null, null).forEach((x, z) -> round.add(new int[]{x, z}));
      Columns land = new Columns();
      try (OpenRegions files = new OpenRegions(dest.region())) {
         for (int[] c : spread(round, GROUND_CHUNKS)) {
            if (cancelled.getAsBoolean()) {
               return null;
            }

            if (saved != null && saved.has(c[0], c[1])) {
               files.read(c[0], c[1], decoder, land, true);
            } else if (seed != null) {
               for (int k = 0; k < 4; k++) {
                  double y = seed.at(c[0] * 16 + 4 + (k & 1) * 8, c[1] * 16 + 4 + (k >> 1) * 8);
                  if (!Double.isNaN(y)) {
                     land.add((int)Math.round(y));
                  }
               }
            }
         }
      }

      if (pasted.size == 0 || land.size == 0) {
         return null;
      }

      int p = pasted.median();
      int l = land.median();
      int minY = land.minY != Integer.MAX_VALUE ? land.minY : pasted.minY;
      int maxY = land.maxY != Integer.MIN_VALUE ? land.maxY : pasted.maxY;
      int lo = minY == Integer.MAX_VALUE ? Integer.MIN_VALUE / 2 : minY + GROUND_ABOVE_BOTTOM - p;
      int hi = maxY == Integer.MIN_VALUE ? Integer.MAX_VALUE / 2 : maxY - pasted.top;
      int dy = l - p;
      if (lo <= hi) {
         dy = Math.max(lo, Math.min(hi, dy));
      } else {
         dy = 0;
      }

      return new PasteTerrain.Lift(dy, p, l, lo, hi);
   }

   private static Map<String, Object> read(RegionFile f, int i, ChunkDecoder decoder) {
      try {
         RegionFile.Chunk chunk = f.chunk(i);
         if (!chunk.ok()) {
            return null;
         }

         Map<String, Object> root = Nbt.read(chunk.data(), ChunkDecoder.SKIP_BUT_BIOMES, ChunkDecoder.COUNT);
         return decoder.decode(root, ChunkDecoder.facts(root)) ? root : null;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static List<int[]> spread(List<int[]> all, int n) {
      if (all.size() <= n) {
         return all;
      }

      List<int[]> out = new ArrayList<>(n);
      for (int k = 0; k < n; k++) {
         out.add(all.get((int)((long)k * all.size() / n)));
      }

      return out;
   }

   private static final class Columns {
      int[] values = new int[1024];
      int size;
      int top = Integer.MIN_VALUE;
      int low = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int maxY = Integer.MIN_VALUE;

      void add(int y) {
         if (this.size == this.values.length) {
            this.values = Arrays.copyOf(this.values, this.size * 2);
         }

         this.values[this.size++] = y;
      }

      int median() {
         int[] v = Arrays.copyOf(this.values, this.size);
         Arrays.sort(v);
         return v[v.length / 2];
      }
   }

   private static final class OpenRegions implements AutoCloseable {
      private final Path folder;
      private final Map<Long, RegionFile> open = new HashMap<>();

      OpenRegions(Path folder) {
         this.folder = folder;
      }

      void read(int cx, int cz, ChunkDecoder decoder, Columns into, boolean ground) {
         long key = WorldLayout.key(cx >> 5, cz >> 5);
         RegionFile f = this.open.get(key);
         if (f == null && !this.open.containsKey(key)) {
            Path file = this.folder.resolve(RegionFile.name(cx >> 5, cz >> 5));
            try {
               f = Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) ? RegionFile.open(file) : null;
            } catch (IOException | RuntimeException e) {
               f = null;
            }

            this.open.put(key, f);
         }

         int i = (cz & 31) * 32 + (cx & 31);
         if (f == null || !f.header().present(i)) {
            return;
         }

         Map<String, Object> root = PasteTerrain.read(f, i, decoder);
         if (root == null) {
            return;
         }

         List<?> sections = Nbt.list(root, "sections");
         if (sections != null) {
            for (Object s : sections) {
               long y = Nbt.number(s, "Y", Long.MIN_VALUE);
               if (y != Long.MIN_VALUE && Nbt.has(s, "block_states")) {
                  into.minY = (int)Math.min(into.minY, y * 16);
                  into.maxY = (int)Math.max(into.maxY, y * 16 + 15);
               }
            }
         }

         for (int at = 0; at < 256; at++) {
            if (decoder.top[at] == 0 && decoder.water[at] == 0) {
               continue;
            }

            into.top = Math.max(into.top, decoder.height[at]);
            if ((decoder.top[at] & Surface.LEAVES) != 0) {
               continue;
            }

            int y = decoder.height[at];
            into.low = Math.min(into.low, y - Math.min(decoder.water[at], 254));
            if (ground) {
               into.add(y);
            }
         }
      }

      @Override
      public void close() {
         for (RegionFile f : this.open.values()) {
            try {
               if (f != null) {
                  f.close();
               }
            } catch (IOException ignored) {
            }
         }
      }
   }
}
