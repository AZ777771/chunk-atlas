package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record DroppedFiles(DroppedFiles.Kind kind, Path path, List<String> files, Message problem) {
   public enum Kind {
      WORLD,
      REGIONS,
      ZIP,
      NOTHING
   }

   static final Message WHAT = Message.of("chunkatlas.open.what");
   static final Message BEDROCK = Message.of("chunkatlas.open.bedrock");

   public static DroppedFiles look(List<Path> dropped) {
      List<Path> paths = new ArrayList<>();
      for (Path p : dropped) {
         try {
            paths.add(p.toRealPath());
         } catch (IOException e) {
            return nothing(Message.of("chunkatlas.open.gone", String.valueOf(p.getFileName())));
         }
      }

      paths.removeIf(p -> name(p).startsWith(".") || name(p).endsWith(".mcc"));
      if (paths.isEmpty()) {
         return nothing(WHAT);
      }

      for (Path p : paths) {
         if (name(p).equals("level.dat") && p.getParent() != null) {
            return folder(p.getParent());
         }
      }

      Path first = paths.get(0);
      if (paths.size() == 1) {
         if (Files.isDirectory(first)) {
            return folder(first);
         }

         String low = name(first).toLowerCase(Locale.ROOT);
         if (low.endsWith(".zip")) {
            return new DroppedFiles(Kind.ZIP, first, null, null);
         }

         if (low.endsWith(".mcworld")) {
            return nothing(BEDROCK);
         }
      }

      for (Path p : paths) {
         if (name(p).equals("region") && Files.isDirectory(p)) {
            return folder(p);
         }
      }

      List<String> names = new ArrayList<>();
      for (Path p : paths) {
         if (name(p).endsWith(".mcr")) {
            return nothing(Message.of(WorldLayout.Note.TOO_OLD.key()));
         }

         if (RegionFile.coords(name(p)).isEmpty() || !Files.isRegularFile(p) || p.getParent() == null || !land(p.getParent())) {
            return nothing(WHAT);
         }

         if (!p.getParent().equals(first.getParent())) {
            return nothing(Message.of("chunkatlas.open.one_folder"));
         }

         names.add(name(p));
      }

      return new DroppedFiles(Kind.REGIONS, first.getParent(), List.copyOf(names), null);
   }

   static DroppedFiles folder(Path folder) {
      boolean level = Files.isRegularFile(folder.resolve("level.dat"));
      WorldLayout.Layout layout = WorldLayout.read(folder);
      if (!layout.dimensions().isEmpty()) {
         return !level && name(folder).matches("DIM-?\\d{1,9}")
            ? new DroppedFiles(Kind.REGIONS, folder.resolve("region"), null, null)
            : new DroppedFiles(Kind.WORLD, folder, null, null);
      }

      boolean old = layout.tooOld();
      try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "r.*.mc[ar]")) {
         for (Path f : files) {
            if (RegionFile.coords(name(f)).isPresent() && land(folder)) {
               return new DroppedFiles(Kind.REGIONS, folder, null, null);
            }

            old |= name(f).endsWith(".mcr");
         }
      } catch (IOException | RuntimeException e) {
         return nothing(Message.of("chunkatlas.open.unreadable"));
      }

      if (old) {
         return nothing(Message.of(WorldLayout.Note.TOO_OLD.key()));
      }

      if (Files.isRegularFile(folder.resolve("db").resolve("CURRENT"))) {
         return nothing(BEDROCK);
      }

      return nothing(level ? Message.of(WorldLayout.Note.NO_TERRAIN.key()) : WHAT);
   }

   private static boolean land(Path folder) {
      return !name(folder).equals("entities") && !name(folder).equals("poi");
   }

   private static DroppedFiles nothing(Message why) {
      return new DroppedFiles(Kind.NOTHING, null, null, why);
   }

   private static String name(Path p) {
      return p.getFileName() == null ? "" : p.getFileName().toString();
   }

   public boolean isIn(Path saves) {
      if (this.kind != Kind.WORLD) {
         return false;
      }

      try {
         return saves.toRealPath().equals(this.path.getParent());
      } catch (IOException e) {
         return false;
      }
   }
}
