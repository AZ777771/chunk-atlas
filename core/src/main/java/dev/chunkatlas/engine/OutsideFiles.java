package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

public record OutsideFiles(Path from, List<String> files, Path folder, boolean world, String name, int version, WorldLayout.Layout layout, Path unpacked) {
   private static final int LOOKED_AT = 16;

   public static OutsideFiles read(DroppedFiles found, Path home, IntConsumer percent, BooleanSupplier cancelled) throws IOException, Refused {
      return read(found, home, WorldZip.LIMIT, percent, cancelled);
   }

   static OutsideFiles read(DroppedFiles found, Path home, long limit, IntConsumer percent, BooleanSupplier cancelled) throws IOException, Refused {
      if (found.problem() != null) {
         throw new Refused(found.problem());
      }

      if (found.kind() != DroppedFiles.Kind.ZIP) {
         return read(found, found.path(), null);
      }

      Path folder = WorldZip.unpack(found.path(), home, limit, percent, cancelled);
      if (folder == null) {
         return null;
      }

      OutsideFiles out = null;
      try {
         DroppedFiles in = DroppedFiles.folder(folder);
         if (in.problem() != null) {
            throw new Refused(in.problem());
         }

         out = read(in, found.path(), folder);
         return out;
      } finally {
         if (out == null) {
            WorldZip.clear(home, folder);
         }
      }
   }

   private static OutsideFiles read(DroppedFiles found, Path from, Path unpacked) throws IOException {
      Path folder = found.path().toRealPath();
      if (found.kind() == DroppedFiles.Kind.WORLD) {
         WorldLayout.Layout layout = WorldLayout.read(folder);
         LevelMarkers.Markers m = LevelMarkers.read(folder);
         GameVersions.learn(m.versionName(), m.dataVersion());
         return new OutsideFiles(from, null, folder, true, LevelMarkers.name(folder), m.dataVersion() > 0 ? m.dataVersion() : version(layout), layout, unpacked);
      }

      Set<String> only = found.files() == null ? null : new HashSet<>(found.files());
      boolean region = folder.getFileName() != null && folder.getFileName().toString().equals("region");
      String id = dimension(folder);
      int n = only != null ? only.size() : WorldLayout.list(folder).size();
      WorldLayout.Dimension d = new WorldLayout.Dimension(
         id, WorldLayout.label(id), folder, beside(folder, region, "entities"), beside(folder, region, "poi"), n, only
      );
      WorldLayout.Layout layout = new WorldLayout.Layout(folder, List.of(d), false, WorldLayout.Note.NONE);
      String name = WorldLayout.regions(d).values().stream().map(r -> r.file().getFileName().toString()).sorted().findFirst().orElse(String.valueOf(folder.getFileName()));
      return new OutsideFiles(from, found.files(), folder, false, name, version(layout), layout, unpacked);
   }

   private static Optional<Path> beside(Path folder, boolean region, String name) {
      return region && Safe.plainDir(folder.resolveSibling(name)) ? Optional.of(folder.resolveSibling(name)) : Optional.empty();
   }

   static String dimension(Path region) {
      Path in = region.getParent();
      if (in == null || in.getFileName() == null || !region.getFileName().toString().equals("region")) {
         return "minecraft:overworld";
      }

      String name = in.getFileName().toString();
      if (name.equals("DIM-1")) {
         return "minecraft:the_nether";
      } else if (name.equals("DIM1")) {
         return "minecraft:the_end";
      } else if (name.matches("DIM-?\\d{1,9}")) {
         return name;
      }

      for (int i = in.getNameCount() - 3; i >= 0; i--) {
         if (in.getName(i).toString().equals("dimensions")) {
            return (in.getName(i + 1) + ":" + in.subpath(i + 2, in.getNameCount()).toString().replace('\\', '/')).toLowerCase(Locale.ROOT);
         }
      }

      return "minecraft:overworld";
   }

   private static int version(WorldLayout.Layout layout) {
      int newest = 0;
      int looked = 0;
      for (WorldLayout.Dimension d : layout.dimensions()) {
         for (WorldLayout.RegionInfo r : WorldLayout.regions(d).values()) {
            if (looked++ >= LOOKED_AT) {
               return newest;
            }

            try (RegionFile f = RegionFile.open(r.file())) {
               for (int i = 0; i < RegionFile.CHUNKS; i++) {
                  if (f.header().present(i)) {
                     RegionFile.Chunk c = f.chunk(i);
                     if (c.ok()) {
                        newest = Math.max(newest, (int)Nbt.number(Nbt.read(c.data()), "DataVersion", 0L));
                        break;
                     }
                  }
               }
            } catch (IOException | RuntimeException ignored) {
            }
         }
      }

      return newest;
   }

   public int regionFiles() {
      return this.layout.dimensions().stream().mapToInt(WorldLayout.Dimension::regionFiles).sum();
   }

   public int chunks(BooleanSupplier cancelled) {
      int n = 0;
      for (WorldLayout.Dimension d : this.layout.dimensions()) {
         for (WorldLayout.RegionInfo r : WorldLayout.regions(d).values()) {
            if (cancelled.getAsBoolean()) {
               return n;
            }

            try {
               RegionFile.Header h = RegionFile.header(r.file());
               for (int i = 0; i < RegionFile.CHUNKS; i++) {
                  n += h.present(i) ? 1 : 0;
               }
            } catch (IOException | RuntimeException ignored) {
            }
         }
      }

      return n;
   }

   public Message noNewWorld() {
      return this.world && Files.isRegularFile(this.folder.resolve("level.dat")) ? null : Message.of("chunkatlas.open.no_level");
   }

   public boolean close(Path home) {
      if (this.unpacked == null) {
         return true;
      }

      WorldMap.clearCache(home, this.folder, null);
      return WorldZip.clear(home, this.unpacked);
   }
}
