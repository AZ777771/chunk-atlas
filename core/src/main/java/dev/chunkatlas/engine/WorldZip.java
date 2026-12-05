package dev.chunkatlas.engine;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public final class WorldZip {
   public static final long LIMIT = 8L << 30;
   private static final int MOST_FILES = 200_000;
   private static final long SPARE = 1L << 30;
   private static final String DIR = "opened";

   private WorldZip() {
   }

   private record Item(String path, ZipEntry entry) {
   }

   static Path dir(Path home) {
      return home.resolve(DIR);
   }

   static Path unpack(Path zip, Path home, long limit, IntConsumer percent, BooleanSupplier cancelled) throws IOException, Refused {
      Path own = RunFolders.make(dir(home));
      boolean done = false;
      try (ZipFile z = open(zip)) {
         List<Item> files = new ArrayList<>();
         var all = z.entries();
         while (all.hasMoreElements()) {
            ZipEntry e = all.nextElement();
            String path = e.getName().replace('\\', '/');
            if (!safe(path)) {
               throw new Refused("chunkatlas.open.zip.paths");
            }

            if (!path.endsWith("/")) {
               files.add(new Item(path, e));
            }
         }

         String root = root(files);
         if (root == null) {
            throw new Refused(DroppedFiles.WHAT);
         }

         files.removeIf(f -> !f.path().startsWith(root) || f.path().equals(root + "session.lock"));
         long bytes = files.stream().mapToLong(f -> Math.max(0L, f.entry().getSize())).sum();
         long free = Safe.free(home);
         if (bytes > limit || files.size() > MOST_FILES) {
            throw new Refused("chunkatlas.open.zip.big", Safe.size(limit));
         }

         if (free >= 0L && bytes > free - SPARE) {
            throw new Refused("chunkatlas.open.zip.space", Safe.size(bytes));
         }

         String name = zip.getFileName().toString();
         String clean = SelectionFiles.cleanName(name.substring(0, name.length() - 4));
         Path world = own.resolve(clean.isBlank() ? "world" : clean);
         Files.createDirectories(world);
         long written = 0L;
         byte[] buffer = new byte[1 << 16];
         for (Item f : files) {
            ZipEntry e = f.entry();
            Path to = world.resolve(f.path().substring(root.length())).normalize();
            if (!to.startsWith(world) || to.equals(world)) {
               throw new Refused("chunkatlas.open.zip.paths");
            }

            Files.createDirectories(to.getParent());
            try (InputStream in = z.getInputStream(e); OutputStream out = Files.newOutputStream(to, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
               for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                  if (cancelled.getAsBoolean()) {
                     return null;
                  }

                  written += n;
                  if (written > limit) {
                     throw new Refused("chunkatlas.open.zip.big", Safe.size(limit));
                  }

                  out.write(buffer, 0, n);
               }
            }

            if (e.getLastModifiedTime() != null) {
               Files.setLastModifiedTime(to, e.getLastModifiedTime());
            }

            percent.accept(bytes <= 0L ? 0 : (int)Math.min(100L, written * 100L / bytes));
         }

         done = true;
         return world.toRealPath();
      } catch (ZipException | IllegalArgumentException e) {
         throw new Refused("chunkatlas.open.zip.broken");
      } finally {
         if (!done) {
            RunFolders.delete(own);
         }
      }
   }

   private static ZipFile open(Path zip) throws IOException {
      try {
         return new ZipFile(zip.toFile(), StandardCharsets.UTF_8);
      } catch (ZipException | IllegalArgumentException e) {
         return new ZipFile(zip.toFile(), StandardCharsets.ISO_8859_1);
      }
   }

   static boolean safe(String name) {
      if (name.isEmpty() || name.startsWith("/") || name.matches("[A-Za-z]:.*") || name.indexOf('\0') >= 0) {
         return false;
      }

      for (String part : name.split("/")) {
         if (part.isEmpty() || part.equals(".") || part.equals("..")) {
            return false;
         }
      }

      return true;
   }

   private static String root(List<Item> files) {
      String level = null;
      String region = null;
      for (Item f : files) {
         String n = f.path();
         int slash = n.lastIndexOf('/') + 1;
         String folder = n.substring(0, slash);
         String file = n.substring(slash);
         if (folder.startsWith("__MACOSX/")) {
            continue;
         }

         if (file.equals("level.dat") && (level == null || depth(folder) < depth(level))) {
            level = folder;
         } else if (RegionFile.coords(file).isPresent() && !folder.endsWith("entities/") && !folder.endsWith("poi/") && (region == null || depth(folder) < depth(region))) {
            region = folder;
         }
      }

      if (level != null || region == null) {
         return level;
      }

      return region.equals("region/") ? "" : region.endsWith("/region/") ? region.substring(0, region.length() - "region/".length()) : region;
   }

   private static long depth(String folder) {
      return folder.chars().filter(c -> c == '/').count();
   }

   public static boolean clear(Path home, Path world) {
      Path own = world == null ? null : world.getParent();
      try {
         if (own == null || !Files.exists(own, LinkOption.NOFOLLOW_LINKS)) {
            return true;
         }

         if (!own.getParent().equals(dir(home).toRealPath())) {
            return false;
         }
      } catch (IOException e) {
         return false;
      }

      return RunFolders.delete(own);
   }

   public static void clearOld(Path home) {
      RunFolders.clearOld(dir(home));
   }
}
