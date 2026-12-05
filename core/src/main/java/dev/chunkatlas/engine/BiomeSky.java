package dev.chunkatlas.engine;

import java.util.Map;
import java.util.Random;

public final class BiomeSky {
   public record Biome(boolean falls, float temperature, boolean patches, int floating, double much, double fireflies) {
   }

   private static final Biome NOTHING = new Biome(false, 0.5F, false, 0, 0.0, 0.0);
   public static final int EACH = 3;
   private static final int LINES = 1023;

   private final LookColours look;
   private final int sea;
   private final Map<Integer, Biome> biomes;

   public BiomeSky(LookColours look, int sea, Map<Integer, Biome> biomes) {
      this.look = look;
      this.sea = sea;
      this.biomes = Map.copyOf(biomes);
   }

   public Biome biome(int number) {
      return this.biomes.getOrDefault(number, NOTHING);
   }

   public boolean open() {
      return this.look.open;
   }

   public boolean ownSky() {
      return this.look.glow != LookColours.NONE || this.look.ownSkybox();
   }

   public int low() {
      return this.look.sea();
   }

   public int falls(int biome, int x, int y, int z) {
      Biome b = this.biome(biome);
      return !b.falls() ? 0 : y >= SnowLine.of(b.temperature(), b.patches(), this.sea, x, z) ? 2 : 1;
   }

   public int kinds(int[] squares) {
      int out = 0;
      int before = -1;
      for (int s : squares) {
         out |= s >>> 16 != 0 ? 4 : 0;
         out |= (s & LiveLand.FIREFLIES) != 0 ? 8 : 0;
         int b = LiveLand.biome(s);
         if (b != before) {
            before = b;
            Biome biome = this.biome(LiveLand.biome(s));
            out |= (biome.falls() ? 1 : 0) | (biome.much() > 0.0 ? 2 : 0) | (biome.fireflies() > 0.0 ? 8 : 0);
         }
      }

      return out;
   }

   public int[] picture(int[] squares, int side, int rx, int rz) {
      int[] out = new int[squares.length * EACH];
      int of = 512 / side;
      byte[] fireflies = this.fireflies(squares, side, rx, rz);
      for (int i = 0; i < squares.length; i++) {
         this.put(out, i, squares[i], fireflies[i], rx * 512 + i % side * of + of / 2, rz * 512 + i / side * of + of / 2);
      }

      return out;
   }

   private void put(int[] out, int i, int square, int fireflies, int x, int z) {
      int number = LiveLand.biome(square);
      Biome b = this.biome(number);
      int line = 0;
      if (b.falls()) {
         int y = SnowLine.of(b.temperature(), b.patches(), this.sea, x, z);
         line = y == SnowLine.ALWAYS ? 1 : y == SnowLine.NEVER ? LINES : Math.max(1, Math.min(LINES, y - LiveLand.LOW));
      }

      out[i * EACH] = number < 0 ? 0 : 0xFF000000 | turned(this.look.fog(number));
      out[i * EACH + 1] = square >>> 16 | line << 16 | fireflies << 26;
      out[i * EACH + 2] = turned(b.floating()) | (int)Math.round(b.much() * 255.0) << 24;
   }

   public int[] chunk(int cx, int cz, Chunks squares) {
      byte[] fireflies = new byte[6 * 6];
      for (int k = 0; k < 9; k++) {
         int dx = k % 3 - 1;
         int dz = k / 3 - 1;
         int[] of = squares.of(cx + dx, cz + dz);
         for (int i = 0; of != null && i < 16; i++) {
            if ((of[i] & LiveLand.FIREFLIES) != 0) {
               round(fireflies, 6, dx * 4 + (i & 3) + 1, dz * 4 + (i >> 2) + 1, AT_BUSH, NEAR_BUSH);
            }
         }

         if (of != null) {
            Random r = chance(cx + dx, cz + dz);
            int z = r.nextInt(4);
            int x = r.nextInt(4);
            this.some(fireflies, 6, of[z * 4 + x], dx * 4 + x + 1, dz * 4 + z + 1, r);
         }
      }

      int[] own = squares.of(cx, cz);
      int[] out = new int[16 * EACH];
      for (int i = 0; own != null && i < 16; i++) {
         this.put(out, i, own[i], fireflies[((i >> 2) + 1) * 6 + (i & 3) + 1], cx * 16 + (i & 3) * 4 + 2, cz * 16 + (i >> 2) * 4 + 2);
      }

      return out;
   }

   public interface Chunks {
      int[] of(int cx, int cz);
   }

   private static final int AT_BUSH = 48;
   private static final int NEAR_BUSH = 26;

   byte[] fireflies(int[] squares, int side, int rx, int rz) {
      byte[] out = new byte[squares.length];
      for (int i = 0; i < squares.length; i++) {
         if ((squares[i] & LiveLand.FIREFLIES) != 0) {
            round(out, side, i % side, i / side, AT_BUSH, NEAR_BUSH);
         }
      }

      int chunk = side / 32;
      for (int i = 0; chunk > 0 && i < 32 * 32; i++) {
         int x = i % 32;
         int z = i / 32;
         Random r = chance(rx * 32L + x, rz * 32L + z);
         int at = (z * chunk + r.nextInt(chunk)) * side + x * chunk + r.nextInt(chunk);
         this.some(out, side, squares[at], at % side, at / side, r);
      }

      return out;
   }

   private static Random chance(long cx, long cz) {
      return new Random(cx * 341873128712L + cz * 132897987541L);
   }

   private void some(byte[] out, int side, int square, int x, int z, Random r) {
      double many = this.biome(LiveLand.biome(square)).fireflies();
      double h = r.nextDouble();
      if (h < many) {
         round(out, side, x, z, AT_BUSH, h < many * 0.25 ? AT_BUSH : NEAR_BUSH);
      }
   }

   private static void round(byte[] out, int side, int x, int z, int at, int near) {
      for (int i = 0; i < 9; i++) {
         int nx = x + i % 3 - 1;
         int nz = z + i / 3 - 1;
         if (nx >= 0 && nz >= 0 && nx < side && nz < side) {
            out[nz * side + nx] = (byte)Math.max(out[nz * side + nx], i == 4 ? at : near);
         }
      }
   }

   private static int turned(int rgb) {
      return rgb >> 16 & 255 | rgb & 0xFF00 | (rgb & 255) << 16;
   }
}
