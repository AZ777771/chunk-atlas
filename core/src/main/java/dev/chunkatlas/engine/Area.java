package dev.chunkatlas.engine;

import java.util.Locale;

public final class Area {
   public static final double MAX_RADIUS = 30_000_000.0;
   private static final int ROUND_POINTS = 128;
   private static final int SAMPLES = 64;
   private static final double STAR_INNER = 0.3819660112501051;
   private static final String BOX = "box";
   private static final double REGULAR = 1.0E-3;

   public enum Shape {
      SQUARE(0),
      CIRCLE(0),
      DIAMOND(4),
      TRIANGLE(3),
      PENTAGON(5),
      HEXAGON(6),
      STAR(5);

      private final double[] corners;
      private final double halfWidth;
      private final double halfLength;
      private final double middle;

      Shape(int points) {
         if (points == 0) {
            this.corners = null;
            this.halfWidth = 1.0;
            this.halfLength = 1.0;
            this.middle = 0.0;
            return;
         }

         boolean star = this.name().equals("STAR");
         int n = star ? points * 2 : points;
         double[] p = new double[n * 2];
         double wide = 0.0;
         double north = 0.0;
         double south = 0.0;
         for (int i = 0; i < n; i++) {
            double angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / n;
            double far = star && (i & 1) == 1 ? STAR_INNER : 1.0;
            p[2 * i] = Math.cos(angle) * far;
            p[2 * i + 1] = Math.sin(angle) * far;
            wide = Math.max(wide, p[2 * i]);
            north = Math.min(north, p[2 * i + 1]);
            south = Math.max(south, p[2 * i + 1]);
         }

         this.halfWidth = wide;
         this.halfLength = (south - north) / 2.0;
         this.middle = -(south + north) / 2.0 / this.halfLength;
         for (int i = 0; i < n; i++) {
            p[2 * i] = whole(p[2 * i] / wide);
            p[2 * i + 1] = whole(p[2 * i + 1] / this.halfLength + this.middle);
         }

         this.corners = p;
      }

      private static double whole(double v) {
         return Math.abs(v - Math.rint(v)) < 1.0E-9 ? Math.rint(v) + 0.0 : v;
      }

      public String id() {
         return this.name().toLowerCase(Locale.ROOT);
      }

      public static Shape of(String id) {
         if ("rectangle".equalsIgnoreCase(id)) {
            return SQUARE;
         } else if ("ellipse".equalsIgnoreCase(id)) {
            return CIRCLE;
         }

         for (Shape s : values()) {
            if (s.id().equalsIgnoreCase(id == null ? "" : id.strip())) {
               return s;
            }
         }

         return null;
      }

      public static Shape of(int ordinal) {
         Shape[] all = values();
         return all[Math.max(0, Math.min(all.length - 1, ordinal))];
      }
   }

   private final Area.Shape shape;
   private final double cx;
   private final double cz;
   private final double rx;
   private final double rz;
   private final double[] corners;
   private volatile AreaEdge edge;

   public Area(Area.Shape shape, double cx, double cz, double rx, double rz) {
      if (shape == null) {
         throw new IllegalArgumentException("no shape");
      }

      this.shape = shape;
      this.cx = cx;
      this.cz = cz;
      this.rx = clampRadius(rx);
      this.rz = clampRadius(rz);
      this.corners = shape.corners != null ? this.makeCorners() : null;
   }

   public Area.Shape shape() {
      return this.shape;
   }

   public double cx() {
      return this.cx;
   }

   public double cz() {
      return this.cz;
   }

   public double rx() {
      return this.rx;
   }

   public double rz() {
      return this.rz;
   }

   @Override
   public boolean equals(Object o) {
      return o instanceof Area a && a.shape == this.shape && a.cx == this.cx && a.cz == this.cz && a.rx == this.rx && a.rz == this.rz;
   }

   @Override
   public int hashCode() {
      return java.util.Objects.hash(this.shape, this.cx, this.cz, this.rx, this.rz);
   }

   @Override
   public String toString() {
      return this.write();
   }

   private double middleZ() {
      return this.cz + this.shape.middle * this.rz;
   }

   private static double clampRadius(double r) {
      return Double.isNaN(r) ? 1.0 : Math.max(0.5, Math.min(MAX_RADIUS, r));
   }

   public static Area of(Area.Shape shape, double cx, double cz, double r) {
      return new Area(shape, cx, cz, r, r);
   }

   public Area at(double x, double z) {
      return new Area(this.shape, x, z, this.rx, this.rz);
   }

   public boolean contains(double x, double z) {
      double dx = x - this.cx;
      double dz = z - this.cz;
      return switch (this.shape) {
         case SQUARE -> Math.abs(dx) <= this.rx && Math.abs(dz) <= this.rz;
         case CIRCLE -> {
            if (this.rx == this.rz) {
               yield dx * dx + dz * dz <= this.rx * this.rx;
            }

            double a = dx / this.rx;
            double b = dz / this.rz;
            yield a * a + b * b <= 1.0;
         }
         case DIAMOND -> Math.abs(dx) * this.rz + Math.abs(dz) * this.rx <= this.rx * this.rz;
         default -> Math.abs(dx) <= this.rx && Math.abs(dz) <= this.rz && inPolygon(this.corners, x, z);
      };
   }

   public boolean containsChunk(int chunkX, int chunkZ) {
      return this.contains(chunkX * 16.0 + 8.0, chunkZ * 16.0 + 8.0);
   }

   public double[] bounds() {
      return new double[]{this.cx - this.rx, this.cz - this.rz, this.cx + this.rx, this.cz + this.rz};
   }

   public boolean holds(double x, double z, double size) {
      double h = size / 2.0;
      return Math.abs(x - this.cx) + h <= this.rx && Math.abs(z - this.cz) + h <= this.rz && (h < this.rx || h < this.rz);
   }

   public int[] chunkBounds() {
      double[] b = this.bounds();
      return new int[]{(int)Math.floor((b[0] - 8.0) / 16.0), (int)Math.floor((b[1] - 8.0) / 16.0), (int)Math.ceil((b[2] - 8.0) / 16.0), (int)Math.ceil((b[3] - 8.0) / 16.0)};
   }

   public long chunkCount() {
      return this.chunkCount(TaskBook.MAX_CHUNKS);
   }

   public long chunkCount(long limit) {
      if (this.shape == Shape.SQUARE) {
         return span(this.cx, this.rx) * span(this.cz, this.rz);
      }

      int[] b = this.chunkBounds();
      long rows = (long)b[3] - b[1] + 1L;
      if (this.shape != Shape.STAR && rows > 4L * SAMPLES) {
         long least = this.leastCount(b, rows);
         if (least > limit) {
            return least;
         }
      }

      long n = 0L;
      for (int z = b[1]; z <= b[3] && n <= limit; z++) {
         int[] run = this.row(z, b[0], b[2]);
         for (int i = 0; i < run.length; i += 2) {
            n += run[i + 1] - run[i] + 1;
         }
      }

      return n;
   }

   private long leastCount(int[] b, long rows) {
      long sum = 0L;
      long prevRow = 0L;
      long prevCount = 0L;
      for (int i = 0; i <= SAMPLES; i++) {
         long at = i == SAMPLES ? rows - 1L : rows * i / SAMPLES;
         int[] run = this.row((int)(b[1] + at), b[0], b[2]);
         long count = run.length == 0 ? 0L : run[1] - run[0] + 1L;
         if (i > 0) {
            long gap = at - prevRow;
            sum += gap * (prevCount - 2L) + (count - prevCount) * (gap - 1L) / 2L;
         }

         prevRow = at;
         prevCount = count;
      }

      return sum;
   }

   private static long span(double c, double r) {
      long lo = (long)Math.ceil((c - r - 8.0) / 16.0);
      long hi = (long)Math.floor((c + r - 8.0) / 16.0);
      while (lo <= hi && Math.abs(lo * 16.0 + 8.0 - c) > r) {
         lo++;
      }

      while (hi >= lo && Math.abs(hi * 16.0 + 8.0 - c) > r) {
         hi--;
      }

      while (Math.abs((lo - 1) * 16.0 + 8.0 - c) <= r) {
         lo--;
      }

      while (Math.abs((hi + 1) * 16.0 + 8.0 - c) <= r) {
         hi++;
      }

      return Math.max(0L, hi - lo + 1L);
   }

   public ChunkSelection chunks() {
      ChunkSelection out = new ChunkSelection();
      int[] b = this.chunkBounds();
      for (int z = b[1]; z <= b[3]; z++) {
         int[] run = this.row(z, b[0], b[2]);
         for (int i = 0; i < run.length; i += 2) {
            for (int x = run[i]; x <= run[i + 1]; x++) {
               out.add(x, z);
            }
         }
      }

      return out;
   }

   int[] row(int chunkZ, int minX, int maxX) {
      int mid = (int)Math.floor((this.cx - 8.0) / 16.0);
      mid = Math.max(minX, Math.min(maxX, mid));
      if (this.shape == Shape.STAR) {
         return this.starRow(chunkZ, minX, maxX);
      }

      int seed = Integer.MIN_VALUE;
      if (this.containsChunk(mid, chunkZ)) {
         seed = mid;
      } else if (mid + 1 <= maxX && this.containsChunk(mid + 1, chunkZ)) {
         seed = mid + 1;
      } else {
         for (int x = Math.max(minX, mid - 2); x <= Math.min(maxX, mid + 3); x++) {
            if (this.containsChunk(x, chunkZ)) {
               seed = x;
               break;
            }
         }
      }

      if (seed == Integer.MIN_VALUE) {
         return new int[0];
      }

      int lo = minX;
      int hi = seed;
      while (lo < hi) {
         int m = lo + (hi - lo) / 2;
         if (this.containsChunk(m, chunkZ)) {
            hi = m;
         } else {
            lo = m + 1;
         }
      }

      int first = lo;
      lo = seed;
      hi = maxX;
      while (lo < hi) {
         int m = lo + (hi - lo + 1) / 2;
         if (this.containsChunk(m, chunkZ)) {
            lo = m;
         } else {
            hi = m - 1;
         }
      }

      return new int[]{first, lo};
   }

   private int[] starRow(int chunkZ, int minX, int maxX) {
      double z = chunkZ * 16.0 + 8.0;
      double[] p = this.corners;
      int n = p.length / 2;
      double[] xs = new double[n];
      int m = 0;
      for (int i = 0, j = n - 1; i < n; j = i++) {
         if (p[2 * i + 1] > z != p[2 * j + 1] > z) {
            xs[m++] = (p[2 * j] - p[2 * i]) * (z - p[2 * i + 1]) / (p[2 * j + 1] - p[2 * i + 1]) + p[2 * i];
         }
      }

      java.util.Arrays.sort(xs, 0, m);
      int[] out = new int[m];
      int k = 0;
      for (int i = 0; i + 1 < m; i += 2) {
         int lo = Math.max(minX, (int)Math.ceil((xs[i] - 8.0) / 16.0));
         int hi = Math.min(maxX, (int)Math.floor((xs[i + 1] - 8.0) / 16.0));
         while (lo <= hi && !this.containsChunk(lo, chunkZ)) {
            lo++;
         }

         while (hi >= lo && !this.containsChunk(hi, chunkZ)) {
            hi--;
         }

         while (lo > minX && this.containsChunk(lo - 1, chunkZ)) {
            lo--;
         }

         while (hi < maxX && this.containsChunk(hi + 1, chunkZ)) {
            hi++;
         }

         if (lo <= hi && k > 0 && lo <= out[k - 1] + 1) {
            out[k - 1] = Math.max(out[k - 1], hi);
         } else if (lo <= hi) {
            out[k++] = lo;
            out[k++] = hi;
         }
      }

      return java.util.Arrays.copyOf(out, k);
   }

   private double[] makeCorners() {
      double[] p = this.shape.corners;
      double[] out = new double[p.length];
      for (int i = 0; i < p.length; i += 2) {
         out[i] = this.cx + p[i] * this.rx;
         out[i + 1] = this.cz + p[i + 1] * this.rz;
      }

      return out;
   }

   public double[] outline() {
      return switch (this.shape) {
         case SQUARE -> new double[]{
            this.cx - this.rx, this.cz - this.rz, this.cx + this.rx, this.cz - this.rz, this.cx + this.rx, this.cz + this.rz, this.cx - this.rx, this.cz + this.rz
         };
         case CIRCLE -> {
            double[] out = new double[ROUND_POINTS * 2];
            for (int i = 0; i < ROUND_POINTS; i++) {
               double angle = -Math.PI / 2.0 + 2.0 * Math.PI * i / ROUND_POINTS;
               out[2 * i] = this.cx + Math.cos(angle) * this.rx;
               out[2 * i + 1] = this.cz + Math.sin(angle) * this.rz;
            }

            yield out;
         }
         default -> this.corners.clone();
      };
   }

   public AreaEdge edge() {
      AreaEdge e = this.edge;
      if (e == null) {
         e = new AreaEdge(this);
         this.edge = e;
      }

      return e;
   }

   public double edgeDistance(double x, double z) {
      double[] p = this.nearestEdge(x, z);
      return Math.hypot(p[0] - x, p[1] - z);
   }

   public double[] nearestEdge(double x, double z) {
      if (this.shape == Shape.CIRCLE && this.rx == this.rz) {
         double dx = x - this.cx;
         double dz = z - this.cz;
         double d = Math.hypot(dx, dz);
         if (d < 1.0E-9) {
            return new double[]{this.cx, this.cz - this.rx};
         }

         return new double[]{this.cx + dx / d * this.rx, this.cz + dz / d * this.rx};
      }

      double[] p = this.outline();
      double best = Double.MAX_VALUE;
      double[] out = {this.cx, this.cz};
      int n = p.length / 2;
      for (int i = 0; i < n; i++) {
         double ax = p[2 * i];
         double az = p[2 * i + 1];
         double bx = p[2 * ((i + 1) % n)];
         double bz = p[2 * ((i + 1) % n) + 1];
         double ex = bx - ax;
         double ez = bz - az;
         double len = ex * ex + ez * ez;
         double t = len == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, ((x - ax) * ex + (z - az) * ez) / len));
         double qx = ax + ex * t;
         double qz = az + ez * t;
         double d = (qx - x) * (qx - x) + (qz - z) * (qz - z);
         if (d < best) {
            best = d;
            out[0] = qx;
            out[1] = qz;
         }
      }

      return out;
   }

   public double[] nearestInside(double x, double z, double margin) {
      if (this.contains(x, z) && this.edgeDistance(x, z) >= margin) {
         return new double[]{x, z};
      }

      double[] e = this.nearestEdge(x, z);
      return this.inward(e[0], e[1], margin);
   }

   private double[] inward(double ex, double ez, double margin) {
      double dx = this.cx - ex;
      double dz = this.middleZ() - ez;
      double d = Math.hypot(dx, dz);
      if (d < 1.0E-9) {
         return new double[]{this.cx, this.middleZ()};
      }

      double ux = dx / d;
      double uz = dz / d;
      double step = Math.min(margin, d);
      double[] p = {ex + ux * step, ez + uz * step};
      for (int i = 0; i < 64 && (!this.contains(p[0], p[1]) || this.edgeDistance(p[0], p[1]) < margin * 0.5) && step < d; i++) {
         step = Math.min(d, step + Math.max(0.5, margin * 0.5));
         p[0] = ex + ux * step;
         p[1] = ez + uz * step;
      }

      return p;
   }

   public double[] wrap(double x, double z, double margin) {
      if (this.shape == Shape.SQUARE) {
         double dx = x - this.cx;
         double dz = z - this.cz;
         double m = Math.min(margin, Math.min(this.rx, this.rz) * 0.5);
         double nx = x;
         double nz = z;
         if (Math.abs(dx) > this.rx - m * 0.5) {
            nx = this.cx - Math.signum(dx) * (this.rx - m);
         }

         if (Math.abs(dz) > this.rz - m * 0.5) {
            nz = this.cz - Math.signum(dz) * (this.rz - m);
         }

         nx = Math.max(this.cx - this.rx + m, Math.min(this.cx + this.rx - m, nx));
         nz = Math.max(this.cz - this.rz + m, Math.min(this.cz + this.rz - m, nz));
         return new double[]{nx, nz};
      }

      double dx = x - this.cx;
      double middle = this.middleZ();
      double dz = z - middle;
      double d = Math.hypot(dx, dz);
      if (d < 1.0E-9) {
         return new double[]{this.cx, middle};
      }

      double ux = -dx / d;
      double uz = -dz / d;
      double lo = 0.0;
      double hi = 2.0 * Math.max(this.rx, this.rz) + 1.0;
      for (int i = 0; i < 48; i++) {
         double m = (lo + hi) / 2.0;
         if (this.contains(this.cx + ux * m, middle + uz * m)) {
            lo = m;
         } else {
            hi = m;
         }
      }

      return this.inward(this.cx + ux * lo, middle + uz * lo, margin);
   }

   public String write() {
      if (this.shape.corners == null) {
         String name = this.rx == this.rz ? this.shape.id() : this.shape == Shape.SQUARE ? "rectangle" : "ellipse";
         return name + " " + num(this.cx) + " " + num(this.cz) + " " + num(this.rx) + " " + num(this.rz);
      }

      double r = this.rx / this.shape.halfWidth;
      if (Math.abs(r * this.shape.halfLength - this.rz) <= REGULAR) {
         String radius = num(neat(r));
         return this.shape.id() + " " + num(this.cx) + " " + num(neat(this.middleZ())) + " " + radius + " " + radius;
      }

      return this.shape.id() + " " + BOX + " " + num(this.cx) + " " + num(this.cz) + " " + num(this.rx) + " " + num(this.rz);
   }

   public static Area read(String line) {
      String[] p = line == null ? new String[0] : line.strip().split("\\s+");
      boolean box = p.length > 1 && p[1].equals(BOX);
      int at = box ? 2 : 1;
      if (p.length < at + (box ? 4 : 3)) {
         return null;
      }

      Area.Shape shape = Shape.of(p[0]);
      try {
         double cx = Double.parseDouble(p[at]);
         double cz = Double.parseDouble(p[at + 1]);
         double rx = Double.parseDouble(p[at + 2]);
         double rz = p.length > at + 3 ? Double.parseDouble(p[at + 3]) : rx;
         if (shape == null || !Double.isFinite(cx) || !Double.isFinite(cz) || Math.abs(cx) > MAX_RADIUS || Math.abs(cz) > MAX_RADIUS) {
            return null;
         }

         if (box || !shape.id().equalsIgnoreCase(p[0])) {
            return new Area(shape, cx, cz, rx, rz);
         }

         double r = clampRadius(rx);
         return new Area(shape, cx, cz - shape.middle * r * shape.halfLength, r * shape.halfWidth, r * shape.halfLength);
      } catch (NumberFormatException e) {
         return null;
      }
   }

   private static double neat(double v) {
      return Math.rint(v * 1.0E6) / 1.0E6;
   }

   private static String num(double v) {
      return v == Math.rint(v) && Math.abs(v) < 1.0E15 ? Long.toString((long)v) : Double.toString(v);
   }

   private static boolean inPolygon(double[] p, double x, double z) {
      boolean in = false;
      int n = p.length / 2;
      for (int i = 0, j = n - 1; i < n; j = i++) {
         double xi = p[2 * i];
         double zi = p[2 * i + 1];
         double xj = p[2 * j];
         double zj = p[2 * j + 1];
         if (zi > z != zj > z && x < (xj - xi) * (z - zi) / (zj - zi) + xi) {
            in = !in;
         }
      }

      return in || onEdge(p, x, z);
   }

   private static boolean onEdge(double[] p, double x, double z) {
      int n = p.length / 2;
      for (int i = 0; i < n; i++) {
         double ax = p[2 * i];
         double az = p[2 * i + 1];
         double bx = p[2 * ((i + 1) % n)];
         double bz = p[2 * ((i + 1) % n) + 1];
         double cross = (bx - ax) * (z - az) - (bz - az) * (x - ax);
         if (Math.abs(cross) < 1.0E-9 && x >= Math.min(ax, bx) - 1.0E-9 && x <= Math.max(ax, bx) + 1.0E-9 && z >= Math.min(az, bz) - 1.0E-9 && z <= Math.max(az, bz) + 1.0E-9) {
            return true;
         }
      }

      return false;
   }
}
