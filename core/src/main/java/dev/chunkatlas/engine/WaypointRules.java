package dev.chunkatlas.engine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.ToLongFunction;

public final class WaypointRules {
   public static final String DEFAULT_COMMAND = "/execute in {dimension} run tp @s {x} {y} {z}";

   private WaypointRules() {
   }

   public static String distance(double blocks, boolean km, String blocksFormat, String kilometresFormat) {
      long n = Math.round(blocks);
      if (km && n >= 1000L) {
         return kilometresFormat.replace("%s", String.format(Locale.ROOT, "%.1f", n / 1000.0));
      }

      return blocksFormat.replace("%s", String.format(Locale.ROOT, "%,d", n));
   }

   public static <T> List<T> oldestToRemove(List<T> items, ToLongFunction<T> created, int keep) {
      if (keep <= 0 || items.size() <= keep) {
         return List.of();
      }

      List<T> sorted = new ArrayList<>(items);
      sorted.sort(Comparator.comparingLong(created));
      return sorted.subList(0, sorted.size() - keep);
   }

   public static boolean reached(double dx, double dy, double dz, double radius) {
      return dx * dx + dy * dy + dz * dz <= radius * radius;
   }

   public static double angle(double lx, double ly, double lz, double dx, double dy, double dz) {
      double a = Math.sqrt(lx * lx + ly * ly + lz * lz);
      double b = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (a == 0.0 || b == 0.0) {
         return 180.0;
      }

      double cos = (lx * dx + ly * dy + lz * dz) / (a * b);
      return Math.toDegrees(Math.acos(Clamp.clamp(cos, -1.0, 1.0)));
   }

   public static int lookedAt(double[] angles, double limit) {
      int best = -1;
      for (int i = 0; i < angles.length; i++) {
         if (angles[i] <= limit && (best < 0 || angles[i] < angles[best])) {
            best = i;
         }
      }

      return best;
   }

   public static boolean valid(String template) {
      return template != null && template.contains("{x}") && template.contains("{z}");
   }

   public static String command(String template, int x, int y, int z, String dimension, String name) {
      String t = valid(template) ? template : DEFAULT_COMMAND;
      if (t.startsWith("/")) {
         t = t.substring(1);
      }

      return t.replace("{x}", centre(x))
         .replace("{y}", Integer.toString(y))
         .replace("{z}", centre(z))
         .replace("{dimension}", dimension == null ? "" : dimension)
         .replace("{name}", cleanName(name));
   }

   private static String centre(int block) {
      return BigDecimal.valueOf(block).add(new BigDecimal("0.5")).toPlainString();
   }

   public static String cleanName(String name) {
      if (name == null) {
         return "";
      }

      StringBuilder out = new StringBuilder(name.length());
      name.codePoints().filter(c -> !Character.isISOControl(c) && c != 0xA7).forEach(out::appendCodePoint);
      return out.toString();
   }

   public static boolean inRange(double distance, int nearer, int farther) {
      return (nearer <= 0 || distance >= nearer) && (farther <= 0 || distance <= farther);
   }

   public static boolean inSet(String set, String shown) {
      return shown == null || set != null && set.equalsIgnoreCase(shown);
   }

   public static String deathName(Collection<String> existing, String plain, String numbered, int keep) {
      if (keep == 1) {
         return plain;
      }

      if (!numbered.contains("%s")) {
         numbered = numbered + " %s";
      }

      int at = numbered.indexOf("%s");
      String before = numbered.substring(0, at);
      String after = numbered.substring(at + 2);
      int top = 0;
      for (String name : existing) {
         if (name.equals(plain)) {
            top = Math.max(top, 1);
         } else if (name.length() > before.length() + after.length() && name.startsWith(before) && name.endsWith(after)) {
            String n = name.substring(before.length(), name.length() - after.length());
            if (n.chars().allMatch(c -> c >= '0' && c <= '9') && n.length() <= 9) {
               top = Math.max(top, Integer.parseInt(n));
            }
         }
      }

      return numbered.replace("%s", Integer.toString(top + 1));
   }

   public static int oneOf(int[] values, int value, int fallback) {
      for (int v : values) {
         if (v == value) {
            return value;
         }
      }

      return fallback;
   }
}
