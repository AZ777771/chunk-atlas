package dev.chunkatlas.seed;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;

final class SeedFast {
   static final int LAYER = 32;
   static final int KEEP = 16;
   static final int OVER_GUESS = 48;
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();

   private final NoiseBasedChunkGenerator generator;
   private final NoiseGeneratorSettings settings;
   private final RandomState random;
   private final BiomeSource source;
   private final LevelHeightAccessor height;
   private final PalettedContainerFactory containers;
   private final Aquifer.FluidPicker fluids;
   private final MaterialRule rule;
   private final Set<Holder<Biome>> possible;
   private final long zoomSeed;
   private final DensityFunction finalDensity;

   final long[] spent = new long[4];
   int widened;
   int overGuess = Integer.MIN_VALUE;

   private SeedFast(
      NoiseBasedChunkGenerator generator, RandomState random, LevelHeightAccessor height, PalettedContainerFactory containers, Aquifer.FluidPicker fluids, long seed
   ) {
      this.generator = generator;
      this.settings = generator.generatorSettings().value();
      this.random = random;
      this.source = generator.getBiomeSource();
      this.height = height;
      this.containers = containers;
      this.fluids = fluids;
      this.rule = this.settings.materialRule().value();
      this.possible = Set.copyOf(this.source.possibleBiomes());
      this.zoomSeed = BiomeManager.obfuscateSeed(seed);
      this.finalDensity = this.settings.noiseRouter().finalDensity();
   }

   static SeedFast of(ChunkGenerator generator, RandomState random, LevelHeightAccessor height, HolderLookup.Provider access, long seed) {
      if (!(generator instanceof NoiseBasedChunkGenerator noise) || !(access instanceof RegistryAccess registries)) {
         return null;
      }

      try {
         return new SeedFast(noise, random, height, PalettedContainerFactory.create(registries), noise.globalFluidPicker.get(), seed);
      } catch (RuntimeException | LinkageError e) {
         return null;
      }
   }

   String times(int chunks) {
      String s = String.format(java.util.Locale.ROOT, "biomes %.2f, terrain number %.2f, fill %.2f, surface %.2f",
         this.spent[0] / 1e6 / chunks, this.spent[1] / 1e6 / chunks, this.spent[2] / 1e6 / chunks, this.spent[3] / 1e6 / chunks);
      s += String.format(java.util.Locale.ROOT, "; first layer reached higher in %d of %d chunks; ground at most %d over the guess", this.widened, chunks, this.overGuess);
      java.util.Arrays.fill(this.spent, 0L);
      this.widened = 0;
      this.overGuess = Integer.MIN_VALUE;
      return s;
   }

   final class Density {
      private final int x0;
      private final int z0;
      private final int sizeX;
      private final int sizeZ;
      private final NoiseChunk noise;
      private final DensitySampler.Bound sampler;
      private final Map<Integer, float[]> layers = new HashMap<>();
      private final int minY;
      private final int maxY;

      Density(int x0, int z0, int sizeX, int sizeZ) {
         this.x0 = x0;
         this.z0 = z0;
         this.sizeX = sizeX;
         this.sizeZ = sizeZ;
         NoiseSettings ns = SeedFast.this.settings.noiseSettings().clampToHeightAccessor(SeedFast.this.height);
         this.minY = ns.minY();
         this.maxY = ns.minY() + ns.height();
         this.noise = new NoiseChunk(
            SeedFast.this.random, Beardifier.EMPTY, SeedFast.this.settings, SeedFast.this.fluids, Blender.empty(),
            new DensityVolume(sizeX, ns.height(), sizeZ, x0, ns.minY(), z0)
         );
         this.sampler = this.noise.cachingSamplers().get(SeedFast.this.finalDensity);
      }

      float[] layer(int k) {
         float[] known = this.layers.get(k);
         if (known == null) {
            long t0 = System.nanoTime();
            int lo = Math.max(this.minY, k * LAYER);
            int hi = Math.min(this.maxY, k * LAYER + LAYER);
            DensityVolume v = new DensityVolume(this.sizeX, hi - lo, this.sizeZ, this.x0, lo, this.z0);
            DensityBuffer buffer = DensityBuffer.createUnpooled(v.size());
            this.sampler.sampleVolume(buffer, v);
            known = new float[this.sizeX * this.sizeZ * LAYER];
            for (int z = 0; z < this.sizeZ; z++) {
               for (int x = 0; x < this.sizeX; x++) {
                  for (int y = lo; y < hi; y++) {
                     known[y - k * LAYER + (x + z * this.sizeX) * LAYER] = buffer.get(v.indexUnchecked(x, y - lo, z));
                  }
               }
            }

            this.layers.put(k, known);
            SeedFast.this.spent[1] += System.nanoTime() - t0;
         }

         return known;
      }

      float at(int bx, int y, int bz) {
         int k = Math.floorDiv(y, LAYER);
         return this.layer(k)[y - k * LAYER + (bx - this.x0 + (bz - this.z0) * this.sizeX) * LAYER];
      }

      void close() {
         this.noise.close();
      }
   }

   Density density(int cx, int cz, int chunksX, int chunksZ) {
      return new Density(cx * 16, cz * 16, chunksX * 16, chunksZ * 16);
   }

   ProtoChunk top(int cx, int cz, int guessTop, Density density, BiomeResolver outside, int keep, boolean fewVeins) {
      return this.top(cx, cz, guessTop, density, outside, keep, fewVeins, false, null);
   }

   ProtoChunk top(int cx, int cz, int guessTop, Density density, BiomeResolver outside, int keep, boolean fewVeins, boolean allBiomes, int[] bottoms) {
      ChunkPos pos = new ChunkPos(cx, cz);
      ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, this.height, this.containers, null);
      NoiseSettings ns = this.settings.noiseSettings().clampToHeightAccessor(chunk.getHeightAccessorForGeneration());
      int minY = ns.minY();
      int maxY = ns.minY() + ns.height();
      int x0 = pos.getMinBlockX();
      int z0 = pos.getMinBlockZ();
      long t0 = System.nanoTime();
      long densityBefore = this.spent[1];
      NoiseChunk noise = new NoiseChunk(this.random, Beardifier.EMPTY, this.settings, this.fluids, Blender.empty(), new DensityVolume(16, ns.height(), 16, x0, minY, z0));
      int lo;
      int hi;
      try {
         Aquifer aquifer = noise.aquifer();
         int top = Math.min(maxY, Math.max(guessTop + OVER_GUESS, this.settings.seaLevel() + 8));
         int k = Math.floorDiv(top - 1, LAYER);
         int first = k;
         while (k * LAYER + LAYER < maxY && this.anyAt(density, aquifer, x0, z0, k * LAYER + LAYER - 1)) {
            k++;
         }

         hi = Math.min(maxY, k * LAYER + LAYER);
         this.widened += k > first ? 1 : 0;
         Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
         Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
         lo = hi;
         for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
               int under = -1;
               for (int y = hi - 1; y >= minY && under < keep; y--) {
                  BlockState state = aquifer.computeSubstance(x0 + x, y, z0 + z, density.at(x0 + x, y, z0 + z));
                  if (state == null) {
                     state = this.settings.defaultBlock();
                  }

                  if (state != AIR) {
                     chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
                     oceanFloor.update(x, y, z, state);
                     worldSurface.update(x, y, z, state);
                     if (under >= 0 || state.getFluidState().isEmpty()) {
                        under++;
                     }
                  }

                  lo = Math.min(lo, y);
                  if (bottoms != null) {
                     bottoms[x + z * 16] = y;
                  }
               }
            }
         }

      } finally {
         noise.close();
      }

      long t2 = System.nanoTime();
      this.spent[2] += t2 - t0 - (this.spent[1] - densityBefore);
      DensityBufferPool pool = this.random.acquireDensityBufferPool();
      try {
         Climate.Sampler sampler = this.random.createClimateSampler(SamplerContext.builder().enableCaches().useBufferArena(pool).build());
         int s0 = allBiomes ? 0 : chunk.getSectionIndex(Math.max(minY, lo - 4));
         int s1 = allBiomes ? chunk.getSectionsCount() - 1 : chunk.getSectionIndex(Math.min(maxY - 1, hi + 4));
         int qy0 = QuartPos.fromSection(chunk.getSectionYFromSectionIndex(s0));
         BiomeResolver resolver = this.source.createResolverForChunk(
            sampler, QuartPos.fromBlock(x0), qy0, QuartPos.fromBlock(z0), QuartPos.fromBlock(16), (s1 - s0 + 1) * 4, QuartPos.fromBlock(16)
         );
         for (int s = s0; s <= s1; s++) {
            LevelChunkSection section = chunk.getSection(s);
            section.fillBiomesFromNoise(resolver, QuartPos.fromBlock(x0), QuartPos.fromSection(chunk.getSectionYFromSectionIndex(s)), QuartPos.fromBlock(z0));
         }
      } finally {
         this.random.releaseDensityBufferPool(pool);
      }

      long t3 = System.nanoTime();
      this.spent[0] += t3 - t2;
      chunk.setPersistedStatus(ChunkStatus.BIOMES);
      int qx0 = QuartPos.fromBlock(x0);
      int qz0 = QuartPos.fromBlock(z0);
      BiomeManager biomes = new BiomeManager(
         (qx, qy, qz) -> qx >= qx0 && qx < qx0 + 4 && qz >= qz0 && qz < qz0 + 4 ? chunk.getNoiseBiome(qx, qy, qz) : outside.getNoiseBiome(qx, qy, qz),
         this.zoomSeed
      );
      int sLo = Math.floorDiv(lo, 8) * 8;
      int above = chunk.getSectionYFromSectionIndex(chunk.getHighestFilledSectionIndex()) * 16 + 16;
      DensityVolume volume = fewVeins ? new DensityVolume(16, 1, 16, x0, above, z0) : new DensityVolume(16, Math.max(8, hi - sLo), 16, x0, sLo, z0);
      try (NoiseChunk surface = new NoiseChunk(this.random, Beardifier.EMPTY, this.settings, this.fluids, Blender.empty(), volume)) {
         this.generator.buildSurface(chunk, surface, this.random, biomes, this.possible, this.rule);
         chunk.setPersistedStatus(ChunkStatus.TERRAIN);
      }

      Heightmap.primeHeightmaps(chunk, ChunkStatus.FINAL_HEIGHTMAPS);
      this.spent[3] += System.nanoTime() - t3;
      for (int i = 0; i < 256; i++) {
         this.overGuess = Math.max(this.overGuess, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4) - guessTop);
      }

      return chunk;
   }

   void carve(ProtoChunk chunk, BiomeResolver outside) {
      NoiseSettings ns = this.settings.noiseSettings().clampToHeightAccessor(chunk.getHeightAccessorForGeneration());
      int x0 = chunk.getPos().getMinBlockX();
      int z0 = chunk.getPos().getMinBlockZ();
      int qx0 = QuartPos.fromBlock(x0);
      int qz0 = QuartPos.fromBlock(z0);
      BiomeManager biomes = new BiomeManager(
         (qx, qy, qz) -> qx >= qx0 && qx < qx0 + 4 && qz >= qz0 && qz < qz0 + 4 ? chunk.getNoiseBiome(qx, qy, qz) : outside.getNoiseBiome(qx, qy, qz),
         this.zoomSeed
      );
      try (NoiseChunk noise = new NoiseChunk(this.random, Beardifier.EMPTY, this.settings, this.fluids, Blender.empty(), new DensityVolume(16, ns.height(), 16, x0, ns.minY(), z0))) {
         this.generator.generateCarvers(chunk, Blender.empty(), noise, this.random, biomes, null, this.rule);
      }

      Heightmap.primeHeightmaps(chunk, ChunkStatus.FINAL_HEIGHTMAPS);
   }

   private boolean anyAt(Density density, Aquifer aquifer, int x0, int z0, int y) {
      for (int z = 0; z < 16; z++) {
         for (int x = 0; x < 16; x++) {
            BlockState state = aquifer.computeSubstance(x0 + x, y, z0 + z, density.at(x0 + x, y, z0 + z));
            if (state == null || state != AIR) {
               return true;
            }
         }
      }

      return false;
   }
}
