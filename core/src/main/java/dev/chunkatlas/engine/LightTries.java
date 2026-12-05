package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.List;

public final class LightTries {
   public static final int MOST = 64;
   public static final int ALONG = 4;
   static final int STEP = 10;
   static final int JUMP = 2;
   private static final int ROWS = 8;
   public static final double SHARE = 6.0E6;
   private static final double UNKNOWN = 400.0;
   private static final double LEAST = 4.0;

   public static final class Part {
      private final int side;
      private int tries;
      private int all;
      private int row;
      private double hour;
      private int way;
      private int overcast;

      public Part(int side) {
         this.side = side;
      }

      public int tries() {
         return this.tries;
      }

      public void after(Part p) {
         this.tries = Math.min(STEP, p.tries);
         this.all = p.all;
         this.hour = p.hour;
         this.way = p.way;
         this.overcast = p.overcast;
      }

      public void at(double hour, int way, double clouds) {
         int overcast = (int)Math.rint(clouds * 8.0);
         double far = Math.abs(hour - this.hour);
         if (way != this.way || Math.min(far, 24.0 - far) > 0.3) {
            this.tries = Math.min(this.tries, JUMP);
         } else if (far > 0.0 || overcast != this.overcast) {
            this.tries = Math.min(this.tries, STEP);
         }

         this.hour = hour;
         this.way = way;
         this.overcast = overcast;
      }

      public boolean done() {
         return this.tries >= MOST;
      }
   }

   public record Band(Part part, int from, int to, int number, int tries) {
   }

   private double cost = UNKNOWN;

   public void took(long nanos, long pixels) {
      if (nanos > 0L && pixels > 0L) {
         double now = Math.max(LEAST, (double)nanos / pixels);
         this.cost = now > this.cost ? now : this.cost + (now - this.cost) * 0.2;
      }
   }

   public List<Band> next(List<Part> seen) {
      List<Band> out = new ArrayList<>();
      double left = SHARE / this.cost;
      while (true) {
         Part first = null;
         for (Part p : seen) {
            if (!p.done() && (first == null || p.tries < first.tries)) {
               first = p;
            }
         }

         int rows = first == null ? 0 : (int)Math.min(first.side - first.row, left / first.side);
         if (first == null || rows < Math.min(ROWS, first.side - first.row) && !out.isEmpty()) {
            return out;
         }

         rows = Math.max(rows, Math.min(ROWS, first.side - first.row));
         out.add(new Band(first, first.row, first.row + rows, first.all & 4095, first.tries));
         left -= (double)rows * first.side;
         first.row += rows;
         if (first.row == first.side) {
            first.row = 0;
            first.tries++;
            first.all++;
         }
      }
   }
}
