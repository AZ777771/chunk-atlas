package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

final class RunFolders {
   static final String LOCK = ".lock";
   private static final String RUN = Long.toHexString(ThreadLocalRandom.current().nextLong() >>> 1);
   private static final AtomicInteger NEXT = new AtomicInteger();
   private static final Map<String, FileChannel> HELD = new ConcurrentHashMap<>();

   private RunFolders() {
   }

   static Path make(Path dir) throws IOException {
      Files.createDirectories(dir);
      while (true) {
         Path folder = dir.resolve(RUN + "-" + NEXT.incrementAndGet());
         if (Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) {
            continue;
         }

         Files.createDirectory(folder);
         FileChannel lock;
         try {
            lock = open(folder);
         } catch (NoSuchFileException e) {
            continue;
         }

         boolean ours;
         try {
            ours = held(lock);
         } catch (IOException e) {
            ours = true;
         }

         if (ours && Files.exists(folder.resolve(LOCK), LinkOption.NOFOLLOW_LINKS)) {
            HELD.put(folder.getFileName().toString(), lock);
            return folder;
         }

         lock.close();
      }
   }

   private static FileChannel open(Path folder) throws IOException {
      return FileChannel.open(folder.resolve(LOCK), StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
   }

   private static boolean held(FileChannel file) throws IOException {
      try {
         return file.tryLock() != null;
      } catch (OverlappingFileLockException e) {
         return false;
      }
   }

   static void clearOld(Path dir) {
      if (!Safe.plainDir(dir)) {
         return;
      }

      try (DirectoryStream<Path> folders = Files.newDirectoryStream(dir)) {
         for (Path f : folders) {
            if (f.getFileName().toString().startsWith(RUN + "-") || !Safe.plainDir(f)) {
               continue;
            }

            try (FileChannel lock = open(f)) {
               if (held(lock)) {
                  delete(f, lock);
               }
            } catch (IOException | RuntimeException ignored) {
            }
         }
      } catch (IOException | RuntimeException ignored) {
      }
   }

   static boolean delete(Path folder) {
      return !Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS) || delete(folder, HELD.get(folder.getFileName().toString()));
   }

   private static boolean delete(Path folder, FileChannel lock) {
      if (!empty(folder)) {
         return false;
      }

      try {
         Files.deleteIfExists(folder.resolve(LOCK));
         if (lock != null) {
            lock.close();
            HELD.remove(folder.getFileName().toString(), lock);
         }

         Files.deleteIfExists(folder);
         return true;
      } catch (IOException e) {
         return false;
      }
   }

   static boolean empty(Path folder) {
      boolean all = true;
      try (var walk = Files.walk(folder)) {
         for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
            if (p.equals(folder) || p.equals(folder.resolve(LOCK))) {
               continue;
            }

            try {
               Files.deleteIfExists(p);
            } catch (IOException e) {
               all = false;
            }
         }
      } catch (IOException | RuntimeException e) {
         return false;
      }

      return all;
   }
}
