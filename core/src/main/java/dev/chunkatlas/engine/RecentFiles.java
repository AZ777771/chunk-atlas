package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class RecentFiles {
   public static final int MAX = 8;
   private static final String FILE = "recent_files.txt";
   private static final int MOST_NAMES = 256;

   private RecentFiles() {
   }

   public record Entry(boolean world, int version, int count, String name, Path path, List<String> files) {
      public List<Path> paths() {
         return this.files == null ? List.of(this.path) : this.files.stream().map(this.path::resolve).toList();
      }

      private boolean same(Entry o) {
         return this.path.equals(o.path) && java.util.Objects.equals(this.files, o.files);
      }

      private String line() {
         return String.join("\t", this.world ? "world" : "regions", String.valueOf(this.version), String.valueOf(this.count), this.name, this.path.toString(),
            this.files == null ? "" : String.join("|", this.files));
      }
   }

   public static List<RecentFiles.Entry> parse(String text) {
      List<RecentFiles.Entry> out = new ArrayList<>();
      for (String line : text.split("\n")) {
         String[] p = line.split("\t", -1);
         if (p.length == 6 && out.size() < MAX) {
            try {
               out.add(new Entry(p[0].equals("world"), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3], Path.of(p[4]), p[5].isEmpty() ? null : List.of(p[5].split("\\|"))));
            } catch (RuntimeException ignored) {
            }
         }
      }

      return out;
   }

   public static List<RecentFiles.Entry> load(Path home) {
      try {
         Path file = home.resolve(FILE);
         return Files.isRegularFile(file) ? parse(Files.readString(file, StandardCharsets.UTF_8)) : new ArrayList<>();
      } catch (IOException | RuntimeException e) {
         return new ArrayList<>();
      }
   }

   private static void save(Path home, List<RecentFiles.Entry> list) {
      StringBuilder text = new StringBuilder();
      list.forEach(e -> text.append(e.line()).append('\n'));
      try {
         Safe.write(home.resolve(FILE), text.toString().getBytes(StandardCharsets.UTF_8));
      } catch (IOException | RuntimeException ignored) {
      }
   }

   public static void remember(Path home, OutsideFiles f) {
      List<String> files = f.files() == null || f.files().size() > MOST_NAMES ? null : f.files();
      Entry e = new Entry(f.world(), f.version(), files == null && !f.world() ? f.regionFiles() : files == null ? 0 : files.size(), f.name().replaceAll("[\\t\\r\\n]", " "), f.from(), files);
      if (e.line().chars().filter(c -> c == '\t').count() != 5 || e.line().indexOf('\n') >= 0 || e.line().indexOf('\r') >= 0) {
         return;
      }

      List<RecentFiles.Entry> list = load(home);
      list.removeIf(e::same);
      list.add(0, e);
      save(home, list.subList(0, Math.min(MAX, list.size())));
   }

   public static void forget(Path home, RecentFiles.Entry e) {
      List<RecentFiles.Entry> list = load(home);
      list.removeIf(e::same);
      save(home, list);
   }
}
