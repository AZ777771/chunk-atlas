package dev.chunkatlas.engine;

import java.lang.ref.SoftReference;
import java.util.ArrayDeque;
import java.util.List;

public final class LandPictures {
   static final int VERSION = 6;

   public interface Source {
      boolean collect(int[] around, Land land);
   }

   private static final int VIEWS = TileRenderer.DRY | TileRenderer.BIOMES | TileRenderer.HEIGHTMAP | TileRenderer.DEPTHMAP;
   private static final Style VIEW = Style.classic().flat();

   public static boolean isView(int look) {
      return (look & VIEWS) != 0;
   }

   public static Style style(Style style, int look) {
      if (isView(look)) {
         return VIEW;
      }

      return (look & TileRenderer.NIGHT) != 0 && style.get(Style.MAP_TOPS) < 0.5 ? style.with(Style.NIGHT, 1.0) : style;
   }

   public static Style lit(Style style, int look) {
      Style s = style(style, look);
      return isView(look) ? s : s.get(Style.LIVE_LIGHT) > 0.0 ? s.bare() : s.ownBare();
   }

   static boolean finer(Style style) {
      return style.get(Style.LEAN) > 0.0 || style.get(Style.MAP_TOPS) < 0.5 || style.get(Style.SHADOWS) > 0.0;
   }

   public record Picture(int[] argb, SeenColumns seen, int[] motion, LiveLand live) {
   }

   private static final class Bench {
      final Painter painter = new Painter();
      final Land land = new Land();
   }

   private final BlockColours colours;
   private final ArrayDeque<SoftReference<Bench>> benches = new ArrayDeque<>();

   public LandPictures(BlockColours colours) {
      this.colours = colours;
   }

   public LookColours air(String dimension, Style style) {
      return dimension != null && Painter.airy(style) ? this.colours.air(dimension) : null;
   }

   public boolean hasSun(String dimension) {
      LookColours air = dimension == null ? null : this.colours.air(dimension);
      return air == null || air.open;
   }

   public double cloudsAt(String dimension) {
      LookColours air = dimension == null ? null : this.colours.air(dimension);
      return air == null ? CloudSky.HEIGHT : air.clouds;
   }

   public Style in(Style style, String dimension) {
      return style.get(Style.GAME_LIGHT) > 0.0 && !this.hasSun(dimension) ? style.sunless() : style;
   }

   public Picture paint(Source source, int x, int z, int blocks, int pixels, Style style, int look, LookColours air) {
      return this.paint(source, x, z, blocks, pixels, style, look, air, false);
   }

   Picture paint(Source source, int x, int z, int blocks, int pixels, Style style, int look, LookColours air, boolean motion) {
      return this.paint(source, x, z, blocks, pixels, 1, style, look, air, motion);
   }

   public int[] paint(Surface s, int edge, int scale, Style style, int look, String dimension) {
      Style flat = style(style, look).flat();
      return this.paint((around, land) -> {
         land.put(s, null, -edge, -edge);
         land.spread(s, edge);
         return true;
      }, 0, 0, s.side - 2 * edge, 1, scale, flat, look, this.air(dimension, flat), false).argb();
   }

   public record Beside(Surface surface, int edge, int scale, int x, int z) {
   }

   public static boolean farSighted(Style style) {
      return style.get(Style.MAP_TOPS) < 0.5 || style.get(Style.SHADOWS) > 0.0;
   }

   public int[] paint(Surface s, int edge, List<Beside> beside, Style style, int look, String dimension) {
      int n = s.side - 2 * edge;
      Style flat = style(style, look).flat();
      int[] out = this.paint((around, land) -> {
         for (Beside b : beside) {
            land.fill(b);
         }

         Beside own = new Beside(s, edge, 1, 0, 0);
         land.fill(own);
         land.level(own, beside);
         land.spread(s, edge);
         return true;
      }, 0, 0, n, 1, 1, flat, look, this.air(dimension, flat), false).argb();
      for (int i = 0; i < out.length; i++) {
         if (!s.drawn((i / n + edge) * s.side + i % n + edge)) {
            out[i] = 0;
         }
      }

      return out;
   }

   private Picture paint(Source source, int x, int z, int blocks, int pixels, int scale, Style style, int look, LookColours air, boolean motion) {
      Bench b = this.take();
      try {
         b.land.ground(this.colour("minecraft:dirt", 0x866043), this.colour("minecraft:stone", 0x7D7D7D), this.colour("minecraft:grass_block", 0x939393));
         int[] around = Painter.around(style, x, z, blocks, motion);
         b.land.start(around);
         if (!source.collect(around, b.land)) {
            return null;
         }

         if ((look & TileRenderer.BIOMES) != 0) {
            b.land.byBiome();
         }

         if (scale > 1) {
            b.land.shrink(scale);
         }

         int[] out = new int[blocks * pixels * blocks * pixels];
         WaterSheet sheet = motion ? WaterSheet.moving() : null;
         b.painter.paint(b.land, x, z, blocks, pixels, 1, style, TileRenderer.options(look, scale, this.colours), air, out, sheet);
         return new Picture(out, style.get(Style.LEAN) > 0.0 ? SeenColumns.of(b.land, x, z, blocks, pixels, style) : null, sheet != null ? sheet.motion : null, b.painter.live);
      } finally {
         this.give(b);
      }
   }

   public record IsoPicture(int[] argb, LiveLand live, int x, int z) {
   }

   public IsoPicture iso(Source source, int tu, int tv, int pixels, Style style, int look) {
      int side = IsoView.SIDE;
      int[] around = IsoView.around(tu * side, tv * side, side);
      SoftReference<IsoBench> had = this.isoBenches.poll();
      IsoBench kept = had == null ? null : had.get();
      IsoBench b = kept == null ? new IsoBench() : kept;
      try {
         b.land.ground(this.colour("minecraft:dirt", 0x866043), this.colour("minecraft:stone", 0x7D7D7D), this.colour("minecraft:grass_block", 0x939393));
         b.land.start(around);
         if (!source.collect(around, b.land)) {
            return null;
         }

         int[] out = new int[side * pixels * side * pixels];
         b.painter.paint(b.land, tu * side, tv * side, side, pixels, style, TileRenderer.options(look, 1, this.colours), out);
         return new IsoPicture(out, b.painter.live, b.painter.x, b.painter.z);
      } finally {
         b.painter.live = null;
         this.isoBenches.push(new SoftReference<>(b));
      }
   }

   private static final class IsoBench {
      final IsoPainter painter = new IsoPainter();
      final Land land = new Land();
   }

   private final java.util.concurrent.ConcurrentLinkedDeque<SoftReference<IsoBench>> isoBenches = new java.util.concurrent.ConcurrentLinkedDeque<>();

   private int colour(String block, int otherwise) {
      long look = this.colours.look(block);
      return look == 0L ? otherwise : Look.rgb(look);
   }

   private Bench take() {
      synchronized (this.benches) {
         while (!this.benches.isEmpty()) {
            Bench b = this.benches.pop().get();
            if (b != null) {
               return b;
            }
         }
      }

      return new Bench();
   }

   private void give(Bench b) {
      synchronized (this.benches) {
         this.benches.push(new SoftReference<>(b));
      }
   }

   void rest(int most) {
      while (this.isoBenches.size() > most) {
         this.isoBenches.pollLast();
      }

      synchronized (this.benches) {
         while (this.benches.size() > most) {
            this.benches.removeLast();
         }
      }
   }
}
