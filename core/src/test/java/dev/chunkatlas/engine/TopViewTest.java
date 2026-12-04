package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.TopView.Quad;
import dev.chunkatlas.engine.TopView.Result;
import dev.chunkatlas.engine.TopView.Texture;
import dev.chunkatlas.engine.TopView.Tint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TopViewTest {
   private static final int RED = 0xFFC02020;
   private static final int GREEN = 0xFF30A030;
   private static final int BLUE = 0xFF2040C0;

   private final Map<String, Texture> pictures = new HashMap<>();
   private final Map<Integer, Tint> tints = new HashMap<>();

   private Texture solid(String name, int argb) {
      int[] p = new int[256];
      java.util.Arrays.fill(p, argb);
      Texture t = new Texture(16, 16, p);
      this.pictures.put(name, t);
      return t;
   }

   private Result view(List<Quad> quads) {
      return TopView.view(quads, this.pictures::get, i -> this.tints.getOrDefault(i, new Tint(0, -1)), null);
   }

   private static Quad up(String tex, float y, float x0, float z0, float x1, float z1, float u0, float v0, float u1, float v1, int tint) {
      return new Quad(tex, new float[]{x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0}, new float[]{u0, v0, u0, v1, u1, v1, u1, v0}, tint);
   }

   private static Quad up(String tex, float y) {
      return up(tex, y, 0, 0, 1, 1, 0, 0, 1, 1, -1);
   }

   private static Quad down(String tex, float y) {
      return new Quad(tex, new float[]{0, y, 1, 0, y, 0, 1, y, 0, 1, y, 1}, new float[]{0, 1, 0, 0, 1, 0, 1, 1}, -1);
   }

   private static Quad wall(String tex, float y0, float y1, float z) {
      return new Quad(tex, new float[]{1, y1, z, 1, y0, z, 0, y0, z, 0, y1, z}, new float[]{0, 0, 0, 1, 1, 1, 1, 0}, -1);
   }

   private static int r(int rgb) {
      return rgb >> 16 & 255;
   }

   private static int g(int rgb) {
      return rgb >> 8 & 255;
   }

   private static int b(int rgb) {
      return rgb & 255;
   }

   @Test
   void fullCubeMatchesTheAverageOfItsTexture() {
      Random random = new Random(7);
      int[] p = new int[256];
      long r = 0, g = 0, b = 0, a = 0;
      for (int i = 0; i < 256; i++) {
         int alpha = i % 5 == 0 ? 0 : 255 - random.nextInt(60);
         p[i] = alpha << 24 | random.nextInt(0x1000000);
         r += (long)(p[i] >> 16 & 255) * alpha;
         g += (long)(p[i] >> 8 & 255) * alpha;
         b += (long)(p[i] & 255) * alpha;
         a += alpha;
      }

      this.pictures.put("t", new Texture(16, 16, p));
      Result v = this.view(List.of(up("t", 1)));
      assertEquals((int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a), v.rgb());
      assertEquals((int)(a / 256), v.fill());
   }

   @Test
   void slabShowsItsTopNotItsBottomOrSide() {
      this.solid("top", RED);
      this.solid("bottom", BLUE);
      this.solid("side", GREEN);
      Result v = this.view(List.of(down("bottom", 0), wall("side", 0, 0.5F, 0), up("top", 0.5F)));
      assertEquals(RED & 0xFFFFFF, v.rgb());
      assertEquals(255, v.fill());
   }

   @Test
   void snowLayerShowsItsTop() {
      this.solid("top", RED);
      this.solid("side", GREEN);
      Result v = this.view(List.of(wall("side", 0, 2 / 16F, 0), up("top", 2 / 16F)));
      assertEquals(RED & 0xFFFFFF, v.rgb());
   }

   @Test
   void stairsWithAnotherTextureOnTheSideShowTheirTopOnBothSteps() {
      this.solid("top", RED);
      this.solid("side", BLUE);
      List<Quad> quads = List.of(wall("side", 0.5F, 1, 0.5F), up("top", 0.5F, 0, 0.5F, 1, 1, 0, 0.5F, 1, 1, -1), up("top", 1, 0, 0, 1, 0.5F, 0, 0, 1, 0.5F, -1));
      Result v = this.view(quads);
      assertEquals(RED & 0xFFFFFF, v.rgb());
      assertEquals(255, v.fill());
   }

   @Test
   void higherTopHidesLowerOne() {
      this.solid("high", RED);
      this.solid("low", BLUE);
      Result v = this.view(List.of(up("low", 0.5F), up("high", 1)));
      assertEquals(RED & 0xFFFFFF, v.rgb());
   }

   @Test
   void modelUsingAQuarterOfItsTextureShowsThatQuarter() {
      int[] p = new int[256];
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            p[y * 16 + x] = x < 8 && y < 8 ? RED : BLUE;
         }
      }

      this.pictures.put("t", new Texture(16, 16, p));
      Result v = this.view(List.of(up("t", 1, 0, 0, 1, 1, 0, 0, 0.5F, 0.5F, -1)));
      assertEquals(RED & 0xFFFFFF, v.rgb());
   }

   @Test
   void partOfTheBlockUnderASmallerTopStaysVisible() {
      this.solid("top", RED);
      this.solid("base", BLUE);
      Result v = this.view(List.of(up("base", 0.5F), up("top", 1, 0.25F, 0.25F, 0.75F, 0.75F, 0, 0, 1, 1, -1)));
      assertEquals(r(RED) / 4 + r(BLUE) * 3 / 4, r(v.rgb()), 1);
      assertEquals(b(RED) / 4 + b(BLUE) * 3 / 4, b(v.rgb()), 1);
   }

   @Test
   void seeThroughTexelsShowWhatIsUnderThem() {
      int[] holes = new int[256];
      for (int i = 0; i < 256; i++) {
         holes[i] = i % 2 == 0 ? RED : 0;
      }

      this.pictures.put("holes", new Texture(16, 16, holes));
      this.solid("base", BLUE);
      Result v = this.view(List.of(up("base", 0.5F), up("holes", 1)));
      assertEquals(255, v.fill());
      assertEquals((r(RED) + r(BLUE)) / 2, r(v.rgb()), 1);
      Result alone = this.view(List.of(up("holes", 1)));
      assertEquals(127, alone.fill());
      assertEquals(RED & 0xFFFFFF, alone.rgb());
   }

   @Test
   void tintedAndUntintedPartsKeepTheirOwnColour() {
      this.solid("grey", 0xFFC8C8C8);
      this.solid("brown", 0xFF643C1E);
      this.tints.put(0, new Tint(Look.TINT_GRASS, -1));
      Result v = this.view(List.of(up("grey", 1, 0, 0, 0.5F, 1, 0, 0, 1, 1, 0), up("brown", 1, 0.5F, 0, 1, 1, 0, 0, 1, 1, -1)));
      assertEquals(Look.TINT_GRASS, v.tint());
      int plains = BlockColours.defaultTint(Look.TINT_GRASS);
      assertEquals((200 * r(plains) / 255 + 100) / 2, r(v.rgb()) * r(plains) / 255, 2);
      assertEquals((200 * g(plains) / 255 + 60) / 2, g(v.rgb()) * g(plains) / 255, 2);
      assertEquals((200 * b(plains) / 255 + 30) / 2, b(v.rgb()) * b(plains) / 255, 2);
   }

   @Test
   void allTintedGivesTheTextureColourAndItsKind() {
      this.solid("grey", 0xFFC8C8C8);
      this.tints.put(0, new Tint(Look.TINT_FOLIAGE, -1));
      Result v = this.view(List.of(up("grey", 1, 0, 0, 1, 1, 0, 0, 1, 1, 0)));
      assertEquals(Look.TINT_FOLIAGE, v.tint());
      assertEquals(0xC8C8C8, v.rgb());
   }

   @Test
   void fixedColourOfAnotherModsResolverIsMultipliedIn() {
      this.solid("grey", 0xFFC8C8C8);
      this.tints.put(0, new Tint(Look.TINT_NONE, 0x808040));
      Result v = this.view(List.of(up("grey", 1, 0, 0, 1, 1, 0, 0, 1, 1, 0)));
      assertEquals(Look.TINT_NONE, v.tint());
      assertEquals(200 * 0x80 / 255 << 16 | 200 * 0x80 / 255 << 8 | 200 * 0x40 / 255, v.rgb());
   }

   @Test
   void plantSeenEdgeOnUsesThePartsOfTheTextureItDraws() {
      int[] p = new int[256];
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            p[y * 16 + x] = x < 8 ? GREEN : 0;
         }
      }

      this.pictures.put("plant", new Texture(16, 16, p));
      Quad a = new Quad("plant", new float[]{0, 1, 0, 0, 0, 0, 1, 0, 1, 1, 1, 1}, new float[]{0, 0, 0, 1, 1, 1, 1, 0}, -1);
      Quad c = new Quad("plant", new float[]{0, 1, 1, 0, 0, 1, 1, 0, 0, 1, 1, 0}, new float[]{0, 0, 0, 1, 1, 1, 1, 0}, -1);
      Result v = this.view(List.of(a, c));
      assertNotNull(v);
      assertEquals(GREEN & 0xFFFFFF, v.rgb());
      assertEquals(127, v.fill());
      Quad half = new Quad("plant", new float[]{0, 1, 0, 0, 0, 0, 1, 0, 1, 1, 1, 1}, new float[]{0, 0, 0, 1, 0.5F, 1, 0.5F, 0}, -1);
      Result left = this.view(List.of(half));
      assertEquals(255, left.fill());
   }

   @Test
   void gridHasTheColourOnEachPixel() {
      this.solid("top", RED);
      int[] grid = new int[256];
      TopView.view(List.of(up("top", 1, 0, 0, 0.5F, 1, 0, 0, 1, 1, -1)), this.pictures::get, i -> new Tint(0, -1), grid);
      assertEquals(RED, grid[0]);
      assertEquals(0, grid[15]);
      List<Integer> seen = new ArrayList<>();
      for (int p : grid) {
         seen.add(p);
      }

      assertEquals(128, seen.stream().filter(p -> p != 0).count());
   }

   @Test
   void unknownBlockOfAModIsLikeAVanillaBlockOfItsKind() {
      assertTrue(LikeVanilla.of("mod:maple_leaves").contains("minecraft:oak_leaves"));
      assertTrue(LikeVanilla.of("mod:grey_stone_bricks").contains("minecraft:bricks") || LikeVanilla.of("mod:grey_stone_bricks").contains("minecraft:stone_bricks"));
      assertTrue(LikeVanilla.of("mod:willow_planks").contains("minecraft:oak_planks"));
      assertTrue(LikeVanilla.of("mod:willow_log").contains("minecraft:oak_log"));
      assertTrue(LikeVanilla.of("mod:coal_ore").get(0).startsWith("minecraft:"));
      assertTrue(LikeVanilla.of("mod:sparkle_machine").isEmpty());
   }
}
