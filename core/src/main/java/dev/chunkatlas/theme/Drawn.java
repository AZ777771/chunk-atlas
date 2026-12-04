package dev.chunkatlas.theme;

public final class Drawn {
   public final int fill;
   public final int edge;
   public final int text;
   public final boolean shadow;
   public final int pad;
   public final boolean mark;
   private final boolean edged;
   private final String texture;
   private final Canvas.Picture tex;
   private final String sprite;
   private final int texW;
   private final int texH;
   private final int left;
   private final int top;
   private final int right;
   private final int bottom;
   private final boolean tile;
   private final int unit;
   private final int growL;
   private final int growT;
   private final int growR;
   private final int growB;
   private final int tint;

   public Drawn(Piece p, String texture, Canvas.Picture tex) {
      this.fill = p.fill();
      this.edge = p.edge();
      this.text = p.text();
      this.shadow = p.shadow();
      this.pad = p.pad();
      this.mark = p.mark();
      this.edged = p.hasEdge();
      this.texture = texture;
      this.tex = tex;
      this.texW = p.texW();
      this.texH = p.texH();
      this.left = p.left();
      this.top = p.top();
      this.right = p.right();
      this.bottom = p.bottom();
      this.tile = p.tile();
      this.unit = p.unit();
      this.sprite = texture == null ? p.sprite() : null;
      this.growL = p.grow().left();
      this.growT = p.grow().top();
      this.growR = p.grow().right();
      this.growB = p.grow().bottom();
      this.tint = p.tint();
   }

   public boolean picture() {
      return this.texture != null || this.tex != null || this.sprite != null;
   }

   public boolean shows() {
      return this.picture() || this.fill >>> 24 != 0 || this.edged;
   }

   public void draw(Canvas g, int x, int y, int w, int h) {
      this.draw(g, x, y, w, h, -1);
   }

   public void draw(Canvas g, int x, int y, int w, int h, int argb) {
      if (!this.picture()) {
         int alpha = argb >>> 24;
         g.fill(x, y, x + w, y + h, alpha == 0xFF ? this.fill : faded(this.fill, alpha));
         if (this.edged) {
            g.outline(x, y, w, h, alpha == 0xFF ? this.edge : faded(this.edge, alpha));
         }

         return;
      }

      if (this.tint != -1) {
         argb = argb == -1 ? this.tint : times(this.tint, argb);
      }

      x -= this.growL;
      y -= this.growT;
      w += this.growL + this.growR;
      h += this.growT + this.growB;
      if (this.texW == 0) {
         g.sprite(this.sprite, x, y, w, h, argb);
         return;
      }

      int l = this.left;
      int r = this.right;
      int t = this.top;
      int b = this.bottom;
      if (w < l + r) {
         l = w * l / (l + r);
         r = w - l;
      }

      if (h < t + b) {
         t = h * t / (t + b);
         b = h - t;
      }

      int midW = this.texW - this.left - this.right;
      int midH = this.texH - this.top - this.bottom;
      int xm = x + l;
      int ym = y + t;
      int wm = w - l - r;
      int hm = h - t - b;
      this.part(g, x, y, l, t, 0, 0, this.left, this.top, false, argb);
      this.part(g, xm, y, wm, t, this.left, 0, midW, this.top, this.tile, argb);
      this.part(g, xm + wm, y, r, t, this.left + midW, 0, this.right, this.top, false, argb);
      this.part(g, x, ym, l, hm, 0, this.top, this.left, midH, this.tile, argb);
      this.part(g, xm, ym, wm, hm, this.left, this.top, midW, midH, this.tile, argb);
      this.part(g, xm + wm, ym, r, hm, this.left + midW, this.top, this.right, midH, this.tile, argb);
      this.part(g, x, ym + hm, l, b, 0, this.top + midH, this.left, this.bottom, false, argb);
      this.part(g, xm, ym + hm, wm, b, this.left, this.top + midH, midW, this.bottom, this.tile, argb);
      this.part(g, xm + wm, ym + hm, r, b, this.left + midW, this.top + midH, this.right, this.bottom, false, argb);
   }

   private void part(Canvas g, int dx, int dy, int dw, int dh, int u, int v, int sw, int sh, boolean repeat, int argb) {
      if (dw <= 0 || dh <= 0 || sw <= 0 || sh <= 0) {
         return;
      }

      if (!repeat && this.sprite == null || dw == sw && dh == sh) {
         this.blit(g, dx, dy, dw, dh, u, v, sw, sh, argb);
         return;
      }

      int wholeW = this.unit > 0 && dw != sw ? dw / this.unit * this.unit : dw;
      int wholeH = this.unit > 0 && dh != sh ? dh / this.unit * this.unit : dh;
      for (int ty = 0; ty < dh; ) {
         int th = ty >= wholeH ? dh - ty : Math.min(sh, wholeH - ty);
         for (int tx = 0; tx < dw; ) {
            int tw = tx >= wholeW ? dw - tx : Math.min(sw, wholeW - tx);
            this.blit(g, dx + tx, dy + ty, tw, th, u, v, tw, th, argb);
            tx += tw;
         }

         ty += th;
      }
   }

   private static int times(int a, int b) {
      int out = 0;
      for (int s = 0; s < 32; s += 8) {
         out |= (a >>> s & 0xFF) * (b >>> s & 0xFF) / 0xFF << s;
      }

      return out;
   }

   private static int faded(int colour, int alpha) {
      return Math.round((colour >>> 24) * alpha / 255.0F) << 24 | colour & 0xFFFFFF;
   }

   private void blit(Canvas g, int dx, int dy, int dw, int dh, int u, int v, int sw, int sh, int argb) {
      if (this.tex != null) {
         g.picture(this.tex, dx, dy, u, v, dw, dh, sw, sh, this.texW, this.texH, argb);
      } else if (this.sprite != null) {
         g.spritePart(this.sprite, dx, dy, u, v, dw, dh, this.texW, this.texH, argb);
      } else {
         g.blit(this.texture, dx, dy, u, v, dw, dh, sw, sh, this.texW, this.texH, argb);
      }
   }
}
