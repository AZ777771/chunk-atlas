package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class InfoLines {
   public static final List<String> IDS = List.of("coords", "biome", "light", "time", "angle", "chunk", "dimension", "weather", "real_time", "facing", "speed");

   public record Entry(String id, boolean on) {
   }

   private InfoLines() {
   }

   public static List<Entry> defaults() {
      return fromFlags(true, false, false, false, false);
   }

   public static List<Entry> fromFlags(boolean coords, boolean biome, boolean light, boolean time, boolean angle) {
      boolean[] on = {coords, biome, light, time, angle};
      List<Entry> out = new ArrayList<>();
      for (int i = 0; i < IDS.size(); i++) {
         out.add(new Entry(IDS.get(i), i < on.length && on[i]));
      }

      return out;
   }

   public static List<Entry> checked(List<Entry> read) {
      if (read == null) {
         return defaults();
      }

      List<Entry> out = new ArrayList<>();
      for (Entry e : read) {
         if (e != null && e.id() != null && IDS.contains(e.id()) && out.stream().noneMatch(o -> o.id().equals(e.id()))) {
            out.add(e);
         }
      }

      for (String id : IDS) {
         if (out.stream().noneMatch(o -> o.id().equals(id))) {
            out.add(new Entry(id, false));
         }
      }

      return out;
   }

   public static List<Entry> move(List<Entry> list, int index, int by) {
      int to = index + by;
      List<Entry> out = new ArrayList<>(list);
      if (index < 0 || index >= list.size() || to < 0 || to >= list.size()) {
         return out;
      }

      out.set(index, list.get(to));
      out.set(to, list.get(index));
      return out;
   }

   public static double speed(double shown, double moved) {
      if (moved > 20.0) {
         return shown;
      }

      double now = shown + (moved * 20.0 - shown) * 0.3;
      return moved == 0.0 && now < 0.05 ? 0.0 : now;
   }

   public static String clock(int hour, int minute, boolean h24) {
      if (h24) {
         return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
      }

      int h = hour % 12 == 0 ? 12 : hour % 12;
      return String.format(Locale.ROOT, "%d:%02d %s", h, minute, hour < 12 ? "AM" : "PM");
   }
}
