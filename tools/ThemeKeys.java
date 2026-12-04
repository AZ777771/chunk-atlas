import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ThemeKeys {
   private static final Pattern SECTION = Pattern.compile("\\s*// ---- (.+?) ----");
   private static final Pattern DOC = Pattern.compile("\\s*/\\*\\* (.+?) \\*/");
   private static final Pattern COLOUR = Pattern.compile("= colour\\(\"([a-z-]+)\", \"[^\"]+\", 0x([0-9A-F]{8})\\)");
   private static final Pattern NUMBER = Pattern.compile("= number\\(\"([a-z-]+)\", \"[^\"]+\", (\\d+), (\\d+), (\\d+)\\)");
   private static final Pattern PIECE = Pattern.compile("= (?:piece|follows)\\(\"([a-z-]+)\"");

   public static void main(String[] args) throws IOException {
      Path root = Path.of(args.length > 0 ? args[0] : ".");
      Path page = root.resolve("docs/themes.md");
      String was = Files.readString(page);
      Path theme = root.resolve("core/src/main/java/dev/chunkatlas/theme");
      String now = part(was, "keys", list(Files.readString(theme.resolve("Keys.java")), true));
      now = part(now, "pieces", list(Files.readString(theme.resolve("Pieces.java")), false));
      now = part(now, "example", "```json\n" + Files.readString(root.resolve("core/src/test/resources/dev/chunkatlas/theme/example/theme.json")).strip() + "\n```\n");
      if (args.length > 1) {
         if (!now.equals(was)) {
            System.out.println("docs/themes.md is out of date: run java tools/ThemeKeys.java");
            System.exit(1);
         }
      } else {
         Files.writeString(page, now);
      }
   }

   private static String part(String page, String name, String text) {
      String from = "<!-- " + name + ": written by tools/ThemeKeys.java -->\n";
      String to = "<!-- end of " + name + " -->";
      int a = page.indexOf(from) + from.length();
      int b = page.indexOf(to);
      if (a < from.length() || b < a) {
         throw new IllegalStateException("docs/themes.md has no place for " + name);
      }

      return page.substring(0, a) + text + page.substring(b);
   }

   private static String list(String code, boolean keys) {
      StringBuilder out = new StringBuilder();
      List<String> names = new ArrayList<>();
      String doc = null;
      for (String line : code.split("\n")) {
         Matcher section = SECTION.matcher(line);
         Matcher about = DOC.matcher(line);
         Matcher colour = COLOUR.matcher(line);
         Matcher number = NUMBER.matcher(line);
         Matcher piece = PIECE.matcher(line);
         if (section.matches() || about.matches()) {
            flush(out, names, doc);
            doc = about.matches() ? about.group(1).replaceAll("\\{@\\w+ ([^}]*)\\}", "$1") : null;
            if (section.matches() && keys) {
               out.append(out.isEmpty() ? "" : "\n").append("**").append(section.group(1)).append("**\n\n");
            }
         } else if (keys && colour.find()) {
            names.add("`" + colour.group(1) + "` #" + colour.group(2));
         } else if (keys && number.find()) {
            names.add("`" + number.group(1) + "` " + number.group(2) + " (" + number.group(3) + " to " + number.group(4) + ")");
         } else if (!keys && piece.find()) {
            names.add("`" + piece.group(1) + "`");
         }
      }

      flush(out, names, doc);
      return out.toString();
   }

   private static void flush(StringBuilder out, List<String> names, String doc) {
      if (!names.isEmpty()) {
         out.append("- ").append(String.join(", ", names)).append(doc == null ? "" : ": " + doc).append('\n');
         names.clear();
      }
   }
}
