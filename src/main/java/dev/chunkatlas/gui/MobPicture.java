package dev.chunkatlas.gui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class MobPicture {
   private static final int MOST = 64;
   private static final int LEAST = 9;
   private static final float SOLID = 0.2F;
   private static final int HOLE = 26;
   private static final float TINY = 10.0F;
   private static final float UP = 0.7F;
   private static final float SIDE = 0.45F;
   private static final float DOWN = 0.4F;
   private static final float TALL = 1.4F;
   private static final float DIM = 0.035F;
   private static final float DIMMEST = 0.4F;
   private static final float NOSE = 5.0F;

   private MobPicture() {
   }

   public record Picture(List<Image> sizes, boolean whole) {
   }

   public record Image(int w, int h, int[] argb) {
   }

   public record Quad(Supplier<Image> texture, float[] corners, int argb, boolean glow) {
   }

   public static final class Part {
      public final List<String> names = new ArrayList<>();
      public final Matrix4f place;
      public final List<float[]> boxes = new ArrayList<>();
      public final List<Part> children = new ArrayList<>();
      public boolean head;
      public boolean shown = true;
      Part parent;

      public Part(Matrix4f place) {
         this.place = place;
      }

      public void add(Part child) {
         child.parent = this;
         this.children.add(child);
      }

      public boolean top() {
         return this.parent == null;
      }

      private Matrix4f toModel() {
         return this.parent == null ? new Matrix4f(this.place) : this.parent.toModel().mul(this.place);
      }

      private boolean drawn() {
         return this.shown && (!this.boxes.isEmpty() || this.children.stream().anyMatch(Part::drawn));
      }
   }

   static Part headOf(Collection<Part> tops) {
      Part best = nearest(tops);
      if (best != null && best.head && best.names.stream().noneMatch("head"::equals)) {
         Part inner = nearest(best.children);
         return inner == null || inner.names.stream().noneMatch("head"::equals) && front(inner) < front(best) / 2.0F ? best : inner;
      }

      return best;
   }

   public static boolean headed(Collection<Part> tops) {
      return headOf(tops) != null;
   }

   private static float front(Part p) {
      float[] face = face(p);
      float[] b = face == null ? new float[6] : bounds(face);
      return (b[3] - b[0]) * (b[4] - b[1]);
   }

   private static Part nearest(Collection<Part> tops) {
      Part best = null;
      int rank = Integer.MAX_VALUE;
      Deque<Part> next = new ArrayDeque<>(tops);
      while (!next.isEmpty()) {
         Part p = next.poll();
         if (!p.drawn()) {
            continue;
         }

         int r = p.head ? 1 : Integer.MAX_VALUE;
         for (String name : p.names) {
            r = Math.min(r, rank(name));
         }

         if (r < rank || r == rank && r > 1 && r < Integer.MAX_VALUE && front(p) > front(best)) {
            best = p;
            rank = r;
         }

         next.addAll(p.children);
      }

      return best;
   }

   private static int rank(String name) {
      if (name.equals("head")) {
         return 0;
      }

      String[] words = name.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT).split("[^a-z]+");
      List<String> all = Arrays.asList(words);
      if (!all.contains("head") || name.matches(".*_r\\d+")) {
         return Integer.MAX_VALUE;
      }

      return 1 + words.length + (all.contains("left") || all.contains("right") ? 10 : 0);
   }

   static float[] face(Part head) {
      float[][] best = new float[1][];
      face(head, 1.0F, straight(head.toModel()), new float[1], best);
      return best[0];
   }

   private static void face(Part p, float weight, Matrix4f view, float[] most, float[][] best) {
      if (!p.shown) {
         return;
      }

      for (float[] box : p.boxes) {
         float[] seen = moved(box, view);
         float size = size(bounds(seen)) * weight;
         if (size > most[0]) {
            most[0] = size;
            best[0] = seen;
         }
      }

      for (Part c : p.children) {
         face(c, weight / 2.0F, new Matrix4f(view).mul(c.place), most, best);
      }
   }

   public static boolean side(String id) {
      return Sides.IDS.contains(id);
   }

   private static final class Sides {
      static final Set<String> IDS = read();

      private static Set<String> read() {
         Set<String> ids = new HashSet<>();
         try (InputStream in = MobPicture.class.getResourceAsStream("/assets/chunkatlas/chunkatlas/mob_sides.txt")) {
            if (in != null) {
               for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                  String id = line.strip();
                  if (!id.isEmpty() && !id.startsWith("#")) {
                     ids.add(id);
                  }
               }
            }
         } catch (IOException x) {
         }

         return ids;
      }
   }

   public static int shape(List<Quad> drawn) {
      int hash = drawn.size();
      for (Quad q : drawn) {
         for (int i = 3; i < 20; i += 5) {
            hash = hash * 31 + Float.floatToIntBits(q.corners[i]) * 17 + Float.floatToIntBits(q.corners[i + 1]);
         }
      }

      return hash;
   }

   public static Picture picture(Collection<Part> tops, List<Quad> drawn, boolean side) {
      if (side) {
         List<Quad> turned = new ArrayList<>();
         for (Quad q : drawn) {
            float[] c = q.corners.clone();
            for (int i = 0; i < c.length; i += 5) {
               float x = c[i];
               c[i] = c[i + 2];
               c[i + 2] = -x;
            }

            turned.add(new Quad(q.texture, c, q.argb, q.glow));
         }

         Image m = whole(turned);
         if (m != null) {
            return sizes(m, true);
         }
      }

      return picture(tops, drawn);
   }

   public static Picture picture(Collection<Part> tops, List<Quad> drawn) {
      Part head = headOf(tops);
      Part centre = head != null && face(head) != null ? head : biggest(tops);
      Image m = centre == null ? null : around(centre, centre == head, drawn);
      boolean whole = m == null || centre != head;
      if (m == null) {
         m = whole(drawn);
      }

      if (m == null) {
         return null;
      }

      return sizes(m, whole);
   }

   private static Picture sizes(Image m, boolean whole) {
      List<Image> sizes = new ArrayList<>();
      for (; m != null; m = Math.max(m.w, m.h) > LEAST ? half(m) : null) {
         sizes.add(outlined(m));
      }

      return new Picture(sizes, whole);
   }

   static int[] fit(int[] longest, int side) {
      int[] best = {longest.length - 1, 0};
      int off = Integer.MAX_VALUE;
      for (int i = 0; i < longest.length; i++) {
         int times = 0;
         int miss = Integer.MAX_VALUE;
         for (int t = Math.max(1, side / longest[i]); t <= side / longest[i] + 1; t++) {
            int got = t * longest[i];
            if (got >= side * 0.8F && got <= side * 1.25F && Math.abs(side - got) < miss) {
               times = t;
               miss = Math.abs(side - got);
            }
         }

         if (times > 0 && miss < off) {
            best = new int[]{i, times};
            off = miss;
         }

         if (times > 0 && (miss <= side * 0.15F || i > 0 && off <= side * 0.35F)) {
            break;
         }
      }

      return best;
   }

   public static int colours(List<Quad> drawn) {
      int hash = 0;
      int last = -1;
      for (Quad q : drawn) {
         int now = (q.argb >> 22 & 3) << 4 | (q.argb >> 14 & 3) << 2 | q.argb >> 6 & 3;
         if (now != last && !q.glow) {
            hash = hash * 31 + now;
            last = now;
         }
      }

      return hash;
   }

   private static Part biggest(Collection<Part> tops) {
      Part best = null;
      float most = 0.0F;
      Deque<Part> next = new ArrayDeque<>(tops);
      while (!next.isEmpty()) {
         Part p = next.poll();
         if (!p.shown) {
            continue;
         }

         Matrix4f view = straight(p.toModel());
         for (float[] box : p.boxes) {
            float size = size(bounds(moved(box, view)));
            if (size > most * 1.01F) {
               most = size;
               best = p;
            }
         }

         next.addAll(p.children);
      }

      return best;
   }

   private static float size(float[] b) {
      float w = b[3] - b[0];
      float h = b[4] - b[1];
      return w * h * Math.min(b[5] - b[2], Math.min(w, h));
   }

   private static Image around(Part centre, boolean head, List<Quad> drawn) {
      Matrix4f view = straight(centre.toModel());
      List<float[]> own = new ArrayList<>();
      gather(centre, new Matrix4f(), own);
      int at = find(own, drawn);
      int boxes = centre.boxes.stream().mapToInt(b -> b.length / 20).sum();
      Matrix4f back = at < 0 ? null : back(own.subList(0, boxes), drawn, at);
      if (back == null && at >= 0) {
         back = back(own, drawn, at);
      }

      if (back == null) {
         return null;
      }

      back.mulLocal(view);
      Matrix4f turn = new Matrix4f();
      if (new Matrix4f(back).invert().transformDirection(new Vector3f(0.0F, 0.0F, -1.0F)).z > 0.0F) {
         turn.rotationY((float)Math.PI);
      }

      back.mulLocal(turn);
      float[] face = bounds(moved(face(centre), turn));
      boolean tiny = head && (face[3] - face[0]) * (face[4] - face[1]) < TINY;
      List<Quad> quads = new ArrayList<>();
      float[] all = face;
      float low = upright(moved(face(centre), turn), face[2]) ? face[1] + (float)Math.ceil(TALL * (face[3] - face[0])) : face[4];
      for (int i = 0; i < drawn.size(); ) {
         List<Quad> box = new ArrayList<>();
         float[] b = null;
         do {
            Quad q = drawn.get(i++);
            Quad moved = new Quad(q.texture, moved(q.corners, back), q.argb, q.glow);
            box.add(moved);
            b = join(b, bounds(moved.corners));
         } while (i < drawn.size() && i != at && i != at + own.size()
            && (touch(drawn, i - 1, i) || box.size() == 1 && i + 1 < drawn.size() && touch(drawn, i - 1, i + 1) && touch(drawn, i, i + 1)));

         boolean mine = i > at && i <= at + own.size();
         if (!tail(b, face) && (mine || !head || tiny || belongs(b, face))) {
            quads.addAll(box);
            if (b[2] < face[2] - 0.5F) {
               low = Math.max(low, b[4]);
            }

            all = join(all, b);
         }
      }

      float longer = Math.max(face[3] - face[0], face[4] - face[1]);
      face[4] = Math.min(face[4], low);
      float more = tiny ? 2.0F : 1.0F;
      float x = face[0] - past(face[0] - all[0], SIDE * longer * more);
      float y = face[1] - past(face[1] - all[1], UP * longer);
      float w = face[3] + past(all[3] - face[3], SIDE * longer * more) - x;
      float h = face[4] + (low > face[4] ? past(all[4] - face[4], DOWN * longer * more) : 0.0F) - y;
      float scale = Math.min(2.0F * Math.max(1.0F, Math.round(density(quads, face))), MOST / Math.max(w, h));
      int pw = Math.max(1, (int)Math.ceil(w * scale - 0.01F));
      int ph = Math.max(1, (int)Math.ceil(h * scale - 0.01F));
      Image m = paint(quads, x, y, pw / scale, ph / scale, pw, ph, Math.max(all[2], face[2] - NOSE));
      int[] cut = cut(m);
      if (cut == null) {
         return null;
      }

      cut[0] -= cut[0] % 2;
      cut[1] -= cut[1] % 2;
      return solid(crop(m, cut));
   }

   private static float past(float reach, float most) {
      return Math.max(0.0F, (float)Math.ceil(Math.min(reach, most) - 0.8F));
   }

   private static boolean belongs(float[] b, float[] face) {
      if (b[0] < face[0] - 1.5F || b[3] > face[3] + 1.5F || b[2] < face[2] - 8.5F || b[5] < face[2] - 0.5F || b[5] > face[5] + 1.5F) {
         return false;
      }

      return b[1] >= face[1] - 1.5F && b[4] <= face[4] + 1.5F || b[4] <= face[1] + 0.5F && b[4] >= face[1] - 1.5F;
   }

   private static boolean tail(float[] b, float[] face) {
      return b[2] > face[5] - 1.5F && b[1] > face[1] && Math.abs(b[0] + b[3] - face[0] - face[3]) > (face[3] - face[0]) / 4.0F;
   }

   private static boolean touch(List<Quad> quads, int i, int j) {
      float[] a = quads.get(i).corners;
      float[] b = quads.get(j).corners;
      for (int p = 0; p < 20; p += 5) {
         for (int q = 0; q < 20; q += 5) {
            if (Math.abs(a[p] - b[q]) + Math.abs(a[p + 1] - b[q + 1]) + Math.abs(a[p + 2] - b[q + 2]) < 1.0E-3F) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean upright(float[] box, float front) {
      for (int i = 0; i + 20 <= box.length; i += 20) {
         float[] b = bounds(Arrays.copyOfRange(box, i, i + 20));
         if (b[5] < front + 0.1F) {
            return true;
         }
      }

      return false;
   }

   private static void gather(Part p, Matrix4f view, List<float[]> out) {
      if (p.shown) {
         for (float[] box : p.boxes) {
            float[] seen = moved(box, view);
            for (int i = 0; i + 20 <= seen.length; i += 20) {
               out.add(Arrays.copyOfRange(seen, i, i + 20));
            }
         }

         for (Part c : p.children) {
            gather(c, new Matrix4f(view).mul(c.place), out);
         }
      }
   }

   private static int find(List<float[]> own, List<Quad> drawn) {
      for (int at = 0; at + own.size() <= drawn.size(); at++) {
         int n = 0;
         while (n < own.size() && same(own.get(n), drawn.get(at + n).corners)) {
            n++;
         }

         if (n == own.size()) {
            return at;
         }
      }

      return -1;
   }

   private static boolean same(float[] a, float[] b) {
      for (int i = 0; i < 20; i += 5) {
         if (Math.abs(a[i + 3] - b[i + 3]) > 1.0E-5F || Math.abs(a[i + 4] - b[i + 4]) > 1.0E-5F) {
            return false;
         }
      }

      return true;
   }

   private static Matrix4f back(List<float[]> own, List<Quad> drawn, int at) {
      Vector3f[] a = new Vector3f[4];
      Vector3f[] b = new Vector3f[4];
      for (int k = 0; k < 4; k++) {
         float most = k == 0 ? -1.0F : 0.05F;
         for (int i = 0; i < own.size(); i++) {
            for (int c = 0; c < 20; c += 5) {
               Vector3f p = corner(own.get(i), c);
               float far = k == 0 ? 0.0F : switch (k) {
                  case 1 -> p.distance(a[0]);
                  case 2 -> new Vector3f(p).sub(a[0]).cross(new Vector3f(a[1]).sub(a[0])).length();
                  default -> Math.abs(new Vector3f(p).sub(a[0]).dot(new Vector3f(a[1]).sub(a[0]).cross(new Vector3f(a[2]).sub(a[0]))));
               };
               if (far > most) {
                  most = far;
                  a[k] = p;
                  b[k] = corner(drawn.get(at + i).corners, c);
               }
            }
         }

         if (a[k] == null) {
            return null;
         }
      }

      Matrix4f from = frame(b);
      return Math.abs(from.determinant()) < 1.0E-6F ? null : frame(a).mul(from.invert());
   }

   private static Vector3f corner(float[] c, int i) {
      return new Vector3f(c[i], c[i + 1], c[i + 2]);
   }

   private static Matrix4f frame(Vector3f[] p) {
      Matrix4f m = new Matrix4f();
      for (int k = 0; k < 3; k++) {
         m.setColumn(k, new Vector4f(new Vector3f(p[k + 1]).sub(p[0]), 0.0F));
      }

      return m.setColumn(3, new Vector4f(p[0], 1.0F));
   }

   static Image whole(List<Quad> quads) {
      float[] b = null;
      for (Quad q : quads) {
         b = join(b, bounds(q.corners));
      }

      if (b == null || !(b[3] - b[0] > 0.01F && b[4] - b[1] > 0.01F && b[3] - b[0] < 4096.0F && b[4] - b[1] < 4096.0F)) {
         return null;
      }

      for (int pass = 0; pass < 2; pass++) {
         float x = b[0];
         float y = b[1];
         float w = b[3] - x;
         float h = b[4] - y;
         float scale = Math.min(pass == 0 ? 4.0F : 1.0F, (pass == 0 ? 2 * MOST : MOST) / Math.max(w, h));
         int pw = Math.max(1, (int)Math.ceil(w * scale - 0.01F));
         int ph = Math.max(1, (int)Math.ceil(h * scale - 0.01F));
         Image all = paint(quads, x, y, pw / scale, ph / scale, pw, ph, b[2]);
         int[] cut = cut(all);
         if (cut == null) {
            return null;
         }

         if (pass == 1) {
            return solid(crop(all, cut));
         }

         b = new float[]{x + cut[0] / scale, y + cut[1] / scale, b[2], x + cut[2] / scale, y + cut[3] / scale, b[5]};
      }

      return null;
   }

   private static Image half(Image m) {
      int w = (m.w + 1) / 2;
      int h = (m.h + 1) / 2;
      int[] out = new int[w * h];
      for (int i = 0; i < out.length; i++) {
         int[] sum = new int[4];
         int n = 0;
         for (int k = 0; k < 4; k++) {
            int x = i % w * 2 + k % 2;
            int y = i / w * 2 + k / 2;
            int p = x < m.w && y < m.h ? m.argb[y * m.w + x] : 0;
            if (p != 0) {
               n++;
               for (int c = 0; c < 4; c++) {
                  sum[c] += p >>> c * 8 & 0xFF;
               }
            }
         }

         if (n >= 2) {
            out[i] = sum[3] / n << 24 | sum[2] / n << 16 | sum[1] / n << 8 | sum[0] / n;
         }
      }

      return new Image(w, h, out);
   }

   private static Image outlined(Image m) {
      int w = m.w + 2;
      int[] out = new int[w * (m.h + 2)];
      int[] around = {1, -1, w, -w};
      for (int y = 0; y < m.h; y++) {
         for (int x = 0; x < m.w; x++) {
            int p = m.argb[y * m.w + x];
            if (p != 0) {
               int at = (y + 1) * w + x + 1;
               out[at] = p;
               for (int d : around) {
                  if (out[at + d] == 0) {
                     out[at + d] = MapInk.MOB_EDGE;
                  }
               }
            }
         }
      }

      return new Image(w, m.h + 2, out);
   }

   static Image paint(List<Quad> quads, float x, float y, float w, float h, int pw, int ph, float front) {
      int[] out = new int[pw * ph];
      float[] depth = new float[pw * ph];
      Arrays.fill(depth, Float.MAX_VALUE);
      for (Quad q : quads) {
         float[] c = q.corners;
         Image tex = q.texture.get();
         if (tex == null) {
            continue;
         }

         float[] b = bounds(c);
         int x0 = Math.max(0, (int)Math.floor((b[0] - x) / w * pw - 0.5F));
         int x1 = Math.min(pw - 1, (int)Math.ceil((b[3] - x) / w * pw));
         int y0 = Math.max(0, (int)Math.floor((b[1] - y) / h * ph - 0.5F));
         int y1 = Math.min(ph - 1, (int)Math.ceil((b[4] - y) / h * ph));
         for (int py = y0; py <= y1; py++) {
            for (int px = x0; px <= x1; px++) {
               float sx = x + (px + 0.5F) / pw * w;
               float sy = y + (py + 0.5F) / ph * h;
               if (!spot(c, 0, 5, 10, sx, sy, out, depth, py * pw + px, q, tex, front)) {
                  spot(c, 0, 10, 15, sx, sy, out, depth, py * pw + px, q, tex, front);
               }
            }
         }
      }

      return new Image(pw, ph, out);
   }

   private static boolean spot(float[] c, int i, int j, int k, float x, float y, int[] out, float[] depth, int at, Quad q, Image tex, float front) {
      float ax = c[j] - c[i];
      float ay = c[j + 1] - c[i + 1];
      float bx = c[k] - c[i];
      float by = c[k + 1] - c[i + 1];
      float area = ax * by - ay * bx;
      if (!(Math.abs(area) > 1.0E-4F)) {
         return false;
      }

      float s = ((x - c[i]) * by - (y - c[i + 1]) * bx) / area;
      float t = (ax * (y - c[i + 1]) - ay * (x - c[i])) / area;
      if (s < -1.0E-4F || t < -1.0E-4F || s + t > 1.0001F) {
         return false;
      }

      float z = c[i + 2] + s * (c[j + 2] - c[i + 2]) + t * (c[k + 2] - c[i + 2]);
      if (z > depth[at] + 5.0E-3F) {
         return true;
      }

      int u = Math.floorMod((int)Math.floor((c[i + 3] + s * (c[j + 3] - c[i + 3]) + t * (c[k + 3] - c[i + 3])) * tex.w), tex.w);
      int v = Math.floorMod((int)Math.floor((c[i + 4] + s * (c[j + 4] - c[i + 4]) + t * (c[k + 4] - c[i + 4])) * tex.h), tex.h);
      int p = times(tex.argb[v * tex.w + u], q.argb);
      int a = p >>> 24;
      if (a < HOLE) {
         return true;
      }

      int under = out[at];
      if (q.glow) {
         if (under != 0) {
            out[at] = under & 0xFF000000 | glow(under, p, a, 16) | glow(under, p, a, 8) | glow(under, p, a, 0);
         }

         return true;
      }

      if (a < 0xFF) {
         a = a * 3 / 5;
      }

      p = times(p, shade(z - front));
      int ua = under >>> 24;
      out[at] = a == 0xFF || ua == 0 ? p : Math.min(0xFF, a + ua * (0xFF - a) / 0xFF) << 24 | over(under, p, a, 16) | over(under, p, a, 8) | over(under, p, a, 0);
      depth[at] = z;
      return true;
   }

   private static int shade(float back) {
      int l = Math.round(0xFF * (1.0F - Math.min(DIMMEST, Math.max(0.0F, back) * DIM)));
      return 0xFF000000 | l << 16 | l << 8 | l;
   }

   private static int glow(int under, int p, int a, int shift) {
      int bright = Math.max(p >> 16 & 0xFF, Math.max(p >> 8 & 0xFF, p & 0xFF)) * a / 0xFF;
      return ((p >> shift & 0xFF) * a + (under >> shift & 0xFF) * (0xFF - bright)) / 0xFF << shift;
   }

   private static int over(int under, int p, int a, int shift) {
      return ((p >> shift & 0xFF) * a + (under >> shift & 0xFF) * (0xFF - a)) / 0xFF << shift;
   }

   private static int times(int p, int tint) {
      if (tint == -1) {
         return p;
      }

      int out = 0;
      for (int shift = 0; shift < 32; shift += 8) {
         out |= (p >>> shift & 0xFF) * (tint >>> shift & 0xFF) / 0xFF << shift;
      }

      return out;
   }

   private static float density(List<Quad> quads, float[] face) {
      float most = 0.01F;
      float out = 1.0F;
      for (Quad q : quads) {
         float[] b = bounds(q.corners);
         float area = area(q.corners, 0, 0, 1.0F, 1.0F);
         if (Math.abs(b[2] - face[2]) < 0.01F && b[0] > face[0] - 0.01F && b[3] < face[3] + 0.01F && area > most && q.texture.get() != null) {
            most = area;
            out = (float)Math.sqrt(area(q.corners, 0, 3, q.texture.get().w, q.texture.get().h) / area);
         }
      }

      return out;
   }

   private static float area(float[] c, int i, int o, float sx, float sy) {
      float sum = 0.0F;
      for (int k = 0; k < 4; k++) {
         int p = i + k * 5 + o;
         int q = i + (k + 1) % 4 * 5 + o;
         sum += c[p] * sx * c[q + 1] * sy - c[q] * sx * c[p + 1] * sy;
      }

      return Math.abs(sum) / 2.0F;
   }

   private static Matrix4f straight(Matrix4f toModel) {
      Vector3f[] axes = new Vector3f[3];
      boolean[] used = new boolean[3];
      for (int i = 0; i < 3; i++) {
         Vector3f a = toModel.getColumn(i, new Vector3f()).normalize();
         int at = -1;
         for (int k = 0; k < 3; k++) {
            if (!used[k] && (at < 0 || Math.abs(a.get(k)) > Math.abs(a.get(at)) + 1.0E-3F)) {
               at = k;
            }
         }

         used[at] = true;
         axes[i] = new Vector3f().setComponent(at, a.get(at) < 0.0F ? -1.0F : 1.0F);
      }

      return new Matrix4f().setColumn(0, new Vector4f(axes[0], 0.0F)).setColumn(1, new Vector4f(axes[1], 0.0F))
         .setColumn(2, new Vector4f(axes[2], 0.0F));
   }

   private static float[] moved(float[] corners, Matrix4f by) {
      float[] out = corners.clone();
      Vector3f p = new Vector3f();
      for (int i = 0; i < out.length; i += 5) {
         by.transformPosition(p.set(out[i], out[i + 1], out[i + 2]));
         out[i] = p.x;
         out[i + 1] = p.y;
         out[i + 2] = p.z;
      }

      return out;
   }

   static float[] bounds(float[] corners) {
      float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
      for (int i = 0; i < corners.length; i += 5) {
         for (int k = 0; k < 3; k++) {
            b[k] = Math.min(b[k], corners[i + k]);
            b[k + 3] = Math.max(b[k + 3], corners[i + k]);
         }
      }

      return b;
   }

   private static float[] join(float[] a, float[] b) {
      if (a != null) {
         for (int k = 0; k < 3; k++) {
            b[k] = Math.min(a[k], b[k]);
            b[k + 3] = Math.max(a[k + 3], b[k + 3]);
         }
      }

      return b;
   }

   private static int[] cut(Image m) {
      int[] c = {m.w, m.h, 0, 0};
      for (int i = 0; i < m.argb.length; i++) {
         if (m.argb[i] != 0) {
            c[0] = Math.min(c[0], i % m.w);
            c[1] = Math.min(c[1], i / m.w);
            c[2] = Math.max(c[2], i % m.w + 1);
            c[3] = Math.max(c[3], i / m.w + 1);
         }
      }

      return c[2] == 0 ? null : c;
   }

   private static Image crop(Image m, int[] c) {
      int w = c[2] - c[0];
      int[] out = new int[w * (c[3] - c[1])];
      for (int y = c[1]; y < c[3]; y++) {
         System.arraycopy(m.argb, y * m.w + c[0], out, (y - c[1]) * w, w);
      }

      return new Image(w, c[3] - c[1], out);
   }

   private static Image solid(Image m) {
      int n = 0;
      for (int p : m.argb) {
         n += p != 0 ? 1 : 0;
      }

      return n >= m.argb.length * SOLID ? m : null;
   }
}
