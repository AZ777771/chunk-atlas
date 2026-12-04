package dev.chunkatlas.seed;

import dev.chunkatlas.port.Pos;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelTickAccess;

final class SeedLevel implements WorldGenLevel {
   private final SeedWorld world;
   private final int minY;
   private final int height;
   private final int seaLevel;
   private final long seed;
   private final ProtoChunk[] chunks;
   private final int cx;
   private final int cz;
   private final RandomSource random;
   private final BiomeManager biomes;
   private final Slab slab;
   private long subTicks;

   interface Slab {
      boolean under(int x, int y, int z);

      void met(boolean write);
   }

   SeedLevel(SeedWorld world, int minY, int maxY, int seaLevel, long seed) {
      this(world, minY, maxY, seaLevel, seed, null, null, null);
   }

   private SeedLevel(SeedWorld world, int minY, int maxY, int seaLevel, long seed, ProtoChunk[] chunks, RandomSource random, Slab slab) {
      this.world = world;
      this.minY = minY;
      this.height = maxY - minY;
      this.seaLevel = seaLevel;
      this.seed = seed;
      this.chunks = chunks;
      this.cx = chunks == null ? 0 : Pos.cx(chunks[4].getPos());
      this.cz = chunks == null ? 0 : Pos.cz(chunks[4].getPos());
      this.random = random;
      this.biomes = chunks == null ? null : new BiomeManager(this, BiomeManager.obfuscateSeed(seed));
      this.slab = slab;
   }

   static SeedLevel around(SeedWorld world, int minY, int maxY, int seaLevel, long seed, ProtoChunk[] chunks, RandomSource random) {
      return new SeedLevel(world, minY, maxY, seaLevel, seed, chunks, random, null);
   }

   static SeedLevel aroundSlab(SeedWorld world, int minY, int maxY, int seaLevel, long seed, ProtoChunk[] chunks, RandomSource random, Slab slab) {
      return new SeedLevel(world, minY, maxY, seaLevel, seed, chunks, random, slab);
   }

   private void watch(BlockPos pos, boolean write) {
      if (this.slab != null && this.slab.under(pos.getX(), pos.getY(), pos.getZ())) {
         this.slab.met(write);
      }
   }

   private ProtoChunk chunkAt(int x, int z) {
      int dx = x - this.cx + 1;
      int dz = z - this.cz + 1;
      return dx < 0 || dz < 0 || dx > 2 || dz > 2 ? null : this.chunks[dz * 3 + dx];
   }

   private ProtoChunk chunkOf(BlockPos pos) {
      ProtoChunk c = this.chunkAt(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
      if (c == null) {
         throw no("a block beyond the chunks made, at " + pos.toShortString());
      }

      return c;
   }

   private static UnsupportedOperationException no(String what) {
      return new UnsupportedOperationException(what);
   }

   @Override
   public int getMinY() {
      return this.minY;
   }

   @Override
   public int getHeight() {
      return this.height;
   }

   @Override
   public int getHeight(Heightmap.Types type, int x, int z) {
      if (this.chunks != null) {
         return this.chunkOf(new BlockPos(x, this.minY, z)).getHeight(type, x & 15, z & 15) + 1;
      }

      return this.world.placingHeight(type, x, z);
   }

   @Override
   public int getSeaLevel() {
      return this.seaLevel;
   }

   @Override
   public long getSeed() {
      return this.seed;
   }

   @Override
   public Holder<Biome> getBiome(BlockPos pos) {
      return this.chunks != null ? this.biomes.getBiome(pos) : this.world.placingBiome(pos);
   }

   @Override
   public BlockState getBlockState(BlockPos pos) {
      if (this.chunks == null) {
         return this.world.placingBlock(pos);
      }

      ProtoChunk c = this.chunkOf(pos);
      this.watch(pos, false);
      return c.getBlockState(pos);
   }

   @Override
   public FluidState getFluidState(BlockPos pos) {
      if (this.chunks == null) {
         return this.world.placingBlock(pos).getFluidState();
      }

      ProtoChunk c = this.chunkOf(pos);
      this.watch(pos, false);
      return c.getFluidState(pos);
   }

   @Override
   public String toString() {
      return "Chunk Atlas seed map level";
   }

   private boolean region(String what) {
      if (this.chunks == null) {
         throw no(what);
      }

      return true;
   }

   @Override
   public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
      this.region("getChunk");
      ProtoChunk c = this.chunkAt(x, z);
      if (c == null && load) {
         throw no("a chunk beyond the chunks made, " + x + ", " + z);
      }

      return c;
   }

   @Override
   public boolean hasChunk(int x, int z) {
      return this.region("hasChunk") && this.chunkAt(x, z) != null;
   }

   @Override
   public BiomeManager getBiomeManager() {
      this.region("getBiomeManager");
      return this.biomes;
   }

   @Override
   public Holder<Biome> getUncachedNoiseBiome(int qx, int qy, int qz) {
      this.region("getUncachedNoiseBiome");
      return this.world.uncachedBiome(qx, qy, qz);
   }

   @Override
   public boolean ensureCanWrite(BlockPos pos) {
      return this.region("ensureCanWrite")
         && this.chunkAt(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) != null;
   }

   @Override
   public boolean setBlock(BlockPos pos, BlockState state, int flags, int updateLimit) {
      this.region("setBlock");
      if (!this.ensureCanWrite(pos)) {
         return false;
      }

      ProtoChunk chunk = this.chunkOf(pos);
      this.watch(pos, true);
      BlockState old = chunk.setBlockState(pos, state, flags);
      if (state.hasBlockEntity()) {
         CompoundTag tag = new CompoundTag();
         tag.putInt("x", pos.getX());
         tag.putInt("y", pos.getY());
         tag.putInt("z", pos.getZ());
         tag.putString("id", "DUMMY");
         chunk.setBlockEntityNbt(tag);
      } else if (old != null && old.hasBlockEntity()) {
         chunk.removeBlockEntity(pos);
      }

      if ((flags & 16) == 0) {
         BlockPos post = state.getPostProcessPos(this, pos);
         if (post != null) {
            this.chunkOf(post).markPosForPostProcessing(post);
         }
      }

      return true;
   }

   @Override
   public boolean destroyBlock(BlockPos pos, boolean drop, Entity breaker, int updateLimit) {
      this.region("destroyBlock");
      return !this.getBlockState(pos).isAir() && this.setBlock(pos, Blocks.AIR.defaultBlockState(), 3, updateLimit);
   }

   @Override
   public boolean removeBlock(BlockPos pos, boolean moving) {
      this.region("removeBlock");
      return this.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
   }

   @Override
   public BlockEntity getBlockEntity(BlockPos pos) {
      this.region("getBlockEntity");
      ProtoChunk chunk = this.chunkOf(pos);
      BlockEntity entity = chunk.getBlockEntity(pos);
      if (entity != null) {
         return entity;
      }

      CompoundTag tag = chunk.getBlockEntityNbt(pos);
      BlockState state = chunk.getBlockState(pos);
      if (tag != null && "DUMMY".equals(tag.getStringOr("id", "")) && state.getBlock() instanceof EntityBlock block) {
         entity = block.newBlockEntity(pos, state);
         if (entity != null) {
            chunk.setBlockEntity(entity);
         }
      }

      return entity;
   }

   @Override
   public boolean isStateAtPosition(BlockPos pos, Predicate<BlockState> predicate) {
      this.region("isStateAtPosition");
      return predicate.test(this.getBlockState(pos));
   }

   @Override
   public boolean isFluidAtPosition(BlockPos pos, Predicate<FluidState> predicate) {
      this.region("isFluidAtPosition");
      return predicate.test(this.getFluidState(pos));
   }

   @Override
   public int getBrightness(LightLayer layer, BlockPos pos) {
      this.region("getBrightness");
      return 0;
   }

   @Override
   public int getRawBrightness(BlockPos pos, int darken) {
      this.region("getRawBrightness");
      return 0;
   }

   @Override
   public <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> type, AABB box, Predicate<? super T> filter) {
      this.region("getEntities");
      return List.of();
   }

   @Override
   public List<Entity> getEntities(Entity except, AABB box, Predicate<? super Entity> filter) {
      this.region("getEntities");
      return List.of();
   }

   @Override
   public List<? extends Player> players() {
      this.region("players");
      return List.of();
   }

   @Override
   public boolean isClientSide() {
      this.region("isClientSide");
      return false;
   }

   @Override
   public int getSkyDarken() {
      this.region("getSkyDarken");
      return 0;
   }

   @Override
   public long nextSubTickCount() {
      this.region("nextSubTickCount");
      return this.subTicks++;
   }

   @Override
   public long getGameTime() {
      this.region("getGameTime");
      return 0L;
   }

   @Override
   public RegistryAccess registryAccess() {
      this.region("registryAccess");
      return this.world.registries();
   }

   @Override
   public RandomSource getRandom() {
      this.region("getRandom");
      return this.random;
   }

   private static <T> LevelTickAccess<T> noTicks() {
      return new LevelTickAccess<>() {
         @Override
         public boolean willTickThisTick(BlockPos pos, T type) {
            return false;
         }

         @Override
         public void schedule(net.minecraft.world.ticks.ScheduledTick<T> tick) {
         }

         @Override
         public boolean hasScheduledTick(BlockPos pos, T type) {
            return false;
         }

         @Override
         public int count() {
            return 0;
         }
      };
   }

   @Override
   public LevelTickAccess<Block> getBlockTicks() {
      this.region("getBlockTicks");
      return noTicks();
   }

   @Override
   public LevelTickAccess<Fluid> getFluidTicks() {
      this.region("getFluidTicks");
      return noTicks();
   }

   @Override
   public boolean addFreshEntity(Entity entity) {
      this.region("addFreshEntity");
      return true;
   }

   @Override
   public void addParticle(ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
      this.region("addParticle");
   }

   @Override
   public void gameEvent(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context) {
      this.region("gameEvent");
   }

   @Override
   public void levelEvent(Entity source, int type, BlockPos pos, int data) {
      this.region("levelEvent");
   }

   @Override
   public void playSound(Entity except, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
      this.region("playSound");
   }

   @Override
   public MinecraftServer getServer() {
      throw no("getServer");
   }

   @Override
   public ServerLevel getLevel() {
      throw no("getLevel");
   }

   @Override
   public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
      throw no("getCurrentDifficultyAt");
   }

   @Override
   public EnvironmentAttributeReader environmentAttributes() {
      throw no("environmentAttributes");
   }

   @Override
   public FeatureFlagSet enabledFeatures() {
      throw no("enabledFeatures");
   }

   @Override
   public WorldBorder getWorldBorder() {
      throw no("getWorldBorder");
   }

   @Override
   public ChunkSource getChunkSource() {
      throw no("getChunkSource");
   }

   @Override
   public DimensionType dimensionType() {
      throw no("dimensionType");
   }

   @Override
   public LevelLightEngine getLightEngine() {
      throw no("getLightEngine");
   }

   @Override
   public LevelData getLevelData() {
      throw no("getLevelData");
   }
}
