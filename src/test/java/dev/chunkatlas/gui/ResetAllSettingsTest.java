package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.minimap.Config;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ResetAllSettingsTest {
   @BeforeAll
   static void home() throws IOException, ReflectiveOperationException {
      System.setProperty("chunkatlas.home", Files.createTempDirectory("reset-all").toString());
      forget();
   }

   @AfterAll
   static void away() throws ReflectiveOperationException {
      forget();
   }

   private static void forget() throws ReflectiveOperationException {
      java.lang.reflect.Field f = Settings.class.getDeclaredField("values");
      f.setAccessible(true);
      f.set(null, null);
   }

   private static final String[] WORDS = {
      "true", "false", "0", "1", "2", "3", "4", "5", "7", "10", "15", "30", "60", "100", "128", "200", "500", "1000", "-1",
      "x", "LAST_CHANGED", "TERRAIN", "TOP_RIGHT", "BOTTOM_LEFT", "never", "1s", "\"x\"", "\"minecraft:zombie\"",
      "0.5", "0.8", "8", "16", "32", "[\"minecraft:zombie\"]"
   };

   private static List<String> candidates(Class<?> type) {
      List<String> all = new ArrayList<>(List.of(WORDS));
      if (type != null && type.isEnum()) {
         for (Object c : type.getEnumConstants()) {
            all.add("\"" + c + "\"");
         }
      }

      List<dev.chunkatlas.engine.InfoLines.Entry> flipped = new ArrayList<>();
      for (dev.chunkatlas.engine.InfoLines.Entry l : dev.chunkatlas.engine.InfoLines.defaults()) {
         flipped.add(new dev.chunkatlas.engine.InfoLines.Entry(l.id(), !l.on()));
      }

      all.add(new com.google.gson.Gson().toJson(flipped));
      for (RadarRules.Mark m : RadarRules.Mark.values()) {
         all.add(m.name());
      }

      return all;
   }

   private static Class<?> fieldType(String key) {
      try {
         return Config.class.getDeclaredField(key.substring(2)).getType();
      } catch (NoSuchFieldException e) {
         return null;
      }
   }

   private static List<String> changeEverything(Map<String, String> fresh, Config[] config) {
      List<String> unchanged = new ArrayList<>();
      for (Map.Entry<String, String> e : fresh.entrySet()) {
         String key = e.getKey();
         boolean changed = false;
         for (String value : candidates(config == null ? null : fieldType(key))) {
            if (config != null) {
               Config next = Config.withOptions(config[0], Map.of(key, value));
               if (!e.getValue().equals(next.options().get(key))) {
                  config[0] = next;
                  changed = true;
                  break;
               }
            } else {
               Settings.apply(Map.of(key, value));
               if (!e.getValue().equals(Settings.options().get(key))) {
                  changed = true;
                  break;
               }
            }
         }

         if (!changed) {
            unchanged.add(key);
         }
      }

      return unchanged;
   }

   private static Map<String, String> notFresh(Map<String, String> fresh, Map<String, String> now) {
      Map<String, String> m = new LinkedHashMap<>();
      for (Map.Entry<String, String> e : now.entrySet()) {
         if (!e.getValue().equals(fresh.get(e.getKey()))) {
            m.put(e.getKey(), e.getValue() + " (fresh " + fresh.get(e.getKey()) + ")");
         }
      }

      return m;
   }

   @Test
   void resetAllPutsEverySettingOfBothFilesBackToAFreshInstall() {
      Map<String, String> freshMap = Settings.options();
      Config fresh = new Config();
      Map<String, String> freshMinimap = fresh.options();

      Config[] config = {new Config()};
      config[0].seedMapAgreed = true;
      List<String> unchanged = new ArrayList<>(changeEverything(freshMap, null));
      unchanged.addAll(changeEverything(freshMinimap, config));
      assertEquals(List.of(), unchanged, "options no value could be set on, so reset was not checked for them");
      assertEquals(freshMap.keySet(), notFresh(freshMap, Settings.options()).keySet());
      assertEquals(freshMinimap.keySet(), notFresh(freshMinimap, config[0].options()).keySet());
      Config now = config[0];
      now.slimeSeed = 12345L;
      now.seedMapAgreed = !fresh.seedMapAgreed;
      now.xaeroAsked = !fresh.xaeroAsked;

      for (int tab = 0; tab < SettingsScreen.TAB_COUNT; tab++) {
         if (tab != SettingsScreen.BACKUPS && tab != SettingsScreen.KEYS) {
            now = SettingsScreen.resetOptions(tab, now);
         }
      }

      now = SettingsScreen.sweep(now);
      assertEquals(Map.of(), notFresh(freshMap, Settings.options()));
      assertEquals(Map.of(), notFresh(freshMinimap, now.options()));
      assertEquals(12345L, now.slimeSeed);
      assertEquals(!fresh.seedMapAgreed, now.seedMapAgreed);
      assertEquals(!fresh.xaeroAsked, now.xaeroAsked);
   }

   @Test
   void resetThisTabPutsTimeOfDayAndCloudsBack() {
      Settings.liveTime(60);
      Settings.clouds(true);
      Settings.cloudShadows(true);
      Settings.waves(false);
      Settings.shoreLines(false);
      Settings.shimmer(false);
      SettingsScreen.resetOptions(SettingsScreen.MAP, new Config());
      assertEquals(Settings.OWN_TIME, Settings.liveTime());
      assertEquals(false, Settings.clouds() || Settings.cloudShadows());
      assertEquals(true, Settings.waves() && Settings.shoreLines() && Settings.shimmer());
   }
}
