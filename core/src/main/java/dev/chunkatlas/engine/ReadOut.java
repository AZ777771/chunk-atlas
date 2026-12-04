package dev.chunkatlas.engine;

import java.util.List;
import java.util.function.ToIntFunction;

public final class ReadOut {
   private static final String SEPARATOR = " · ";
   private static final String ELLIPSIS = "…";

   private ReadOut() {
   }

   public static String fit(List<String> parts, int room, ToIntFunction<String> width) {
      if (parts.isEmpty()) {
         return "";
      }

      StringBuilder out = new StringBuilder(parts.get(0));
      for (int i = 1; i < parts.size(); i++) {
         String next = out + SEPARATOR + parts.get(i);
         if (width.applyAsInt(next) > room) {
            break;
         }

         out.setLength(0);
         out.append(next);
      }

      String text = out.toString();
      if (width.applyAsInt(text) <= room) {
         return text;
      }

      int keep = text.length();
      while (keep > 0 && width.applyAsInt(text.substring(0, keep) + ELLIPSIS) > room) {
         keep--;
      }

      if (keep > 0 && keep < text.length() && Character.isLowSurrogate(text.charAt(keep)) && Character.isHighSurrogate(text.charAt(keep - 1))) {
         keep--;
      }

      return keep == 0 ? "" : text.substring(0, keep).stripTrailing() + ELLIPSIS;
   }

   public static int left(int centre, int w, int lo, int hi) {
      return Math.max(lo, Math.min(centre - w / 2, hi - w));
   }
}
