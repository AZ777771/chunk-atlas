package dev.chunkatlas.gui;

import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.EdgeField;
import dev.chunkatlas.engine.EdgeLook;
import dev.chunkatlas.engine.KeptChunks;
import dev.chunkatlas.engine.KeptStore;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.WorldMap;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.theme.Edge;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

final class MapEdge {
   private static final int REGION = 512;
   private static final double CELL_PIXELS = 3.0;
   private static final int MOST = 250;
   private static final long AGAIN_NS = 150_000_000L;
   private static final double FAR = 0.2;
   private static final int PICTURE = 1;
   private static final int PIXELS = 2;
   private static final int SUN = 4;
   static long tourSpent;
   static int tourTimes = 1;
   static double tourRain = -1.0;
   private static final long START = System.nanoTime();
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;

   private record Of(Edge edge, int grid, int colour, int air, WorldMap world, String dimension, int level, Object index, long pictures, long explored, long kept) {
   }

   private record Made(EdgeLook.Sheet sheet, Tex picture, Of of) {
   }

   private Made made;
   private CompletableFuture<Made> coming;
   private long askedAt;
   private int[] sent;
   private final Map<Long, long[]> seen = new HashMap<>();
   private Object seenOf;
   private Edge edge;
   private double blockPixels;
   private final int[] view = new int[4];

   MapEdge(MapScreen map) {
      this.map = map;
   }

   void prepare(Edge edge, double lean) {
      long from = System.nanoTime();
      this.edge = edge != null && (!edge.isEmpty() || Settings.edgeColour() >= 0) && Gfx.edges() ? edge : null;
      if (this.edge == null) {
         this.release();
         return;
      }

      double zoom = this.map.seedZoom();
      double halfHigh = (this.map.seedBottom() - this.map.seedTop()) / 2.0 / zoom;
      this.blockPixels = zoom * this.mc.getWindow().getGuiScale();
      this.view[0] = region(this.map.seedCx() - this.map.width / 2.0 / zoom);
      this.view[1] = region(this.map.seedCx() + this.map.width / 2.0 / zoom);
      this.view[2] = region(this.map.seedCz() - halfHigh);
      this.view[3] = region(this.map.seedCz() + halfHigh);
      this.field();
      if (this.made != null) {
         this.send(lean);
      }

      tourSpent += System.nanoTime() - from;
   }

   private static int region(double block) {
      return Math.floorDiv((int)Math.floor(block), REGION);
   }

   private void field() {
      if (this.coming != null && this.coming.isDone()) {
         if (!this.coming.isCompletedExceptionally()) {
            this.dropField();
            this.made = this.coming.join();
            this.sent = null;
         }

         this.coming = null;
      }

      int level = 0;
      while (level < 5 && (16 << level) * this.blockPixels < CELL_PIXELS) {
         level++;
      }

      WorldMap world = this.map.paints();
      KeptStore kept = this.map.keptChunks();
      String dimension = this.map.seedDimension();
      LookColours air = this.edge.air && !world.hasSun(dimension) ? world.air(dimension) : null;
      Of now = new Of(
         this.edge, EdgeLook.pixel(this.edge, this.blockPixels), Settings.edgeColour(), air == null ? -1 : air.fog(), world, dimension, level, this.map.indexNow(), this.map.picturesTaken(), this.map.hidingNow() ? this.map.exploredGeneration() : 0L,
         kept == null ? 0L : kept.generation()
      );
      if (this.made != null && (this.made.of.world != world || !Objects.equals(this.made.of.dimension, now.dimension))) {
         this.dropField();
      }

      EdgeField f = this.made == null ? null : this.made.sheet.field;
      boolean there = f != null && this.view[0] > f.rx && this.view[2] > f.rz && this.view[1] < f.rx + f.wide - 1 && this.view[3] < f.rz + f.tall - 1;
      long time = System.nanoTime();
      if (this.coming != null || there && this.made.of.equals(now) || there && time - this.askedAt < AGAIN_NS) {
         return;
      }

      this.askedAt = time;
      int moreX = 1 + Math.max(1, (this.view[1] - this.view[0] + 1) / 8);
      int moreZ = 1 + Math.max(1, (this.view[3] - this.view[2] + 1) / 8);
      int rx = this.view[0] - moreX;
      int rz = this.view[2] - moreZ;
      int wide = Math.min(MOST, this.view[1] + moreX - rx + 1);
      int tall = Math.min(MOST, this.view[3] + moreZ - rz + 1);
      Map<Long, long[]> known = this.known(world, now.dimension, kept, rx, rz, wide, tall);
      this.coming = CompletableFuture.supplyAsync(() -> make(EdgeField.of(rx, rz, wide, tall, now.level, EdgeLook.hole(now.edge), known::get), now), Background::start);
   }

   private static Made make(EdgeField f, Of of) {
      EdgeLook.Sheet sheet = new EdgeLook.Sheet(f, of.edge, of.grid, of.colour, of.air);
      Tex t = Tex.create("Chunk Atlas map edge", sheet.wide, sheet.tall);
      t.putAbgr(sheet.pixels);
      return new Made(sheet, t, of);
   }

   private Map<Long, long[]> known(WorldMap world, String dimension, KeptStore kept, int rx, int rz, int wide, int tall) {
      Object of = dimension + System.identityHashCode(world);
      if (!of.equals(this.seenOf)) {
         this.seen.clear();
         this.seenOf = of;
      }

      this.seen.putAll(this.map.seedDrawn());
      Map<Long, long[]> saved = this.map.seedPresent();
      Set<Long> keys = new HashSet<>(this.seen.keySet());
      if (saved != null) {
         keys.addAll(saved.keySet());
      }

      if (kept != null) {
         keys.addAll(kept.regions());
      }

      Map<Long, long[]> out = new HashMap<>();
      for (long key : keys) {
         int x = (int)(key >> 32);
         int z = (int)key;
         if (x < rx || z < rz || x >= rx + wide || z >= rz + tall) {
            continue;
         }

         long[] bits = this.seen.get(key);
         bits = bits != null ? bits : saved == null ? null : saved.get(key);
         KeptChunks more = kept == null ? null : kept.cached(x, z);
         long[] also = more == null ? null : more.bits(x, z);
         long[] all = new long[16];
         long[] only = this.map.exploredOnly(x, z);
         for (int i = 0; i < 16; i++) {
            all[i] = ((bits == null ? 0L : bits[i]) | (also == null ? 0L : also[i])) & (only == null ? -1L : only[i]);
         }

         out.put(key, all);
      }

      return out;
   }

   private void send(double lean) {
      WorldMap world = this.map.paints();
      String dimension = this.map.seedDimension();
      Style painted = world.painted();
      boolean own = !painted.isBare() || painted.isOwnBare();
      double[] light = EdgeLook.light(
         painted.isOwnBare() ? painted.own() : own ? painted : MapStyles.live(), own, world.hasSun(dimension), StillLight.hour(this.mc, Settings.lookBits(), false)
      );
      boolean here = this.map.live() != null && this.mc.level != null && Ids.of(this.mc.level.dimension()).equals(dimension);
      double rain = tourRain >= 0.0 ? tourRain : here ? this.mc.level.getRainLevel(1.0F) : 0.0;
      double seconds = Settings.motion() ? (System.nanoTime() - START) / 1.0E9 : 0.0;
      int[] to = EdgeLook.numbers(this.made.sheet, new EdgeLook.Now(lean, rain, light, seconds, !own, world.hasSun(dimension)));
      if (!Arrays.equals(to, this.sent)) {
         this.made.picture.putAbgr(to);
         this.made.picture.upload(0, 0, EdgeLook.MANY, 1);
         this.sent = to;
      }
   }

   void draw(Gfx g, int baseRx, int baseRz, double lean) {
      if (this.edge == null || this.made == null) {
         return;
      }

      long from = System.nanoTime();
      EdgeField f = this.made.sheet.field;
      Edge now = this.made.sheet.edge;
      double reach = EdgeLook.reach(now, this.made.sheet.grid);
      boolean ofLand = now.ofLand();
      boolean leans = lean > 0.0;
      boolean lands = ofLand || leans && this.blockPixels >= FAR;
      float[] shapes = new float[16 * 16];
      int many = 0;
      for (int rz = this.view[2]; rz <= this.view[3]; rz++) {
         int first = this.view[0];
         for (int rx = this.view[0]; rx <= this.view[1] + 1; rx++) {
            boolean shows = rx <= this.view[1] && f.shows(rx, rz, reach, leans);
            MapScreen.Shown land = shows && lands && rx >= f.rx && rz >= f.rz && rx < f.rx + 256 && rz < f.rz + 256 ? this.map.shownLand(rx, rz) : null;
            if (shows && land == null) {
               continue;
            }

            if (rx > first) {
               shapes = many * 16 == shapes.length ? Arrays.copyOf(shapes, many * 32) : shapes;
               shape(shapes, many++, first, rz, rx - first, baseRx, baseRz, first - f.rx, rz - f.rz);
            }

            first = rx + 1;
            if (land != null) {
               float[] one = new float[16];
               shape(one, 0, rx, rz, 1, baseRx, baseRz, 0.0F, 0.0F);
               var sun = ofLand ? LiveLight.sunIn(land.live()) : null;
               int has = PICTURE | (land.picture().height() > land.picture().width() ? PIXELS : 0) | (sun != null ? SUN : 0);
               for (int i = 0; i < tourTimes; i++) {
                  g.edge(land.picture(), sun, this.made.picture, one, 1, rx - f.rx << 16 | rz - f.rz << 8 | has);
               }
            }
         }
      }

      for (int i = 0; i < tourTimes && many > 0; i++) {
         g.edge(null, null, this.made.picture, shapes, many, 0);
      }

      tourSpent += System.nanoTime() - from;
   }

   private static void shape(float[] to, int i, int rx, int rz, int wide, int baseRx, int baseRz, float u, float v) {
      for (int k = 0; k < 4; k++) {
         int x = k < 2 ? 0 : wide;
         int z = k == 0 || k == 3 ? 0 : 1;
         to[i * 16 + k * 4] = (rx - baseRx + x) * REGION;
         to[i * 16 + k * 4 + 1] = (rz - baseRz + z) * REGION;
         to[i * 16 + k * 4 + 2] = u + x;
         to[i * 16 + k * 4 + 3] = v + z;
      }
   }

   boolean settled() {
      return this.edge == null || this.made != null && this.coming == null && this.made.of.edge == this.edge && this.made.of.colour == Settings.edgeColour();
   }

   private void dropField() {
      if (this.made != null) {
         this.made.picture.close();
         this.made = null;
      }

      this.sent = null;
   }

   void release() {
      this.dropField();
      if (this.coming != null) {
         this.coming.thenAccept(m -> m.picture.close());
         this.coming = null;
      }
   }
}
