package dev.chunkatlas.theme;

public final class Icon {
   private final String sprite;
   private final String texture;
   private final Canvas.Picture tex;

   private Icon(String sprite, String texture, Canvas.Picture tex) {
      this.sprite = sprite;
      this.texture = texture;
      this.tex = tex;
   }

   public static Icon sprite(String id) {
      return new Icon(id, null, null);
   }

   public static Icon texture(String id) {
      return new Icon(null, id, null);
   }

   public static Icon picture(Canvas.Picture tex) {
      return new Icon(null, null, tex);
   }

   public void draw(Canvas g, int x, int y, int size, int argb) {
      if (this.tex != null) {
         g.picture(this.tex, x, y, 0.0F, 0.0F, size, size, this.tex.width(), this.tex.height(), this.tex.width(), this.tex.height(), argb);
      } else if (this.texture != null) {
         g.blit(this.texture, x, y, 0.0F, 0.0F, size, size, 16, 16, 16, 16, argb);
      } else {
         g.sprite(this.sprite, x, y, size, size, argb);
      }
   }
}
