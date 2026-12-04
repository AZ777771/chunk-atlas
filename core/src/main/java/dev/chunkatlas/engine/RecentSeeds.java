package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class RecentSeeds {
   public static final int MAX = 8;
   private static final String FILE = "recent_seeds.txt";

   private RecentSeeds() {
   }

   private static boolean same(String a, String b) {
      return a.equals(b) || SeedMapSettings.parseSeed(a) != null && SeedMapSettings.parseSeed(a).equals(SeedMapSettings.parseSeed(b));
   }

   private static int indexOf(List<String> list, String seed) {
      for (int i = 0; i < list.size(); i++) {
         if (same(list.get(i), seed)) {
            return i;
         }
      }

      return -1;
   }

   public static List<String> with(List<String> list, String seed) {
      String s = seed == null ? "" : seed.strip();
      List<String> next = new ArrayList<>(list);
      if (s.isEmpty() || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
         return next;
      }

      int at = indexOf(next, s);
      next.add(0, at < 0 ? s : next.remove(at));
      while (next.size() > MAX) {
         next.remove(next.size() - 1);
      }

      return next;
   }

   public static List<String> parse(String text) {
      List<String> list = new ArrayList<>();
      if (text != null) {
         for (String line : text.split("\n")) {
            String s = line.strip();
            if (!s.isEmpty() && indexOf(list, s) < 0 && list.size() < MAX) {
               list.add(s);
            }
         }
      }

      return list;
   }

   public static String join(List<String> list) {
      return String.join("\n", list) + (list.isEmpty() ? "" : "\n");
   }

   public static List<String> load(Path home) {
      Path file = home.resolve(FILE);
      try {
         if (!Files.isRegularFile(file)) {
            return new ArrayList<>();
         }

         return parse(Files.readString(file, StandardCharsets.UTF_8));
      } catch (IOException | RuntimeException e) {
         try {
            Files.move(file, home.resolve(FILE + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            System.getLogger("chunkatlas").log(System.Logger.Level.WARNING, "The recent seeds file could not be read ({0}); kept as {1}.broken", e.getClass().getSimpleName(), FILE);
         } catch (IOException | RuntimeException ignored) {
         }

         return new ArrayList<>();
      }
   }

   public static void save(Path home, List<String> list) {
      try {
         Path file = home.resolve(FILE);
         if (list.isEmpty()) {
            Files.deleteIfExists(file);
         } else {
            Files.createDirectories(home);
            Path tmp = home.resolve(FILE + ".tmp");
            Files.writeString(tmp, join(list), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException | RuntimeException ignored) {
      }
   }

   public static List<String> remember(Path home, String seed) {
      List<String> list = with(load(home), seed);
      save(home, list);
      return list;
   }

   public static void forget(Path home) {
      save(home, List.of());
   }
}
