package dev.chunkatlas.theme;

public record Piece(
   int fill, int edge, int text, boolean shadow, int pad, boolean mark, Art art, String sprite, int texW, int texH, int left, int top, int right, int bottom, boolean tile,
   int unit, Grow grow, int tint, String block
) {
   public record Grow(int left, int top, int right, int bottom) {
      public static final Grow NONE = new Grow(0, 0, 0, 0);
   }

   public static final String PLAYERS_BLOCK = "player";
   public static final int MOST_SIZE = 2048;

   public record Art(String theme, String file, Source source) {
   }

   public boolean picture() {
      return this.art != null || this.sprite != null;
   }

   public Piece gameOnly() {
      return this.art == null || this.sprite.endsWith(".png")
         ? this
         : new Piece(this.fill, this.edge, this.text, this.shadow, this.pad, this.mark, null, this.sprite, 0, 0, 0, 0, 0, 0, false, 0, this.grow, this.tint, null);
   }

   public Piece fileOnly() {
      return new Piece(
         this.fill, this.edge, this.text, this.shadow, this.pad, this.mark, this.art, null, this.texW, this.texH, this.left, this.top, this.right, this.bottom, this.tile, this.unit, this.grow, this.tint, null
      );
   }

   public Piece plain() {
      return new Piece(this.fill, this.edge, this.text, this.shadow, this.pad, this.mark, null, null, 0, 0, 0, 0, 0, 0, false, 0, Grow.NONE, -1, null);
   }

   public Piece made(int side) {
      return new Piece(this.fill, this.edge, this.text, this.shadow, this.pad, this.mark, null, null, side + 2, side + 2, 1, 1, 1, 1, true, 0, Grow.NONE, -1, null);
   }

   public boolean hasEdge() {
      return this.edge >>> 24 != 0;
   }
}
