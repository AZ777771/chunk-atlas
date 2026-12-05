package dev.chunkatlas.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class LabLook {
   private LabLook() {
   }

   private static int colour(String json, String key) {
      Matcher m = Pattern.compile("\"(?:minecraft:visual/)?" + key + "\"\\s*:\\s*(?:\"#([0-9a-fA-F]{6,8})\"|(\\d+))").matcher(json);
      return !m.find() ? LookColours.NONE : (int)(m.group(1) != null ? Long.parseLong(m.group(1), 16) : Long.parseLong(m.group(2))) & 0xFFFFFF;
   }

   private static String value(String json, String key, String other) {
      Matcher m = Pattern.compile("\"(?:minecraft:visual/)?" + key + "\"\\s*:\\s*\"?([^\",\\s}]+)").matcher(json);
      return m.find() ? m.group(1) : other;
   }

   public static LookColours read(String what) throws IOException {
      String[] p = what.split(",");
      String type = "data/" + p[0].replace(":", "/dimension_type/") + ".json";
      String dimension = null;
      Map<Integer, LookColours.Biome> biomes = new HashMap<>();
      for (int i = 3; i < p.length; i++) {
         try (ZipFile zip = new ZipFile(p[i])) {
            for (ZipEntry e : Collections.list(zip.entries())) {
               String n = e.getName();
               Matcher m = Pattern.compile("data/([^/]+)/worldgen/biome/(.+)\\.json").matcher(n);
               boolean biome = m.matches();
               if (biome || n.equals(type)) {
                  String json = new String(zip.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
                  if (biome) {
                     biomes.put((int)BiomeIndex.of(m.group(1) + ":" + m.group(2)),
                        new LookColours.Biome(colour(json, "fog_color"), colour(json, "sky_color"), colour(json, "water_fog_color")));
                  } else {
                     dimension = json;
                  }
               }
            }
         }
      }

      if (dimension == null) {
         throw new IllegalArgumentException(type);
      }

      return new LookColours(
         new LookColours.Dimension(colour(dimension, "fog_color"), colour(dimension, "sky_color"), colour(dimension, "water_fog_color"),
            colour(dimension, "ambient_light_color"), colour(dimension, "sky_light_color"), Double.parseDouble(value(dimension, "fog_end_distance", "0")),
            value(dimension, "has_skylight", "true").equals("true"), !value(dimension, "skybox", "none").equals("none"), Integer.parseInt(p[1]),
            Integer.parseInt(p[2]), Double.parseDouble(value(dimension, "cloud_height", "NaN"))),
         biomes);
   }
}
