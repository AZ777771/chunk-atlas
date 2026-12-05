package dev.chunkatlas.engine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public record StyleFile(Style style, Set<String> off, String from) {
   private static final String OFF = "off";
   private static final String FROM = "from";
   private static final String NAME = "name";
   private static final String GONE = "without-hours";

   public StyleFile {
      off = Set.copyOf(off);
   }

   public static StyleFile shipped(String id) {
      return new StyleFile(Style.shipped(id), Set.of(), id);
   }

   public static StyleFile read(String json) throws IOException {
      return read(json, null);
   }

   public StyleFile on(String json) throws IOException {
      return read(json, this);
   }

   private static StyleFile read(String json, StyleFile on) throws IOException {
      List<String> off = new ArrayList<>();
      List<String> from = new ArrayList<>();
      List<String> gone = new ArrayList<>();
      try {
         Style s = Style.read(json, on == null ? null : on.style, Map.of(OFF, off, FROM, from, GONE, gone));
         for (String hour : gone) {
            s = s.with(s.hours().without(Double.parseDouble(hour)));
         }

         Set<String> now = off.isEmpty() && on != null ? on.off : new TreeSet<>(off);
         now = new TreeSet<>(now);
         now.removeIf(word -> !word.matches("[a-z0-9-]+"));
         return new StyleFile(s, now, on != null ? on.from : from.isEmpty() ? "" : from.get(0));
      } catch (RuntimeException e) {
         throw new IOException("no map style", e);
      }
   }

   public static String name(String json) {
      List<String> name = new ArrayList<>();
      try {
         Style.read(json, null, Map.of(NAME, name));
      } catch (RuntimeException e) {
         return "";
      }

      return name.isEmpty() ? "" : name.get(0);
   }

   public String write(String name) {
      StringBuilder s = new StringBuilder("{\n");
      for (String[] word : new String[][]{{NAME, name}, {FROM, this.from}}) {
         if (!word[1].isEmpty()) {
            s.append("  \"").append(word[0]).append("\": \"").append(word[1].replaceAll("[\"\\\\\\p{Cntrl}]", "")).append("\",\n");
         }
      }

      if (!this.off.isEmpty()) {
         s.append(list(OFF, this.off)).append(",\n");
      }

      return s.append(this.style.write().substring(2)).toString();
   }

   public String changes(StyleFile base) {
      List<String> lines = new ArrayList<>();
      for (Style.Key k : Style.keys()) {
         if (this.style.get(k) != base.style.get(k)) {
            lines.add(this.style.line(k));
         }
      }

      if (!this.off.equals(base.off)) {
         lines.add(list(OFF, this.off.isEmpty() ? Set.of("") : this.off));
      }

      List<String> gone = new ArrayList<>();
      for (double hour : base.style.hours().times()) {
         if (this.style.hours().place(hour) < 0) {
            gone.add(Hours.number(hour));
         }
      }

      if (!gone.isEmpty()) {
         lines.add("  \"" + GONE + "\": [" + String.join(", ", gone) + "]");
      }

      String hours = this.style.hours().write(base.style.hours());
      if (!hours.isEmpty()) {
         lines.add("  \"hours\": " + hours);
      }

      return lines.isEmpty() ? "" : "{\n" + String.join(",\n", lines) + "\n}\n";
   }

   private static String list(String name, Set<String> words) {
      return "  \"" + name + "\": [\"" + String.join("\", \"", new TreeSet<>(words)) + "\"]";
   }

   public StyleFile with(Style style) {
      return new StyleFile(style, this.off, this.from);
   }

   public StyleFile off(String name, boolean off) {
      Set<String> now = new TreeSet<>(this.off);
      if (off) {
         now.add(name);
      } else {
         now.remove(name);
      }

      return new StyleFile(this.style, now, this.from);
   }

   public Style shown() {
      Style s = this.style;
      for (String name : this.off) {
         StyleRows.Switch w = StyleRows.named(name);
         s = w == null ? s : w.off(s);
      }

      return s;
   }
}
