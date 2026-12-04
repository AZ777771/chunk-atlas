package dev.chunkatlas;

import dev.chunkatlas.engine.Profiles;
import dev.chunkatlas.engine.Safe;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.Minimap;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProfileStore {
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private static final String SUFFIX = ".profile";
   private static Map<String, Map<String, String>> saved;
   private static int reloads;
   private static int[] stamp;
   private static String matched;

   private ProfileStore() {
   }

   private static Path dir() {
      return ChunkAtlas.settingsDir().resolve(dev.chunkatlas.engine.SettingsFiles.PROFILES);
   }

   public static Map<String, String> now() {
      Map<String, String> m = new LinkedHashMap<>(Settings.options());
      m.putAll(Config.get().options());
      return m;
   }

   public static synchronized Map<String, Map<String, String>> saved() {
      if (saved == null) {
         saved = read();
      }

      return saved;
   }

   public static synchronized void reload() {
      saved = null;
      reloads++;
   }

   public static String existing(String name) {
      return Profiles.same(new ArrayList<>(saved().keySet()), name);
   }

   public static synchronized String matching() {
      int[] now = {Settings.changes(), Config.changes(), reloads};
      if (!java.util.Arrays.equals(now, stamp)) {
         matched = Profiles.match(now(), saved(), Settings.lastProfile());
         stamp = new int[]{Settings.changes(), Config.changes(), reloads};
      }

      return matched;
   }

   public static void apply(String name, Map<String, String> profile) {
      Settings.lastProfile(name);
      Settings.apply(profile);
      Config.adopt(profile);
      Minimap.CACHE.clear();
   }

   public static boolean save(String name, Map<String, String> options) {
      String old = existing(name);
      if (old == null && saved().size() >= Profiles.SAVED_MAX) {
         return false;
      }

      String use = old != null ? old : name;
      try {
         Safe.write(dir().resolve(use + SUFFIX), Profiles.toText(options).getBytes(StandardCharsets.UTF_8));
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not save profile {}: {}", use, e.toString());
         return false;
      }

      reload();
      return true;
   }

   public static boolean delete(String name) {
      try {
         Files.deleteIfExists(dir().resolve(name + SUFFIX));
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not delete profile {}: {}", name, e.toString());
         return false;
      }

      if (name.equals(Settings.lastProfile())) {
         Settings.lastProfile(null);
      }

      reload();
      return true;
   }

   private static Map<String, Map<String, String>> read() {
      Map<String, Map<String, String>> out = new LinkedHashMap<>();
      Path dir = dir();
      if (!Files.isDirectory(dir)) {
         return out;
      }

      List<Path> files = new ArrayList<>();
      try (DirectoryStream<Path> all = Files.newDirectoryStream(dir, "*" + SUFFIX)) {
         all.forEach(files::add);
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not list the profiles: {}", e.toString());
         return out;
      }

      files.sort(null);
      for (Path file : files) {
         String fileName = file.getFileName().toString();
         String name = fileName.substring(0, fileName.length() - SUFFIX.length());
         try {
            Map<String, String> options = Profiles.fromText(Files.readString(file, StandardCharsets.UTF_8));
            if (options == null || !name.equals(Profiles.name(name))) {
               LOG.warn("Skipping profile file {}: not a profile or its name is not allowed", fileName);
            } else {
               out.put(name, options);
            }
         } catch (IOException | RuntimeException e) {
            LOG.warn("Skipping profile file {}: {}", fileName, e.toString());
         }
      }

      return out;
   }
}
