package dev.chunkatlas.engine;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import javax.tools.ToolProvider;

public abstract class WaterShader {
   public static final Path FILE = Path.of("../src/main/resources/assets/chunkatlas/shaders/include/water.glsl");

   public abstract int draw(int[] argb, int[] mask, int[] patterns, int size, int place, int step, float strength, int[] out);

   private static String java(String glsl) {
      String s = glsl.replace("const float", "static final float").replace("bool ", "boolean ");
      s = s.replace("float(", "(float)(").replace("int(", "(int)(");
      s = Pattern.compile("(?<![\\w.])(\\d+\\.\\d+)").matcher(s).replaceAll("$1F");
      s = Pattern.compile("^((?:int|float|boolean) \\w+)(;|\\()", Pattern.MULTILINE).matcher(s).replaceAll("static $1$2");
      return s;
   }

   static WaterShader read() throws IOException, ReflectiveOperationException {
      Path dir = Files.createTempDirectory("water-shader");
      Path source = dir.resolve("Made.java");
      Files.writeString(source, """
         public final class Made extends dev.chunkatlas.engine.WaterShader {
            static int[] picture, mask, patterns;
            static int side;
            static float sin(float v) { return (float)Math.sin(v); }
            static float exp(float v) { return (float)Math.exp(v); }
            static float sqrt(float v) { return (float)Math.sqrt(v); }
            static float floor(float v) { return (float)Math.floor(v); }
            static float fract(float v) { return v - (float)Math.floor(v); }
            static float abs(float v) { return Math.abs(v); }
            static float min(float a, float b) { return Math.min(a, b); }
            static float max(float a, float b) { return Math.max(a, b); }
            static float clamp(float v, float a, float b) { return Math.min(Math.max(v, a), b); }
            static float mix(float a, float b, float t) { return a * (1F - t) + b * t; }
            static int mask(int x, int y, int c) { return mask[y * side + x] >> c * 8 & 255; }
            static int pattern(int x, int y, int c) { return patterns[(y == 512 ? 512 : y & 511) * 512 + (x & 511)] >> c * 8 & 255; }
            static float picture(int x, int y, int c) { return (picture[y * side + x] >> 16 - c * 8 & 255) / 255F; }
            public int draw(int[] argb, int[] m, int[] p, int size, int place, int step, float strength, int[] out) {
               picture = argb; mask = m; patterns = p; side = size;
               int n = 0;
               for (int i = 0; i < size * size; i++) {
                  if (move(i % size, i / size, size, place, step, strength)) {
                     out[i] = 0xFF000000 | Math.round(tone(0) * 255F) << 16 | Math.round(tone(1) * 255F) << 8 | Math.round(tone(2) * 255F);
                     n++;
                  }
               }
               return n;
            }
         """ + java(Files.readString(FILE)) + "}\n");
      java.io.ByteArrayOutputStream said = new java.io.ByteArrayOutputStream();
      if (ToolProvider.getSystemJavaCompiler().run(null, said, said, "-cp", System.getProperty("java.class.path"), "-d", dir.toString(), source.toString()) != 0) {
         throw new IOException(said.toString());
      }

      return (WaterShader)new URLClassLoader(new URL[]{dir.toUri().toURL()}, WaterShader.class.getClassLoader()).loadClass("Made").getDeclaredConstructor().newInstance();
   }
}
