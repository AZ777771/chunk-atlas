package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

public final class RadarRules {
   public enum Kind {
      PLAYERS("players"), HOSTILE("hostile"), PASSIVE("passive"), NEUTRAL("neutral"), VILLAGERS("villagers"), TAMED("tamed"), ITEMS("items"), OTHER("other");

      public final String id;

      Kind(String id) {
         this.id = id;
      }
   }

   public enum Mark { FACES, DOTS, ARROWS }

   public record Group(String id, boolean on, int colour, boolean names, Mark mark) {
   }

   public enum Filter { OFF, SHOW_ONLY, HIDE }

   private static final java.util.Set<String> NEVER = java.util.Set.of("minecraft:marker", "minecraft:interaction", "minecraft:area_effect_cloud",
      "minecraft:lightning_bolt", "minecraft:block_display", "minecraft:item_display", "minecraft:text_display", "minecraft:painting", "minecraft:leash_knot");
   private static final java.util.Set<String> FACELESS = java.util.Set.of("minecraft:tnt", "minecraft:item", "minecraft:experience_orb", "minecraft:falling_block", "minecraft:eye_of_ender");

   public static final int[] RANGES = {16, 32, 64, 128, 0};
   public static final int[] HEIGHTS = {0, 8, 16, 32};
   public static final double FADE_FROM = 4.0;
   public static final double FADE_TO = 20.0;
   public static final int FADED = 0x66;
   public static final int NAMES_MAX = 8;

   private RadarRules() {
   }

   public static Kind classify(boolean player, boolean hostile, boolean villager, boolean tamed, boolean neutral) {
      if (player) {
         return Kind.PLAYERS;
      }

      if (tamed) {
         return Kind.TAMED;
      }

      if (villager) {
         return Kind.VILLAGERS;
      }

      if (hostile) {
         return Kind.HOSTILE;
      }

      return neutral ? Kind.NEUTRAL : Kind.PASSIVE;
   }

   public static Kind classifyMob(boolean enemy, boolean angerable, boolean villager, boolean tamed, boolean provoked) {
      return classify(false, enemy && !angerable, villager, tamed, angerable || provoked);
   }

   public static boolean never(String typeId) {
      return NEVER.contains(typeId);
   }

   public static boolean facing(String typeId) {
      return !FACELESS.contains(typeId) && !typeId.endsWith("minecart");
   }

   public static float motionYaw(double dx, double dz) {
      return dx * dx + dz * dz > 1.0E-4 ? (float)Math.toDegrees(Math.atan2(-dx, dz)) : Float.NaN;
   }

   private static int colour(Kind k) {
      return switch (k) {
         case PLAYERS -> 0xFFFFFF;
         case HOSTILE -> 0xFF6B6B;
         case NEUTRAL, VILLAGERS -> 0xFFD84A;
         case PASSIVE, TAMED -> 0x7FE07F;
         case ITEMS -> 0x4FC3F7;
         case OTHER -> 0xD98CFF;
      };
   }

   public static Mark defaultMark(Kind k, Mark old) {
      return switch (k) {
         case ITEMS -> Mark.FACES;
         case OTHER -> Mark.ARROWS;
         default -> old == null ? Mark.FACES : old;
      };
   }

   public static List<Group> defaults() {
      return fromFlags(null, null, null);
   }

   public static List<Group> fromFlags(Boolean players, Boolean hostile, Boolean friendly) {
      return fromFlags(players, hostile, friendly, null);
   }

   public static List<Group> fromFlags(Boolean players, Boolean hostile, Boolean friendly, Mark old) {
      boolean p = !Boolean.FALSE.equals(players);
      boolean h = !Boolean.FALSE.equals(hostile);
      boolean f = !Boolean.FALSE.equals(friendly);
      List<Group> out = new ArrayList<>();
      for (Kind k : Kind.values()) {
         boolean on = k == Kind.PLAYERS ? p : k == Kind.HOSTILE ? h : k != Kind.ITEMS && k != Kind.OTHER && f;
         out.add(new Group(k.id, on, colour(k), k == Kind.PLAYERS, defaultMark(k, old)));
      }

      return out;
   }

   public static List<Group> checked(List<Group> read, Mark old) {
      List<Group> out = new ArrayList<>();
      for (Group fresh : fromFlags(null, null, null, old)) {
         Group found = null;
         if (read != null) {
            for (Group g : read) {
               if (g != null && fresh.id().equals(g.id())) {
                  found = g;
                  break;
               }
            }
         }

         out.add(found == null ? fresh : new Group(fresh.id(), found.on(), found.colour() & 0xFFFFFF, found.names(), found.mark() == null ? fresh.mark() : found.mark()));
      }

      return out;
   }

   public static Group get(List<Group> list, Kind kind) {
      return list.get(kind.ordinal());
   }

   public static List<Group> with(List<Group> list, Kind kind, Group group) {
      List<Group> out = new ArrayList<>(list);
      out.set(kind.ordinal(), group);
      return out;
   }

   public static boolean boxInCircle(double cx, double cy, double r, double x0, double y0, double x1, double y1) {
      double dx = Math.max(Math.abs(x0 - cx), Math.abs(x1 - cx));
      double dy = Math.max(Math.abs(y0 - cy), Math.abs(y1 - cy));
      return dx * dx + dy * dy <= r * r;
   }

   public static String entry(String typed) {
      if (typed == null) {
         return null;
      }

      String e = typed.strip().toLowerCase(java.util.Locale.ROOT);
      int colon = e.indexOf(':');
      if (colon <= 0 || colon != e.lastIndexOf(':') || colon == e.length() - 1) {
         return null;
      }

      String space = e.substring(0, colon);
      String name = e.substring(colon + 1);
      for (int i = 0; i < space.length(); i++) {
         char c = space.charAt(i);
         if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')) {
            return null;
         }
      }

      if (name.equals("*")) {
         return e;
      }

      for (int i = 0; i < name.length(); i++) {
         char c = name.charAt(i);
         if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/')) {
            return null;
         }
      }

      return e;
   }

   public static boolean listed(List<String> entries, String typeId) {
      if (entries == null || typeId == null) {
         return false;
      }

      int colon = typeId.indexOf(':');
      String all = colon < 0 ? null : typeId.substring(0, colon + 1) + "*";
      for (String raw : entries) {
         String e = entry(raw);
         if (e != null && (e.equals(typeId) || e.equals(all))) {
            return true;
         }
      }

      return false;
   }

   public static boolean passes(Filter filter, List<String> entries, String typeId) {
      return switch (filter == null ? Filter.OFF : filter) {
         case OFF -> true;
         case SHOW_ONLY -> listed(entries, typeId);
         case HIDE -> !listed(entries, typeId);
      };
   }

   public static List<String> withEntry(List<String> entries, String typed) {
      List<String> out = new ArrayList<>(entries == null ? List.of() : entries);
      String e = entry(typed);
      if (e != null && !out.contains(e)) {
         out.add(e);
      }

      return out;
   }

   public static List<Group> withNames(List<Group> list, boolean names) {
      List<Group> out = new ArrayList<>();
      for (Group g : list) {
         out.add(new Group(g.id(), g.on(), g.colour(), names, g.mark()));
      }

      return out;
   }

   public static boolean inReach(double dx, double dz, int range, double dy, int heightRange) {
      if (heightRange > 0 && Math.abs(dy) >= heightRange) {
         return false;
      }

      return range <= 0 || dx * dx + dz * dz <= (double)range * range;
   }

   public static boolean playerInReach(double dx, double dz, int range) {
      return inReach(dx, dz, range, 0.0, 0);
   }

   public static <T> void nearest(List<T> list, Comparator<? super T> nearer, ToDoubleFunction<? super T> dy, int heightRange, int most) {
      if (heightRange > 0) {
         list.removeIf(t -> Math.abs(dy.applyAsDouble(t)) >= heightRange);
      }

      list.sort(nearer);
      if (list.size() > most) {
         list.subList(most, list.size()).clear();
      }
   }

   public static int alpha(double dy, boolean fade) {
      if (!fade) {
         return 0xFF;
      }

      double d = Math.abs(dy);
      if (d <= FADE_FROM) {
         return 0xFF;
      }

      if (d >= FADE_TO) {
         return FADED;
      }

      return (int)Math.round(0xFF - (0xFF - FADED) * (d - FADE_FROM) / (FADE_TO - FADE_FROM));
   }
}
