package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class TileRenderer {
   private TileRenderer() {
   }

   public static final int DRY = 1;
   public static final int CONTOURS = 2;
   public static final int BIOMES = 4;
   public static final int SLICE = 8;
   public static final int SOLID_WATER = 32;
   public static final int SHADE_STRONG = 64;
   public static final int SHADE_OFF = 128;
   public static final int NO_BIOME_TINT = 256;
   public static final int HEIGHT_TINT = 512;
   public static final int NIGHT = 1024;
   public static final int HEIGHTMAP = 2048;
   public static final int DEPTHMAP = 4096;
   public static final int PLANTS = 8192;
   public static final int SHADE_MEDIUM = 16384;

   static Shader.Options options(int style, int step, BlockColours colours) {
      int shading = (style & SHADE_OFF) != 0 ? Shader.SHADE_OFF : (style & SHADE_STRONG) != 0 ? Shader.SHADE_STRONG
         : (style & SHADE_MEDIUM) != 0 ? Shader.SHADE_MEDIUM : Shader.SHADE_SOFT;
      long water = colours.look("minecraft:water");
      return new Shader.Options(
         shading,
         (style & SOLID_WATER) == 0,
         (style & NO_BIOME_TINT) == 0,
         (style & HEIGHT_TINT) != 0,
         (style & NIGHT) != 0,
         (style & CONTOURS) != 0,
         (style & DRY) != 0,
         step,
         water == 0L ? 0xB0B0B0 : Look.rgb(water),
         (biome, kind) -> colours.tint(BiomeIndex.name(biome), kind),
         (style & HEIGHTMAP) != 0 ? Shader.RAMP_HEIGHT : (style & DEPTHMAP) != 0 ? Shader.RAMP_DEPTH : Shader.RAMP_NONE,
         (style & PLANTS) != 0
      );
   }

   public static RegionFacts facts(WorldLayout.RegionInfo region, Optional<Path> entitiesFile, BooleanSupplier cancelled) {
      RegionFacts facts = new RegionFacts();

      try (RegionFile file = RegionFile.open(region.file())) {
         RegionFile.Header header = file.header();

         for (int index = 0; index < 1024; index++) {
            if (header.present(index)) {
               if ((index & 31) == 0 && cancelled.getAsBoolean()) {
                  return null;
               }

               facts.savedAt[index] = header.timestamps[index];
               RegionFile.Chunk chunk = file.chunk(index);

               try {
                  if (!chunk.ok()) {
                     throw new IOException(chunk.problem());
                  }

                  facts.set(index, ChunkDecoder.facts(Nbt.read(chunk.data(), ChunkDecoder.SKIP_BLOCKS, ChunkDecoder.COUNT)));
               } catch (IOException | RuntimeException e) {
                  facts.state[index] = 3;
               }
            }
         }
      } catch (IOException | RuntimeException e) {
         Arrays.fill(facts.state, (byte)3);
         return facts;
      }

      if (entitiesFile.isPresent()) {
         countEntities(entitiesFile.get(), 0L, null, facts, cancelled);
      }

      return facts;
   }

   static RegionMarks.Mobs countEntities(Path file, long key, RegionMarks.Mobs had, RegionFacts facts, BooleanSupplier cancelled) {
      RegionMarks.Mobs now = had != null && had.key() == key ? had : null;
      if (now == null && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
         int[] marks = new int[1024];
         short[] many = new short[1024];
         try (RegionFile region = RegionFile.open(file)) {
            for (int index = 0; index < 1024; index++) {
               if (facts.state[index] != 0 && facts.state[index] != 3 && region.header().present(index)) {
                  if (cancelled.getAsBoolean()) {
                     return had;
                  }

                  marks[index] = region.mark(index);
                  if (had != null && had.file()[index] == marks[index]) {
                     many[index] = had.many()[index];
                     continue;
                  }

                  many[index] = -1;
                  RegionFile.Chunk chunk = region.chunk(index);
                  if (chunk.ok()) {
                     try {
                        many[index] = (short)Math.min(32767, Nbt.count(Nbt.read(chunk.data(), ChunkDecoder.SKIP, ChunkDecoder.COUNT), "Entities"));
                     } catch (IOException | RuntimeException ignored) {
                     }
                  }
               }
            }

            now = new RegionMarks.Mobs(key, marks, many);
         } catch (IOException | RuntimeException ignored) {
            return had;
         }
      }

      for (int index = 0; now != null && index < 1024; index++) {
         if (facts.state[index] != 0 && facts.state[index] != 3 && now.many()[index] >= 0) {
            facts.entities[index] = (short)Math.min(32767, Math.max(0, facts.entities[index]) + now.many()[index]);
         }
      }

      return now;
   }
}
