package dev.chunkatlas.seed;

import dev.chunkatlas.port.Ids;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

final class SeedFeatures {
   private static final int KEPT = 640;
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");

   private final SeedWorld world;
   private final SeedChunks chunks;
   private final ChunkGenerator generator;
   private final long seed;
   private final Set<Holder<Biome>> possible;
   private final List<FeatureSorter.StepFeatureData> steps;
   private final Registry<PlacedFeature> placed;
   private final PositionalRandomFactory regionRandom;
   private final Store<ProtoChunk> terrain = new Store<>();
   private final Store<SeedChunks.Changes[]> decorated = new Store<>();
   private final Map<String, String> failed = new ConcurrentHashMap<>();

   SeedFeatures(
      SeedWorld world, SeedChunks chunks, ChunkGenerator generator, long seed, Set<Holder<Biome>> possible,
      List<FeatureSorter.StepFeatureData> steps, Registry<PlacedFeature> placed, PositionalRandomFactory regionRandom
   ) {
      this.world = world;
      this.chunks = chunks;
      this.generator = generator;
      this.seed = seed;
      this.possible = possible;
      this.steps = steps;
      this.placed = placed;
      this.regionRandom = regionRandom;
   }

   ProtoChunk make(int cx, int cz, int caveY) {
      ProtoChunk out = this.chunks.copy(this.terrain(cx, cz, caveY));
      for (int dz = -1; dz <= 1; dz++) {
         for (int dx = -1; dx <= 1; dx++) {
            SeedChunks.Changes[] d = this.decorated(cx + dx, cz + dz, caveY);
            this.chunks.apply(out, d[(1 - dz) * 3 + 1 - dx]);
         }
      }

      return out;
   }

   String failures() {
      StringBuilder b = new StringBuilder();
      this.failed.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> b.append(b.isEmpty() ? "" : "; ").append(e.getKey()).append(": ").append(e.getValue()));
      return b.toString();
   }

   private ProtoChunk terrain(int cx, int cz, int caveY) {
      return this.terrain.get(new Key(cx, cz, caveY), () -> this.world.terrainChunk(cx, cz, caveY));
   }

   private SeedChunks.Changes[] decorated(int cx, int cz, int caveY) {
      return this.decorated.get(new Key(cx, cz, caveY), () -> this.decorate(cx, cz, caveY));
   }

   private SeedChunks.Changes[] decorate(int cx, int cz, int caveY) {
      ProtoChunk[] made = new ProtoChunk[9];
      ProtoChunk[] work = new ProtoChunk[9];
      for (int i = 0; i < 9; i++) {
         made[i] = this.terrain(cx + i % 3 - 1, cz + i / 3 - 1, caveY);
         work[i] = this.chunks.copy(made[i]);
      }

      SeedLevel level = this.world.around(work, this.regionRandom.at(work[4].getPos().getWorldPosition()));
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
            PlacedFeature feature = data.features().get(index);
            random.setFeatureSeed(decoration, index, step);
            try {
               placer.placeWithBiomeCheck(feature, random, origin);
            } catch (RuntimeException e) {
               this.failed(feature, e);
               placer = new FeaturePlacer(level, this.generator);
            }
         }
      }

      SeedChunks.Changes[] out = new SeedChunks.Changes[9];
      for (int i = 0; i < 9; i++) {
         out[i] = this.chunks.changes(made[i], work[i]);
      }

      return out;
   }

   private void failed(PlacedFeature feature, RuntimeException e) {
      String id = this.placed.getResourceKey(feature).map(Ids::of).orElse(String.valueOf(feature));
      String why = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
      if (this.failed.putIfAbsent(id, why) == null) {
         this.world.lastFeatureError = id + ": " + why;
         LOG.warn("Seed map close-ups: the feature {} can't be placed in memory ({}); it is left out", id, why, e);
      }
   }

   private record Key(int cx, int cz, int y) {
   }

   private static final class Store<V> {
      private final LinkedHashMap<Key, CompletableFuture<V>> held = new LinkedHashMap<>(256, 0.75F, true);

      V get(Key key, Supplier<V> make) {
         CompletableFuture<V> f;
         boolean mine = false;
         synchronized (this) {
            f = this.held.get(key);
            if (f == null) {
               f = new CompletableFuture<>();
               this.held.put(key, f);
               mine = true;
               var it = this.held.entrySet().iterator();
               while (this.held.size() > KEPT && it.hasNext()) {
                  it.next();
                  it.remove();
               }
            }
         }

         if (mine) {
            try {
               f.complete(make.get());
            } catch (RuntimeException | Error e) {
               f.completeExceptionally(e);
               synchronized (this) {
                  this.held.remove(key, f);
               }

               throw e;
            }
         }

         try {
            return f.join();
         } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : e;
         }
      }
   }
}
