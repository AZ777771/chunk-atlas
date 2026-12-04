package dev.chunkatlas.theme;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Choice {
   public static final String LINE = "line";
   public static final String NO_FRAME = "none";
   private static final String OLD_LINE = "simple";
   private final String theme;
   private final String frame;
   private final String icons;
   private final Map<String, String> changes;

   public Choice(String theme, Map<String, String> changes) {
      this(theme, null, null, changes);
   }

   public Choice(String theme, String frame, String icons, Map<String, String> changes) {
      this.theme = Themes.validId(theme) ? Themes.today(theme) : Themes.NORMAL;
      this.frame = Themes.validId(frame) ? frame.equals(OLD_LINE) ? LINE : frame : null;
      this.icons = Themes.validId(icons) ? icons : null;
      this.changes = Map.copyOf(changes);
   }

   public static Choice normal() {
      return new Choice(Themes.NORMAL, Map.of());
   }

   public String theme() {
      return this.theme;
   }

   public String frame() {
      return this.frame;
   }

   public Choice withTheme(String id) {
      return new Choice(id, this.frame, this.icons, this.changes);
   }

   public Choice withFrame(String id) {
      return new Choice(this.theme, id, this.icons, this.changes);
   }

   public String icons() {
      return this.icons;
   }

   public Choice withIcons(String id) {
      return new Choice(this.theme, this.frame, id, this.changes);
   }

   public Map<String, String> changes() {
      return this.changes;
   }

   public boolean isNormal() {
      return this.theme.equals(Themes.NORMAL) && this.frame == null && this.icons == null && this.changes.isEmpty();
   }

   public static Choice read(String text) {
      try {
         if (Json.parse(text) instanceof Map<?, ?> top) {
            Map<String, String> changes = new LinkedHashMap<>();
            if (top.get("changes") instanceof Map<?, ?> m) {
               for (Map.Entry<?, ?> e : m.entrySet()) {
                  Object v = e.getValue();
                  if (v instanceof String || v instanceof Boolean) {
                     changes.put(String.valueOf(e.getKey()), String.valueOf(v));
                  } else if (v instanceof Number n) {
                     changes.put(String.valueOf(e.getKey()), n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf((long)n.doubleValue()) : String.valueOf(n));
                  }
               }
            }

            return new Choice(top.get("theme") instanceof String s ? s : Themes.NORMAL, top.get("minimap-frame") instanceof String f ? f : null, top.get("icons") instanceof String i ? i : null, changes);
         }
      } catch (RuntimeException e) {
      }

      return normal();
   }

   public String write() {
      StringBuilder out = new StringBuilder("{\n  \"theme\": ").append(quote(this.theme));
      if (this.frame != null) {
         out.append(",\n  \"minimap-frame\": ").append(quote(this.frame));
      }

      if (this.icons != null) {
         out.append(",\n  \"icons\": ").append(quote(this.icons));
      }

      if (!this.changes.isEmpty()) {
         out.append(",\n  \"changes\": {");
         String sep = "\n    ";
         for (Map.Entry<String, String> e : new java.util.TreeMap<>(this.changes).entrySet()) {
            out.append(sep).append(quote(e.getKey())).append(": ").append(quote(e.getValue()));
            sep = ",\n    ";
         }

         out.append("\n  }");
      }

      return out.append("\n}\n").toString();
   }

   private static String quote(String s) {
      return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
   }
}
