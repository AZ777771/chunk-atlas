package dev.chunkatlas.theme;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

public final class ThemeFiles {
   private static final int MOST_FILES = 2000;

   private ThemeFiles() {
   }

   public record Named(String id, String name) {
   }

   public static String state(Path folder, Collection<String> ids, Path choice) {
      StringBuilder out = new StringBuilder();
      add(out, choice);
      for (String id : ids) {
         for (Path file : files(folder.resolve(id))) {
            add(out, file);
         }
      }

      return out.toString();
   }

   public static String trouble(Path folder, Collection<String> ids, Path choice) {
      if (Files.isRegularFile(choice) && !json(choice)) {
         return choice.getFileName().toString();
      }

      for (String id : ids) {
         Path root = folder.resolve(id);
         for (Path file : files(root)) {
            String name = file.getFileName().toString();
            if (name.endsWith(".json") ? !json(file) : name.endsWith(".png") && !picture(file)) {
               return id + "/" + root.relativize(file).toString().replace('\\', '/');
            }
         }
      }

      return null;
   }

   public static List<Named> named(Path folder, String json) {
      List<Named> out = new ArrayList<>();
      for (Path file : entries(folder)) {
         String id = file.getFileName().toString();
         if (Themes.validId(id) && Files.isRegularFile(file.resolve(json))) {
            String text;
            try {
               text = Files.readString(file.resolve(json), StandardCharsets.UTF_8);
            } catch (IOException e) {
               text = null;
            }

            out.add(new Named(id, nameIn(text, id)));
         }
      }

      return out;
   }

   public static String nameIn(String text, String id) {
      try {
         return text != null && Json.parse(text) instanceof Map<?, ?> top && top.get("name") instanceof String s && !s.isBlank() ? s : id;
      } catch (RuntimeException e) {
         return id;
      }
   }

   private static void add(StringBuilder out, Path file) {
      try {
         out.append(file.getFileName()).append(' ').append(Files.size(file)).append(' ').append(Files.getLastModifiedTime(file).toMillis()).append('\n');
      } catch (IOException e) {
         out.append(file.getFileName()).append(" -\n");
      }
   }

   private static boolean json(Path file) {
      try {
         return Json.parse(Files.readString(file, StandardCharsets.UTF_8)) instanceof Map;
      } catch (IOException | RuntimeException e) {
         return false;
      }
   }

   private static boolean picture(Path file) {
      try {
         BufferedImage image = ImageIO.read(new ByteArrayInputStream(Files.readAllBytes(file)));
         return image != null;
      } catch (IOException | RuntimeException e) {
         return false;
      }
   }

   private static List<Path> files(Path root) {
      List<Path> out = new ArrayList<>();
      for (Path file : entries(root)) {
         if (Files.isDirectory(file)) {
            entries(file).stream().filter(Files::isRegularFile).forEach(out::add);
         } else {
            out.add(file);
         }
      }

      return out.size() > MOST_FILES ? out.subList(0, MOST_FILES) : out;
   }

   private static List<Path> entries(Path folder) {
      if (!Files.isDirectory(folder)) {
         return List.of();
      }

      try (Stream<Path> list = Files.list(folder)) {
         return list.sorted().toList();
      } catch (IOException | RuntimeException e) {
         return List.of();
      }
   }
}
