package dev.chunkatlas.seed;

import dev.chunkatlas.GameColours;
import dev.chunkatlas.engine.LandPictures;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Surface;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;

public interface SeedSampler {
   int NO_CAVE = Integer.MIN_VALUE;

   long seed();

   MinecraftServer server();

   String dimension();

   boolean hasSlime();

   boolean slimeChunk(int chunkX, int chunkZ);

   int biomeAt(int blockX, int blockZ);

   int biomeAt(int blockX, int blockY, int blockZ);

   String biomeId(int id);

   int biomeColour(int id);

   List<Integer> possibleBiomes();

   int[] nearestBiome(int biome, int blockX, int blockZ, int maxBlocks);

   boolean flat();

   boolean hasTerrain();

   double groundAt(int blockX, int blockZ);

   void keepHeightsIn(Path home);

   default Terrain terrain(int rx, int rz, int n, BooleanSupplier cancelled) {
      return this.terrain(rx, rz, n, NO_CAVE, false, cancelled);
   }

   Terrain terrain(int rx, int rz, int n, int caveY, boolean quick, BooleanSupplier cancelled);

   Terrain sheet(int sx, int sz, int regions, int n, int caveY, BooleanSupplier cancelled);

   boolean canMakeChunks();

   boolean makeChunk(int cx, int cz, int caveY, Surface into, int ox, int oz, boolean features);

   default boolean makeChunk(int cx, int cz, int caveY, Surface into, int ox, int oz) {
      return this.makeChunk(cx, cz, caveY, into, ox, oz, false);
   }

   default boolean makeBlock(int cx0, int cz0, int w, int h, long which, int caveY, Surface into, int ox, int oz, boolean features) {
      return false;
   }

   default String tourSplit() {
      return "";
   }

   List<String> kinds();

   List<Found> structures(int rx, int rz, boolean full, BooleanSupplier cancelled);

   List<Found> features(int rx, int rz, BooleanSupplier cancelled);

   List<Found> rings();

   Found nearest(String kind, int blockX, int blockZ, int maxBlocks, BooleanSupplier cancelled);

   String bench();

   String groundCheck(int cx, int cz);

   int[] tourLand(int cx, int cz);

   String featureState();

   String tourCheck(int px, int pz);

   String tourMatch(String name, int cx, int cz);

   String tourFast(String name, int cx, int cz);

   String tourFastFeatures(String name, int cx, int cz);

   static boolean isFeature(String kind) {
      return SeedKinds.isFeature(kind);
   }

   static int apron(int blocksPerPixel) {
      return blocksPerPixel >= 16 ? 2 : blocksPerPixel >= 4 ? 4 : 6;
   }

   record Found(String kind, String structure, int x, int z, boolean checked) {
   }

   record Terrain(short[] biomes, int side, int step, Surface detail, int blocksPerPixel) {
      public boolean slim() {
         return this.detail == null;
      }

      public Terrain slimmed() {
         return new Terrain(this.biomes, this.side, this.step, null, this.blocksPerPixel);
      }

      public long weight() {
         return this.detail == null ? 0L : (long)this.detail.side * this.detail.side;
      }

      public int biomeAt(int ox, int oz) {
         return this.biomes[(oz / this.step + 1) * this.side + ox / this.step + 1];
      }

      public int[] pixels(Style style, int look, String dimension) {
         return Pictures.OF.paint(this.detail, apron(this.blocksPerPixel), this.blocksPerPixel, style, look, dimension);
      }

      int[] pixels(java.util.List<LandPictures.Beside> beside, int edge, Style style, int look, String dimension) {
         return Pictures.OF.paint(this.detail, edge, beside, style, look, dimension);
      }

      private static final class Pictures {
         static final LandPictures OF = new LandPictures(GameColours.get());
      }
   }
}
