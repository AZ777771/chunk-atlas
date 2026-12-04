package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NbtEdit {
   private NbtEdit() {
   }

   public enum Type {
      BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, STRING, BYTES, INTS, LONGS, LIST, COMPOUND;

      public boolean hasValue() {
         return this.ordinal() <= STRING.ordinal();
      }

      public Object blank() {
         return switch (this) {
            case BYTE -> (byte)0;
            case SHORT -> (short)0;
            case INT -> 0;
            case LONG -> 0L;
            case FLOAT -> 0f;
            case DOUBLE -> 0.0;
            case STRING -> "";
            case BYTES -> new byte[0];
            case INTS -> new int[0];
            case LONGS -> new long[0];
            case LIST -> new ArrayList<Object>();
            case COMPOUND -> new LinkedHashMap<String, Object>();
         };
      }

      public boolean matches(Object v) {
         return switch (this) {
            case BYTE -> v instanceof Byte;
            case SHORT -> v instanceof Short;
            case INT -> v instanceof Integer;
            case LONG -> v instanceof Long;
            case FLOAT -> v instanceof Float;
            case DOUBLE -> v instanceof Double;
            case STRING -> v instanceof String;
            case BYTES -> v instanceof byte[];
            case INTS -> v instanceof int[];
            case LONGS -> v instanceof long[];
            case LIST -> v instanceof List;
            case COMPOUND -> v instanceof Map;
         };
      }

      public static Type of(Object v) {
         for (Type t : values()) {
            if (t.matches(v)) {
               return t;
            }
         }

         return null;
      }
   }

   public enum Problem {
      NO_NAME, NAME_USED, WRONG_TYPE, MISSING
   }

   public static Type elementType(List<?> list) {
      return list.isEmpty() ? null : Type.of(list.get(0));
   }

   public static Problem checkName(Map<String, Object> compound, String name) {
      if (name == null || name.isBlank()) {
         return Problem.NO_NAME;
      }

      return compound.containsKey(name) ? Problem.NAME_USED : null;
   }

   public static Problem add(Map<String, Object> compound, String name, Object value) {
      Problem p = checkName(compound, name);
      if (p != null) {
         return p;
      }

      if (Type.of(value) == null) {
         return Problem.WRONG_TYPE;
      }

      compound.put(name, value);
      return null;
   }

   public static Problem add(List<Object> list, Object value) {
      Type t = Type.of(value);
      Type has = elementType(list);
      if (t == null || has != null && has != t) {
         return Problem.WRONG_TYPE;
      }

      list.add(value);
      return null;
   }

   public static boolean delete(Map<String, Object> compound, String name) {
      return compound.remove(name) != null;
   }

   public static boolean delete(List<Object> list, int index) {
      if (index < 0 || index >= list.size()) {
         return false;
      }

      list.remove(index);
      return true;
   }

   public static Problem rename(Map<String, Object> compound, String from, String to) {
      if (!compound.containsKey(from)) {
         return Problem.MISSING;
      }

      if (from.equals(to)) {
         return null;
      }

      Problem p = checkName(compound, to);
      if (p != null) {
         return p;
      }

      Map<String, Object> all = new LinkedHashMap<>(compound);
      compound.clear();
      for (Map.Entry<String, Object> e : all.entrySet()) {
         compound.put(e.getKey().equals(from) ? to : e.getKey(), e.getValue());
      }

      return null;
   }

   public static final int NAME_BYTES_MAX = 65535;

   public static boolean tooLong(String name) {
      long bytes = 0;
      for (int i = 0; i < name.length(); i++) {
         char c = name.charAt(i);
         bytes += c >= 0x0001 && c <= 0x007F ? 1 : c <= 0x07FF ? 2 : 3;
         if (bytes > NAME_BYTES_MAX) {
            return true;
         }
      }

      return false;
   }

   public static boolean renamed(String key, String typed) {
      return !key.equals(typed);
   }

   @SuppressWarnings("unchecked")
   public static <T> T copy(T v) {
      if (v instanceof Map<?, ?> m) {
         Map<String, Object> out = new LinkedHashMap<>();
         for (Map.Entry<?, ?> e : m.entrySet()) {
            out.put((String)e.getKey(), copy(e.getValue()));
         }

         return (T)out;
      } else if (v instanceof List<?> l) {
         List<Object> out = new ArrayList<>(l.size());
         for (Object o : l) {
            out.add(copy(o));
         }

         return (T)out;
      } else if (v instanceof byte[] a) {
         return (T)a.clone();
      } else if (v instanceof int[] a) {
         return (T)a.clone();
      } else if (v instanceof long[] a) {
         return (T)a.clone();
      }

      return v;
   }

   public static boolean differs(Object a, Object b) {
      if (a instanceof Map<?, ?> x && b instanceof Map<?, ?> y) {
         if (x.size() != y.size()) {
            return true;
         }

         for (Map.Entry<?, ?> e : x.entrySet()) {
            Object other = y.get(e.getKey());
            if (other == null || differs(e.getValue(), other)) {
               return true;
            }
         }

         return false;
      } else if (a instanceof List<?> x && b instanceof List<?> y) {
         if (x.size() != y.size()) {
            return true;
         }

         for (int i = 0; i < x.size(); i++) {
            if (differs(x.get(i), y.get(i))) {
               return true;
            }
         }

         return false;
      } else if (a instanceof byte[] x && b instanceof byte[] y) {
         return !Arrays.equals(x, y);
      } else if (a instanceof int[] x && b instanceof int[] y) {
         return !Arrays.equals(x, y);
      } else if (a instanceof long[] x && b instanceof long[] y) {
         return !Arrays.equals(x, y);
      }

      return a == null || !a.equals(b);
   }
}
