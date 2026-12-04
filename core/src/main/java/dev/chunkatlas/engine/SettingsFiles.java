package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.function.Consumer;

public final class SettingsFiles {
   public static final String FOLDER = "chunkatlas";
   public static final String MAP = "settings.properties";
   public static final String MINIMAP = "minimap.json";
   public static final String PROFILES = "profiles";
   public static final String SERVER = "server.properties";
   private static final String PROFILE_SUFFIX = ".profile";

   public enum Action {
      NOTHING,
      MOVE,
      SKIP
   }

   private SettingsFiles() {
   }

   public static Action decide(boolean oldExists, boolean newExists, boolean oldReadable, boolean newEmpty, boolean oldEmpty) {
      if (!oldExists) {
         return Action.NOTHING;
      }

      if (newExists) {
         return newEmpty && !oldEmpty && oldReadable ? Action.MOVE : Action.NOTHING;
      }

      return oldReadable ? Action.MOVE : Action.SKIP;
   }

   public static boolean moveOnce(Path old, Path fresh, Consumer<String> log) {
      try {
         Files.deleteIfExists(temp(fresh));
         boolean exists = Files.exists(old);
         boolean readable = exists && Files.isRegularFile(old) && Files.isReadable(old);
         boolean here = Files.exists(fresh);
         Action what = decide(exists, here, readable, here && Files.isRegularFile(fresh) && Files.size(fresh) == 0, readable && Files.size(old) == 0);
         if (what == Action.SKIP) {
            log.accept("Could not move " + old.getFileName() + " to " + FOLDER + "/: it cannot be read; left where it is");
         }

         if (what != Action.MOVE) {
            return false;
         }

         Files.createDirectories(fresh.getParent());
         if (Files.isSymbolicLink(old)) {
            copyInto(old, fresh);
            return true;
         }

         try {
            Files.move(old, fresh, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException e) {
            copyInto(old, fresh);
            Files.delete(old);
         }

         return true;
      } catch (IOException | RuntimeException e) {
         log.accept("Could not move " + old.getFileName() + " to " + FOLDER + "/: " + e.getClass().getSimpleName());
         return false;
      }
   }

   private static Path temp(Path fresh) {
      return fresh.resolveSibling(fresh.getFileName() + ".tmp");
   }

   static void copyInto(Path from, Path fresh) throws IOException {
      Path tmp = temp(fresh);
      try {
         Files.copy(from, tmp, StandardCopyOption.REPLACE_EXISTING);
         if (!Arrays.equals(Files.readAllBytes(from), Files.readAllBytes(tmp))) {
            throw new IOException("the copy differs from the original");
         }

         try {
            Files.move(tmp, fresh, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, fresh, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(tmp);
      }
   }

   public static void moveProfiles(Path oldDir, Path newDir, Consumer<String> log) {
      try {
         if (Files.isDirectory(newDir)) {
            try (DirectoryStream<Path> left = Files.newDirectoryStream(newDir, "*" + PROFILE_SUFFIX + ".tmp")) {
               for (Path file : left) {
                  Files.deleteIfExists(file);
               }
            }
         }

         if (!Files.isDirectory(oldDir)) {
            return;
         }

         try (DirectoryStream<Path> all = Files.newDirectoryStream(oldDir, "*" + PROFILE_SUFFIX)) {
            for (Path file : all) {
               moveOnce(file, newDir.resolve(file.getFileName().toString()), log);
            }
         }
      } catch (IOException | RuntimeException e) {
         log.accept("Could not move the saved profiles to " + FOLDER + "/: " + e.getClass().getSimpleName());
      }
   }

   public static void moveClient(Path home, Path config, Path folder, Consumer<String> log) {
      moveOnce(home.resolve("settings.properties"), folder.resolve(MAP), log);
      moveOnce(config.resolve("chunkatlas-minimap.json"), folder.resolve(MINIMAP), log);
      moveProfiles(home.resolve("profiles"), folder.resolve(PROFILES), log);
   }

   public static void moveServer(Path config, Path folder, Consumer<String> log) {
      moveOnce(config.resolve("chunkatlas-server.properties"), folder.resolve(SERVER), log);
   }
}
