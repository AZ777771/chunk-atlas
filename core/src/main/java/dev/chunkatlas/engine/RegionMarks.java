package dev.chunkatlas.engine;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

final class RegionMarks {
   final long size;
   final long modified;
   final int[] file;
   final long[] like;
   final int[] above;
   final int[] walls;
   final short[] open;
   short[] west;
   final RegionFacts facts;
   int bad;
   volatile RegionMarks.Mobs mobs;
   volatile boolean kept;

   record Mobs(long key, int[] file, short[] many) {
   }

   RegionMarks(long size, long modified, int[] file, long[] like, int[] above, int[] walls, short[] open, RegionFacts facts) {
      this.size = size;
      this.modified = modified;
      this.file = file;
      this.like = like;
      this.above = above;
      this.walls = walls;
      this.open = open;
      this.facts = facts;
   }

   RegionMarks(long size, long modified) {
      this(size, modified, new int[1024], new long[1024], new int[1024], new int[1024], new short[1024 * 16], new RegionFacts());
   }

   RegionMarks next(long size, long modified) {
      RegionMarks m = new RegionMarks(size, modified, this.file.clone(), this.like.clone(), this.above.clone(), this.walls.clone(), this.open.clone(),
         this.facts.copy());
      m.mobs = this.mobs;
      m.west = this.west == null ? null : this.west.clone();
      return m;
   }

   short[] openOf(int i) {
      return this.facts.state[i] == RegionFacts.FULL ? Arrays.copyOfRange(this.open, i * 16, i * 16 + 16) : null;
   }

   short[] westOf(int i) {
      return this.facts.state[i] == RegionFacts.FULL ? Arrays.copyOfRange(this.west, i * 16, i * 16 + 16) : null;
   }

   static int above(PackedChunk land) {
      return land == null ? 0 : (int)land.hash();
   }

   static int walls(Sides.Chunk sides) {
      if (sides == null) {
         return 0;
      }

      long h = 5L;
      int run = Sides.runsSouthOf(sides, 14);
      for (int z = 14; z >= 0; z--) {
         for (int x = 0; x < 16; x++) {
            int many = sides.count[z * 16 + x] & 255;
            h = WorldMap.mix(h, many);
            for (int end = run + many; run < end; run++) {
               int colour = sides.runs[run] & 255;
               h = WorldMap.mix(h, (long)(sides.runs[run] >> 8 & 255) << 32 | (colour > Sides.MOST ? colour : sides.palette[colour]) & 0xFFFFFFFFL);
            }
         }
      }

      return (int)h;
   }

   static final long UNREADABLE = 1L;
   private static final int TOP = 32;
   private static final int FLOOR = 42;
   private static final long WET = 1L << 52;
   private static final long THERE = 1L << 53;
   private static final long MIXED = 1L << 54;

   static long like(PackedChunk land, Surface s, Sides.Chunk sides) {
      long h = WorldMap.mix(land == null ? 3L : land.hash(), sides == null ? 4L : sides.hash());
      int top = Land.LOWEST;
      int floor = land == null ? Land.LOWEST : Land.HIGHEST;
      boolean wet = sides != null && sides.over != null;
      int end = 0;
      for (int z = 15; z >= 0 && land != null; z--) {
         for (int x = 0; x < 16; x++) {
            int i = z * 16 + x;
            int run = end;
            end += sides == null ? 0 : sides.count[i] & 255;
            if (!s.drawn(i)) {
               floor = Land.LOWEST;
               continue;
            }

            int deep = s.depth[i] & 255;
            int height = Math.max(Land.LOWEST + 1, Math.min(Land.HIGHEST, s.height[i] + 1));
            int ground = Math.max(Land.LOWEST, deep == 255 ? height - Painter.DEEP : height - deep);
            top = Math.max(top, height);
            wet |= deep != 0;
            floor = Math.min(floor, sides == null && (s.top[i] & Surface.LEAVES) != 0 ? Land.LOWEST : end > run ? Daylight.stands(sides, run, end, ground) : ground);
         }
      }

      if (sides != null && sides.roof) {
         top = Land.HIGHEST;
      }

      return h & 0xFFFFFFFFL | (long)(top - Land.LOWEST) << TOP | (long)(Math.max(Land.LOWEST, floor) - Land.LOWEST) << FLOOR | (wet ? WET : 0L) | THERE;
   }

   static long mixed(long a, long b) {
      int floor = Math.min(a == 0L ? Land.HIGHEST : floor(a), b == 0L ? Land.HIGHEST : floor(b));
      return (a ^ b) & 0xFFFFFFFFL | (long)(Math.max(top(a), top(b)) - Land.LOWEST) << TOP | (long)(floor - Land.LOWEST) << FLOOR | (a | b) & WET | THERE | MIXED;
   }

   static boolean mixed(long like) {
      return (like & MIXED) != 0L;
   }

   static int top(long like) {
      return (int)(like >>> TOP & 1023) + Land.LOWEST;
   }

   static int floor(long like) {
      return (int)(like >>> FLOOR & 1023) + Land.LOWEST;
   }

   static boolean wet(long like) {
      return (like & WET) != 0L;
   }

   void write(DataOutputStream out) throws IOException {
      out.writeLong(this.size);
      out.writeLong(this.modified);
      out.writeInt(this.bad);
      for (int i = 0; i < 1024; i++) {
         out.writeInt(this.file[i]);
      }

      for (int i = 0; i < 1024; i++) {
         out.writeLong(this.like[i]);
      }

      for (int i = 0; i < 1024; i++) {
         out.writeInt(this.above[i]);
         out.writeInt(this.walls[i]);
      }

      for (int i = 0; i < this.open.length; i++) {
         out.writeShort(this.open[i] - (i == 0 ? 0 : this.open[i - 1]));
      }

      RegionMarks.Mobs m = this.mobs;
      out.writeBoolean(m != null);
      if (m != null) {
         out.writeLong(m.key());
         for (int i = 0; i < 1024; i++) {
            out.writeInt(m.file()[i]);
            out.writeShort(m.many()[i]);
         }
      }

      this.facts.write(out);
   }

   static RegionMarks read(DataInputStream in) throws IOException {
      long size = in.readLong();
      long modified = in.readLong();
      int bad = in.readInt();
      int[] file = new int[1024];
      for (int i = 0; i < 1024; i++) {
         file[i] = in.readInt();
      }

      long[] like = new long[1024];
      for (int i = 0; i < 1024; i++) {
         like[i] = in.readLong();
      }

      int[] above = new int[1024];
      int[] walls = new int[1024];
      for (int i = 0; i < 1024; i++) {
         above[i] = in.readInt();
         walls[i] = in.readInt();
      }

      short[] open = new short[1024 * 16];
      for (int i = 0; i < open.length; i++) {
         open[i] = (short)(in.readShort() + (i == 0 ? 0 : open[i - 1]));
      }

      RegionMarks.Mobs mobs = null;
      if (in.readBoolean()) {
         long key = in.readLong();
         int[] of = new int[1024];
         short[] many = new short[1024];
         for (int i = 0; i < 1024; i++) {
            of[i] = in.readInt();
            many[i] = in.readShort();
         }

         mobs = new RegionMarks.Mobs(key, of, many);
      }

      RegionMarks m = new RegionMarks(size, modified, file, like, above, walls, open, RegionFacts.read(in));
      m.bad = bad;
      m.mobs = mobs;
      m.kept = true;
      return m;
   }

   static final long BYTES = 80_000L;
}
