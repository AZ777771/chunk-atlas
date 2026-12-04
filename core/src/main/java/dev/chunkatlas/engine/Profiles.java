package dev.chunkatlas.engine;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

public final class Profiles {
   public static final String VANILLA_NAME = "Vanilla";
   public static final String FULL_NAME = "Full";
   public static final String CUSTOM = "Custom";
   public static final int NAME_MAX = 24;
   public static final int SAVED_MAX = 12;
   public static final String FILE_MARK = "chunkatlas-profile=1";

   private static final String[] MOB_KINDS = {"hostile", "passive", "neutral", "villagers", "tamed"};

   public static final Map<String, String> VANILLA = built(true);
   public static final Map<String, String> FULL = built(false);

   private Profiles() {
   }

   private static Map<String, String> built(boolean vanilla) {
      Map<String, String> m = new LinkedHashMap<>();
      m.put("s.map.unexplored", vanilla ? Integer.toString(Unexplored.HIDDEN) : Integer.toString(Unexplored.SHOWN));
      m.put("s.map.explore_range", "0");
      m.put("s.edit_mode", Boolean.toString(!vanilla));
      m.put("s.map.mobs", "false");
      m.put("m.seedMap", "false");
      m.put("m.slimeChunks", "false");
      m.put("m.radarGroups.players.on", "true");
      for (String kind : MOB_KINDS) {
         m.put("m.radarGroups." + kind + ".on", Boolean.toString(!vanilla));
      }

      return Collections.unmodifiableMap(m);
   }

   public static Map<String, String> builtIn(String name) {
      return VANILLA_NAME.equals(name) ? VANILLA : FULL_NAME.equals(name) ? FULL : null;
   }

   private static final String[] OLDER_KINDS = {"players", "hostile", "passive", "neutral", "villagers", "tamed"};

   public static void looks(Map<String, String> saved, String prefix) {
      String detailed = saved.remove(prefix + "look.detailed");
      String style = saved.get(prefix + "look.style");
      boolean none = style == null ? detailed != null : style.isBlank();
      boolean item = detailed != null && !Boolean.parseBoolean(detailed.strip());
      if (none || item) {
         saved.put(prefix + "look.style", item ? "vanilla" : "classic");
         saved.put(prefix + "look.leans", "false");
      }
   }

   public static Map<String, String> upgraded(Map<String, String> profile) {
      if (profile.containsKey("s.look.detailed") || profile.containsKey("s.look.style")) {
         profile = new LinkedHashMap<>(profile);
         looks(profile, "s.");
      }

      String old = profile.get("m.radarStyle");
      boolean noFilter = profile.containsKey("m.radarRange") && !profile.containsKey("m.radarFilter");
      if (old == null && !noFilter) {
         return profile;
      }

      Map<String, String> out = new LinkedHashMap<>(profile);
      if (noFilter) {
         out.put("m.radarFilter", "\"OFF\"");
      }

      if (old == null) {
         return out;
      }

      out.remove("m.radarStyle");
      String mark = old.replace("\"", "");
      mark = "ICONS".equals(mark) ? "FACES" : mark;
      if ("FACES".equals(mark) || "DOTS".equals(mark) || "ARROWS".equals(mark)) {
         for (String id : OLDER_KINDS) {
            out.putIfAbsent("m.radarGroups." + id + ".style", mark);
         }
      }

      return out;
   }

   public static boolean holds(Map<String, String> now, Map<String, String> profile) {
      Map<String, String> held = upgraded(profile);
      if (held.isEmpty()) {
         return false;
      }

      for (Map.Entry<String, String> e : held.entrySet()) {
         if (!e.getValue().equals(now.get(e.getKey()))) {
            return false;
         }
      }

      return true;
   }

   public static String match(Map<String, String> now, Map<String, Map<String, String>> saved) {
      return match(now, saved, null);
   }

   public static String match(Map<String, String> now, Map<String, Map<String, String>> saved, String last) {
      if (last != null) {
         Map<String, String> chosen = builtIn(last);
         if (chosen == null) {
            chosen = saved.get(last);
         }

         if (chosen != null && holds(now, chosen)) {
            return last;
         }
      }

      if (holds(now, VANILLA)) {
         return VANILLA_NAME;
      }

      if (holds(now, FULL)) {
         return FULL_NAME;
      }

      Map<String, Map<String, String>> sorted = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
      sorted.putAll(saved);
      for (Map.Entry<String, Map<String, String>> e : sorted.entrySet()) {
         if (holds(now, e.getValue())) {
            return e.getKey();
         }
      }

      return CUSTOM;
   }

   public static String name(String typed) {
      if (typed == null) {
         return null;
      }

      String t = typed.strip();
      if (t.isEmpty() || t.codePointCount(0, t.length()) > NAME_MAX) {
         return null;
      }

      for (int i = 0; i < t.length(); ) {
         int c = t.codePointAt(i);
         if (!Character.isLetterOrDigit(c) && c != ' ' && c != '-' && c != '_') {
            return null;
         }

         i += Character.charCount(c);
      }

      for (String reserved : new String[]{VANILLA_NAME, FULL_NAME, CUSTOM}) {
         if (t.equalsIgnoreCase(reserved)) {
            return null;
         }
      }

      return device(t) ? null : t;
   }

   private static boolean device(String name) {
      String up = name.toUpperCase(Locale.ROOT);
      return up.equals("CON") || up.equals("PRN") || up.equals("AUX") || up.equals("NUL")
         || up.length() == 4 && (up.startsWith("COM") || up.startsWith("LPT")) && up.charAt(3) >= '1' && up.charAt(3) <= '9';
   }

   public static String same(List<String> names, String name) {
      String lower = name.toLowerCase(Locale.ROOT);
      for (String n : names) {
         if (n.toLowerCase(Locale.ROOT).equals(lower)) {
            return n;
         }
      }

      return null;
   }

   public static String toText(Map<String, String> profile) {
      Properties p = new Properties();
      p.putAll(profile);
      StringWriter out = new StringWriter();
      try {
         p.store(out, null);
      } catch (IOException e) {
         throw new IllegalStateException(e);
      }

      StringBuilder text = new StringBuilder(FILE_MARK).append('\n');
      for (String line : out.toString().split("\\R")) {
         if (!line.startsWith("#") && !line.isEmpty()) {
            text.append(line).append('\n');
         }
      }

      return text.toString();
   }

   public static Map<String, String> fromText(String text) {
      if (text == null) {
         return null;
      }

      Properties p = new Properties();
      try {
         p.load(new StringReader(text));
      } catch (IOException | IllegalArgumentException e) {
         return null;
      }

      if (!"1".equals(p.getProperty("chunkatlas-profile"))) {
         return null;
      }

      Map<String, String> out = new TreeMap<>();
      for (String key : p.stringPropertyNames()) {
         if (key.startsWith("s.") || key.startsWith("m.")) {
            out.put(key, p.getProperty(key));
         }
      }

      return out;
   }
}
