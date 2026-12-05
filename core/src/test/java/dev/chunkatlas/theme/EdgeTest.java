package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EdgeTest {
   private static final Path SHIPPED = Path.of("../src/main/resources/assets/chunkatlas/chunkatlas/edges");
   @TempDir
   Path folder;

   private record Folder(Path root) implements Source {
      @Override
      public String name() {
         return "test";
      }

      @Override
      public String text(String id) {
         try {
            return Files.isRegularFile(this.root.resolve(id).resolve(Edge.JSON)) ? Files.readString(this.root.resolve(id).resolve(Edge.JSON)) : null;
         } catch (IOException e) {
            throw new IllegalStateException(e);
         }
      }

      @Override
      public boolean has(String id, String file) {
         return Files.isRegularFile(this.root.resolve(id).resolve(file));
      }

      @Override
      public String resource(String id, String file) {
         return null;
      }

      @Override
      public byte[] bytes(String id, String file) {
         try {
            return Files.readAllBytes(this.root.resolve(id).resolve(file));
         } catch (IOException e) {
            return null;
         }
      }
   }

   private static List<String> shipped() throws IOException {
      try (Stream<Path> list = Files.list(SHIPPED)) {
         return list.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
      }
   }

   private void write(String id, String json) throws IOException {
      Files.createDirectories(this.folder.resolve(id));
      Files.writeString(this.folder.resolve(id).resolve(Edge.JSON), json);
   }

   private void picture(String id, String file, int w, int h) throws IOException {
      BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      for (int i = 0; i < w * h; i++) {
         image.setRGB(i % w, i / w, i % 3 == 0 ? 0xFF336699 : 0xFF88AACC);
      }

      Files.createDirectories(this.folder.resolve(id));
      ImageIO.write(image, "png", this.folder.resolve(id).resolve(file).toFile());
   }

   private Edge read(String id) {
      return Edge.read(id, List.of(new Folder(this.folder), new Folder(SHIPPED)), line -> {
         throw new AssertionError(line);
      });
   }

   private String refused(String id) {
      return assertThrows(IllegalArgumentException.class, () -> this.read(id)).getMessage();
   }

   @Test
   void theModsOwnCanAllBeUsedAndOneIsNormal() throws IOException {
      List<Edge> all = new ArrayList<>();
      for (String id : shipped()) {
         all.add(this.read(id));
      }

      assertEquals(8, all.size());
      assertEquals(1, all.stream().filter(e -> e.normal).count());
      assertEquals(1, all.stream().filter(Edge::isEmpty).count());
      assertEquals(8, all.stream().map(e -> e.name).distinct().count());
   }

   @Test
   void noneOfTheModsOwnIsBrown() throws IOException {
      for (String id : shipped()) {
         Edge e = this.read(id);
         List<Edge.Paint> paints = new ArrayList<>(List.of(e.beyond));
         e.bands.forEach(b -> paints.add(b.paint()));
         e.lines.forEach(l -> paints.add(new Edge.Paint(l.rgb(), null, 1.0, Edge.Land.COVER)));
         paints.add(new Edge.Paint(e.rain, null, 1.0, Edge.Land.COVER));
         for (Edge.Paint p : paints) {
            assertFalse(brown(p.rgb()), id + " " + Integer.toHexString(p.rgb()));
            for (int c : p.picture() == null ? new int[0] : p.picture().argb()) {
               assertFalse(brown(c), id + " " + Integer.toHexString(c));
            }
         }
      }

      assertTrue(brown(0xE2CEA6));
   }

   private static boolean brown(int rgb) {
      float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
      return hsb[0] * 360.0F >= 20.0F && hsb[0] * 360.0F <= 60.0F && hsb[1] > 0.12F;
   }

   @Test
   void oneJsonAndOnePictureAreAnEdge() throws IOException {
      this.write("mine", "{ \"name\": \"Mine\", \"beyond\": \"ground.png\" }");
      this.picture("mine", "ground.png", 16, 16);
      Edge e = this.read("mine");
      assertEquals("Mine", e.name);
      assertEquals(16 * 16, e.beyond.picture().argb().length);
      assertEquals(0xFF336699, e.beyond.picture().argb()[0]);
      assertEquals(3, e.bands.size());
      assertEquals(24.0, e.reach(), 0.001);
      assertEquals(List.of(new ThemeFiles.Named("mine", "Mine")), ThemeFiles.named(this.folder, Edge.JSON));
   }

   @Test
   void oneColourIsAnEdge() throws IOException {
      this.write("one", "{ \"beyond\": \"#224466\" }");
      Edge e = this.read("one");
      assertEquals("one", e.name);
      assertEquals(0x224466, e.ground());
      assertFalse(e.isEmpty());
      assertTrue(e.reach() > 0.0 && e.fray != null);
      this.write("none", "{}");
      assertTrue(this.read("none").isEmpty());
   }

   @Test
   void theExampleInTheDocsIsAnEdge() throws IOException {
      String page = Files.readString(Path.of("../docs/themes.md"));
      int from = page.indexOf("```json\n", page.indexOf("## Map edges")) + 8;
      this.write("fog", page.substring(from, page.indexOf("```", from)));
      this.picture("fog", "fog.png", 16, 16);
      Edge e = this.read("fog");
      assertEquals("My fog", e.name);
      assertTrue(e.beyond.picture() != null && e.reach() > 0.0);
   }

   @Test
   void everythingInItIsRead() throws IOException {
      this.write(
         "all",
         "{ \"beyond\": { \"colour\": \"#808080\", \"strength\": 0.5 }, \"width\": 40, \"fray-width\": 10, \"pixel\": 4, \"above\": true, \"night\": true, \"air\": true, \"small-holes\": true,"
            + " \"bands\": [ { \"colour\": \"#111111\", \"width\": 6 }, { \"land\": \"tint\", \"colour\": \"#222222\" }, { \"land\": \"pale\", \"colour\": \"#333333\", \"strength\": 0.25 } ],"
            + " \"line\": [ \"#010203\", { \"colour\": \"#040506\", \"width\": 2 } ], \"shadow\": { \"x\": 3, \"z\": 4, \"strength\": 0.5 }, \"moves\": [2, -1], \"rain\": \"#777777\" }"
      );
      Edge e = this.read("all");
      assertEquals(0.5, e.beyond.strength());
      assertEquals(List.of(6.0, 12.0, 12.0), e.bands.stream().map(Edge.Band::width).toList());
      assertEquals(Edge.Land.TINT, e.bands.get(1).paint().land());
      assertEquals(List.of(new Edge.Line(1.0, 0x010203), new Edge.Line(2.0, 0x040506)), e.lines);
      assertEquals(List.of(new Edge.Shadow(3.0, 4.0, 0, 0.5)), e.shadows);
      assertEquals(40.0, e.reach(), 0.001);
      assertTrue(e.above && e.night && e.air && e.smallHoles && e.ofLand());
      assertEquals(-1.0, e.movesZ);
      this.write("child", "{ \"parent\": \"all\", \"pixel\": 8, \"line\": \"none\" }");
      Edge c = this.read("child");
      assertEquals("child", c.name);
      assertEquals(8, c.pixel);
      assertEquals(0, c.lines.size());
      assertEquals(e.bands, c.bands);
   }

   @Test
   void whatIsWrongIsSaidAndTheEdgeRefused() throws IOException {
      this.write("broken", "{ \"beyond\": \"#224466\" ");
      assertTrue(this.refused("broken").contains("ends too early"), this.refused("broken"));
      this.write("missing", "{ \"beyond\": \"ground.png\" }");
      assertTrue(this.refused("missing").contains("ground.png isn't there"));
      this.write("huge", "{ \"beyond\": \"ground.png\" }");
      this.picture("huge", "ground.png", 300, 16);
      assertTrue(this.refused("huge").contains("ground.png is 300 x 16; 256 x 256 is the most"));
      this.write("text", "{ \"fray\": \"ground.png\", \"beyond\": \"#224466\" }");
      Files.writeString(this.folder.resolve("text/ground.png"), "not a picture, whatever its name says it is");
      assertTrue(this.refused("text").contains("ground.png is"), this.refused("text"));
      this.write("colour", "{ \"bands\": [ { \"colour\": \"blue\" } ] }");
      assertTrue(this.refused("colour").startsWith("band 1: blue isn't a colour"));
      this.write("outside", "{ \"beyond\": \"../mine/ground.png\" }");
      assertTrue(this.refused("outside").contains("isn't a colour"));
      this.write("round", "{ \"parent\": \"round\" }");
      assertTrue(this.refused("round").contains("circle"));
      this.write("wide", "{ \"beyond\": \"#224466\", \"width\": 5000 }");
      assertTrue(this.refused("wide").contains("\"width\" isn't a number from 0 to 160"));
      assertTrue(this.refused("gone").contains("edge.json"));
      List<String> log = new ArrayList<>();
      this.write("word", "{ \"beyond\": \"#224466\", \"colour\": \"#224466\" }");
      Edge.read("word", List.of(new Folder(this.folder)), log::add);
      assertEquals(1, log.size());
   }

   @Test
   void noCodeNamesAnEdge() throws IOException {
      List<Path> code = new ArrayList<>();
      for (String root : List.of("../src/main/java", "../core/src/main/java", "../versions", "../src/main/resources/assets/chunkatlas/shaders")) {
         try (Stream<Path> all = Files.walk(Path.of(root))) {
            all.filter(p -> !p.toString().contains("/build/") && p.toString().matches(".*\\.(java|glsl|fsh|vsh)")).forEach(code::add);
         }
      }

      assertTrue(code.size() > 100);
      int about = 0;
      for (Path p : code) {
         String text = Files.readString(p);
         boolean edge = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).contains("edge") && !text.contains("class EdgePan");
         about += edge ? 1 : 0;
         for (String line : text.split("\n")) {
            for (String id : shipped()) {
               assertFalse(line.contains("\"" + id + "\"") && (edge || line.toLowerCase(java.util.Locale.ROOT).contains("edge") && !line.contains("List.of(\"floating\"")), p + ": " + line.strip());
            }
         }
      }

      assertTrue(about >= 5, "files about edges: " + about);
   }
}
