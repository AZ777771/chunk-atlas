package dev.chunkatlas.theme;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Theme {
   final String id;
   final String name;
   final String parent;
   final Map<String, Object> colours;
   final Map<String, Object> numbers;
   final Map<String, Map<String, Object>> pieces;
   final String icons;
   final String sprites;
   final String frame;
   final Source source;

   private Theme(
      String id, String name, String parent, Map<String, Object> colours, Map<String, Object> numbers, Map<String, Map<String, Object>> pieces, String icons, String sprites, String frame, Source source
   ) {
      this.id = id;
      this.name = name;
      this.parent = parent;
      this.colours = colours;
      this.numbers = numbers;
      this.pieces = pieces;
      this.icons = icons;
      this.sprites = sprites;
      this.frame = frame;
      this.source = source;
   }

   @SuppressWarnings("unchecked")
   static Theme read(String id, String text, Source source) {
      Object root = Json.parse(text);
      if (!(root instanceof Map<?, ?> top)) {
         throw new IllegalArgumentException("not an object");
      }

      String name = top.get("name") instanceof String s && !s.isBlank() ? s.strip() : id;
      String parent = top.get("parent") instanceof String s && !s.isBlank() ? s.strip() : id.equals(Themes.ROOT) ? null : Themes.ROOT;
      Map<String, Object> colours = top.get("colours") instanceof Map<?, ?> m ? (Map<String, Object>)m : Map.of();
      Map<String, Object> numbers = top.get("numbers") instanceof Map<?, ?> m ? (Map<String, Object>)m : Map.of();
      Map<String, Map<String, Object>> pieces = new LinkedHashMap<>();
      if (top.get("pieces") instanceof Map<?, ?> m) {
         for (Map.Entry<?, ?> e : m.entrySet()) {
            if (e.getValue() instanceof Map<?, ?> fields) {
               pieces.put((String)e.getKey(), (Map<String, Object>)fields);
            }
         }
      }

      return new Theme(id, name, parent, colours, numbers, pieces, word(top, "icons"), word(top, "sprites"), word(top, "minimap-frame"), source);
   }

   private static String word(Map<?, ?> top, String field) {
      return top.get(field) instanceof String s && !s.isBlank() ? s.strip() : null;
   }

   String file() {
      return this.source.file(this.id);
   }
}
