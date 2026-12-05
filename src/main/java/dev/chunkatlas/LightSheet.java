package dev.chunkatlas;

import dev.chunkatlas.engine.CloudSky;
import dev.chunkatlas.port.Packs;
import dev.chunkatlas.port.Tex;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

public final class LightSheet {
   private LightSheet() {
   }

   public static Tex make(String label) {
      Tex t = Tex.create(label, CloudSky.WIDE, CloudSky.ROWS);
      t.putAbgr(CloudSky.sheet(clouds()));
      return t;
   }

   private static int[] clouds() {
      byte[] png = Packs.bytes(CloudSky.PICTURE);
      try {
         BufferedImage image = png == null ? null : ImageIO.read(new ByteArrayInputStream(png));
         return image == null ? null : CloudSky.cells(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()), image.getWidth(), image.getHeight());
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }
}
