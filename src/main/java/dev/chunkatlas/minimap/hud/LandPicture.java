package dev.chunkatlas.minimap.hud;

import dev.chunkatlas.engine.BiomeSky;
import dev.chunkatlas.engine.ChunkLand;
import dev.chunkatlas.engine.LandRing;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.Unexplored;
import dev.chunkatlas.gui.MinimapLight;
import dev.chunkatlas.minimap.map.Tile;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;

final class LandPicture implements AutoCloseable {
   private static final long WAIT = 1_500_000_000L;

   private final LandRing ring = new LandRing();
   private final MinimapLight light = new MinimapLight();
   private Tex land;
   private Tex heights;
   private CardPicture sun;
   private CardPicture lit;
   private boolean plain;
   private int columns = 1;
   private long sunOf;
   private CardPicture flash;
   private long flashOf;
   private Tex weather;
   private BiomeSky weatherOf;
   private int[][] squares = new int[0][];
   private long[] squaresOf = new long[0];
   private boolean[] weathered = new boolean[0];
   private byte[] kinds = new byte[0];
   private boolean waiting;
   private long waitsUntil;
   private String dimension;
   private int drawn;
   private int sent;

   static ChunkLand land(Terrain.Look look, Tile tile, int cx, int cz, int side) {
      return tile != null ? tile.land().at(side) : look.useFar ? look.far.land(cx, cz, side) : null;
   }

   void again(Terrain.Look look) {
      String in = look.cache.dimension();
      if (in != null && in.equals(this.dimension)) {
         this.ring.again();
         this.waiting = true;
         this.waitsUntil = System.nanoTime() + WAIT;
      } else {
         this.ring.forget();
         this.waiting = false;
      }

      this.dimension = in;
   }

   void changed(int cx, int cz) {
      this.ring.changed(cx, cz);
   }

   boolean seen(int cx, int cz) {
      return this.ring.seen(cx, cz);
   }

   void update(Terrain.Look look, int c0x, int c0z, int c1x, int c1z, double blocks, double density, MinimapLight.On on) {
      this.drawn = 0;
      this.sent = 0;
      MinimapLight.Land what = look.cache.lit();
      int columns = what.painted().isOwnBare() ? 2 : 1;
      if (this.ring.fit(blocks, density) || this.land == null || (this.ring.level() == 0 ? 1 : columns) != this.columns || !this.plain && !Gfx.lights()) {
         this.columns = this.ring.level() == 0 ? 1 : columns;
         this.make();
      }

      this.ring.look(c0x, c0z, c1x, c1z);
      if (this.waiting && System.nanoTime() > this.waitsUntil) {
         this.waiting = false;
         this.ring.again();
      }

      boolean all = false;
      if (!this.plain) {
         double[] view = {c0x * 16.0, c0z * 16.0, c1x * 16.0 + 16.0, c1z * 16.0 + 16.0};
         all = this.light.frame(Minecraft.getInstance(), what, on, this.ring.level(), density, view, this::falls);
         if (this.sunOf != this.light.sun()) {
            this.sunOf = this.light.sun();
            this.ring.sunMoved();
         }
      }

      List<int[]> fresh = this.ring.missing();
      for (int[] c : fresh) {
         this.put(look, what, c[0], c[1]);
      }

      List<int[]> parts = this.ring.together(fresh);
      this.send(parts);
      if (this.plain) {
         return;
      }

      List<int[]> dark = this.ring.together(this.ring.dark());
      if (!dark.isEmpty()) {
         Gfx.sunlightParts(this.sun, this.land, this.heights, this.light.numbers(), this.ring.corners(dark), dark.size());
      }

      List<int[]> unlit = this.ring.unlit(all);
      if (!unlit.isEmpty()) {
         this.light(unlit);
      }
   }

   private void light(List<int[]> chunks) {
      List<int[]> parts = this.ring.together(chunks);
      float[] corners = this.ring.corners(parts);
      int[] first = this.ring.first();
      int place = LiveNumbers.place(first[0], first[1]);
      Gfx.litParts(this.lit, this.land, this.sun, this.light.numbers(), corners, parts.size(), place);
      if (!this.light.weathers()) {
         return;
      }

      if (this.light.flash() != 0L) {
         this.flash = this.flash == null ? CardPicture.create(this.ring.side()) : this.flash;
         if (this.flash != null) {
            Gfx.sunlightParts(this.flash, this.land, this.heights, this.light.weatherNumbers(), corners, parts.size());
            Gfx.flashParts(this.lit, this.land, this.flash, this.light.weatherNumbers(), corners, parts.size(), place);
         }
      }

      if (this.ring.level() <= 2 && this.light.shown().over(this.kinds(chunks))) {
         Gfx.weatherParts(this.lit, this.land, this.weather, this.light.weatherNumbers(), corners, parts.size(), place);
      }
   }

   private int kinds(List<int[]> chunks) {
      BiomeSky sky = this.light.sky();
      int cells = this.ring.side() / this.ring.chunk();
      if (this.weather == null) {
         this.weather = Tex.create("Chunk Atlas minimap biomes", cells * 4 * BiomeSky.EACH, cells * 4);
         this.weather.upload();
         this.weatherOf = null;
      }

      if (sky != this.weatherOf) {
         this.weatherOf = sky;
         Arrays.fill(this.weathered, false);
      }

      int out = 0;
      List<int[]> put = new java.util.ArrayList<>();
      for (int[] c : chunks) {
         int at = this.at(c[0], c[1]);
         if (!this.weathered[at]) {
            this.weathered[at] = true;
            int[] numbers = sky.chunk(c[0], c[1], this::squares);
            int x = this.ring.place(c[0]) * 4 * BiomeSky.EACH;
            int z = this.ring.place(c[1]) * 4;
            for (int i = 0; i < numbers.length; i++) {
               this.weather.set(x + i % (4 * BiomeSky.EACH), z + i / (4 * BiomeSky.EACH), turned(numbers[i]));
            }

            int[] of = this.squares(c[0], c[1]);
            this.kinds[at] = (byte)(of == null ? 0 : sky.kinds(of));
            put.add(c);
         }

         out |= this.kinds[at];
      }

      for (int[] r : this.ring.together(put)) {
         this.weather.upload(this.ring.place(r[0]) * 4 * BiomeSky.EACH, this.ring.place(r[1]) * 4, r[2] * 4 * BiomeSky.EACH, r[3] * 4);
      }

      return out;
   }

   private int at(int cx, int cz) {
      return this.ring.place(cz) * (this.ring.side() / this.ring.chunk()) + this.ring.place(cx);
   }

   private int[] squares(int cx, int cz) {
      int at = this.at(cx, cz);
      return this.squaresOf[at] == LandRing.key(cx, cz) ? this.squares[at] : null;
   }

   private int falls(int x, int z) {
      int[] of = this.squares(x >> 4, z >> 4);
      return of == null || this.light.sky() == null ? 0 : this.light.sky().falls(dev.chunkatlas.engine.LiveLand.biome(of[(z >> 2 & 3) * 4 + (x >> 2 & 3)]), x, 64, z);
   }

   private void make() {
      this.drop();
      this.ring.forget();
      int side = this.ring.side();
      this.plain = !Gfx.lights();
      if (!this.plain) {
         this.sun = CardPicture.create(side);
         this.lit = this.sun == null ? null : CardPicture.create(side);
         this.plain = this.lit == null;
      }

      if (this.plain) {
         this.land = Tex.create("Chunk Atlas minimap", side, side);
      } else {
         this.sun.fill(1.0F, 0.0F, 0.5F, 1.0F);
         this.lit.fill(0.0F, 0.0F, 0.0F, 0.0F);
         this.land = Tex.create("Chunk Atlas minimap", side, side * 2 + this.airs() * 2);
         this.heights = Tex.create("Chunk Atlas minimap heights", side * this.columns, side * this.columns);
         this.heights.upload();
      }

      this.land.upload();
      int places = side / this.ring.chunk() * (side / this.ring.chunk());
      this.squares = new int[places][];
      this.squaresOf = new long[places];
      this.weathered = new boolean[places];
      this.kinds = new byte[places];
      Arrays.fill(this.squaresOf, Long.MIN_VALUE);
   }

   private int airs() {
      return this.ring.side() / this.ring.chunk() * Math.min(4, this.ring.chunk());
   }

   private void put(Terrain.Look look, MinimapLight.Land what, int cx, int cz) {
      Tile tile = look.cache.tile(cx, cz);
      int n = this.ring.chunk();
      ChunkLand own = land(look, tile, cx, cz, n);
      int[] kept = tile == null && look.kept != null ? look.kept.get(cx, cz) : null;
      boolean old = own != null && !own.in.equals(what.painted());
      if (!this.plain && this.ring.hasLight(cx, cz) && (old || own == null && this.waiting)) {
         this.ring.keep(cx, cz);
         return;
      }

      boolean explored = look.explored == null || look.explored.has(cx, cz);
      int mode = look.explored == null ? Unexplored.SHOWN : look.unexplored;
      int u0 = this.ring.place(cx) * n;
      int v0 = this.ring.place(cz) * n;
      int side = this.ring.side();
      int step = 16 / n;
      boolean any = false;
      for (int v = 0; v < n; v++) {
         for (int u = 0; u < n; u++) {
            int lx = u * step + step / 2;
            int lz = v * step + step / 2;
            int colour = own == null ? 0 : own.colour(u, v, n);
            boolean lights = colour != 0;
            if (colour == 0 && kept != null) {
               colour = kept[lz << 4 | lx];
               colour = colour == 0 ? 0 : colour | 0xFF000000;
            }

            if (Unexplored.hidden(mode, false, tile != null || colour != 0, explored)) {
               colour = 0;
               lights = false;
               if (look.seeded) {
                  colour = look.seed.colour(cx * 16 + lx, cz * 16 + lz);
               }
            } else if (colour == 0 && look.seeded && tile == null) {
               colour = look.seed.colour(cx * 16 + lx, cz * 16 + lz);
            }

            this.land.set(u0 + u, v0 + v, colour == 0 ? look.blank : colour | 0xFF000000);
            any |= lights;
            if (!this.plain) {
               this.land.set(u0 + u, v0 + v + side, lights && !old ? turned(own.what(u, v, n)) : 0);
            }
         }
      }

      this.drawn += n * n;
      if (this.plain) {
         return;
      }

      int many = n * this.columns;
      for (int i = 0; i < many * many; i++) {
         this.heights.set(u0 * this.columns + i % many, v0 * this.columns + i / many, any && !old ? turned(own.column(i % many, i / many, many)) : 0);
      }

      int airs = Math.min(4, n);
      for (int i = 0; i < airs * airs * 2; i++) {
         int x = i % airs;
         int z = i / airs % airs;
         int which = i / (airs * airs);
         this.land.set(u0 / n * airs + x, side * 2 + v0 / n * airs + z + which * this.airs(), any && !old ? turned(own.air(x, z, airs, which)) : 0);
      }

      int at = this.at(cx, cz);
      this.squares[at] = any && !old ? own.squares() : null;
      this.squaresOf[at] = LandRing.key(cx, cz);
      this.weathered[at] = false;
      double[] way = this.light.way();
      this.ring.put(cx, cz, way[0], way[1]);
   }

   private static int turned(int c) {
      return c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
   }

   private void send(List<int[]> parts) {
      int n = this.ring.chunk();
      int side = this.ring.side();
      for (int[] r : parts) {
         int x = this.ring.place(r[0]) * n;
         int z = this.ring.place(r[1]) * n;
         int w = r[2] * n;
         int h = r[3] * n;
         this.land.upload(x, z, w, h);
         this.sent += w * h;
         if (!this.plain) {
            int c = this.columns;
            int airs = Math.min(4, n);
            this.land.upload(x, z + side, w, h);
            this.heights.upload(x * c, z * c, w * c, h * c);
            this.land.upload(x / n * airs, side * 2 + z / n * airs, r[2] * airs, r[3] * airs);
            this.land.upload(x / n * airs, side * 2 + z / n * airs + this.airs(), r[2] * airs, r[3] * airs);
            this.sent += w * h * (1 + c * c) + r[2] * r[3] * airs * airs * 2;
         }
      }
   }

   int drawn() {
      return this.drawn;
   }

   int sent() {
      return this.sent;
   }

   int side() {
      return this.ring.side();
   }

   double fine() {
      return this.ring.chunk() / 16.0;
   }

   boolean ready() {
      return this.land != null;
   }

   void draw(Gfx g, float[] quads, int rows, int argb, boolean smooth) {
      if (this.plain) {
         g.quads(this.land, quads, rows, argb, smooth);
      } else {
         g.quads(this.lit, quads, rows, argb, smooth);
      }
   }

   private static Tex drop(Tex t) {
      if (t != null) {
         t.close();
      }

      return null;
   }

   private static CardPicture drop(CardPicture p) {
      if (p != null) {
         p.close();
      }

      return null;
   }

   private void drop() {
      this.land = drop(this.land);
      this.heights = drop(this.heights);
      this.weather = drop(this.weather);
      this.sun = drop(this.sun);
      this.lit = drop(this.lit);
      this.flash = drop(this.flash);
   }

   @Override
   public void close() {
      this.drop();
      this.light.close();
   }
}
