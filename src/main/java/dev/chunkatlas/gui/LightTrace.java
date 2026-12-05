package dev.chunkatlas.gui;

import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.LightTries;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.port.CardClock;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LightTrace {
   private static final int SMALL = 64;
   private static final int IDLE = 120;
   private static final int CARRY = 3;
   private static final double CLOSE = 4.0;

   static long tourPixels;
   static int tourTries;
   static long tourCard;

   private static final LightTries TRIES = new LightTries();
   private static final CardClock CLOCK = new CardClock();
   private static long timed;
   private static CardPicture work;
   private static int idle;
   private static boolean none;
   private static double strength;
   private static double hour;
   private static boolean close;
   private static double overcast;
   private static final double[] VIEW = new double[4];
   private static final Map<LightTries.Part, Region> SEEN = new LinkedHashMap<>();

   private LightTrace() {
   }

   static final class Region {
      private final int from;
      private final int even;
      private final int tall;
      private final int side;
      private LightTries.Part[] tries;
      private CardPicture before;
      private LightTries.Part[] beforeTries;
      private CardPicture light;
      private Tex land;
      private Tex heights;
      private Tex numbers;

      Region(LiveLand land, int side, int[] argb) {
         this.side = side;
         this.from = land.from;
         this.tall = land.highest() + 128;
         this.even = even(argb);
      }

      void after(Region r, CardPicture light) {
         this.before = light;
         this.beforeTries = r.tries;
      }

      void close() {
         this.tries = null;
         if (this.before != null) {
            this.before.close();
            this.before = null;
         }
      }
   }

   private static final int BEGIN = 2;
   private static int begun;

   private static int even(int[] argb) {
      double r = 0.0;
      double g = 0.0;
      double b = 0.0;
      int many = 1;
      for (int i = 0; i < argb.length; i += 7) {
         int c = argb[i];
         if (c != 0) {
            r += (c >> 16 & 255) * (c >> 16 & 255) / 65025.0;
            g += (c >> 8 & 255) * (c >> 8 & 255) / 65025.0;
            b += (c & 255) * (c & 255) / 65025.0;
            many++;
         }
      }

      return (int)(r / many * 31.0) << 11 | (int)(g / many * 63.0) << 5 | (int)(b / many * 31.0);
   }

   static boolean frame(Style look, double at, double zoom, double clouds) {
      begun = 0;
      strength = none || Settings.liveLight() == 0 || Settings.quality() == 0 ? 0.0 : look.get(Style.PATH_LIGHT);
      hour = at;
      overcast = clouds;
      close = strength > 0.0 && zoom >= CLOSE;
      SEEN.clear();
      return close;
   }

   static void view(double x0, double x1, double z0, double z1) {
      VIEW[0] = x0;
      VIEW[1] = x1;
      VIEW[2] = z0;
      VIEW[3] = z1;
   }

   static boolean turn(Region r) {
      return r.before != null || begun++ < BEGIN;
   }

   static boolean on(int side) {
      return strength > 0.0 && side >= SMALL && !none && Gfx.traces();
   }

   static CardPicture picture(int side) {
      CardPicture p = CardPicture.fine(side, 2);
      none |= p == null;
      return p;
   }

   static void seen(Region r, CardPicture light, Tex land, Tex heights, Tex numbers) {
      boolean fresh = r.tries == null || r.light != light;
      r.light = light;
      r.land = land;
      r.heights = heights;
      r.numbers = numbers;
      if (fresh) {
         r.tries = null;
         if (!working(r.side)) {
            return;
         }

         LightTries.Part[] parts = new LightTries.Part[LightTries.ALONG * LightTries.ALONG];
         for (int i = 0; i < parts.length; i++) {
            parts[i] = new LightTries.Part(r.side / LightTries.ALONG);
         }

         r.tries = parts;
         boolean carried = r.before != null && r.beforeTries != null;
         Gfx.trace(light, work, carried ? r.before : light, land, heights, numbers, new int[]{0, 0, r.side, r.side}, r.from, r.even, carried ? CARRY << 19 : 0, r.tall);
         if (carried) {
            for (int i = 0; i < parts.length; i++) {
               parts[i].after(r.beforeTries[i]);
            }
         }
      }

      if (r.before != null) {
         r.before.close();
         r.before = null;
         r.beforeTries = null;
      }

      double wide = 512.0 / LightTries.ALONG;
      for (int i = 0; i < r.tries.length; i++) {
         double x = i % LightTries.ALONG * wide;
         double z = i / LightTries.ALONG * wide;
         r.tries[i].at(hour, Settings.quality() + (close ? 4 : 0), overcast);
         if (x < VIEW[1] && x + wide > VIEW[0] && z < VIEW[3] && z + wide > VIEW[2]) {
            SEEN.put(r.tries[i], r);
         }
      }
   }

   private static boolean working(int side) {
      if (work == null || work.side() != side) {
         if (work != null) {
            work.close();
         }

         work = CardPicture.fine(side, 1);
         none |= work == null;
      }

      idle = 0;
      return work != null;
   }

   private static int[] box(Region r, LightTries.Band b) {
      int i = 0;
      while (r.tries[i] != b.part()) {
         i++;
      }

      int side = r.side / LightTries.ALONG;
      return new int[]{i % LightTries.ALONG * side, i / LightTries.ALONG * side + b.from(), side, b.to() - b.from()};
   }

   static void work() {
      long took = CLOCK.took();
      TRIES.took(took, timed);
      tourCard += took;
      tourTries = LightTries.MOST;
      for (LightTries.Part p : SEEN.keySet()) {
         tourTries = Math.min(tourTries, p.tries());
      }

      List<LightTries.Band> next = TRIES.next(List.copyOf(SEEN.keySet()));
      if (next.isEmpty()) {
         if (work != null && ++idle > IDLE) {
            work.close();
            work = null;
         }

         return;
      }

      boolean times = CLOCK.start();
      long pixels = 0L;
      for (LightTries.Band b : next) {
         Region r = SEEN.get(b.part());
         if (!working(r.side)) {
            break;
         }

         int[] box = box(r, b);
         int how = b.number() | b.tries() + 1 << 12 | Settings.quality() << 19;
         Gfx.trace(r.light, work, r.light, r.land, r.heights, r.numbers, box, r.from, r.even, how, r.tall);
         pixels += (long)box[2] * box[3];
      }

      if (times) {
         CLOCK.stop();
         timed = pixels;
      }

      tourPixels += pixels;
   }

   static void closed() {
      SEEN.clear();
      if (work != null) {
         work.close();
         work = null;
      }
   }
}
