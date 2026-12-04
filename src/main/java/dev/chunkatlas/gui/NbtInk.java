package dev.chunkatlas.gui;

import java.util.List;
import java.util.Map;

final class NbtInk {
   static final int SMALL = 0xFFE0A070;
   static final int INT = 0xFF8FB8FF;
   static final int LONG = 0xFF6FD0C8;
   static final int DECIMAL = 0xFFF0A0D0;
   static final int TEXT = 0xFFFFD84A;
   static final int LIST = 0xFFB48CFF;
   static final int COMPOUND = 0xFFC8C8C8;
   static final int ARRAY = 0xFF9AC48A;

   private NbtInk() {
   }

   static int of(Object v) {
      if (v instanceof Byte || v instanceof Short) return SMALL;
      if (v instanceof Integer) return INT;
      if (v instanceof Long) return LONG;
      if (v instanceof Float || v instanceof Double) return DECIMAL;
      if (v instanceof String) return TEXT;
      if (v instanceof List) return LIST;
      if (v instanceof Map) return COMPOUND;
      return ARRAY;
   }
}
