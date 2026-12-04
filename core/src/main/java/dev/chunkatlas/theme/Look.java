package dev.chunkatlas.theme;

import java.util.List;
import java.util.Map;

public final class Look {
   private final String id;
   private final String name;
   private final int[] values;
   private final Map<String, Piece> pieces;
   private final List<Icons> icons;

   Look(String id, String name, int[] values, Map<String, Piece> pieces, List<Icons> icons) {
      this.id = id;
      this.name = name;
      this.values = values;
      this.pieces = pieces;
      this.icons = icons;
   }

   public String id() {
      return this.id;
   }

   public String name() {
      return this.name;
   }

   public int value(Keys.Key key) {
      return this.values[key.at];
   }

   public Piece piece(String name) {
      return this.pieces.get(name);
   }

   public List<Icons> icons() {
      return this.icons;
   }

   public record Icons(String id, Source source, String folder, String sprites) {
      public String file(String name) {
         return this.folder + name + ".png";
      }
   }
}
