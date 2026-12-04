package dev.chunkatlas;

import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.TileRenderer;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

public final class StillLight {
   public static final double NOON = 12.5;
   private static final ArrayDeque<Job> ASKED = new ArrayDeque<>();
   private static final Map<Integer, CardPicture> WORK = new HashMap<>();
   private static final long IDLE = 5_000_000_000L;
   private static long worked;
   private static boolean told;

   private StillLight() {
   }

   public static double hour(Minecraft mc, int look, boolean under) {
      if ((look & TileRenderer.NIGHT) != 0) {
         return 0.0;
      } else if (under) {
         return NOON;
      }

      double hour = Settings.liveTime() == Settings.OWN_TIME ? MapStyles.live().get(dev.chunkatlas.engine.Style.LIVE_TIME) : Settings.liveTime() / 10.0;
      return hour >= 0.0 ? hour : mc.level == null ? NOON : (Game.dayTime(mc.level) % 24000L / 1000.0 + 6.0) % 24.0;
   }

   public static Tex land(String label, int[] abgr, int[] pixels, int[] air, int side) {
      Tex t = made(label, abgr, pixels, air, side);
      t.upload();
      return t;
   }

   private static Tex made(String label, int[] abgr, int[] pixels, int[] air, int side) {
      int rows = side * 2 + (air.length + side - 1) / side;
      Tex t = Tex.create(label, side, rows);
      int[] both = Arrays.copyOf(abgr, side * rows);
      System.arraycopy(pixels, 0, both, side * side, side * side);
      System.arraycopy(air, 0, both, side * side * 2, air.length);
      t.putAbgr(both);
      return t;
   }

   public static Tex heights(LiveLand land) {
      Tex t = columns(land);
      if (t != null) {
         t.upload();
      }

      return t;
   }

   private static Tex columns(LiveLand land) {
      if (land.heights.length == 0) {
         return null;
      }

      Tex t = Tex.create("Chunk Atlas map heights", land.wide, land.rows());
      t.putAbgr(land.heights);
      return t;
   }

   public static void draw(CardPicture to, CardPicture sun, Tex land, Tex heights, int from, Tex numbers, int place) {
      if (heights == null) {
         sun.fill(1.0F, 0.0F, 0.5F, 1.0F);
      } else {
         Gfx.sunlight(sun, land, heights, numbers, from);
      }

      Gfx.lit(to, land, sun, numbers, place);
   }

   public static int waiting() {
      return ASKED.size();
   }

   public interface Asked {
      int[] pixels();

      void drop();
   }

   public interface Lighter {
      Asked ask(int[] argb, LiveLand land, int side, int[] numbers, int place);
   }

   private static final class Job implements Asked {
      private final int[] argb;
      private final int from;
      private final int side;
      private final int place;
      private final CompletableFuture<Tex[]> needs;
      private CardPicture.Reading reading;
      private int[] done;
      private boolean dropped;

      private Job(int[] argb, LiveLand land, int side, int[] numbers, int place) {
         this.argb = argb;
         this.from = land.from;
         this.side = side;
         this.place = place;
         this.needs = CompletableFuture.supplyAsync(() -> needs(argb, land, side, numbers), Background::start);
      }

      @Override
      public int[] pixels() {
         return this.done;
      }

      @Override
      public void drop() {
         this.dropped = true;
         if (ASKED.remove(this)) {
            this.close();
         }
      }

      private void close() {
         if (this.reading != null) {
            this.reading.close();
            this.reading = null;
         }

         this.needs.thenAccept(all -> {
            for (Tex t : all) {
               if (t != null) {
                  t.close();
               }
            }
         });
      }
   }

   private static Tex[] needs(int[] argb, LiveLand live, int side, int[] to) {
      int[] abgr = new int[argb.length];
      for (int i = 0; i < abgr.length; i++) {
         int c = argb[i];
         abgr[i] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
      }

      Tex land = made("Chunk Atlas map part", abgr, live.pixels, live.air, side);
      Tex heights = columns(live);
      Tex numbers = Tex.create("Chunk Atlas part light", LiveNumbers.MANY, 1);
      numbers.putAbgr(to);
      return new Tex[]{land, heights, numbers};
   }

   public static final int SHADED = 0xBF;

   public static Asked ask(int[] argb, LiveLand land, int side, int[] numbers, int place) {
      Job a = new Job(argb, land, side, numbers, place);
      ASKED.add(a);
      return a;
   }

   public static void frame() {
      long now = System.nanoTime();
      Job next = null;
      for (var it = ASKED.iterator(); it.hasNext();) {
         Job a = it.next();
         if (a.dropped) {
            a.close();
            it.remove();
         } else if (a.reading == null) {
            next = a.needs.isDone() ? a : null;
            break;
         } else {
            int[] abgr = a.reading.pixels();
            if (abgr == null) {
               continue;
            }

            for (int i = 0; i < abgr.length; i++) {
               int c = abgr[i];
               abgr[i] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
            }

            a.done = abgr;
            a.close();
            it.remove();
         }
      }

      if (next != null) {
         worked = now;
         if (!light(next)) {
            next.done = next.argb;
            next.close();
            ASKED.remove(next);
         }
      } else if (!WORK.isEmpty() && now - worked > IDLE) {
         WORK.values().forEach(CardPicture::close);
         WORK.clear();
      }
   }

   private static boolean light(Job a) {
      if (!Gfx.lights() || a.needs.isCompletedExceptionally()) {
         return false;
      }

      CardPicture sun = work(a.side);
      CardPicture to = work(-a.side);
      if (sun == null || to == null) {
         if (!told) {
            told = true;
            LoggerFactory.getLogger("Chunk Atlas").warn("The graphics card could not make a picture for the light on the minimap: the land shows without light");
         }

         return false;
      }

      Tex[] needs = a.needs.join();
      for (Tex t : needs) {
         if (t != null) {
            t.upload();
         }
      }

      draw(to, sun, needs[0], needs[1], a.from, needs[2], a.place);
      a.reading = to.read();
      return true;
   }

   private static CardPicture work(int side) {
      CardPicture p = WORK.get(side);
      if (p == null && (p = CardPicture.create(Math.abs(side))) != null) {
         WORK.put(side, p);
      }

      return p;
   }
}
