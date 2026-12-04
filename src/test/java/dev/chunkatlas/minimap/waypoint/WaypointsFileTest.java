package dev.chunkatlas.minimap.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class WaypointsFileTest {
   private static final String HOME = "{\"name\":\"Home\"}";

   private static Waypoints.Loaded read(String text) {
      return Waypoints.fromText(text);
   }

   @Test
   void aPlainListIsEverySet() {
      Waypoints.Loaded l = read("[" + HOME + "]");
      assertNull(l.set());
      assertEquals("Home", l.list().get(0).name);
   }

   @Test
   void anObjectHasASetAndWaypointsInAnyOrder() {
      assertEquals("Base", read("{\"set\":\"Base\",\"waypoints\":[" + HOME + "]}").set());
      Waypoints.Loaded l = read("{\"waypoints\":[" + HOME + "],\"set\":\"Base\"}");
      assertEquals("Base", l.set());
      assertEquals(1, l.list().size());
   }

   @Test
   void unknownKeysOfEveryTypeAreIgnored() {
      for (String extra : new String[]{"\"v\":1", "\"v\":1.5e3", "\"v\":true", "\"v\":null", "\"v\":\"s\"", "\"v\":[1,{}]", "\"v\":{\"a\":[]}"}) {
         Waypoints.Loaded l = read("{\"set\":\"a\"," + extra + ",\"waypoints\":[]," + extra.replace("\"v\"", "\"w\"") + "}");
         assertEquals("a", l.set(), extra);
         assertEquals(0, l.list().size(), extra);
      }
   }

   @Test
   void aSetThatIsNotANonBlankStringIsEverySet() {
      assertNull(read("{\"waypoints\":[],\"set\":null}").set());
      assertNull(read("{\"waypoints\":[],\"set\":5}").set());
      assertNull(read("{\"waypoints\":[],\"set\":\" \"}").set());
   }

   @Test
   void aByteOrderMarkIsDropped() {
      assertEquals(1, read("﻿[" + HOME + "]").list().size());
      assertEquals("a", read("﻿{\"set\":\"a\",\"waypoints\":[]}").set());
   }

   @Test
   void anEmptyFileIsAnEmptyList() {
      for (String text : new String[]{"", "  \n", "﻿"}) {
         assertEquals(0, read(text).list().size());
         assertNull(read(text).set());
      }
   }

   @Test
   void garbageAndABadWaypointsValueAreUnreadable() {
      for (String bad : new String[]{"hello", "5", "null", "\"a\"", "{}", "{\"set\":\"a\"}", "{\"waypoints\":5}", "{\"waypoints\":{}}", "{\"waypoints\":null}"}) {
         assertNull(read(bad), bad);
      }
      for (String bad : new String[]{"[", "{\"set\":", "[1 2]", "[}"}) {
         try {
            assertNull(read(bad), bad);
         } catch (RuntimeException expected) {
         }
      }
   }
}
