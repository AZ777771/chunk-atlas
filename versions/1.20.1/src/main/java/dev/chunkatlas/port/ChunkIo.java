package dev.chunkatlas.port;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;

public final class ChunkIo {
   private ChunkIo() {
   }

   public static CompletableFuture<Optional<CompoundTag>> read(ServerLevel level, int cx, int cz) {
      return level.getChunkSource().chunkMap.read(new ChunkPos(cx, cz));
   }

   public static void write(ServerLevel level, int cx, int cz, CompoundTag tag) {
      level.getChunkSource().chunkMap.write(new ChunkPos(cx, cz), tag);
   }

   public static CompletableFuture<Optional<CompoundTag>> readEntities(ServerLevel level, int cx, int cz) {
      return entities(level).worker.loadAsync(new ChunkPos(cx, cz));
   }

   public static void writeEntities(ServerLevel level, int cx, int cz, CompoundTag tag) {
      EntityStorage owner = entities(level);
      IOWorker storage = owner.worker;
      ChunkPos pos = new ChunkPos(cx, cz);
      if (tag == null) {
         owner.emptyChunks.add(pos.toLong());
      } else {
         owner.emptyChunks.remove(pos.toLong());
      }

      storage.store(pos, tag);
   }

   private static EntityStorage entities(ServerLevel level) {
      return (EntityStorage)level.entityManager.permanentStorage;
   }

   public static CompletableFuture<Optional<CompoundTag>> readPoi(ServerLevel level, int cx, int cz) {
      return level.getPoiManager().worker.loadAsync(new ChunkPos(cx, cz));
   }

   public static CompletableFuture<Void> flush(ServerLevel level) {
      return level.getChunkSource().chunkMap.worker.synchronize(false);
   }

   public static boolean savedFull(CompoundTag tag) {
      return ChunkStatus.byName(tag.getString("Status")) == ChunkStatus.FULL;
   }

   public static net.minecraft.nbt.NbtAccounter limit(int max) {
      return new net.minecraft.nbt.NbtAccounter(max);
   }
}
