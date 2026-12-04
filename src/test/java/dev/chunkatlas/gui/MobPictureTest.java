package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class MobPictureTest {
   private static final int TEX = 64;

   private static MobPicture.Image texture(int finer) {
      int[] p = new int[TEX * finer * TEX * finer];
      for (int i = 0; i < p.length; i++) {
         p[i] = 0xFF00007F | i % (TEX * finer) * 4 / finer << 16 | i / (TEX * finer) * 4 / finer << 8;
      }

      return new MobPicture.Image(TEX * finer, TEX * finer, p);
   }

   private static MobPicture.Part part(String name, float x, float y, float z) {
      MobPicture.Part p = new MobPicture.Part(new Matrix4f().translation(x, y, z));
      if (name != null) {
         p.names.add(name);
      }

      return p;
   }

   private static MobPicture.Part box(MobPicture.Part p, int u, int v, float x, float y, float z, int w, int h, int d) {
      float r = x + w;
      float b = y + h;
      float k = z + d;
      float[] out = new float[120];
      float[][] faces = {
         {r, y, k, x, y, k, x, y, z, r, y, z, u + d, v, w, d}, {r, b, z, x, b, z, x, b, k, r, b, k, u + d + w, v, w, d},
         {x, y, z, x, y, k, x, b, k, x, b, z, u, v + d, d, h}, {r, y, z, x, y, z, x, b, z, r, b, z, u + d, v + d, w, h},
         {r, y, k, r, y, z, r, b, z, r, b, k, u + d + w, v + d, d, h}, {x, y, k, r, y, k, r, b, k, x, b, k, u + d + w + d, v + d, w, h}
      };
      for (int f = 0; f < 6; f++) {
         float[] c = faces[f];
         for (int i = 0; i < 4; i++) {
            System.arraycopy(c, i * 3, out, f * 20 + i * 5, 3);
            out[f * 20 + i * 5 + 3] = (c[12] + (i == 0 || i == 3 ? c[14] : 0)) / TEX;
            out[f * 20 + i * 5 + 4] = (c[13] + (i > 1 ? c[15] : 0)) / TEX;
         }
      }

      p.boxes.add(out);
      return p;
   }

   @Test
   void theHeadIsThePartCalledThat() {
      MobPicture.Part root = part(null, 0, 0, 0);
      MobPicture.Part body = box(part("body", 0, 0, 0), 0, 0, -8, 0, -8, 16, 16, 16);
      MobPicture.Part ears = box(part("head_ears", 0, 0, 0), 0, 0, -8, 0, -8, 16, 4, 1);
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      root.add(body);
      root.add(ears);
      body.add(head);
      assertSame(head, MobPicture.headOf(List.of(root)));
      head.shown = false;
      assertSame(ears, MobPicture.headOf(List.of(root)), "a hidden part is no head");
   }

   @Test
   void thePartTheGameCallsTheHeadComesBeforeLongerNames() {
      MobPicture.Part neck = box(part(null, 0, 0, 0), 0, 0, -2, -8, -2, 4, 12, 4);
      neck.head = true;
      MobPicture.Part other = box(part("mainHead", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      assertSame(neck, MobPicture.headOf(List.of(other, neck)));
      MobPicture.Part piece = box(part("head_r1", 0, 0, 0), 0, 0, -3, -12, -4, 6, 5, 7);
      neck.add(piece);
      assertSame(neck, MobPicture.headOf(List.of(other, neck)), "a turned piece of the head is not the head");
      neck.add(box(part("head_feather", 0, 0, 0), 0, 0, -1, -14, 0, 2, 4, 1));
      assertSame(neck, MobPicture.headOf(List.of(other, neck)), "something small on the head");
      MobPicture.Part real = box(part("realHead", 0, 0, 0), 0, 0, -3, -12, -4, 6, 5, 7);
      neck.add(real);
      assertSame(real, MobPicture.headOf(List.of(other, neck)), "the head on the neck, by a longer name");
      MobPicture.Part inner = box(part("head", 0, 0, 0), 0, 0, -3, -12, -4, 6, 5, 7);
      neck.add(inner);
      assertSame(inner, MobPicture.headOf(List.of(other, neck)), "a neck the game counts as the head, with the head on it");
   }

   @Test
   void withManyHeadsTheMiddleOne() {
      MobPicture.Part right = box(part("right_head", 0, 0, 0), 0, 0, 0, 0, 0, 6, 6, 6);
      MobPicture.Part middle = box(part("center_head", 0, 0, 0), 0, 0, 0, 0, 0, 8, 8, 8);
      assertSame(middle, MobPicture.headOf(List.of(right, middle)));
      assertSame(right, MobPicture.headOf(List.of(right, box(part("headwear", 0, 0, 0), 0, 0, 0, 0, 0, 8, 8, 8))));
      assertNull(MobPicture.headOf(List.of(box(part("body", 0, 0, 0), 0, 0, 0, 0, 0, 8, 8, 8))));
      assertNull(MobPicture.headOf(List.of(part("head", 0, 0, 0))), "a head with nothing in it");
   }

   @Test
   void theFaceIsTheHeadsBoxNotItsPlatesOrSnout() {
      MobPicture.Part head = part("head", 3, -5, 2);
      box(head, 0, 0, -10, -20, 0, 20, 16, 0);
      box(head, 0, 0, -2, 0, -14, 4, 3, 10);
      box(head, 0, 0, -4, -4, -4, 8, 6, 7);
      assertArrayEquals(new float[]{-4, -4, -4, 4, 2, 3}, MobPicture.bounds(MobPicture.face(head)), 1.0E-4F);
   }

   private static List<MobPicture.Quad> drawn(MobPicture.Part top, MobPicture.Image texture, Matrix4f at) {
      List<MobPicture.Quad> out = new ArrayList<>();
      draw(top, new Matrix4f(at), texture, out);
      return out;
   }

   private static void draw(MobPicture.Part p, Matrix4f at, MobPicture.Image texture, List<MobPicture.Quad> out) {
      Matrix4f m = new Matrix4f(at).mul(p.place);
      for (float[] box : p.boxes) {
         for (int i = 0; i < box.length; i += 20) {
            float[] c = Arrays.copyOfRange(box, i, i + 20);
            for (int k = 0; k < 20; k += 5) {
               Vector3f v = m.transformPosition(new Vector3f(c[k], c[k + 1], c[k + 2]));
               c[k] = v.x;
               c[k + 1] = v.y;
               c[k + 2] = v.z;
            }

            out.add(new MobPicture.Quad(() -> texture, c, -1, false));
         }
      }

      p.children.forEach(c -> draw(c, m, texture, out));
   }

   private static MobPicture.Picture picture(MobPicture.Part top) {
      return MobPicture.picture(List.of(top), drawn(top, texture(1), new Matrix4f().translation(3, -20, 5).scale(0.9375F)));
   }

   private static void assertSize(int w, int h, MobPicture.Picture p) {
      MobPicture.Image m = p.sizes().get(0);
      assertEquals(w * 2 + 2 + "x" + (h * 2 + 2), m.w() + "x" + m.h());
   }

   private static void assertShows(int u, int v, MobPicture.Picture p, int x, int y) {
      MobPicture.Image m = p.sizes().get(0);
      int got = m.argb()[(y * 2 + 1) * m.w() + x * 2 + 1];
      float light = (got & 0xFF) / 127.0F;
      assertEquals(u + "," + v, Math.round((got >> 16 & 0xFF) / light / 4) + "," + Math.round((got >> 8 & 0xFF) / light / 4), "at " + x + "," + y);
   }

   @Test
   void theHeadIsSeenFromTheFrontWithTheNoseOverItAndTheEarsBesideIt() {
      MobPicture.Part root = part(null, 0, 24, 0);
      root.add(box(part("body", 0, 0, 0), 0, 32, -6, -20, 0, 12, 10, 12));
      MobPicture.Part head = box(part("head", 0, -20, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      root.add(head);
      head.add(box(part("nose", 0, -2, 0), 24, 0, -1, -1, -6, 2, 4, 2));
      head.add(box(part("left_ear", 0, 0, 0), 40, 40, 4, -8, -1, 2, 3, 1));
      head.add(box(part("right_ear", 0, 0, 0), 40, 40, -6, -8, -1, 2, 3, 1));
      MobPicture.Picture p = picture(root);
      assertFalse(p.whole());
      assertSize(12, 9, p);
      assertShows(8, 8, p, 2, 0);
      assertShows(26, 2, p, 5, 5);
      assertShows(41, 41, p, 0, 0);
      MobPicture.Image m = p.sizes().get(0);
      assertEquals(0, m.argb()[0], "a corner of the outline is empty");
      assertEquals(0xFF, (m.argb()[2 * m.w()] >>> 24) + 0xF, "the outline");
      assertEquals(0, m.argb()[12 * m.w() + 2], "the body is not in it");
      int face = m.argb()[m.w() + 5] & 0xFF;
      int nose = m.argb()[11 * m.w() + 11] & 0xFF;
      int ear = m.argb()[m.w() + 1] & 0xFF;
      assertTrue(nose > face && face > ear, "the farther back the darker: " + nose + " " + face + " " + ear);
   }

   @Test
   void aFrogShowsTheEyesOnTopOfItsFlatHead() {
      MobPicture.Part root = part(null, 0, 24, 0);
      MobPicture.Part body = box(part("body", 0, -2, 4), 0, 32, -3.5F, -2, -8, 7, 3, 9);
      root.add(body);
      MobPicture.Part head = box(part("head", 0, -2, -1), 0, 0, -3.5F, -2, -7, 7, 3, 9);
      body.add(head);
      MobPicture.Part eyes = part("eyes", -0.5F, 0, 2);
      head.add(eyes);
      eyes.add(box(part("right_eye", -1.5F, -3, -6.5F), 40, 0, -1.5F, -1, -1.5F, 3, 2, 3));
      eyes.add(box(part("left_eye", 2.5F, -3, -6.5F), 40, 8, -1.5F, -1, -1.5F, 3, 2, 3));
      MobPicture.Picture p = picture(root);
      assertSize(7, 5, p);
      assertShows(43, 3, p, 0, 0);
      assertShows(43, 11, p, 4, 0);
      assertShows(9, 9, p, 0, 2);
   }

   @Test
   void aHorseHasItsEarsAndMuzzleButNotItsNeck() {
      MobPicture.Part root = part(null, 0, 0, 0);
      root.add(box(part("body", 0, 11, 5), 0, 32, -5, -8, -17, 10, 10, 22));
      MobPicture.Part neck = new MobPicture.Part(new Matrix4f().translation(0, 4, -12).rotateX((float)Math.PI / 6));
      neck.names.add("head_parts");
      box(neck, 0, 35, -2, -6, -2, 4, 12, 7);
      root.add(neck);
      neck.add(box(part("upper_mouth", 0, 0, 0), 0, 25, -2, -11, -7, 4, 5, 5));
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 13, -3, -11, -2, 6, 5, 7);
      neck.add(head);
      head.add(box(part("left_ear", 0, 0, 0), 19, 16, 0.5F, -13, 4, 2, 3, 1));
      head.add(box(part("right_ear", 0, 0, 0), 19, 16, -2.5F, -13, 4, 2, 3, 1));
      MobPicture.Picture p = picture(root);
      assertSize(6, 7, p);
      assertShows(7, 20, p, 0, 2);
      assertShows(5, 30, p, 1, 2);
      assertShows(8, 34, p, 4, 6);
   }

   @Test
   void aTallUprightBoxEndsInNeck() {
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 0, -4, -16, -6, 8, 18, 6);
      assertSize(8, 12, picture(head));
   }

   @Test
   void withoutAHeadTheBiggestBoxIsTheFace() {
      MobPicture.Part root = part(null, 0, 0, 0);
      root.add(box(part("tentacle0", 0, 0, 0), 48, 0, -5, 8, -1, 2, 18, 2));
      root.add(box(part("cube", 0, 0, 0), 0, 0, -6, -8, -6, 12, 16, 12));
      MobPicture.Picture p = picture(root);
      assertTrue(p.whole());
      assertShows(12, 12, p, 0, 0);
      assertShows(50, 2, p, 1, 16);
   }

   @Test
   void aTiltedHeadIsSeenStraightAndATurnedOneFromItsFront() {
      MobPicture.Part tilted = new MobPicture.Part(new Matrix4f().rotationX(0.5F));
      tilted.names.add("head");
      box(tilted, 0, 0, -4, -8, -4, 8, 8, 8);
      assertShows(8, 8, picture(tilted), 0, 0);

      MobPicture.Part up = new MobPicture.Part(new Matrix4f().rotationX((float)(Math.PI / 2)));
      MobPicture.Part down = new MobPicture.Part(new Matrix4f().rotationX((float)(-Math.PI / 2)));
      down.names.add("head");
      up.add(box(down, 0, 0, -4, -8, -4, 8, 8, 8));
      assertShows(8, 8, picture(up), 0, 0);

      MobPicture.Part away = box(part("head", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      MobPicture.Picture p = MobPicture.picture(List.of(away), drawn(away, texture(1), new Matrix4f().rotationY((float)Math.PI)));
      assertShows(24, 8, p, 0, 0);
   }

   @Test
   void whatIsWornOnTheHeadIsOnIt() {
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      List<MobPicture.Quad> all = drawn(head, texture(1), new Matrix4f());
      int[] hat = new int[TEX * TEX];
      Arrays.fill(hat, 0, TEX * 13, 0xFF0000FF);
      List<MobPicture.Quad> worn = drawn(box(part(null, 0, 0, 0), 0, 0, -4.5F, -8.5F, -4.5F, 9, 8, 9), new MobPicture.Image(TEX, TEX, hat), new Matrix4f());
      all.addAll(worn);
      MobPicture.Picture p = MobPicture.picture(List.of(head), all);
      assertSize(8, 8, p);
      MobPicture.Image m = p.sizes().get(0);
      assertEquals(0, m.argb()[m.w() + 1] & 0xFFFF00, "the hat");
      assertShows(8, 15, p, 0, 7);
   }

   @Test
   void aFinerTextureKeepsItsPixels() {
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      MobPicture.Picture p = MobPicture.picture(List.of(head), drawn(head, texture(2), new Matrix4f()));
      assertEquals(34, p.sizes().get(0).w());
      assertEquals(List.of(34, 18, 10), p.sizes().stream().map(MobPicture.Image::w).toList());
   }

   @Test
   void anEmptyHeadIsNoPicture() {
      MobPicture.Part head = box(part("head", 0, 0, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      assertNull(MobPicture.picture(List.of(head), drawn(head, new MobPicture.Image(64, 64, new int[64 * 64]), new Matrix4f())));
   }

   @Test
   void aMobWithoutAModelIsCutToWhatShows() {
      int[] red = new int[16];
      Arrays.fill(red, 0xFFFF0000);
      MobPicture.Image paint = new MobPicture.Image(4, 4, red);
      MobPicture.Image holes = new MobPicture.Image(1, 1, new int[1]);
      float[] near = {0, 0, 0, 0, 0, 6, 0, 0, 1, 0, 6, 4, 0, 1, 1, 0, 4, 0, 0, 1};
      float[] wide = {-50, -50, 5, 0, 0, 50, -50, 5, 1, 0, 50, 50, 5, 1, 1, -50, 50, 5, 0, 1};
      MobPicture.Picture p = MobPicture.picture(
         List.of(), List.of(new MobPicture.Quad(() -> paint, near, 0xFF80FFFF, false), new MobPicture.Quad(() -> holes, wide, -1, false), new MobPicture.Quad(() -> null, wide, -1, false))
      );
      assertNotNull(p);
      assertTrue(p.whole());
      MobPicture.Image m = p.sizes().get(0);
      assertEquals(8, m.w());
      assertEquals(6, m.h());
      assertEquals(0xFF800000, m.argb()[m.w() + 1]);
      assertNull(MobPicture.picture(List.of(), List.of(new MobPicture.Quad(() -> holes, wide, -1, false))));
      assertNull(MobPicture.picture(List.of(), List.of()));
   }

   @Test
   void aPictureIsDrawnInWholeScreenPixels() {
      for (int gui : new int[]{2, 3, 4, 6}) {
         for (int side : new int[]{6, 8, 12, 16}) {
            int[] fit = MobPicture.fit(new int[]{18, 10}, side * gui);
            int got = fit[1] * new int[]{18, 10}[fit[0]];
            assertTrue(got >= side * gui * 0.8 && got <= side * gui * 1.25, side + " at " + gui + ": " + got);
         }
      }

      assertArrayEquals(new int[]{2, 3}, MobPicture.fit(new int[]{48, 25, 14, 8}, 36), "small and whole rather than large and coarse, and not under four fifths");
      assertEquals(0, MobPicture.fit(new int[]{18, 10}, 6)[1], "no room even for the smallest");
   }

   @Test
   void aPictureIsNeverUnderEightyPercentOrOverAQuarterMoreThanWanted() {
      for (int longest = 8; longest <= 64; longest++) {
         List<Integer> chain = new ArrayList<>(List.of(longest));
         for (int p = longest - 2; p > 9; ) {
            p = (p + 1) / 2;
            chain.add(p + 2);
         }

         int[] sizes = chain.stream().mapToInt(Integer::intValue).toArray();
         for (int gui = 1; gui <= 4; gui++) {
            for (int side = 4; side <= 24; side++) {
               int[] fit = MobPicture.fit(sizes, side * gui);
               if (fit[1] > 0) {
                  int got = fit[1] * sizes[fit[0]];
                  assertTrue(got >= side * gui * 0.8 && got <= side * gui * 1.25, "length " + longest + ", " + side + " at scale " + gui + ": " + got);
               }
            }
         }
      }
   }

   @Test
   void mobsListedAsSideViewsAreSeenFromTheSide() {
      assertTrue(MobPicture.side("minecraft:cod"));
      assertTrue(MobPicture.side("minecraft:nautilus"));
      assertFalse(MobPicture.side("minecraft:cow"));
      assertFalse(MobPicture.side("somemod:cod"));
      MobPicture.Part root = part(null, 0, 24, 0);
      root.add(box(part("body", 0, 0, 0), 0, 0, -1, -2, -6, 2, 4, 12));
      List<MobPicture.Quad> drawn = drawn(root, texture(1), new Matrix4f().translation(3, -20, 5).scale(0.9375F));
      MobPicture.Image front = MobPicture.picture(List.of(root), drawn, false).sizes().get(0);
      MobPicture.Picture side = MobPicture.picture(List.of(root), drawn, true);
      assertTrue(front.w() < front.h(), "from the front it is narrow");
      assertTrue(side.whole());
      assertTrue(side.sizes().get(0).w() > side.sizes().get(0).h(), "from the side it is long");
   }

   @Test
   void thePicturesKeyKnowsTheShapeButNotThePose() {
      MobPicture.Part root = part(null, 0, 24, 0);
      MobPicture.Part head = box(part("head", 0, -20, 0), 0, 0, -4, -8, -4, 8, 8, 8);
      root.add(head);
      MobPicture.Part horn = box(part("horn", 0, 0, 0), 40, 40, -1, -10, -1, 2, 3, 2);
      head.add(horn);
      List<MobPicture.Quad> with = drawn(root, texture(1), new Matrix4f());
      MobPicture.Part bare = part(null, 0, 24, 0);
      bare.add(box(part("head", 0, -20, 0), 0, 0, -4, -8, -4, 8, 8, 8));
      List<MobPicture.Quad> without = drawn(bare, texture(1), new Matrix4f());
      assertNotEquals(MobPicture.shape(with), MobPicture.shape(without));
      assertEquals(MobPicture.shape(with), MobPicture.shape(drawn(root, texture(1), new Matrix4f().translation(7, 2, 1).rotationY(1.0F))));
   }
}
