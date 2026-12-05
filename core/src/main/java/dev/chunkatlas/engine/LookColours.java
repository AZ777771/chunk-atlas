package dev.chunkatlas.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class LookColours {
   public static final int NONE = -1;
   private static final int CLOUDS = Integer.MIN_VALUE;
   private static final int USUAL_FOG = 0xC0D8FF;
   private static final int CLOSED_FOG = 0x302821;
   private static final int USUAL_SKY = 0x78A7FF;
   private static final int USUAL_WATER_FOG = 0x050533;
   private static final int USUAL_AMBIENT = 0x808080;
   private static final double[] USUAL_HUE = hue(USUAL_SKY);

   public record Dimension(
      int fog, int sky, int waterFog, int ambient, int skyLight, double fogEnd, boolean hasSkyLight, boolean ownSkybox, int lowest, int sea, double clouds
   ) {
   }

   public record Biome(int fog, int sky, int waterFog) {
   }

   private final int fog;
   private final int sky;
   private final int waterFog;
   private final double[] closed;
   private final double fogEnd;
   final boolean open;
   final int glow;
   final int hazeTop;
   final int hazeDeep;
   final double clouds;
   private final int[] biomes;
   private final long id;
   private final Dimension dimension;
   private final Map<Integer, Biome> given;

   public LookColours(Dimension d, Map<Integer, Biome> biomes) {
      this.open = d.hasSkyLight && !d.ownSkybox;
      boolean shut = !d.hasSkyLight && !d.ownSkybox;
      this.fog = d.fog != NONE && !(shut && d.fog == USUAL_FOG) ? d.fog : !d.hasSkyLight && d.ambient != NONE ? d.ambient : shut ? CLOSED_FOG : USUAL_FOG;
      this.sky = d.sky == NONE ? USUAL_SKY : d.sky;
      this.waterFog = d.waterFog == NONE ? USUAL_WATER_FOG : d.waterFog;
      this.glow = d.ownSkybox ? d.skyLight : NONE;
      this.clouds = d.clouds;
      this.closed = hue(this.glow != NONE ? this.glow : d.ambient != NONE ? d.ambient : USUAL_AMBIENT);
      this.fogEnd = d.fogEnd;
      boolean sea = d.sea > d.lowest;
      this.hazeTop = sea ? d.sea + 46 : d.lowest + 70;
      this.hazeDeep = sea ? 46 : 56;
      int most = -1;
      for (int b : biomes.keySet()) {
         most = Math.max(most, b);
      }

      this.biomes = new int[(most + 1) * 3];
      Arrays.fill(this.biomes, NONE);
      biomes.forEach((b, c) -> {
         if (b >= 0) {
            this.biomes[b * 3] = c.fog;
            this.biomes[b * 3 + 1] = c.sky;
            this.biomes[b * 3 + 2] = c.waterFog;
         }
      });
      this.id = this.name();
      this.dimension = d;
      this.given = Map.copyOf(biomes);
   }

   boolean ownSkybox() {
      return this.dimension.ownSkybox;
   }

   int sea() {
      return this.dimension.sea > this.dimension.lowest ? this.dimension.sea : Integer.MIN_VALUE;
   }

   byte[] write() {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(4096);
      try (DataOutputStream out = new DataOutputStream(bytes)) {
         Dimension d = this.dimension;
         out.writeInt(CLOUDS);
         out.writeDouble(d.clouds);
         for (int v : new int[]{d.fog, d.sky, d.waterFog, d.ambient, d.skyLight, d.lowest, d.sea}) {
            out.writeInt(v);
         }

         out.writeDouble(d.fogEnd);
         out.writeBoolean(d.hasSkyLight);
         out.writeBoolean(d.ownSkybox);
         for (Map.Entry<Integer, Biome> e : this.given.entrySet()) {
            String name = BiomeIndex.name(e.getKey());
            if (name != null) {
               out.writeUTF(name);
               out.writeInt(e.getValue().fog);
               out.writeInt(e.getValue().sky);
               out.writeInt(e.getValue().waterFog);
            }
         }
      } catch (IOException e) {
         throw new IllegalStateException(e);
      }

      return bytes.toByteArray();
   }

   static LookColours read(byte[] from) {
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(from))) {
         int[] v = new int[7];
         v[0] = in.readInt();
         double clouds = v[0] == CLOUDS ? in.readDouble() : CloudSky.HEIGHT;
         v[0] = v[0] == CLOUDS ? in.readInt() : v[0];
         for (int i = 1; i < v.length; i++) {
            v[i] = in.readInt();
         }

         Dimension d = new Dimension(v[0], v[1], v[2], v[3], v[4], in.readDouble(), in.readBoolean(), in.readBoolean(), v[5], v[6], clouds);
         Map<Integer, Biome> biomes = new HashMap<>();
         while (in.available() > 0) {
            int n = BiomeIndex.of(in.readUTF());
            biomes.put(n, new Biome(in.readInt(), in.readInt(), in.readInt()));
         }

         return new LookColours(d, biomes);
      } catch (IOException e) {
         return null;
      }
   }

   public long id() {
      return this.id;
   }

   private long name() {
      long h = 17L;
      for (long v : new long[]{
         this.fog, this.sky, this.waterFog, this.glow, Arrays.hashCode(this.closed), Double.doubleToLongBits(this.fogEnd), this.open ? 1L : 0L, this.hazeTop, this.hazeDeep
      }) {
         h = WorldMap.mix(h, v);
      }

      TreeMap<String, long[]> own = new TreeMap<>();
      for (int b = 0; b < this.biomes.length / 3; b++) {
         String name = BiomeIndex.name(b);
         int[] c = {this.of(b, 0, this.fog), this.of(b, 1, this.sky), this.of(b, 2, this.waterFog)};
         if (name != null && (c[0] != this.fog || c[1] != this.sky || c[2] != this.waterFog)) {
            own.put(name, new long[]{WorldMap.hash(name), c[0], c[1], c[2]});
         }
      }

      for (long[] biome : own.values()) {
         for (long v : biome) {
            h = WorldMap.mix(h, v);
         }
      }

      return h;
   }

   private int of(int biome, int what, int dimension) {
      int i = biome * 3 + what;
      return biome < 0 || i >= this.biomes.length || this.biomes[i] == NONE ? dimension : this.biomes[i];
   }

   public int fog() {
      return this.fog;
   }

   int fog(int biome) {
      return this.of(biome, 0, this.fog);
   }

   int waterFog(int biome) {
      return this.of(biome, 2, this.waterFog);
   }

   double haze(Style s, int biome) {
      double haze = this.fogEnd > 0.0 ? Math.min(s.get(Style.HAZE_MOST), s.get(Style.HAZE_NEAR) / this.fogEnd)
         : !this.open ? s.get(Style.HAZE_MOST) : s.get(this.fog(biome) == USUAL_FOG ? Style.HAZE_USUAL : Style.HAZE_OWN);
      return haze * s.get(Style.HAZE);
   }

   double[] shade(Style s, int biome) {
      double[] hue = hue(this.of(biome, 1, this.sky));
      if (!this.open) {
         double[] fog = hue(this.fog(biome));
         for (int k = 0; k < 3; k++) {
            hue[k] = 1.0 + (this.glow != NONE ? (this.closed[k] - 1.0) * s.get(Style.SKYBOX_TINT)
               : ((fog[k] + this.closed[k]) * 0.5 - 1.0) * s.get(Style.AMBIENT_TINT));
         }
      }

      double before = 0.0;
      double after = 0.0;
      for (int k = 0; k < 3; k++) {
         double weight = (k == 0 ? 0.299 : k == 1 ? 0.587 : 0.114) * (1 + (s.rgb(Style.SHADE_COLOUR) >> 16 - k * 8 & 255));
         hue[k] = Math.max(0.45, Math.min(1.9, hue[k] / USUAL_HUE[k]));
         before += weight;
         after += weight * hue[k];
      }

      for (int k = 0; k < 3; k++) {
         hue[k] = Math.pow(hue[k] * before / after, s.get(Style.LIGHT_TINT));
      }

      return hue;
   }

   private static double[] hue(int c) {
      double r = (c >> 16 & 255) + 6;
      double g = (c >> 8 & 255) + 6;
      double b = (c & 255) + 6;
      double mean = (r + g + b) / 3.0;
      return new double[]{r / mean, g / mean, b / mean};
   }
}
