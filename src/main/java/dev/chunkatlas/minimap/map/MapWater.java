package dev.chunkatlas.minimap.map;

import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.Motion;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

public final class MapWater {
   private static final int SIDE = 512;
   private static final int CHUNKS = SIDE / 16;
   public static final double MOST = SIDE - 32.0;
   private static final int AIR = SIDE / 4 * (SIDE / 4) * 2 / SIDE;
   private static final long EMPTY = Long.MIN_VALUE;
   private static final int MANY = 48;

   public interface Source {
      int[] water(int cx, int cz);
   }

   private Tex ring;
   private CardPicture sun;
   private final long[] keys = new long[CHUNKS * CHUNKS];
   private final boolean[] used = new boolean[keys.length];
   private final int[] range = new int[4];
   private boolean outdated;
   private Tex numbers;
   private boolean patterns;
   private CompletableFuture<Tex> coming;
   private int[] sent;
   private double clock;
   private long before;

   static boolean wanted() {
      Style s = MapStyles.live();
      return s.get(Style.LIVE_LIGHT) > 0.0 ? Settings.motion() && s.get(Style.LIVE_WATER) > 0.0 : MapStyles.water() > 0.0;
   }

   static int[] of(int[] argb, int[] lit, LiveLand live, int side, int x, int z) {
      int[] out = new int[live.air.length == 0 ? 512 : 544];
      for (int i = 0; i < 256; i++) {
         int at = (z + (i >> 4)) * side + x + (i & 15);
         if (argb[at] != 0 && (live.pixels[at] >> 16 & 255) != 0) {
            out[i] = argb[at] & 0xFFFFFF | lit[at] & 0xFF000000;
            out[256 + i] = turned(live.pixels[at]);
         }
      }

      for (int i = 0; i < out.length - 512; i++) {
         out[512 + i] = turned(live.air[((z / 4 + (i >> 3)) * (side / 4) + x / 4) * 2 + (i & 7)]);
      }

      return out;
   }

   private static int turned(int c) {
      return c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
   }

   public void changed(int cx, int cz) {
      int at = at(cx, cz);
      if (this.keys[at] == Tile.key(cx, cz)) {
         this.keys[at] = EMPTY;
         this.outdated = true;
      }
   }

   public void allChanged() {
      Arrays.fill(this.keys, EMPTY);
      this.outdated = true;
   }

   private static int at(int cx, int cz) {
      return (cz & CHUNKS - 1) * CHUNKS + (cx & CHUNKS - 1);
   }

   public boolean update(Source source, int c0x, int c0z, int c1x, int c1z) {
      if (!Gfx.lights()) {
         return false;
      }

      if (this.ring == null) {
         this.ring = Tex.create("Minimap water", SIDE, SIDE * 2 + AIR);
         this.sun = CardPicture.create(1);
         if (this.sun != null) {
            this.sun.fill(1.0F, 0.0F, 0.5F, 1.0F);
         }

         Arrays.fill(this.used, false);
         this.allChanged();
      }

      int[] to = {c0x, c0z, c1x, c1z};
      if (this.sun == null || !this.outdated && Arrays.equals(to, this.range)) {
         return this.sun != null;
      }

      System.arraycopy(to, 0, this.range, 0, 4);
      this.outdated = false;
      int[] sent = new int[this.keys.length];
      int n = 0;
      for (int cz = c0z; cz <= c1z; cz++) {
         for (int cx = c0x; cx <= c1x; cx++) {
            int at = at(cx, cz);
            if (this.keys[at] != Tile.key(cx, cz)) {
               this.keys[at] = Tile.key(cx, cz);
               int[] water = source.water(cx, cz);
               if (water != null || this.used[at]) {
                  this.used[at] = water != null;
                  this.put(at % CHUNKS * 16, at / CHUNKS * 16, water);
                  sent[n++] = at;
               }
            }
         }
      }

      if (n > MANY) {
         this.ring.upload();
         return true;
      }

      for (int i = 0; i < n; i++) {
         int u = sent[i] % CHUNKS * 16;
         int v = sent[i] / CHUNKS * 16;
         this.ring.upload(u, v, 16, 16);
         this.ring.upload(u, v + SIDE, 16, 16);
         this.ring.upload(u / 2, SIDE * 2 + v / 8, 8, 2);
         this.ring.upload(u / 2 + SIDE / 2, SIDE * 2 + v / 8, 8, 2);
      }

      return true;
   }

   private void put(int u, int v, int[] water) {
      for (int i = 0; i < 512; i++) {
         this.ring.set(u + (i & 15), v + (i >> 4 & 15) + (i >> 8) * SIDE, water == null ? 0 : water[i]);
      }

      for (int i = 0; i < 32; i++) {
         int row = v / 4 + (i >> 3);
         this.ring.set(u / 2 + (i & 7) + (row & 1) * SIDE / 2, SIDE * 2 + (row >> 1), water == null || water.length == 512 ? 0 : water[512 + i]);
      }
   }

   public boolean step(MapCache cache) {
      Style s = MapStyles.live();
      long now = System.nanoTime();
      this.clock += Math.min(0.1, (now - this.before) / 1.0E9) * (cache.own() ? 1.0 : s.get(Style.LIVE_SPEED));
      this.before = now;
      boolean own = cache.own();
      if (this.coming == null && (this.numbers == null || own != this.patterns)) {
         this.coming = CompletableFuture.supplyAsync(() -> numbers(own), Background::start);
         this.patterns = own;
      }

      if (this.coming != null) {
         if (!this.coming.isDone()) {
            return false;
         }

         close(this.numbers);
         this.numbers = this.coming.isCompletedExceptionally() ? null : this.coming.join();
         this.coming = null;
         this.sent = null;
      }

      if (this.numbers == null || own != this.patterns) {
         return false;
      }

      int[] to = cache.light(own ? 0.0 : this.clock, MapStyles.water(), Motion.step((long)(this.clock * 1.0E9), MapStyles.waterSpeed()));
      if (!Arrays.equals(to, this.sent)) {
         this.sent = to;
         this.numbers.putAbgr(to);
         this.numbers.upload(0, 0, LiveNumbers.MANY, 1);
      }

      return true;
   }

   private static Tex numbers(boolean own) {
      Tex t = Tex.create("Minimap water light", own ? Motion.SIDE : LiveNumbers.MANY, own ? Motion.SIDE + 1 : 1);
      if (own) {
         int[] all = new int[Motion.SIDE * (Motion.SIDE + 1)];
         System.arraycopy(Motion.patterns(Style.classic()), 0, all, Motion.SIDE, Motion.SIDE * Motion.SIDE);
         t.putAbgr(all);
      }

      return t;
   }

   public void draw(Gfx g, float[] places, int quads, int rx, int rz, int alpha) {
      g.live(this.ring, this.sun, this.numbers, places, quads, LiveNumbers.place(rx, rz), alpha);
   }

   private static void close(Tex t) {
      if (t != null) {
         t.close();
      }
   }

   public void close() {
      close(this.ring);
      close(this.numbers);
      this.ring = null;
      this.numbers = null;
      if (this.sun != null) {
         this.sun.close();
         this.sun = null;
      }

      if (this.coming != null) {
         this.coming.thenAccept(Tex::close);
         this.coming = null;
      }
   }
}
