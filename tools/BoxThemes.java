import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

public class BoxThemes {
   static final int INK = 0xFF1B1C1D;
   static final int PANEL = 0xFF48494C;
   static final int HEAD = 0xFF57585B;
   static final int HEAD_LIP = 0xFF37383A;
   static final int FOOT = 0xFF333436;
   static final int FIELD = 0xFF2F3032;
   static final int PLATE = 0xFF4B4C4F;
   static final int PLATE_LIP = 0xFF323335;
   static final int PLATE_HOVER = 0xFF606266;
   static final int PLATE_OFF = 0xFF3A3B3D;
   static final int OFF_LIP = 0xFF2D2E30;
   static final int GREEN = 0xFF3F8A2B;
   static final int GREEN_LIP = 0xFF234F17;
   static final int GREEN_HOVER = 0xFF4A9E34;
   static final int GREEN_DARK = 0xFF2F6B20;
   static final int LIGHT = 0xFFCFD1D4;
   static final int LIGHT_LIP = 0xFF5B5C5F;
   static final int RED = 0xFFB8382F;
   static final int RED_LIP = 0xFF64190F;
   static final int RED_HOVER = 0xFFCC463C;
   static final int RED_DARK = 0xFF8E2820;
   static final int WHITE = 0xFFFFFFFF;
   static final int TRACK = 0xFF8A8C90;
   static final int FILL = 0xFF59B53F;

   static File folder;

   public static void main(String[] args) throws IOException {
      String root = args.length > 0 ? args[0] : "src/main/resources/assets/chunkatlas/chunkatlas/themes";
      folder = new File(root, "bedrock");
      folder.mkdirs();
      save("button", plate(LIGHT, LIGHT_LIP, WHITE, 0, INK));
      save("button-hover", plate(0xFFE4E5E7, LIGHT_LIP, WHITE, 0, WHITE));
      save("button-pressed", plate(0xFFA9ABAF, 0, 0xFF8B8D91, 0, WHITE));
      save("button-off", plate(PLATE_OFF, OFF_LIP, 0, 0, INK));
      save("green", plate(GREEN, GREEN_LIP, over(GREEN, 0.28), 0, INK));
      save("green-hover", plate(GREEN_HOVER, GREEN_LIP, over(GREEN_HOVER, 0.35), 0, WHITE));
      save("green-pressed", plate(GREEN_DARK, 0, GREEN_LIP, 0, WHITE));
      save("red", plate(RED, RED_LIP, over(RED, 0.28), 0, INK));
      save("red-hover", plate(RED_HOVER, RED_LIP, over(RED_HOVER, 0.35), 0, WHITE));
      save("red-pressed", plate(RED_DARK, 0, RED_LIP, 0, WHITE));
      save("plate", plate(PLATE, PLATE_LIP, over(PLATE, 0.16), over(PLATE, 0.07), INK));
      save("plate-hover", plate(PLATE_HOVER, PLATE_LIP, over(PLATE_HOVER, 0.2), over(PLATE_HOVER, 0.07), INK));
      save("plate-pressed", plate(PLATE_OFF, 0, OFF_LIP, 0, INK));
      save("plate-off", plate(PLATE_OFF, OFF_LIP, over(PLATE_OFF, 0.1), 0, INK));
      save("plate-on", plate(GREEN, 0, over(GREEN, 0.28), over(GREEN, 0.07), INK));
      save("panel", plate(PANEL, 0, over(PANEL, 0.12), 0, INK));
      save("head", plate(HEAD, HEAD_LIP, over(HEAD, 0.16), over(HEAD, 0.07), INK));
      save("foot", foot());
      save("row-line", lines(0xFF333436, 0xFF5A5B5E));
      save("field", sunk(FIELD, INK));
      save("field-hover", sunk(0xFF3B3C3F, INK));
      save("field-focus", sunk(FIELD, WHITE));
      save("field-off", sunk(PLATE_OFF, 0xFF2A2B2D));
      save("switch", toggle(false, true));
      save("switch-on", toggle(true, true));
      save("switch-off", toggle(false, false));
      save("switch-on-off", toggle(true, false));
      save("check", check(FIELD, 0));
      save("check-on", check(GREEN, WHITE));
      save("check-off", check(PLATE_OFF, 0));
      save("check-on-off", check(PLATE_OFF, 0xFF8C8D90));
      save("track", line(TRACK));
      save("track-on", line(FILL));
      save("knob", plate(LIGHT, LIGHT_LIP, WHITE, 0, INK));
      save("scroll", line(FIELD));
      save("scroll-knob", line(TRACK));
      save("scroll-knob-hover", line(LIGHT));
      folder = new File(root, "vanilla");
      folder.mkdirs();
      save("box", round());
      save("line-head", lines(0xFF555555, 0xFF000000));
      save("line-foot", lines(0xFF000000, 0xFF555555));
   }

   static void save(String name, BufferedImage image) throws IOException {
      ImageIO.write(image, "png", new File(folder, name + ".png"));
   }

   static int over(int c, double much) {
      int out = 0xFF;
      for (int s = 16; s >= 0; s -= 8) {
         int v = c >>> s & 0xFF;
         out = out << 8 | (int)Math.round(v + (0xFF - v) * much);
      }

      return out;
   }

   static BufferedImage image(int w, int h) {
      return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
   }

   static void rect(BufferedImage image, int x, int y, int w, int h, int argb) {
      for (int b = y; b < y + h; b++) {
         for (int a = x; a < x + w; a++) {
            image.setRGB(a, b, argb);
         }
      }
   }

   static BufferedImage plate(int face, int lip, int up, int down, int edge) {
      BufferedImage image = image(16, 16);
      rect(image, 0, 0, 16, 16, edge);
      rect(image, 1, 1, 14, 14, face);
      int bottom = lip == 0 ? 15 : 13;
      if (down != 0) {
         rect(image, 2, bottom - 1, 13, 1, down);
         rect(image, 14, 2, 1, bottom - 2, down);
      }

      if (up != 0) {
         rect(image, 1, 1, 14, 1, up);
         rect(image, 1, 1, 1, bottom - 1, up);
      }

      if (lip != 0) {
         rect(image, 1, 13, 14, 2, lip);
      }

      return image;
   }

   static BufferedImage foot() {
      BufferedImage image = image(16, 16);
      rect(image, 0, 0, 16, 16, INK);
      rect(image, 1, 1, 14, 14, FOOT);
      return image;
   }

   static BufferedImage sunk(int face, int edge) {
      BufferedImage image = image(16, 16);
      rect(image, 0, 0, 16, 16, edge);
      rect(image, 1, 1, 14, 14, over(face, 0.1));
      rect(image, 1, 1, 13, 13, 0xFF232426);
      rect(image, 2, 2, 12, 12, face);
      return image;
   }

   static BufferedImage toggle(boolean on, boolean usable) {
      BufferedImage image = image(30, 15);
      int x = on ? 1 : 15;
      rect(image, 0, 1, 30, 13, INK);
      int face = !usable ? PLATE_OFF : on ? GREEN : 0xFF6E7074;
      rect(image, 1, 2, 28, 11, face);
      rect(image, 1, 2, 28, 1, over(face, 0.25));
      int sign = usable ? WHITE : 0xFF8C8D90;
      if (on) {
         rect(image, 7, 5, 1, 5, sign);
      } else {
         rect(image, 20, 5, 5, 5, sign);
         rect(image, 21, 6, 3, 3, face);
      }

      int knob = on ? 15 : 0;
      rect(image, knob, 0, 15, 15, INK);
      rect(image, knob + 1, 1, 13, 13, usable ? LIGHT : 0xFF77797D);
      rect(image, knob + 1, 1, 13, 1, usable ? WHITE : 0xFF8C8D90);
      rect(image, knob + 1, 11, 13, 3, usable ? LIGHT_LIP : 0xFF4B4C4F);
      return image;
   }

   static BufferedImage check(int face, int mark) {
      BufferedImage image = image(8, 8);
      rect(image, 0, 0, 8, 8, INK);
      rect(image, 1, 1, 6, 6, face);
      if (mark != 0) {
         for (int[] p : new int[][]{{2, 4}, {3, 5}, {4, 4}, {5, 3}, {6, 2}, {2, 3}, {3, 4}, {4, 3}, {5, 2}}) {
            image.setRGB(p[0], p[1], mark);
         }
      }

      return image;
   }

   static BufferedImage line(int face) {
      BufferedImage image = image(8, 8);
      rect(image, 0, 0, 8, 8, INK);
      rect(image, 1, 1, 6, 6, face);
      return image;
   }

   static BufferedImage lines(int upper, int lower) {
      BufferedImage image = image(32, 2);
      rect(image, 0, 0, 32, 1, upper);
      rect(image, 0, 1, 32, 1, lower);
      return image;
   }

   static BufferedImage round() {
      BufferedImage image = image(16, 16);
      rect(image, 1, 0, 14, 16, 0xFF000000);
      rect(image, 0, 1, 16, 14, 0xFF000000);
      rect(image, 1, 1, 14, 14, 0xFF555555);
      rect(image, 3, 2, 10, 12, 0xFF212121);
      rect(image, 2, 3, 12, 10, 0xFF212121);
      return image;
   }
}
