package dev.chunkatlas.engine;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

public final class PainterLab {
   private static final int DETAILED = TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS;

   private record Region(Surface surface, Sides sides) {
   }

   private final Path folder;
   private final BlockColours colours;
   private final Map<Long, Region> regions = new HashMap<>();

   private boolean cave;
   private LookColours look;

   private PainterLab(Path folder, BlockColours colours) {
      this.folder = folder;
      this.colours = colours;
   }

   public static void main(String[] a) throws IOException {
      PainterLab lab = new PainterLab(Path.of(a[1]), colours(Path.of(a[0])));
      String[] rest = Arrays.copyOfRange(a, 3, a.length);
      for (String s : rest) {
         lab.cave |= s.equals("cave");
         lab.look = s.startsWith("look=") ? LabLook.read(s.substring(5)) : lab.look;
      }

      switch (a[2]) {
         case "picture" -> lab.picture(rest);
         case "motion" -> lab.motion(rest);
         case "times" -> lab.times(rest);
         case "masks" -> lab.masks(rest);
         case "same" -> lab.same(Integer.parseInt(rest[0]), Integer.parseInt(rest[1]));
         case "read" -> lab.reading(Integer.parseInt(rest[0]), Integer.parseInt(rest[1]));
         default -> throw new IllegalArgumentException(a[2]);
      }
   }

   private static BlockColours colours(Path file) throws IOException {
      Map<String, Long> looks = new HashMap<>();
      Map<String, Integer> tints = new HashMap<>();
      for (String line : Files.readAllLines(file)) {
         String[] p = line.split(" ");
         if (p[0].equals("L")) {
            boolean leaves = p[1].endsWith("leaves") || p[1].endsWith("wart_block") || p[1].endsWith("azalea");
            looks.put(p[1], Long.parseLong(p[2]) | (leaves ? Look.LEAVES : 0L));
         } else {
            tints.put(p[1] + "#" + p[2], Integer.parseInt(p[3]));
         }
      }

      Map<String, String> renamed = Map.of("minecraft:grass", "minecraft:short_grass", "minecraft:grass_path", "minecraft:dirt_path", "minecraft:chain",
         "minecraft:iron_chain");
      return new BlockColours() {
         @Override
         public int colour(String name) {
            return BlockColours.builtIn().colour(name);
         }

         @Override
         public String id() {
            return "lab";
         }

         @Override
         public long look(String name) {
            Long l = looks.get(renamed.getOrDefault(name, name));
            return l == null ? BlockColours.super.look(name) : l;
         }

         @Override
         public int tint(String biome, int kind) {
            Integer c = tints.get(biome + "#" + kind);
            return c == null ? BlockColours.defaultTint(kind) : c;
         }
      };
   }

   private List<Map<String, Object>> chunks(int rx, int rz) throws IOException {
      List<Map<String, Object>> out = new ArrayList<>();
      Path p = this.folder.resolve("r." + rx + "." + rz + ".mca");
      if (!Files.exists(p)) {
         return null;
      }

      try (RegionFile file = RegionFile.open(p)) {
         for (int i = 0; i < 1024; i++) {
            RegionFile.Chunk c = file.header().present(i) ? file.chunk(i) : null;
            out.add(c == null || !c.ok() ? null : Nbt.read(c.data(), ChunkDecoder.SKIP_BUT_BIOMES_AND_LIGHT, ChunkDecoder.COUNT));
         }
      }

      return out;
   }

   private Region decode(List<Map<String, Object>> chunks, ChunkDecoder decoder, Surface s, Sides sides) {
      short[][] open = new short[32][];
      short[] height = new short[256];
      byte[] depth = new byte[256];
      for (int i = 1023; i >= 0; i--) {
         int cx = i & 31;
         decoder.openSouth = open[cx];
         open[cx] = null;
         Map<String, Object> root = chunks.get(i);
         if (root == null) {
            continue;
         }

         ChunkDecoder.Facts f = ChunkDecoder.facts(root);
         if (!f.fullyGenerated()) {
            continue;
         }

         if (!decoder.decode(root, f)) {
            if (decoder.withSides) {
               sides.put(cx, i >> 5, decoder.sides());
               open[cx] = decoder.openNorth.clone();
            }

            continue;
         }

         for (int k = 0; k < 256; k++) {
            height[k] = (short)decoder.height[k];
            depth[k] = (byte)decoder.water[k];
         }

         s.putChunk(cx * 16, (i >> 5) * 16, decoder.top, decoder.cover, height, depth, decoder.biome, decoder.light);
         if (decoder.withSides) {
            sides.put(cx, i >> 5, decoder.sides());
            open[cx] = decoder.openNorth.clone();
         }
      }

      return new Region(s, sides);
   }

   private Region region(int rx, int rz) {
      return this.regions.computeIfAbsent((long)rx << 32 | rz & 0xFFFFFFFFL, k -> {
         try {
            List<Map<String, Object>> chunks = this.chunks(rx, rz);
            ChunkDecoder d = new ChunkDecoder(this.colours);
            d.night = true;
            d.withSides = true;
            if (this.cave && chunks != null) {
               chunks.stream().filter(c -> c != null).forEach(LabRoof::takeOff);
            }

            return chunks == null ? new Region(null, null) : this.decode(chunks, d, new Surface(512), new Sides(512));
         } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
         }
      });
   }

   private void fill(Land land, int[] around, boolean sides) {
      land.start(around);
      for (int rz = around[1] >> 9; rz <= around[1] + around[3] - 1 >> 9; rz++) {
         for (int rx = around[0] >> 9; rx <= around[0] + around[2] - 1 >> 9; rx++) {
            Region r = this.region(rx, rz);
            if (r.surface() != null) {
               land.put(r.surface(), sides ? r.sides() : null, rx * 512, rz * 512);
            }
         }
      }
   }

   private static Style style(String name, String[] a, int from) throws IOException {
      boolean flat = name.endsWith("-2d");
      String plain = flat ? name.substring(0, name.length() - 3) : name;
      Style s = plain.endsWith(".json") ? Style.read(Files.readString(Path.of(plain))) : Style.shipped(plain);
      s = flat ? s.flat() : s;
      for (int i = from; i < a.length; i++) {
         String[] p = a[i].split("=");
         for (Style.Key k : Style.keys()) {
            if (p.length == 2 && k.name.equals(p[0])) {
               s = s.with(k, k.colour ? Integer.parseInt(p[1].substring(1), 16) : Double.parseDouble(p[1]));
            }
         }
      }

      return s;
   }

   private void picture(String[] a) throws IOException {
      Path out = Path.of(a[0]);
      Style style = style(a[1], a, 7);
      int cx = Integer.parseInt(a[2]);
      int cz = Integer.parseInt(a[3]);
      double scale = Double.parseDouble(a[4]);
      int pixels = Math.max(1, (int)scale);
      int step = scale < 1.0 ? (int)Math.round(1.0 / scale) : 1;
      int wide = Integer.parseInt(a[5]);
      int tall = Integer.parseInt(a[6]);
      boolean sides = !Arrays.asList(a).contains("nosides");
      int x0 = (int)(cx * scale) - wide / 2;
      int z0 = (int)(cz * scale) - tall / 2;
      int side = 256;
      int size = side * pixels / step;
      BufferedImage image = new BufferedImage(wide, tall, BufferedImage.TYPE_INT_RGB);
      for (int i = 0; i < wide * tall; i++) {
         image.setRGB(i % wide, i / wide, 0xDEC9A6);
      }

      Painter painter = new Painter();
      Land land = new Land();
      int[] part = new int[size * size];
      Shader.Options options = TileRenderer.options(DETAILED, 1, this.colours);
      for (int tz = Math.floorDiv(z0, size); tz <= Math.floorDiv(z0 + tall - 1, size); tz++) {
         for (int tx = Math.floorDiv(x0, size); tx <= Math.floorDiv(x0 + wide - 1, size); tx++) {
            this.fill(land, Painter.around(style, tx * side, tz * side, side), sides);
            painter.paint(land, tx * side, tz * side, side, pixels, step, style, options, this.look, part, null);
            for (int i = 0; i < part.length; i++) {
               int px = tx * size + i % size - x0;
               int pz = tz * size + i / size - z0;
               if (part[i] != 0 && px >= 0 && pz >= 0 && px < wide && pz < tall) {
                  image.setRGB(px, pz, part[i] & 0xFFFFFF);
               }
            }
         }
      }

      Files.createDirectories(out.toAbsolutePath().getParent());
      ImageIO.write(image, "png", out.toFile());
   }

   private void motion(String[] a) throws IOException {
      Style style = style(a[1], a, 7);
      int wide = Integer.parseInt(a[4]);
      int tall = Integer.parseInt(a[5]);
      int x0 = Integer.parseInt(a[2]) * 2 - wide / 2;
      int z0 = Integer.parseInt(a[3]) * 2 - tall / 2;
      Shader.Options options = TileRenderer.options(DETAILED, 1, this.colours);
      WaterShader shader;
      try {
         shader = WaterShader.read();
      } catch (ReflectiveOperationException e) {
         throw new IOException(e);
      }

      Map<Long, int[][]> made = new HashMap<>();
      for (int rz = z0 >> 10; rz <= z0 + tall - 1 >> 10; rz++) {
         for (int rx = x0 >> 10; rx <= x0 + wide - 1 >> 10; rx++) {
            Land land = new Land();
            this.fill(land, Painter.around(style, rx * 512, rz * 512, 512, true), true);
            int[] out = new int[1024 * 1024];
            WaterSheet sheet = WaterSheet.moving();
            new Painter().paint(land, rx * 512, rz * 512, 512, 2, 1, style, options, this.look, out, sheet);
            made.put((long)rx << 32 | rz & 0xFFFFFFFFL, new int[][]{out, sheet.any ? sheet.motion : null});
         }
      }

      int[] patterns = Motion.patterns(style);
      Files.createDirectories(Path.of(a[0]));
      String[] ends = a[6].split("-");
      int[] steps = a[6].contains("-") ? java.util.stream.IntStream.rangeClosed(Integer.parseInt(ends[0]), Integer.parseInt(ends[1])).toArray()
         : Arrays.stream(a[6].split(",")).mapToInt(Integer::parseInt).toArray();
      for (int step : steps) {
         BufferedImage image = new BufferedImage(wide, tall, BufferedImage.TYPE_INT_RGB);
         for (Map.Entry<Long, int[][]> e : made.entrySet()) {
            int rx = (int)(e.getKey() >> 32);
            int rz = e.getKey().intValue();
            int[] now = e.getValue()[0].clone();
            if (step >= 0 && e.getValue()[1] != null) {
               shader.draw(e.getValue()[0], e.getValue()[1], patterns, 1024, Motion.place(rx, rz), step, (float)style.get(Style.MOTION_WATER), now);
            }

            for (int i = 0; i < now.length; i++) {
               int px = rx * 1024 + i % 1024 - x0;
               int pz = rz * 1024 + i / 1024 - z0;
               if (px >= 0 && pz >= 0 && px < wide && pz < tall) {
                  image.setRGB(px, pz, now[i] & 0xFFFFFF);
               }
            }
         }

         ImageIO.write(image, "png", Path.of(a[0], String.format("%03d.png", step)).toFile());
      }
   }

   private static double median(double[] v) {
      double[] s = v.clone();
      Arrays.sort(s);
      return (s[(s.length - 1) / 2] + s[s.length / 2]) / 2.0;
   }

   private void times(String[] a) throws IOException {
      Style style = style(a[0], a, 3);
      int x = Integer.parseInt(a[1]) * 512;
      int z = Integer.parseInt(a[2]) * 512;
      Shader.Options options = TileRenderer.options(DETAILED, 1, this.colours);
      Painter painter = new Painter();
      painter.times = new long[4];
      Land land = new Land();
      int[] around = Painter.around(style, x, z, 512);
      for (int pixels = 2; pixels >= 1; pixels--) {
         int[] out = new int[512 * 512 * pixels * pixels];
         double[][] ms = new double[6][30];
         for (int round = -40; round < 30; round++) {
            long t0 = now();
            this.fill(land, around, true);
            long t1 = now();
            painter.paint(land, x, z, 512, pixels, 1, style, options, this.look, out, null);
            long t2 = now();
            if (round >= 0) {
               ms[0][round] = (t1 - t0) / 1e6;
               ms[1][round] = painter.times[0] / 1e6;
               ms[2][round] = painter.times[1] / 1e6;
               ms[3][round] = painter.times[2] / 1e6;
               ms[4][round] = painter.times[3] / 1e6;
               ms[5][round] = (t2 - t0) / 1e6;
            }
         }

         System.out.printf("%s %s,%s %d px: land %.1f, light %.1f, tops %.1f, walk %.1f, water and ink %.1f, all %.1f ms, least %.1f%n", a[0], a[1], a[2], pixels,
            median(ms[0]), median(ms[1]), median(ms[2]), median(ms[3]), median(ms[4]), median(ms[5]), Arrays.stream(ms[5]).min().getAsDouble());
      }
   }

   private void masks(String[] a) throws IOException {
      Style style = style(a[0], a, 3);
      int x = Integer.parseInt(a[1]) * 512;
      int z = Integer.parseInt(a[2]) * 512;
      Shader.Options options = TileRenderer.options(DETAILED, 1, this.colours);
      Painter painter = new Painter();
      Land land = new Land();
      int[][] around = {Painter.around(style, x, z, 512), Painter.around(style, x, z, 512, true)};
      for (int pixels = 2; pixels >= 1; pixels--) {
         int[] out = new int[512 * 512 * pixels * pixels];
         double[][] ms = new double[5][40];
         int size = 0;
         for (int round = -30; round < 40; round++) {
            int[] motion = null;
            for (int turn = 0; turn < 2; turn++) {
               int with = turn ^ round & 1;
               WaterSheet sheet = with == 1 ? WaterSheet.moving() : null;
               long t0 = now();
               this.fill(land, around[with], true);
               long t1 = now();
               painter.paint(land, x, z, 512, pixels, 1, style, options, this.look, out, sheet);
               long t2 = now();
               motion = sheet != null && sheet.any ? sheet.motion : motion;
               ms[with][Math.max(0, round)] = (t1 - t0) / 1e6;
               ms[2 + with][Math.max(0, round)] = (t2 - t1) / 1e6;
            }

            if (motion != null) {
               Path folder = Files.createTempDirectory("masks");
               TileCache cache = new TileCache(folder, folder);
               cache.storeMask("d", 0, 0, 1L, "id", 1 - pixels, motion);
               try (java.util.stream.Stream<Path> files = Files.walk(folder)) {
                  size = (int)files.filter(Files::isRegularFile).mapToLong(f -> f.toFile().length()).sum();
               }

               long t0 = now();
               TileCache.Mask back = cache.loadMask("d", 0, 0, 1L, "id", 1 - pixels);
               ms[4][Math.max(0, round)] = (now() - t0) / 1e6;
               if (!Arrays.equals(back.motion(), motion)) {
                  throw new IOException("not what was stored");
               }
            }
         }

         System.out.printf("%s %s,%s %d px: land %.1f and %.1f, painting without mask %.1f, with %.1f ms; stored %d KB, read in %.1f ms%n", a[0], a[1], a[2], pixels,
            median(ms[0]), median(ms[1]), median(ms[2]), median(ms[3]), size >> 10, median(ms[4]));
      }
   }

   private static long now() {
      return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
   }

   private static int[] paint(Land land, int rx, int rz, int pixels, Style style, Shader.Options options) {
      int[] out = new int[512 * 512 * pixels * pixels];
      new Painter().paint(land, rx * 512, rz * 512, 512, pixels, 1, style, options, out, null);
      return out;
   }

   private void same(int rx, int rz) {
      Style style = Style.shipped("classic").flat();
      Shader.Options options = TileRenderer.options(DETAILED, 1, this.colours);
      Land land = new Land();
      int[] around = Painter.around(style, rx * 512, rz * 512, 512);
      this.fill(land, around, true);
      int[] ours = paint(land, rx, rz, 1, style, options);
      int[] twice = paint(land, rx, rz, 2, style, options);
      Surface s = new Surface(520);
      for (int dz = -1; dz <= 1; dz++) {
         for (int dx = -1; dx <= 1; dx++) {
            Surface r = this.region(rx + dx, rz + dz).surface();
            for (int i = 0; r != null && i < 520 * 520; i++) {
               int x = i % 520 - 4 - dx * 512;
               int z = i / 520 - 4 - dz * 512;
               if (x >= 0 && z >= 0 && x < 512 && z < 512) {
                  int j = z * 512 + x;
                  s.top[i] = r.top[j];
                  s.cover[i] = r.cover[j];
                  s.height[i] = r.height[j];
                  s.depth[i] = r.depth[j];
                  s.biome[i] = r.biome[j];
                  s.light[i] = r.light[j];
               }
            }
         }
      }

      int[] today = Shader.shade(s, 4, options, new int[512 * 512]);
      int[] alone = Shader.shade(this.region(rx, rz).surface(), 0, options, new int[512 * 512]);
      int other = 0;
      int otherTwice = 0;
      int edge = 0;
      int drawn = 0;
      for (int i = 0; i < today.length; i++) {
         drawn += today[i] != 0 ? 1 : 0;
         other += ours[i] != today[i] ? 1 : 0;
         edge += ours[i] != alone[i] ? 1 : 0;
         for (int k = 0; k < 4; k++) {
            otherTwice += twice[(i / 512 * 2 + (k >> 1)) * 1024 + i % 512 * 2 + (k & 1)] != today[i] ? 1 : 0;
         }
      }

      System.out.printf("region %d,%d: %d columns drawn; different from Shader.shade: %d of %d pixels at 1 px, %d of %d at 2 px; from Shader.shade without neighbours: %d%n",
         rx, rz, drawn, other, today.length, otherTwice, twice.length, edge);
   }

   private void reading(int rx, int rz) throws IOException {
      List<Map<String, Object>> chunks = this.chunks(rx, rz);
      ChunkDecoder plain = new ChunkDecoder(this.colours);
      ChunkDecoder with = new ChunkDecoder(this.colours);
      with.withSides = true;
      double[][] ms = new double[2][30];
      Surface s = new Surface(512);
      Sides sides = new Sides(512);
      for (int round = -30; round < 30; round++) {
         for (int k = 0; k < 2; k++) {
            long t = now();
            this.decode(chunks, k == 0 ? plain : with, s, sides);
            if (round >= 0) {
               ms[k][round] = (now() - t) / 1e6;
            }
         }
      }

      System.out.printf("region %d,%d: decoding %.1f ms, with sides %.1f ms; sides %d bytes (surface %d)%n", rx, rz, median(ms[0]), median(ms[1]), sides.bytes(),
         512 * 512 * 14);
   }
}
