package dev.chunkatlas.seed;

import dev.chunkatlas.port.Ids;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;

final class SeedFastFeatures {
   volatile int keep = 4;
   static final int REACH = 16;
   private static final int SAMPLES = 256;
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private final Set<String> logged = java.util.concurrent.ConcurrentHashMap.newKeySet();

   private final SeedWorld world;
   private final ThreadLocal<SeedFast> fast;
   private final List<SeedFast> fasts = new java.util.concurrent.CopyOnWriteArrayList<>();
   private final ChunkGenerator generator;
   private final long seed;
   private final Set<Holder<Biome>> possible;
   private final List<FeatureSorter.StepFeatureData> steps;
   private final PositionalRandomFactory regionRandom;
   volatile boolean buried = true;
   private final String[][] ids;
   private final int[][] highest;

   SeedFastFeatures(
      SeedWorld world, java.util.function.Supplier<SeedFast> fast, ChunkGenerator generator, long seed, Set<Holder<Biome>> possible,
      List<FeatureSorter.StepFeatureData> steps, Registry<PlacedFeature> placed, PositionalRandomFactory regionRandom, LevelHeightAccessor height
   ) {
      this.world = world;
      this.fast = ThreadLocal.withInitial(() -> {
         SeedFast f = fast.get();
         if (!this.fasts.contains(f)) {
            this.fasts.add(f);
         }

         return f;
      });
      this.generator = generator;
      this.seed = seed;
      this.possible = possible;
      this.steps = steps;
      this.regionRandom = regionRandom;
      this.ids = new String[steps.size()][];
      this.highest = new int[steps.size()][];
      WorldGenerationContext context = new WorldGenerationContext(generator, height);
      for (int step = 0; step < steps.size(); step++) {
         List<PlacedFeature> features = steps.get(step).features();
         this.ids[step] = new String[features.size()];
         this.highest[step] = new int[features.size()];
         for (int i = 0; i < features.size(); i++) {
            PlacedFeature f = features.get(i);
            this.ids[step][i] = placed.getResourceKey(f).map(Ids::of).orElse(String.valueOf(f));
            this.highest[step][i] = highest(f, context);
         }
      }
   }

   private static int highest(PlacedFeature feature, WorldGenerationContext context) {
      int top = Integer.MAX_VALUE;
      for (PlacementModifier m : feature.placement()) {
         if (m instanceof HeightRangePlacement range) {
            RandomSource random = new XoroshiroRandomSource(0L);
            top = Integer.MIN_VALUE;
            try {
               for (int i = 0; i < SAMPLES; i++) {
                  top = Math.max(top, range.height().sample(random, context));
               }
            } catch (RuntimeException e) {
               top = Integer.MAX_VALUE;
            }
         } else if (!(m instanceof PlacementFilter) && !(m instanceof RepeatingPlacement) && !(m instanceof InSquarePlacement)) {
            top = Integer.MAX_VALUE;
         }
      }

      return top;
   }

   private static boolean grows(int step) {
      return step == GenerationStep.Decoration.VEGETAL_DECORATION.ordinal() || step == GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal();
   }

   static final class Seen {
      long terrain;
      long carving;
      long features;
      long copying;
      int slabsMade;
      int slabsReused;
      final long[] steps = new long[GenerationStep.Decoration.values().length];
      final Map<String, long[]> byFeature = new TreeMap<>();
      final Map<String, String> failed = new TreeMap<>();

      long[] of(String id) {
         return this.byFeature.computeIfAbsent(id, k -> new long[5]);
      }
   }

   ProtoChunk terrain(int cx, int cz, int guessTop, BiomeResolver outside) {
      SeedFast f = this.fast.get();
      SeedFast.Density d = f.density(cx, cz, 1, 1);
      try {
         return f.top(cx, cz, guessTop, d, outside, 4, true);
      } finally {
         d.close();
      }
   }

   record Slab(ProtoChunk chunk, int[] bottoms) {
   }

   private Slab slab(int cx, int cz, BiomeResolver outside, IntBinaryOperator guessTop) {
      SeedFast f = this.fast.get();
      SeedFast.Density d = f.density(cx, cz, 1, 1);
      try {
         int[] bottoms = new int[256];
         return new Slab(f.top(cx, cz, guessTop.applyAsInt(cx, cz), d, outside, this.keep, true, true, bottoms), bottoms);
      } finally {
         d.close();
      }
   }

   long[] terrainParts() {
      long[] sum = new long[4];
      for (SeedFast f : this.fasts) {
         for (int i = 0; i < 4; i++) {
            sum[i] += f.spent[i];
         }
      }

      return sum;
   }

   ProtoChunk[] block(int cx0, int cz0, int n, boolean skip, boolean carve, BiomeResolver outside, IntBinaryOperator guessTop, Seen seen) {
      return this.block(cx0, cz0, n, n, skip, carve, outside, guessTop, null, seen);
   }

   ProtoChunk[] block(int cx0, int cz0, int w, int h, boolean skip, boolean carve, BiomeResolver outside, IntBinaryOperator guessTop, SlabStore<Slab> slabs, Seen seen) {
      int t = w + 4;
      ProtoChunk[] made = new ProtoChunk[t * (h + 4)];
      int[][] bottoms = new int[made.length][];
      boolean keep = slabs != null && !carve;
      for (int i = 0; i < made.length; i++) {
         int x = cx0 - 2 + i % t;
         int z = cz0 - 2 + i / t;
         long t0 = System.nanoTime();
         Slab s;
         if (keep) {
            boolean[] fresh = new boolean[1];
            s = slabs.get(x, z, () -> {
               fresh[0] = true;
               return this.slab(x, z, outside, guessTop);
            });
            seen.slabsMade += fresh[0] ? 1 : 0;
            seen.slabsReused += fresh[0] ? 0 : 1;
            long tc = System.nanoTime();
            made[i] = this.world.copyChunk(s.chunk());
            seen.copying += System.nanoTime() - tc;
            seen.terrain -= System.nanoTime() - tc;
         } else {
            s = this.slab(x, z, outside, guessTop);
            made[i] = s.chunk();
         }

         bottoms[i] = s.bottoms();
         long t1 = System.nanoTime();
         seen.terrain += t1 - t0;
         if (carve) {
            this.fast.get().carve(made[i], outside);
            seen.carving += System.nanoTime() - t1;
         }
      }

      long t2 = System.nanoTime();
      for (int z = 1; z <= h + 2; z++) {
         for (int x = 1; x <= w + 2; x++) {
            this.decorate(made, bottoms, t, x, z, skip, seen);
         }
      }

      seen.features += System.nanoTime() - t2;
      ProtoChunk[] out = new ProtoChunk[w * h];
      for (int i = 0; i < w * h; i++) {
         out[i] = made[(i / w + 2) * t + i % w + 2];
      }

      return out;
   }

   private void decorate(ProtoChunk[] made, int[][] bottoms, int t, int gx, int gz, boolean skip, Seen seen) {
      ProtoChunk[] work = new ProtoChunk[9];
      int[][] under = new int[9][];
      int low = Integer.MAX_VALUE;
      for (int i = 0; i < 9; i++) {
         int at = (gz + i / 3 - 1) * t + gx + i % 3 - 1;
         work[i] = made[at];
         under[i] = bottoms[at];
         for (int b : under[i]) {
            low = Math.min(low, b);
         }
      }

      Watch watch = new Watch(work[4].getPos().x(), work[4].getPos().z(), under, seen);
      SeedLevel level = this.world.aroundSlab(work, this.regionRandom.at(work[4].getPos().getWorldPosition()), watch);
      BlockPos origin = SectionPos.of(work[4].getPos(), level.getMinSectionY()).origin();
      WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
      long decoration = random.setDecorationSeed(this.seed, origin.getX(), origin.getZ());
      Set<Holder<Biome>> biomes = new ObjectArraySet<>();
      for (ProtoChunk c : work) {
         for (LevelChunkSection section : c.getSections()) {
            section.getBiomes().getAll(biomes::add);
         }
      }

      biomes.retainAll(this.possible);
      FeaturePlacer placer = new FeaturePlacer(level, this.generator);
      for (int step = 0; step < this.steps.size(); step++) {
         FeatureSorter.StepFeatureData data = this.steps.get(step);
         IntSet here = new IntArraySet();
         for (Holder<Biome> b : biomes) {
            List<HolderSet<PlacedFeature>> lists = this.generator.getBiomeGenerationSettings(b).features();
            if (step < lists.size()) {
               lists.get(step).stream().map(Holder::value).forEach(f -> here.add(data.indexMapping().applyAsInt(f)));
            }
         }

         int[] order = here.toIntArray();
         Arrays.sort(order);
         for (int index : order) {
            long[] counts = seen.of(this.ids[step][index]);
            if (skip && !grows(step) && this.highest[step][index] != Integer.MAX_VALUE && (this.buried || this.highest[step][index] + REACH < low)) {
               counts[1]++;
               continue;
            }

            random.setFeatureSeed(decoration, index, step);
            watch.counts = counts;
            long t0 = System.nanoTime();
            try {
               placer.placeWithBiomeCheck(data.features().get(index), random, origin);
            } catch (RuntimeException e) {
               String why = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
               seen.failed.putIfAbsent(this.ids[step][index], why);
               if (this.logged.add(this.ids[step][index])) {
                  this.world.lastFeatureError = this.ids[step][index] + ": " + why;
                  LOG.warn("Seed map close-ups: the feature {} can't be placed in memory ({}); it is left out", this.ids[step][index], why, e);
               }

               placer = new FeaturePlacer(level, this.generator);
            }

            counts[0]++;
            long took = System.nanoTime() - t0;
            counts[2] += took;
            seen.steps[Math.min(step, seen.steps.length - 1)] += took;
         }
      }
   }

   private static final class Watch implements SeedLevel.Slab {
      private final int cx;
      private final int cz;
      private final int[][] bottoms;
      long[] counts;

      Watch(int cx, int cz, int[][] bottoms, Seen seen) {
         this.cx = cx;
         this.cz = cz;
         this.bottoms = bottoms;
         this.counts = seen.of("(none)");
      }

      @Override
      public boolean under(int x, int y, int z) {
         int dx = (x >> 4) - this.cx + 1;
         int dz = (z >> 4) - this.cz + 1;
         return dx >= 0 && dz >= 0 && dx <= 2 && dz <= 2 && y < this.bottoms[dz * 3 + dx][(x & 15) + (z & 15) * 16];
      }

      @Override
      public void met(boolean write) {
         this.counts[write ? 4 : 3]++;
      }
   }
}
