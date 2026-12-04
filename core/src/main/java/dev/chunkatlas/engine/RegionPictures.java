package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.BooleanSupplier;

public final class RegionPictures {
   private final SavedLand land;
   private final LandPictures pictures;
   private final Style style;
   private final int look;
   private final String dimension;

   public RegionPictures(BlockColours colours, String dimension, Style style, int look) {
      this.land = new SavedLand(colours);
      this.pictures = new LandPictures(colours);
      this.style = LandPictures.style(style, look).flat();
      this.look = look;
      this.dimension = dimension;
   }

   public int[] region(Path folder, int rx, int rz, BooleanSupplier cancelled) {
      LandPictures.Picture p = this.pictures.paint((around, to) -> {
         for (int z = around[1] >> 9; z <= around[1] + around[3] - 1 >> 9; z++) {
            for (int x = around[0] >> 9; x <= around[0] + around[2] - 1 >> 9; x++) {
               WorldLayout.RegionInfo r = info(folder, x, z);
               if (r != null && this.land.beside(r, Integer.MIN_VALUE, 0, around, to, cancelled) == null) {
                  return false;
               }
            }
         }

         return true;
      }, rx * 512, rz * 512, 512, 1, this.style, this.look, this.pictures.air(this.dimension, this.style));
      return p == null ? null : p.argb();
   }

   private static WorldLayout.RegionInfo info(Path folder, int rx, int rz) {
      Path file = folder.resolve(RegionFile.name(rx, rz));
      try {
         BasicFileAttributes a = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
         return a.isRegularFile() ? new WorldLayout.RegionInfo(rx, rz, file, a.size(), a.lastModifiedTime().toMillis(), false) : null;
      } catch (IOException e) {
         return null;
      }
   }
}
