package dev.chunkatlas.engine;

import java.util.Arrays;

public final class WaterSheet {
   public static final int WET = 1 << 15;
   public static final int SUN = 1 << 8;
   public static final int FALL = 1 << 9;
   public static final int COVERED = 1 << 14;

   public int[] bed = new int[0];
   public short[] water = new short[0];
   public int[] motion;
   private boolean moving;
   public boolean any;

   static WaterSheet moving() {
      WaterSheet s = new WaterSheet();
      s.moving = true;
      return s;
   }

   void nothing(int pixels) {
      if (!this.moving) {
         this.start(pixels);
      }

      this.motion = null;
      this.any = false;
   }

   void move(int i, int pixels, int mask) {
      if (!this.any) {
         this.motion = new int[pixels];
         this.any = true;
      }

      this.motion[i] = mask;
   }

   boolean isMoving() {
      return this.moving;
   }

   void start(int pixels) {
      if (this.moving) {
         this.motion = null;
      } else if (this.bed.length != pixels) {
         this.bed = new int[pixels];
         this.water = new short[pixels];
      } else if (this.any) {
         Arrays.fill(this.bed, 0);
         Arrays.fill(this.water, (short)0);
      }

      this.any = false;
   }
}
