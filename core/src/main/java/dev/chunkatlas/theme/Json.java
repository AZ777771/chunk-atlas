package dev.chunkatlas.theme;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Json {
   private final String s;
   private int at;

   private Json(String s) {
      this.s = s;
   }

   static Object parse(String text) {
      Json json = new Json(text);
      Object value = json.value(0);
      json.space();
      if (json.at != text.length()) {
         throw new IllegalArgumentException("text after the end");
      }

      return value;
   }

   private void space() {
      while (this.at < this.s.length() && Character.isWhitespace(this.s.charAt(this.at))) {
         this.at++;
      }
   }

   private char peek() {
      this.space();
      if (this.at >= this.s.length()) {
         throw new IllegalArgumentException("ends too early");
      }

      return this.s.charAt(this.at);
   }

   private void expect(char c) {
      if (this.peek() != c) {
         throw new IllegalArgumentException("expected " + c + " at " + this.at);
      }

      this.at++;
   }

   private Object value(int depth) {
      if (depth > 16) {
         throw new IllegalArgumentException("too deep");
      }

      char c = this.peek();
      if (c == '{') {
         this.at++;
         Map<String, Object> map = new LinkedHashMap<>();
         if (this.peek() == '}') {
            this.at++;
            return map;
         }

         while (true) {
            String key = this.string();
            this.expect(':');
            map.put(key, this.value(depth + 1));
            char next = this.peek();
            this.at++;
            if (next == '}') {
               return map;
            } else if (next != ',') {
               throw new IllegalArgumentException("expected , or } at " + (this.at - 1));
            }
         }
      } else if (c == '[') {
         this.at++;
         List<Object> list = new ArrayList<>();
         if (this.peek() == ']') {
            this.at++;
            return list;
         }

         while (true) {
            list.add(this.value(depth + 1));
            char next = this.peek();
            this.at++;
            if (next == ']') {
               return list;
            } else if (next != ',') {
               throw new IllegalArgumentException("expected , or ] at " + (this.at - 1));
            }
         }
      } else if (c == '"') {
         return this.string();
      } else if (this.s.startsWith("true", this.at)) {
         this.at += 4;
         return Boolean.TRUE;
      } else if (this.s.startsWith("false", this.at)) {
         this.at += 5;
         return Boolean.FALSE;
      } else if (this.s.startsWith("null", this.at)) {
         this.at += 4;
         return null;
      }

      int from = this.at;
      while (this.at < this.s.length() && "+-0123456789.eE".indexOf(this.s.charAt(this.at)) >= 0) {
         this.at++;
      }

      if (from == this.at) {
         throw new IllegalArgumentException("unexpected " + c + " at " + from);
      }

      return Double.parseDouble(this.s.substring(from, this.at));
   }

   private String string() {
      this.expect('"');
      StringBuilder out = new StringBuilder();
      while (this.at < this.s.length()) {
         char c = this.s.charAt(this.at++);
         if (c == '"') {
            return out.toString();
         } else if (c == '\\') {
            char e = this.s.charAt(this.at++);
            switch (e) {
               case 'n' -> out.append('\n');
               case 't' -> out.append('\t');
               case 'u' -> {
                  out.append((char)Integer.parseInt(this.s.substring(this.at, this.at + 4), 16));
                  this.at += 4;
               }
               default -> out.append(e);
            }
         } else {
            out.append(c);
         }
      }

      throw new IllegalArgumentException("a string is not closed");
   }
}
