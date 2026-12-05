package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.StyleRows;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookTabTest {
   private static String key(StyleRows.Row r) {
      boolean group = r.kind() == StyleRows.Kind.SWITCH && r.group().equals(r.name());
      return "chunkatlas.look." + (group ? "group." : r.toggle() != null ? "switch." : "") + r.name();
   }

   @Test
   void everyRowHasItsWordsAndNoOtherOfItsGroupHasThem() throws IOException {
      JsonObject lang;
      try (InputStream in = LookTabTest.class.getResourceAsStream("/assets/chunkatlas/lang/en_us.json")) {
         lang = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
      }

      for (String id : Style.SHIPPED) {
         Set<String> seen = new HashSet<>();
         for (StyleRows.Row r : StyleRows.all()) {
            assertTrue(lang.has(key(r)), key(r));
            boolean group = key(r).startsWith("chunkatlas.look.group.");
            if (!group && r.needs().met(Style.shipped(id))) {
               assertTrue(seen.add(r.group() + " " + lang.get(key(r)).getAsString()), id + ": " + key(r));
            }
         }
      }
   }

   @Test
   void whatIsTypedIsRead() {
      assertEquals(0.35, LookTab.number("0.35"));
      assertEquals(0.35, LookTab.number(" 0,35 "));
      assertEquals(35.0, LookTab.number("35 %"));
      assertEquals(28.0, LookTab.number("28°"));
      assertEquals(18.5, LookTab.number("18:30"));
      for (String no : new String[]{"", "x", "1e999", "NaN", ":", "1:2:3", "0.3.4"}) {
         assertTrue(Double.isNaN(LookTab.number(no)), no);
      }
   }

   @Test
   void hoursAreWrittenAsOnAClock() {
      assertEquals("18:00", LookTab.hour(18.0));
      assertEquals("5:15", LookTab.hour(5.25));
   }
}
