package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GameLightTest {
   private static final Style LOOK = Style.shipped("vanilla-game");
   private static Class<?> shader;

   @BeforeAll
   static void read() throws Exception {
      String glsl = Files.readString(Path.of("../src/main/resources/assets/chunkatlas/shaders/include/live.glsl"));
      StringBuilder made = new StringBuilder("""
         public final class Light {
            static float max(float a, float b) { return Math.max(a, b); }
            static float clamp(float v, float a, float b) { return Math.min(Math.max(v, a), b); }
            static float mix(float a, float b, float t) { return a * (1F - t) + b * t; }
         """);
      for (String name : new String[]{"step16", "gameLight", "brightened", "sunToSouth"}) {
         Matcher m = Pattern.compile("^float " + name + "\\(.*?^}$", Pattern.MULTILINE | Pattern.DOTALL).matcher(glsl);
         assertTrue(m.find(), name);
         made.append("public static ").append(m.group().replaceAll("(?<![\\w.])(\\d+\\.\\d+)", "$1F")).append("\n");
      }

      Path dir = Files.createTempDirectory("game-light");
      Path source = dir.resolve("Light.java");
      Files.writeString(source, made.append("}\n"));
      assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", dir.toString(), source.toString()));
      shader = new URLClassLoader(new URL[]{dir.toUri().toURL()}).loadClass("Light");
   }

   private static double run(String name, double... with) throws Exception {
      Class<?>[] kinds = new Class<?>[with.length];
      Object[] all = new Object[with.length];
      for (int i = 0; i < with.length; i++) {
         kinds[i] = float.class;
         all[i] = (float)with[i];
      }

      return (float)shader.getMethod(name, kinds).invoke(null, all);
   }

   private static int[] numbers(double hour) {
      double[] light = LOOK.light(hour);
      return LiveNumbers.of(LOOK, light, light, true, 0.5, new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0));
   }

   private static double[] shown(int rgb, double hour, boolean sun, boolean south, double lamp) throws Exception {
      int[] n = numbers(hour);
      double lit = !sun ? 0.0 : south ? run("sunToSouth", LiveNumbers.unpack(n[1]), LiveNumbers.unpack(n[2])) : 1.0;
      double left = LiveNumbers.unpack(n[12]);
      double share = left + (1.0 - left) * lit;
      double[] tint = {1.0, 0.847, 0.549};
      double[] out = new double[3];
      for (int k = 0; k < 3; k++) {
         out[k] = run("gameLight", LiveNumbers.unpack(n[4 + k]) * share, lamp, tint[k]);
      }

      double more = run("brightened", Math.max(out[0], Math.max(out[1], out[2])));
      for (int k = 0; k < 3; k++) {
         out[k] *= more * (1.0 + (LiveNumbers.unpack(n[8 + k]) - 1.0) * lit) * (south ? 0.8 : 1.0) * (rgb >> 16 - k * 8 & 255);
      }

      return out;
   }

   private static double[] times(int rgb, double by) {
      return new double[]{(rgb >> 16 & 255) * by, (rgb >> 8 & 255) * by, (rgb & 255) * by};
   }

   @Test
   void atNoonInTheSunBlocksHaveTheirOwnColours() throws Exception {
      for (int rgb : new int[]{0x79AB4C, 0xDBCFA3, 0x7D7D7D}) {
         assertArrayEquals(times(rgb, 1.0), shown(rgb, 12.0, true, false, 0.0), 1.0);
         assertArrayEquals(times(rgb, 0.8), shown(rgb, 12.0, true, true, 0.0), 1.0);
         assertTrue(shown(rgb, 12.0, false, false, 0.0)[1] < (rgb >> 8 & 255) * 0.85, "shade");
      }
   }

   @Test
   void nightIsDarkAndBlueAndLampsAreBrightInIt() throws Exception {
      double[] night = shown(0xC8C8C8, 0.0, true, false, 0.0);
      assertTrue(night[2] > night[0] * 1.2 && night[0] < 110.0, java.util.Arrays.toString(night));
      double[] lamp = shown(0xC8C8C8, 0.0, true, false, 12.0 / 15.0);
      assertTrue(lamp[0] > 160.0 && lamp[0] / lamp[2] > night[0] / night[2] * 1.2, java.util.Arrays.toString(lamp));
      double[] dusk = shown(0xC8C8C8, 18.0, true, false, 0.0);
      assertTrue(dusk[0] > dusk[2] * 1.1, java.util.Arrays.toString(dusk));
   }

   @Test
   void theSunGoesByTheClock() {
      for (double hour : new double[]{7.0, 12.0, 17.0, 20.0, 4.0}) {
         double[] v = LOOK.light(hour);
         assertEquals(hour == 7.0 || hour == 20.0 ? 1.0 : hour == 12.0 ? 0.0 : -1.0, Math.signum(Math.rint(v[Hours.SUN.at()] * 100.0)), "in the east at " + hour);
         assertTrue(v[Hours.SUN.at() + 1] >= LOOK.get(Style.GAME_LOW));
         assertEquals(LOOK.get(Style.GAME_SOUTH), v[Hours.SUN.at() + 2]);
      }

      assertEquals(-1.0, LOOK.get(Style.LIVE_TIME), "the game's clock");
   }

   @Test
   void otherwiseItIsVanilla() {
      Style vanilla = Style.shipped("vanilla");
      assertEquals(vanilla.writeStill(), LOOK.still().sunless().writeStill());
      assertEquals(vanilla.still().ownBare().own().writeStill(), LandPictures.lit(LOOK.still().sunless(), 0).own().writeStill());
      assertTrue(LandPictures.lit(LOOK.still(), 0).isBare() && !LandPictures.lit(LOOK.still(), 0).isOwnBare());
   }
}
