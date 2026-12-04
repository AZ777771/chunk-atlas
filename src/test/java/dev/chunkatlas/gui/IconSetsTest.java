package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class IconSetsTest {
   private static final Path ROOT = Files.isDirectory(Path.of("src/main/java/dev/chunkatlas/gui")) ? Path.of("") : Path.of("../..");
   private static final Path SPRITES = ROOT.resolve("src/main/resources/assets/chunkatlas/textures/gui/sprites/icon");
   private static final Pattern TILE = Pattern.compile("\\.tile\\(\\s*\"([a-z_]+)\"");
   private static final Pattern ICON = Pattern.compile("Glass\\.icon\\([\\w.]+, \"([a-z_]+)\"");
   private static final Pattern DOCK = Pattern.compile("DOCK_ICONS = \\{([^}]*)\\}");

   private static Set<String> asked() throws IOException {
      Set<String> names = new TreeSet<>();
      try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
         for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
            String code = Files.readString(file);
            for (Pattern p : List.of(TILE, ICON)) {
               Matcher m = p.matcher(code);
               while (m.find()) {
                  names.add(m.group(1));
               }
            }

            Matcher dock = DOCK.matcher(code);
            while (dock.find()) {
               Matcher word = Pattern.compile("\"([a-z_]+)\"").matcher(dock.group(1));
               while (word.find()) {
                  names.add(word.group(1));
               }
            }
         }
      }

      return names;
   }

   private static Set<String> held(Path folder) throws IOException {
      try (Stream<Path> files = Files.list(folder)) {
         Set<String> names = new TreeSet<>();
         files.forEach(f -> names.add(f.getFileName().toString().replace(".png", "")));
         return names;
      }
   }

   @Test
   void bothSetsHaveExactlyTheIconsTheCodeAsksFor() throws IOException {
      Set<String> asked = asked();
      assertTrue(asked.size() >= 24, "the code asks for " + asked);
      assertEquals(asked, held(SPRITES.resolve("coloured")));
      assertEquals(asked, held(SPRITES.resolve("white")));
   }

   @Test
   void onlyTheTwoSetsAreInTheMod() throws IOException {
      try (Stream<Path> sets = Files.list(SPRITES)) {
         assertEquals(Set.of("coloured", "white"), new TreeSet<>(sets.filter(Files::isDirectory).map(f -> f.getFileName().toString()).toList()));
      }

      try (Stream<Path> sets = Files.list(ROOT.resolve("src/main/resources/assets/chunkatlas/chunkatlas/icons"))) {
         assertEquals(Set.of("coloured", "white"), new TreeSet<>(sets.map(f -> f.getFileName().toString()).toList()));
      }
   }
}
