import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;

public final class UiSheets {
   private static final int ACROSS = 4;
   private static final int DOWN = 4;

   public static void main(String[] args) throws IOException {
      System.setProperty("java.awt.headless", "true");
      if (args[0].equals("join")) {
         join(new File(args[1]));
      } else {
         compare(new File(args[1]), new File(args[2]), args.length > 3 ? new File(args[3]) : null);
      }
   }

   private static File[] pictures(File folder) {
      File[] files = folder.listFiles((d, n) -> n.startsWith("ui-") && n.endsWith(".png"));
      Arrays.sort(files);
      return files;
   }

   private static void join(File folder) throws IOException {
      Map<String, List<File>> groups = new TreeMap<>();
      for (File f : pictures(folder)) {
         String[] part = f.getName().split("-(?=\\d\\d-)")[0].split("-", 2);
         groups.computeIfAbsent(part[1], k -> new ArrayList<>()).add(f);
      }

      for (Map.Entry<String, List<File>> e : groups.entrySet()) {
         List<File> all = e.getValue();
         for (int page = 0; page * ACROSS * DOWN < all.size(); page++) {
            List<File> some = all.subList(page * ACROSS * DOWN, Math.min(all.size(), (page + 1) * ACROSS * DOWN));
            BufferedImage sheet = null;
            Graphics2D g = null;
            int w = 0;
            int h = 0;
            for (int i = 0; i < some.size(); i++) {
               BufferedImage one = ImageIO.read(some.get(i));
               if (sheet == null) {
                  w = one.getWidth() > 1000 ? one.getWidth() / 2 : one.getWidth();
                  h = one.getHeight() * w / one.getWidth();
                  sheet = new BufferedImage(Math.min(ACROSS, some.size()) * (w + 8) + 8, (some.size() + ACROSS - 1) / ACROSS * (h + 26) + 8, BufferedImage.TYPE_INT_RGB);
                  g = sheet.createGraphics();
                  g.setColor(new Color(0x202020));
                  g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
                  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                  g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
               }

               int x = 8 + i % ACROSS * (w + 8);
               int y = 8 + i / ACROSS * (h + 26);
               g.drawImage(one, x, y, w, h, null);
               g.setColor(Color.WHITE);
               g.drawString(some.get(i).getName().replaceAll("^ui-|\\.png$", ""), x, y + h + 15);
            }

            g.dispose();
            File to = new File(folder, "sheet-" + e.getKey() + "-" + (page + 1) + ".png");
            ImageIO.write(sheet, "png", to);
            System.out.println(to.getPath());
         }
      }
   }

   private static final int SMALL = 12;
   private static final int NEAR = 3;

   private static int far(int a, int b) {
      int most = 0;
      for (int s = 0; s < 24; s += 8) {
         most = Math.max(most, Math.abs((a >> s & 0xFF) - (b >> s & 0xFF)));
      }

      return most;
   }

   private static boolean still(BufferedImage one, BufferedImage again, int x, int y) {
      for (int j = Math.max(0, y - NEAR); j <= Math.min(one.getHeight() - 1, y + NEAR); j++) {
         for (int i = Math.max(0, x - NEAR); i <= Math.min(one.getWidth() - 1, x + NEAR); i++) {
            if (far(one.getRGB(i, j), again.getRGB(i, j)) > SMALL) {
               return false;
            }
         }
      }

      return true;
   }

   private static void compare(File a, File b, File noise) throws IOException {
      int same = 0;
      for (File f : pictures(a)) {
         File other = new File(b, f.getName());
         if (!other.exists()) {
            System.out.println(f.getName() + ": missing in the second");
            continue;
         }

         BufferedImage one = ImageIO.read(f);
         BufferedImage two = ImageIO.read(other);
         File third = noise == null ? null : new File(noise, f.getName());
         BufferedImage again = third != null && third.exists() ? ImageIO.read(third) : null;
         if (one.getWidth() != two.getWidth() || one.getHeight() != two.getHeight()) {
            System.out.println(f.getName() + ": sizes differ");
            continue;
         }

         int n = 0;
         int x0 = Integer.MAX_VALUE;
         int y0 = Integer.MAX_VALUE;
         int x1 = -1;
         int y1 = -1;
         for (int y = 0; y < one.getHeight(); y++) {
            for (int x = 0; x < one.getWidth(); x++) {
               int p = one.getRGB(x, y);
               if (p != two.getRGB(x, y) && (again == null || far(p, two.getRGB(x, y)) > SMALL && still(one, again, x, y))) {
                  n++;
                  x0 = Math.min(x0, x);
                  y0 = Math.min(y0, y);
                  x1 = Math.max(x1, x);
                  y1 = Math.max(y1, y);
               }
            }
         }

         if (n == 0) {
            same++;
         } else {
            System.out.println(f.getName() + ": " + n + " pixels differ, in " + x0 + "," + y0 + " to " + x1 + "," + y1);
         }
      }

      System.out.println(same + " the same");
   }
}
