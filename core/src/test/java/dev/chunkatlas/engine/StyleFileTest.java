package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class StyleFileTest {
   private static final double HOUR = 18.0;

   private static StyleRows.Row row(String name) {
      return StyleRows.all().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
   }

   private static StyleFile changed(StyleRows.Row r, StyleFile f) {
      if (r.isColour()) {
         return r.withRgb(f, HOUR, r.rgb(f, HOUR) == 0x40FF80 ? 0x8040FF : 0x40FF80);
      }

      double v = r.value(f, HOUR);
      double to = r.least() + (r.most() - r.least()) * 0.25;
      return r.with(f, HOUR, Math.abs(v - to) < 0.01 ? r.least() + (r.most() - r.least()) * 0.75 : to);
   }

   @Test
   void everyKeyAndPartReachesTheFileAndComesBack() throws IOException {
      for (String id : Style.SHIPPED) {
         StyleFile base = StyleFile.shipped(id);
         assertEquals("", base.changes(base), id);
         StyleFile all = base;
         for (StyleRows.Row r : StyleRows.all()) {
            if (r.key() == null && r.part() == null) {
               continue;
            }

            StyleFile f = changed(r, base);
            if (r.kind() == StyleRows.Kind.LIGHT && r.value(base, HOUR) == 0.0) {
               continue;
            }

            assertNotEquals(base, f, id + " " + r.name());
            assertTrue(r.changed(f, base, HOUR), r.name());
            assertEquals(f, base.on(f.changes(base)), id + " " + r.name());
            assertEquals(f, StyleFile.read(f.write("My look")), id + " " + r.name());
            StyleFile undone = r.undone(f, base, HOUR);
            assertFalse(r.changed(undone, base, HOUR), r.name());
            if (r.part() == null || base.style().hours().place(HOUR) >= 0) {
               assertEquals(base, undone, id + " " + r.name());
            }

            all = changed(r, all);
         }

         assertEquals(all, base.on(all.changes(base)), id);
         assertEquals(all, StyleFile.read(all.write("")), id);
      }
   }

   @Test
   void everyNumberHasARow() {
      Set<String> rows = StyleRows.all().stream().map(r -> r.key() != null ? r.key().name : r.part() != null ? r.part().name() : "").collect(Collectors.toSet());
      for (Hours.Part p : Hours.parts()) {
         assertTrue(rows.contains(p.name()), p.name());
      }

      Set<String> elsewhere = Set.of("sun-south", "live-time", "live-light", "game-light", "plain-water");
      for (Style.Key k : Style.keys()) {
         assertTrue(rows.contains(k.name) != elsewhere.contains(k.name), k.name);
      }
   }

   @Test
   void whatTheTableDoesNotKnowShowsUnderMore() {
      List<StyleRows.Row> without = StyleRows.table().stream().filter(r -> r.key() != Style.GRAIN && r.key() != Style.INK_COLOUR).toList();
      Hours.Part light = new Hours.Part("moon-light", 900, 3, 1.0, 0.0, 8.0);
      Hours.Part way = new Hours.Part("drift", 903, 2, 0.0, -1.0, 1.0);
      List<Hours.Part> parts = new java.util.ArrayList<>(Hours.parts());
      parts.add(light);
      parts.add(way);
      List<StyleRows.Row> more = StyleRows.all(without, Style.keys(), parts).stream().filter(r -> r.group().equals(StyleRows.MORE)).toList();
      assertEquals(List.of("more", "grain", "ink-colour", "hour.moon-light", "hour.moon-light.much", "hour.drift.1", "hour.drift.2"), more.stream().map(StyleRows.Row::name).toList());
      assertEquals(StyleRows.Kind.COLOUR, more.get(2).kind());
   }

   @Test
   void onlyWhatWasChangedIsInTheChanges() throws IOException {
      StyleFile base = StyleFile.shipped("golden");
      StyleFile f = row("hour.foam").with(base, 18.0, 0.5);
      String text = f.changes(base);
      assertEquals("{\n  \"hours\": [\n    {\"hour\": 18, \"foam\": 0.5}\n  ]\n}\n", text);
      assertEquals(0.5, base.on(text).style().hours().at(18.0)[Hours.FOAM.at()]);
      assertEquals(base.style().hours().at(9.0)[Hours.FOAM.at()], base.on(text).style().hours().at(9.0)[Hours.FOAM.at()]);
   }

   @Test
   void hoursCanComeAndGo() throws IOException {
      StyleFile base = StyleFile.shipped("golden");
      Style s = base.style();
      StyleFile f = base.with(s.with(s.hours().with(14.0).without(9.0)));
      StyleFile back = base.on(f.changes(base));
      assertEquals(f, back);
      assertEquals(-1, back.style().hours().place(9.0));
      assertTrue(back.style().hours().place(14.0) >= 0);
   }

   @Test
   void switchesKeepTheirNumbers() throws IOException {
      for (String id : Style.SHIPPED) {
         StyleFile base = StyleFile.shipped(id);
         for (StyleRows.Row r : StyleRows.all()) {
            StyleRows.Switch w = r.toggle();
            if (w == null || !w.isOn(base)) {
               continue;
            }

            StyleFile off = w.turn(base, false, base.style());
            assertFalse(w.isOn(off), id + " " + w.name());
            assertEquals(base.style(), off.style(), id + " " + w.name());
            assertNotEquals(base.shown(), off.shown(), id + " " + w.name());
            assertEquals(off, base.on(off.changes(base)));
            assertEquals(off, StyleFile.read(off.write("")));
            assertEquals(base, w.turn(off, true, base.style()), id + " " + w.name());
         }
      }
   }

   @Test
   void aSwitchOverNothingGetsSomething() {
      StyleFile vanilla = StyleFile.shipped("vanilla");
      StyleRows.Switch ink = StyleRows.named("outlines");
      assertFalse(ink.isOn(vanilla));
      StyleFile on = ink.turn(vanilla, true, vanilla.style());
      assertTrue(ink.isOn(on));
      assertEquals(0.25, on.shown().get(Style.INK));
   }

   @Test
   void cloudsStayWhenOnlyTheirShadowsGo() {
      StyleFile golden = StyleFile.shipped("golden");
      Style s = golden.off("cloud-shadows", true).shown();
      assertTrue(s.get(Style.CLOUDS) > 0.0);
      assertEquals(0.0, s.get(Style.LIVE_CLOUDS));
      s = golden.off("clouds", true).shown();
      assertEquals(0.0, s.get(Style.CLOUDS));
      assertTrue(s.get(Style.LIVE_CLOUDS) > 0.0);
   }

   @Test
   void theSunAndItsColour() {
      StyleFile f = StyleFile.shipped("golden");
      StyleRows.Row from = row("sun-east");
      StyleFile east = from.with(f, 0.0, 90.0);
      assertEquals(90.0, from.value(east, 0.0), 0.1);
      assertEquals(row("sun-up").value(f, 0.0), row("sun-up").value(east, 0.0), 0.1);
      assertTrue(east.style().get(Style.SUN_EAST) > 0.5);
      StyleRows.Row colour = row("hour.sun-light");
      StyleRows.Row much = row("hour.sun-light.much");
      StyleFile blue = colour.withRgb(f, HOUR, 0x4080FF);
      assertEquals(1.74, much.value(blue, HOUR), 1e-9);
      assertEquals(0x4080FF, colour.rgb(blue, HOUR));
      assertEquals(0x4080FF, colour.rgb(much.with(blue, HOUR, 0.5), HOUR));
      assertSame(f, colour.withRgb(f, HOUR, colour.rgb(f, HOUR)));
   }

   @Test
   void aRowIsUndoneWithoutTheOneBesideIt() {
      StyleFile base = StyleFile.shipped("golden");
      for (String[] two : new String[][]{{"sun-east", "sun-up"}, {"hour.sun-light", "hour.sun-light.much"}}) {
         StyleRows.Row a = row(two[0]);
         StyleRows.Row b = row(two[1]);
         StyleFile one = a.isColour() ? a.withRgb(base, HOUR, 0x4080FF) : a.with(base, HOUR, 90.0);
         assertTrue(a.changed(one, base, HOUR) && !b.changed(one, base, HOUR), two[0]);
         StyleFile both = b.with(one, HOUR, b.value(base, HOUR) * 1.5);
         assertTrue(a.changed(both, base, HOUR) && b.changed(both, base, HOUR), two[0]);
         StyleFile left = a.undone(both, base, HOUR);
         assertTrue(!a.changed(left, base, HOUR) && b.changed(left, base, HOUR), two[0]);
         assertEquals(b.value(both, HOUR), b.value(left, HOUR), 0.01);
         assertEquals(base, b.undone(left, base, HOUR), two[0]);
         assertEquals(base, a.undone(b.undone(both, base, HOUR), base, HOUR), two[0]);
      }
   }

   @Test
   void theLightOfTheHoursReplacesTheSettings() {
      assertFalse(row("sun").needs().met(Style.shipped("golden")));
      assertFalse(row("game").toggle().isOn(StyleFile.shipped("golden")));
      assertTrue(row("sun").needs().met(Style.shipped("vanilla")));
      assertFalse(row("hour.foam").needs().met(Style.shipped("vanilla")));
      assertTrue(row("game-net").needs().met(Style.shipped("vanilla-game")));
      assertFalse(row("hour.foam").needs().met(Style.shipped("vanilla-game")));
      assertFalse(row("waves").needs().met(Style.shipped("vanilla")));
   }

   @Test
   void textThatMakesNoSenseIsAProblem() {
      for (String text : new String[]{"", "{", "nonsense", "[]", "{\"hours\": [{\"hour\": \"x\"}]}", "{\"without-hours\": [\"x\"]}", "{\"off\": [\"water\""}) {
         assertThrows(IOException.class, () -> StyleFile.read(text), text);
         assertThrows(IOException.class, () -> StyleFile.shipped("golden").on(text), text);
      }
   }

   @Test
   void waterOffLeavesNoWavesNorLinesAtTheShore() {
      for (String id : Style.SHIPPED) {
         StyleFile f = StyleFile.shipped(id);
         Style off = f.off("water", true).shown();
         assertEquals(0.0, off.get(Style.LIVE_WATER) + off.get(Style.MOTION_WATER) + off.get(Style.LIVE_WAVES) + off.get(Style.SHORE_LINES) + off.get(Style.SHORE_FOAM), id);
         if (!row("water").toggle().isOn(f)) {
            continue;
         }

         assertEquals(f.style(), row("water").toggle().turn(row("water").toggle().turn(f, false, null), true, null).style(), id);
      }

      assertTrue(row("water").toggle().isOn(StyleFile.shipped("realistic")), "it has no lines at the shore of its own");
   }

   @Test
   void namesTravelWithTheText() throws IOException {
      StyleFile f = StyleFile.shipped("golden").off("water", true);
      String text = f.write("My golden hour");
      assertEquals("My golden hour", StyleFile.name(text));
      assertEquals("golden", StyleFile.read(text).from());
      assertEquals("", StyleFile.name("{"));
      assertEquals(Set.of(), StyleFile.read("{\"off\": [\"a\\\"b\"]}").off());
   }
}
