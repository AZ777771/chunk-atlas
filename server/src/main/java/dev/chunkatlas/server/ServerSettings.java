package dev.chunkatlas.server;

import dev.chunkatlas.engine.SettingsFiles;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

final class ServerSettings {
   private static final Properties PROPS = new Properties();
   private static boolean loaded;

   private ServerSettings() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve(SettingsFiles.FOLDER).resolve(SettingsFiles.SERVER);
   }

   private static synchronized Properties props() {
      if (!loaded) {
         loaded = true;
         Path config = FabricLoader.getInstance().getConfigDir();
         SettingsFiles.moveServer(config, config.resolve(SettingsFiles.FOLDER), org.slf4j.LoggerFactory.getLogger("Chunk Atlas")::warn);
         Path f = file();
         if (Files.isRegularFile(f)) {
            try (InputStream in = Files.newInputStream(f)) {
               PROPS.load(in);
            } catch (IOException ignored) {
            }
         }

         PROPS.putIfAbsent("live", "false");
         PROPS.putIfAbsent("max_chunks", "4096");
         PROPS.putIfAbsent("max_megabytes", "64");
         PROPS.putIfAbsent("generate_max_chunks", "100000");
         PROPS.putIfAbsent("live_chunks_per_tick", "32");
         PROPS.putIfAbsent("border_message", dev.chunkatlas.engine.Borders.Options.DEFAULT.message());
         PROPS.putIfAbsent("border_sound", dev.chunkatlas.engine.Borders.Options.DEFAULT.sound());
         PROPS.putIfAbsent("border_effect", dev.chunkatlas.engine.Borders.Options.DEFAULT.effect());
         PROPS.putIfAbsent("border_edge_particles", "false");
         PROPS.putIfAbsent("border_edge_particle", dev.chunkatlas.engine.Borders.Options.DEFAULT.edgeParticle());
         PROPS.putIfAbsent("border_ops_cross", "false");
         PROPS.putIfAbsent("border_message_in", "action_bar");
         PROPS.putIfAbsent("border_edge_range", "16");
         PROPS.putIfAbsent("border_edge_colour", "");
         PROPS.putIfAbsent("border_mobs_outside", "true");
         PROPS.putIfAbsent("pause_other_players", "false");
         PROPS.putIfAbsent("pause_slow_ms", "0");
         PROPS.putIfAbsent("pause_low_memory_percent", "0");
         save();
      }

      return PROPS;
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         try (OutputStream out = Files.newOutputStream(file())) {
            PROPS.store(out, String.join("\n",
               "Chunk Atlas Server. live: make edits right away (true) or when the server stops (false).",
               "border_ops_cross: operators may cross a border (true) or are stopped like anyone (false).",
               "border_message_in: where the border's message shows, action_bar or chat.",
               "border_edge_range: how near the edge (8, 16 or 32 blocks) its particles show.",
               "border_edge_colour: the edge particles' colour as RRGGBB, for a particle that takes one (minecraft:dust); empty for its own.",
               "border_mobs_outside: mobs may spawn naturally outside a border (true) or not (false).",
               "pause_other_players: chunk tasks pause while players besides the one who started them are online.",
               "pause_slow_ms: chunk tasks pause while the average tick over the last 5 seconds is above this many ms (40 or 50; 0 is off).",
               "pause_low_memory_percent: chunk tasks pause while less than this share of memory is free (10 or 20; 0 is off).",
               "A paused task goes on once its reason has been gone for 10 seconds."));
         }
      } catch (IOException ignored) {
      }
   }

   static boolean live() {
      return Boolean.parseBoolean(props().getProperty("live", "false"));
   }

   static synchronized void live(boolean on) {
      props().setProperty("live", Boolean.toString(on));
      save();
   }

   static int maxChunks() {
      return number("max_chunks", 4096, 1, 65536);
   }

   static int maxBytes() {
      return number("max_megabytes", 64, 1, 1024) << 20;
   }

   static int liveChunksPerTick() {
      return number("live_chunks_per_tick", 32, 1, 1024);
   }

   static int generateMaxChunks() {
      return number("generate_max_chunks", 100000, 1, dev.chunkatlas.engine.ChunkGeneration.MAX);
   }

   static dev.chunkatlas.engine.Borders.Options borderOptions() {
      Properties p = props();
      return new dev.chunkatlas.engine.Borders.Options(
         p.getProperty("border_message", ""), p.getProperty("border_sound", ""), p.getProperty("border_effect", ""),
         Boolean.parseBoolean(p.getProperty("border_edge_particles", "false")), p.getProperty("border_edge_particle", ""),
         Boolean.parseBoolean(p.getProperty("border_ops_cross", "false")), "chat".equalsIgnoreCase(p.getProperty("border_message_in", "action_bar").strip()),
         number("border_edge_range", 16, 8, 32), colour(p.getProperty("border_edge_colour", "")), Boolean.parseBoolean(p.getProperty("border_mobs_outside", "true"))
      );
   }

   static dev.chunkatlas.engine.TaskPause.Rules pauseRules() {
      return new dev.chunkatlas.engine.TaskPause.Rules(
         Boolean.parseBoolean(props().getProperty("pause_other_players", "false")), number("pause_slow_ms", 0, 0, 1000), number("pause_low_memory_percent", 0, 0, 90)
      );
   }

   private static int colour(String text) {
      try {
         return text == null || text.isBlank() ? -1 : Integer.parseInt(text.strip().replace("#", ""), 16) & 0xFFFFFF;
      } catch (NumberFormatException e) {
         return -1;
      }
   }

   private static int number(String key, int otherwise, int lo, int hi) {
      try {
         return Math.max(lo, Math.min(hi, Integer.parseInt(props().getProperty(key, Integer.toString(otherwise)).trim())));
      } catch (NumberFormatException e) {
         return otherwise;
      }
   }
}
