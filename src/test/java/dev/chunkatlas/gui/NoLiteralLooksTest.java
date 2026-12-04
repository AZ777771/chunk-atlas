package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.theme.Keys;
import dev.chunkatlas.theme.Pieces;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class NoLiteralLooksTest {
   private static final Map<String, String> ALLOWED = Map.of(
      "MapInk", "what is marked on the map means the same in every theme",
      "NbtInk", "the colour says which kind of value it is",
      "MobFacesTour", "a development tour; it is not in the mod a player gets",
      "DevTour", "the development tour compares pixels; it is not in the mod a player gets",
      "Terrain", "the land of the minimap, not its frame"
   );
   private static final Set<String> MASKS = Set.of("0XFFFFFF", "0X00FFFFFF", "0XFF000000", "0XFF00FF00");
   private static final Pattern LITERAL = Pattern.compile("(?<![\\w.])(0[xX][0-9A-Fa-f]{6}(?:[0-9A-Fa-f]{2})?)(?![0-9A-Fa-fLl_])|-\\d{7,10}\\b(?![Ll])");

   @Test
   void screensAndHudHaveNoColoursOfTheirOwn() throws IOException {
      List<String> found = new ArrayList<>();
      Set<String> seen = new TreeSet<>();
      for (String folder : List.of("gui", "minimap/gui", "minimap/hud")) {
         try (Stream<Path> files = Files.walk(sources().resolve(folder))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
               String name = file.getFileName().toString().replace(".java", "");
               List<String> colours = colours(Files.readString(file));
               if (ALLOWED.containsKey(name)) {
                  seen.add(name);
               } else {
                  colours.forEach(c -> found.add(name + ":" + c));
               }
            }
         }
      }

      assertEquals(List.of(), found, "use a key of the theme (Glass, Ui, UiPieces), or MapInk for what is marked on the map");
      assertEquals(new TreeSet<>(ALLOWED.keySet()), seen, "every class allowed to write colours is still there");
   }

   private static final Map<String, String> SIZES_ALLOWED = Map.of(
      "Glass: 4", "the marks on a slider's line, only drawn when the theme has no picture of it",
      "RulePanel: 6", "the panel's own narrower knob, only drawn when the theme has no picture of one",
      "RulePanel: 10", "the same knob",
      "TasksPanel: 22", "the width of two digits, between two buttons of the theme's size"
   );

   @Test
   void widgetsHaveNoSizesOfTheirOwn() throws IOException {
      Set<String> found = new TreeSet<>();
      for (Map.Entry<String, String> e : code().entrySet()) {
         sizes(e.getValue()).forEach(s -> found.add(e.getKey() + ": " + s));
      }

      assertEquals(new TreeSet<>(SIZES_ALLOWED.keySet()), found, "use a number of the theme (Glass.BUTTON_H, Glass.ICON ...)");
      for (String shared : List.of("Glass", "Ui", "UiPieces", "ButtonKind")) {
         assertFalse(Pattern.compile("static final int \\w+ = \\d+;").matcher(code().get(shared)).find(), shared + " has a size no theme can change");
      }
   }

   @Test
   void knowsASizeFromAPlace() {
      assertEquals(List.of("20"), sizes("Glass.button(g, font, hits, x - 8, f(y, 2), w, 20, t, KIND, mx, my, go);"));
      assertEquals(List.of("16"), sizes("Glass.icon(g, \"undo\", ax - 4, y + (h - 16) / 2, 16, c);"));
      assertEquals(List.of("22", "15"), sizes("UiPieces.COUNT_BOX.draw(g, vx, sy, 22, 15);"));
      assertEquals(List.of(), sizes("UiPieces.UNDERLINE.draw(g, vx, sy, w, 2); Glass.button(g, font, hits, 30, 40, w, Glass.BUTTON_H, t, KIND, mx, my, go);"));
   }

   private static final Pattern WIDGET = Pattern.compile("\\b(button|icon|control)\\(|(?:UiPieces\\.\\w+|\\))\\.draw\\(");

   private static List<String> sizes(String code) {
      List<String> out = new ArrayList<>();
      Matcher m = WIDGET.matcher(code);
      while (m.find()) {
         List<String> args = arguments(code, m.end());
         int from = m.group(1) == null || m.group(1).equals("control") ? 3 : m.group(1).equals("icon") ? 4 : 5;
         int to = m.group(1) != null && m.group(1).equals("icon") ? 4 : from + 1;
         if (args.size() > to && (from != 5 || args.size() >= 10)) {
            for (int i = from; i <= to; i++) {
               if (args.get(i).matches("[3-9]|[1-9]\\d+")) {
                  out.add(args.get(i));
               }
            }
         }
      }

      return out;
   }

   private static List<String> arguments(String code, int at) {
      List<String> out = new ArrayList<>();
      int depth = 0;
      int from = at;
      for (int i = at; i < code.length(); i++) {
         char c = code.charAt(i);
         if (c == '"') {
            i = code.indexOf('"', i + 1);
            if (i < 0) {
               break;
            }
         } else if (c == '(' || c == '[' || c == '{') {
            depth++;
         } else if ((c == ')' || c == ',') && depth == 0) {
            out.add(code.substring(from, i).strip());
            from = i + 1;
            if (c == ')') {
               break;
            }
         } else if (c == ')' || c == ']' || c == '}') {
            depth--;
         }
      }

      return out;
   }

   @Test
   void everyKeyAndPieceIsReadByDrawingCode() throws IOException {
      StringBuilder all = new StringBuilder();
      code().forEach((name, text) -> all.append(text.replaceAll("public static (int|Drawn) \\w+ =[^;]*;", "")));
      Path gfx = sources().resolve("../../../../../versions/26.3/src/main/java/dev/chunkatlas/port/Gfx.java").normalize();
      Path here = Path.of("src/main/java/dev/chunkatlas/port/Gfx.java");
      all.append(Files.readString(Files.isRegularFile(here) ? here : gfx).replaceAll("public static int \\w+ =[^;]*;", ""));
      List<String> unread = new ArrayList<>();
      for (Keys.Key key : Keys.all()) {
         boolean read = false;
         for (String field : key.fields.split(",")) {
            read |= Pattern.compile("\\b" + field.substring(field.indexOf('.') + 1) + "\\b").matcher(all).find();
         }

         if (!read && Pieces.names().stream().noneMatch(p -> Pieces.normal(p).containsValue("@" + key.name))) {
            unread.add(key.name);
         }
      }

      for (String piece : Pieces.names()) {
         if (!Pattern.compile("UiPieces\\." + piece.toUpperCase(java.util.Locale.ROOT).replace('-', '_') + "\\b").matcher(all).find()) {
            unread.add("piece " + piece);
         }
      }

      assertEquals(List.of(), unread);
   }

   private static Map<String, String> code() throws IOException {
      Map<String, String> out = new TreeMap<>();
      for (String folder : List.of("gui", "minimap/gui", "minimap/hud")) {
         try (Stream<Path> files = Files.walk(sources().resolve(folder))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
               String name = file.getFileName().toString().replace(".java", "");
               if (!name.endsWith("Tour") && !name.equals("UiSheets")) {
                  out.put(name, Files.readString(file).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)(^|\\s)//.*$", ""));
               }
            }
         }
      }

      return out;
   }

   @Test
   void knowsAColourFromAMask() {
      assertEquals(List.of("1: 0x8FB8FF"), colours("g.fill(x, y, w, h, alpha << 24 | 0x8FB8FF);"));
      assertEquals(List.of("2: 0x40FFFFFF"), colours("int a;\nint b = 0x40FFFFFF; // not 0x111111"));
      assertEquals(List.of("1: 0xFFFFFFFF"), colours("g.text(font, s, x, y, 0xFFFFFFFF);"));
      assertEquals(List.of("1: 0xFF000000"), colours("g.text(font, s, x, y, 0xFF000000);"));
      assertEquals(List.of("1: -14737633"), colours("g.fill(0, 0, 1, 1, -14737633);"));
      assertTrue(colours("c & 0xFFFFFF | 0xFF000000 | rgb; key & 0xFFFFFFFFL; (any ? 0xFF000000 : X) | rgb").isEmpty());
   }

   private static List<String> colours(String code) {
      List<String> out = new ArrayList<>();
      String[] lines = code.split("\n", -1);
      for (int i = 0; i < lines.length; i++) {
         String line = lines[i].strip();
         if (line.startsWith("*") || line.startsWith("/*") || line.startsWith("//")) {
            continue;
         }

         int comment = line.indexOf(" // ");
         line = comment < 0 ? line : line.substring(0, comment);
         Matcher m = LITERAL.matcher(line);
         while (m.find()) {
            if (!MASKS.contains(m.group().toUpperCase(java.util.Locale.ROOT)) || !mixed(line, m.start(), m.end())) {
               out.add(i + 1 + ": " + m.group());
            }
         }
      }

      return out;
   }

   private static boolean mixed(String line, int from, int to) {
      String before = line.substring(0, from).stripTrailing();
      String after = line.substring(to).stripLeading();
      return before.endsWith("&") || before.endsWith("|") || after.startsWith("&") || after.startsWith("|") || before.endsWith("&=")
         || line.substring(to).matches("[^;,]*\\)\\s*[|&].*") || before.matches(".*[|&] \\([^;,)]*");
   }

   private static Path sources() {
      Path here = Path.of("src/main/java/dev/chunkatlas");
      return Files.isDirectory(here.resolve("gui")) ? here : Path.of("../../src/main/java/dev/chunkatlas");
   }
}
