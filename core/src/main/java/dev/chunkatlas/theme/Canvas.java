package dev.chunkatlas.theme;

public interface Canvas {
   interface Picture extends AutoCloseable {
      int width();

      int height();

      @Override
      void close();
   }

   void fill(int x0, int y0, int x1, int y1, int argb);

   void outline(int x, int y, int w, int h, int argb);

   void picture(Picture picture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb);

   void blit(String texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb);

   void sprite(String sprite, int x, int y, int w, int h, int argb);

   void spritePart(String sprite, int x, int y, int u, int v, int w, int h, int texW, int texH, int argb);
}
