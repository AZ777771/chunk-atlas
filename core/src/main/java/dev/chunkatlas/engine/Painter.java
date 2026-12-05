package dev.chunkatlas.engine;

import java.util.Arrays;

public final class Painter {
   static final int DEEP = 45;
   static final int SEA = 63;
   static final int EMPTY_HEIGHT = -32000;
   private static final int EDGE = 4;
   static final int AWAY = 9;
   private static final int BEFORE = 7;
   private static final int FALLING = 1 << 30;
   static final int SUNNY = 0xFFF4CF;
   static final double BACK = 0.3;
   private static final int LAMP = 0xFE;

   private final Air air = new Air();
   private LookColours look;
   private boolean hazed;
   private boolean tinted;
   private boolean deepened;

   private final Daylight day = new Daylight();
   private Land land;
   private Style style;
   private Shader.Options options;
   private Shader.Tints tints;
   private final Shader.Scratch scratch = new Shader.Scratch();
   private int[] tops = new int[0];
   private int[] tintOf = new int[0];
   private int px;
   private int rise;
   private int perRise;
   private int rim;
   private int side;

   private int[] colour = new int[0];
   private short[] tall;
   private int[] wet;
   private short[] wetTall;
   private int[] sea;
   private int[] glass = new int[0];
   private boolean anyGlass;
   private boolean anyWet;
   private int[] high = new int[0];
   private int[] low;
   private int[] runAt = new int[0];
   private int[] mirror = new int[0];
   private short[] mirrorAt;

   private boolean mapTops;
   private boolean shadows;
   private final float[] sunlight = new float[12];
   private final float[] leafLight = new float[12];
   private final float[] wallLight = new float[12];
   private final float[] waterLight = new float[12];
   private final float[] plainSunlight = new float[12];
   private final float[] plainLeafLight = new float[12];
   private final float[] plainWallLight = new float[12];
   private final float[] glowLight = new float[12];
   private boolean glows;
   private final float[] hue = new float[3];
   private static final double[] MISSING = {0.0, 0.25, 0.7, 1.0};
   private float sx;
   private float sy;
   private float sz;
   private boolean wallsLit;
   private int wall;
   private int leafWall;
   private int roundLeafWall;
   private int under;
   private int wallFoot;
   private float coverShade;
   int earthTo;
   private int earthMix;
   private float smooth;
   private float stepsNorth;
   private float stepsWest;
   private float stepsBright;
   private float stepsDark;
   float plantSaturation;
   float plantBrightness;
   private float leafLightness;
   float leafGrain;
   private int glow;
   private float glowShade;
   private boolean shaped;
   private boolean waves;
   private float corners;
   private float relief;
   private int edgeBack;
   private int edgeFront;
   int grain;
   float saturation;
   float brightness;
   private float even;
   private float knee;
   int tufts;
   private float snow;
   private float grass;
   float leaves;
   int plants;
   private int plantRows;
   int glassMix;
   private float night;
   private float moonlit;
   private float roll;
   private final float[] moon = new float[3];
   private final float[] lamp = new float[3];
   private final float[] bedLight = new float[3];
   private int bedWall;
   private int sunny;
   final int[] westCorner = new int[2];
   final int[] eastCorner = new int[2];
   int[] corner = new int[0];

   private static final int KEPT = 2048;
   private final int[] toneKey = new int[KEPT];
   private final int[] tone = new int[KEPT];
   private final int[] leafKey = new int[KEPT];
   final int[] leafTone = new int[KEPT * 5];

   private int at;
   private int wx;
   private int wz;
   private int px0;
   private int front;
   private int lastRow;

   public static int[] around(Style style, int x, int z, int side) {
      return around(style, x, z, side, false);
   }

   public static int[] around(Style style, int x, int z, int side, boolean sheet) {
      double lean = style.get(Style.LEAN);
      int rim = 8;
      int south = lean == 0.0 ? 0 : (int)Math.ceil((Land.HIGHEST - SEA) * lean) + 2;
      int north = lean == 0.0 ? 0 : Math.max(BEFORE + 2, (int)Math.ceil((SEA - Land.LOWEST) * lean) + 1);
      int[] light = Daylight.reach(style, x - rim, x + side + rim, z - rim - north, z + side + rim + south);
      int more = style.get(Style.MAP_TOPS) < 0.5 || sheet ? Daylight.MARGIN + rim
         : airy(style) ? Air.REACH + 4 + rim : EDGE + AWAY;
      more = style.casts() ? Math.max(more, LiveLand.AROUND) : more;
      int x0 = Math.min(light[0], x - more) & -16;
      int z0 = Math.min(light[2], z - more - north) & -16;
      return new int[]{
         x0, z0, (Math.max(light[1], x + side + more) + 15 & -16) - x0, (Math.max(light[3], z + side + more + south) + 15 & -16) - z0
      };
   }

   void paint(Land land, int x, int z, int blocks, int pixels, int step, Style style, Shader.Options options, int[] out, WaterSheet sheet) {
      this.paint(land, x, z, blocks, pixels, step, style, options, null, out, sheet);
   }

   void paint(
      Land land, int x, int z, int blocks, int pixels, int step, Style style, Shader.Options options, LookColours look, int[] out, WaterSheet sheet
   ) {
      long start = this.timed();
      this.prepare(land, blocks, pixels, style, options);
      this.marks = !this.mapTops || sheet != null || this.bare;
      this.live = null;
      int[] rows = this.rows(x, z, blocks);
      int edge = this.rim / pixels;
      int x0 = x - edge - land.x;
      int x1 = x + blocks + edge - land.x;
      int[] lit = Daylight.reach(style, x0 + land.x, x1 + land.x, rows[2] + land.z, rows[1] + land.z);
      if (this.shadows) {
         this.day.light(land, style, Math.min(2, pixels), Math.max(0, lit[2] - land.z), Math.min(land.deep, lit[3] - land.z));
      }

      if (this.shaped || (this.waves || sheet != null || this.bare) && land.water) {
         this.day.around(land, Math.max(0, rows[2] - Daylight.MARGIN), Math.min(land.deep, rows[1] + Daylight.MARGIN));
      }

      this.breathe(look, rows[2], rows[1]);
      long light = this.timed();
      if (this.mapTops) {
         if (this.tops.length < land.wide * land.wide) {
            this.tops = new int[land.wide * land.wide];
         }

         Shader.shade(land.surface, x0, rows[2], x1 - x0, rows[1] - rows[2], options, this.tops, rows[2] * land.wide + x0, land.wide, this.scratch);
      }

      long tops = this.timed();
      this.lastRow = 0;
      this.walk(x, z, blocks, rows[0], rows[1]);
      if ((this.hazed || this.aired()) && this.lastRow > rows[1]) {
         this.air.blend(land, look, style, rows[2], Math.min(land.deep, this.lastRow));
      }

      long walk = this.timed();
      if (this.anyWet && !this.mapTops) {
         this.water(x, z);
      }

      if (this.anyGlass) {
         this.glass(x, z);
      }

      this.finish(x, z, blocks, step, out);
      if (sheet != null) {
         this.sheet(blocks, step, sheet);
      }

      if (this.bare) {
         this.live = this.live(x, z, blocks);
      }

      if (this.times != null) {
         this.times[0] = light - start;
         this.times[1] = tops - light;
         this.times[2] = walk - tops;
         this.times[3] = this.timed() - walk;
      }
   }

   long[] times;

   private long timed() {
      return this.times == null ? 0L : System.nanoTime();
   }

   LiveLand live;
   private boolean bare;
   private boolean ownBare;
   private boolean gameBare;
   private byte[] kinds = new byte[0];
   private byte kind;

   private boolean marks;

   private void prepare(Land land, int blocks, int pixels, Style s, Shader.Options options) {
      this.land = land;
      this.px = pixels;
      this.rise = (int)Math.round(s.get(Style.LEAN) * 64.0 * pixels);
      this.perRise = this.rise == 0 ? 0 : (1 << 20) / this.rise;
      this.rim = pixels * ((1 + Math.max(2, pixels) + pixels - 1) / pixels);
      this.side = blocks * pixels + this.rim * 2;
      int n = this.side * this.side;
      if (this.colour.length < n) {
         this.colour = new int[n];
         this.tall = new short[n];
         this.wet = new int[n];
         this.wetTall = new short[n];
         this.sea = new int[n];
      } else {
         Arrays.fill(this.colour, 0, n, 0);
      }

      if (this.anyWet) {
         Arrays.fill(this.wet, 0);
      }

      if (this.anyGlass) {
         Arrays.fill(this.glass, 0);
      }

      Arrays.fill(this.tall, 0, n, (short)EMPTY_HEIGHT);
      this.anyWet = false;
      this.anyGlass = false;
      int columns = land.wide;
      if (this.high.length < columns) {
         this.high = new int[columns];
         this.low = new int[columns];
         this.runAt = new int[columns >> 4];
      }

      Arrays.fill(this.high, this.side);
      Arrays.fill(this.low, this.side);
      if (land.water && this.mirror.length < columns * land.deep) {
         this.mirror = new int[columns * land.deep];
         this.mirrorAt = new short[columns * land.deep];
      }

      this.options = options;
      if (this.tints != options.tints()) {
         this.tints = options.tints();
         Arrays.fill(this.tintOf, 0);
      }

      if (s != this.style || this.fineFor != pixels) {
         this.use(s, pixels);
      }

      this.bare = s.isBare();
      this.ownBare = s.isOwnBare();
      this.gameBare = this.bare && !this.ownBare && s.get(Style.GAME_LIGHT) > 0.0;
      if (this.bare && this.kinds.length < n) {
         this.kinds = new byte[this.colour.length];
      }
   }

   private int fineFor;

   static boolean airy(Style s) {
      return hazed(s) || tinted(s) || deepened(s);
   }

   private static boolean hazed(Style s) {
      return s.get(Style.HAZE) > 0.0;
   }

   private static boolean tinted(Style s) {
      return (Daylight.shadows(s) || s.isOwnBare() && s.casts()) && (s.get(Style.LIGHT_TINT) > 0.0 || s.get(Style.SKYBOX_GLOW) > 0.0);
   }

   private static boolean deepened(Style s) {
      return s.get(Style.DEEP_TINT) > 0.0;
   }

   private void breathe(LookColours look, int from, int to) {
      this.look = look;
      this.hazed = look != null && hazed(this.style);
      this.tinted = look != null && tinted(this.style) && !this.bare;
      this.deepened = look != null && deepened(this.style) && this.land.water;
      double glow = this.tinted && look.glow != LookColours.NONE ? this.style.get(Style.SKYBOX_GLOW) : 0.0;
      this.glows = glow > 0.0;
      for (int k = 0; this.glows && k < 12; k++) {
         this.glowLight[k] = (float)(glow * MISSING[k / 3] * this.style.get(Style.SKYBOX_LIGHT)) * (look.glow >> 16 - k % 3 * 8 & 255);
      }

      this.square = -1;
      this.hueOf = -1;
      if (this.hazed || this.tinted || this.deepened || this.aired()) {
         this.air.blend(this.land, look, this.style, from, to);
      }

      this.shadeHue(1.0F, 1.0F, 1.0F);
   }

   private boolean aired() {
      return this.ownBare && this.look != null && (this.hazed || tinted(this.style));
   }

   private int square;
   private int hueOf;

   private void shadeHue(float r, float g, float b) {
      this.hue[0] = r;
      this.hue[1] = g;
      this.hue[2] = b;
      double glow = this.glows ? this.style.get(Style.SKYBOX_GLOW) : 0.0;
      for (int k = 0; k < 12; k++) {
         float f = (float)((1.0 + MISSING[k / 3] * (this.hue[k % 3] - 1.0)) * (1.0 - glow * MISSING[k / 3]));
         this.sunlight[k] = this.plainSunlight[k] * f;
         this.leafLight[k] = this.plainLeafLight[k] * f;
         this.wallLight[k] = this.plainWallLight[k] * f;
      }
   }

   private void hue() {
      if (this.tinted && this.hueOf != this.square) {
         this.hueOf = this.square;
         float[] t = this.air.tint;
         int at = this.square * 3;
         if (t[at] != this.hue[0] || t[at + 1] != this.hue[1] || t[at + 2] != this.hue[2]) {
            this.shadeHue(t[at], t[at + 1], t[at + 2]);
         }
      }
   }

   private void use(Style s, int pixels) {
      this.style = s;
      this.fineFor = pixels;
      this.mapTops = s.get(Style.MAP_TOPS) >= 0.5;
      this.shadows = Daylight.shadows(s);
      double[] way = Daylight.sun(s);
      this.sx = (float)way[0];
      this.sy = (float)way[1];
      this.sz = (float)way[2];
      this.wallsLit = this.shadows && this.sz > 0.0F;
      int c = s.rgb(Style.SUN_COLOUR);
      int d = s.rgb(Style.SHADE_COLOUR);
      double dark = s.get(Style.SHADOWS);
      for (int k = 0; k < 4; k++) {
         for (int m = 0; m < 3; m++) {
            double left = 1.0 - MISSING[k] * dark * (1.0 - (d >> 16 - m * 8 & 255) / 255.0);
            double sun = this.shadows ? (c >> 16 - m * 8 & 255) / 255.0 * s.get(Style.SUN_LIGHT) : 1.0;
            this.plainSunlight[k * 3 + m] = (float)(left * sun);
            this.plainWallLight[k * 3 + m] = (float)(this.shadows ? left * (c >> 16 - m * 8 & 255) / 255.0 : 1.0);
            this.plainLeafLight[k * 3 + m] = (float)(this.shadows ? left : 1.0);
            this.waterLight[k * 3 + m] = (float)(this.shadows ? 1.0 - (1.0 - left) * s.get(Style.WATER_SHADE) : 1.0);
         }
      }

      this.wall = (int)Math.round(s.get(Style.WALLS) * (this.wallsLit ? s.get(Style.SUN_WALLS) : 1.0) * 256.0);
      this.leafWall = (int)Math.round(s.get(Style.LEAF_WALLS) * (this.wallsLit ? s.get(Style.SUN_WALLS) : 1.0) * 256.0);
      this.roundLeafWall = Math.round(mix(this.leafWall, 256.0F, (float)s.get(Style.LEAVES)));
      this.under = (int)Math.round(s.get(Style.UNDER) * 256.0);
      this.wallFoot = (int)Math.round(s.get(Style.WALL_FOOT) * 256.0);
      this.coverShade = (float)s.get(Style.COVER_SHADE);
      this.earthTo = (int)Math.round((1.0 - s.get(Style.GRASS_SIDES)) * 16.0);
      this.earthMix = (int)Math.round(s.get(Style.GRASS_EARTH) * 256.0);
      this.corners = (float)s.get(Style.CORNERS);
      this.smooth = (float)s.get(Style.SMOOTH_LIGHT);
      this.stepsNorth = (float)s.get(Style.STEPS_NORTH);
      this.stepsWest = (float)s.get(Style.STEPS_WEST);
      this.stepsBright = (float)s.get(Style.STEPS_BRIGHT);
      this.stepsDark = (float)s.get(Style.STEPS_DARK);
      this.plantSaturation = (float)s.get(Style.PLANT_SATURATION);
      this.plantBrightness = (float)s.get(Style.PLANT_BRIGHTNESS);
      this.leafLightness = (float)s.get(Style.LEAF_LIGHT);
      this.leafGrain = (float)s.get(Style.LEAF_GRAIN);
      this.glow = (int)Math.min(256.0, s.get(Style.GLOW) * 154.0);
      this.glowShade = (float)s.get(Style.GLOW_SHADE);
      this.shaped = !this.mapTops && (this.corners > 0.0F || s.get(Style.RELIEF) > 0.0);
      this.waves = !this.mapTops && s.get(Style.PLAIN_WATER) < 1.0;
      this.relief = (float)s.get(Style.RELIEF) * 0.91F * 0.03F / 25.0F;
      double edges = s.get(Style.EDGES) * (pixels == 1 ? 0.5 : 1.0);
      this.edgeBack = (int)Math.min(256.0, edges * BACK * 256.0);
      this.edgeFront = (int)Math.min(256.0, edges * 0.22 * 256.0);
      this.grain = (int)Math.round(s.get(Style.GRAIN) * 23.0);
      this.saturation = (float)s.get(Style.SATURATION);
      this.brightness = (float)s.get(Style.BRIGHTNESS);
      this.even = (float)s.get(Style.EVEN_COLOURS);
      this.knee = 255.0F * (1.0F - 0.6F * (float)s.get(Style.SOFT_HIGHLIGHTS));
      this.snow = (float)s.get(Style.SNOW);
      this.grass = (float)s.get(Style.GRASS);
      this.leaves = (float)s.get(Style.LEAVES);
      this.plants = (int)Math.min(256.0, s.get(Style.PLANTS) * 0.55 * 256.0);
      this.tufts = (int)(this.plants * s.get(Style.GRASS_TUFTS));
      this.plantRows = Math.min(pixels, Math.max((pixels + 1) / 2, (int)Math.round(s.get(Style.LEAN) * pixels * 0.85)));
      this.glassMix = (int)Math.min(256.0, s.get(Style.GLASS) * 0.45 * 256.0);
      this.night = (float)s.get(Style.NIGHT);
      this.moonlit = s.isBare() ? 0.0F : this.night;
      this.roll = s.isBare() ? 255.0F : this.knee;
      c = s.rgb(Style.MOON_COLOUR);
      int l = s.rgb(Style.LAMP_COLOUR);
      for (int k = 0; k < 3; k++) {
         this.moon[k] = (c >> 16 - k * 8 & 255) / 255.0F;
         this.lamp[k] = (l >> 16 - k * 8 & 255) / 255.0F;
         this.bedLight[k] = s.isOwnBare() && s.casts() ? (s.rgb(Style.SUN_COLOUR) >> 16 - k * 8 & 255) / 255.0F * (float)s.get(Style.SUN_LIGHT) : 1.0F;
      }

      this.bedWall = s.isOwnBare() ? (int)Math.round(s.own().get(Style.WALLS) * s.own().sunOnWalls() * 256.0) : 256;
      this.sunny = times(SUNNY, 1.0F / this.bedLight[0], 1.0F / this.bedLight[1], 1.0F / this.bedLight[2]);
      Arrays.fill(this.toneKey, 0);
      Arrays.fill(this.leafKey, 0);
      int n = Math.min(2, pixels);
      for (int k = 0; k < 2; k++) {
         int wall = (int)(56.0F * this.corners);
         double u = n == 1 ? 0.5 : 0.25 + k * 0.5;
         this.westCorner[k] = wall * (n == 1 ? 2 : 3 - 2 * k) / 4 + (int)Math.round(this.smooth * 0.2 * 256.0 * Math.max(0.0, 1.0 - u * 1.6));
         this.eastCorner[k] = wall * (n == 1 ? 2 : 1 + 2 * k) / 4 + (int)Math.round(this.smooth * 0.2 * 256.0 * Math.max(0.0, u * 1.6 - 0.6));
      }

      this.corner = new int[256 * n * n];
      for (int i = 0; i < this.corner.length; i++) {
         double u = (i % n + 0.5) / n;
         double w = (i / n % n + 0.5) / n;
         int m = i / (n * n);
         double a = (m & 1) * Math.max(0.0, 1.0 - w * 1.4) + (m >> 1 & 1) * Math.max(0.0, w * 1.4 - 0.4) + (m >> 2 & 1) * Math.max(0.0, u * 1.4 - 0.4)
            + (m >> 3 & 1) * Math.max(0.0, 1.0 - u * 1.4);
         a += 0.5 * ((m >> 4 & 1) * u * (1.0 - w) + (m >> 5 & 1) * (1.0 - u) * (1.0 - w) + (m >> 6 & 1) * u * w + (m >> 7 & 1) * (1.0 - u) * w);
         this.corner[i] = (int)Math.round(a * 0.26 * 256.0 * this.corners) | (int)Math.min(255.0, smoothDark(m, u, w) * this.smooth * 256.0) << 16;
      }
   }

   private static double smoothDark(int round, double u, double w) {
      int n = round & 1;
      int s = round >> 1 & 1;
      int e = round >> 2 & 1;
      int o = round >> 3 & 1;
      double northWest = n + o == 2 ? 3 : n + o + (round >> 5 & 1);
      double northEast = n + e == 2 ? 3 : n + e + (round >> 4 & 1);
      double southWest = s + o == 2 ? 3 : s + o + (round >> 7 & 1);
      double southEast = s + e == 2 ? 3 : s + e + (round >> 6 & 1);
      return 0.18 * ((northWest * (1.0 - u) + northEast * u) * (1.0 - w) + (southWest * (1.0 - u) + southEast * u) * w);
   }

   private int[] rows(int x, int z, int blocks) {
      Land l = this.land;
      int edge = this.rim / this.px;
      int x0 = x - edge - l.x;
      int x1 = x + blocks + edge - l.x;
      int first = z - edge - l.z;
      int last = z + blocks + edge - l.z;
      if (this.rise == 0) {
         return new int[]{first, last, first};
      }

      int to = Math.min(l.deep - AWAY, last + (Land.HIGHEST - SEA) * this.rise / (64 * this.px) + 2);
      for (; to > last; to--) {
         this.front = this.frontOf(to - 1, z);
         if (this.row(highest(l, to - 1, x0, x1)) - this.px < this.side) {
            break;
         }
      }

      int from = this.firstRow(z, first, x0, x1);
      boolean known = true;
      for (int row = first; row <= first + BEFORE + 1; row += BEFORE + 1) {
         for (int cx = x0 >> 4; cx <= x1 - 1 >> 4; cx++) {
            known &= l.sides[(row >> 4) * (l.wide >> 4) + cx] != null;
         }
      }

      return new int[]{from, to, known ? from : Math.min(from, first - 1 - BEFORE)};
   }

   private int frontOf(int row, int z) {
      return (this.land.z + row + 1 - z) * 64 * this.px - 32 + this.rim * 64;
   }

   private int[] covers = new int[0];

   private int firstRow(int z, int row, int x0, int x1) {
      Land l = this.land;
      if (this.covers.length < l.wide) {
         this.covers = new int[l.wide];
      }

      int from = row;
      for (int r = row; r >= AWAY; r--) {
         int in = SEA + Math.floorDiv(this.frontOf(r, z) - 1, this.rise);
         if (r < row && in < Land.LOWEST) {
            break;
         }

         for (int cx = x0 >> 4; cx <= x1 - 1 >> 4; cx++) {
            Sides.Chunk c = l.sides[(r >> 4) * (l.wide >> 4) + cx];
            if ((r & 15) == 15 || r == row) {
               this.runAt[cx] = Sides.runsSouthOf(c, r & 15);
            }

            int run = this.runAt[cx];
            for (int x = cx * 16; x < cx * 16 + 16; x++) {
               int end = run + (c == null ? 0 : c.count[(r & 15) * 16 + (x & 15)] & 255);
               int i = r * l.wide + x;
               int ground = l.ground[i];
               if (x >= x0 && x < x1) {
                  int last = ground == Land.NOTHING ? NO : last(l, x, r);
                  if (ground != Land.NOTHING && r < row && from > r) {
                     int bottom = c == null ? Land.LOWEST : Sides.end(c, Sides.below(c, run, end), end, ground - 1);
                     from = (last == UNKNOWN ? Math.min(SEA, ground) : ground) <= in || last < UNKNOWN && this.covers[x] <= in && bottom <= in ? r : from;
                  }

                  this.covers[x] = ground == Land.NOTHING ? Land.NOTHING
                     : last >= UNKNOWN ? Math.min(l.height[i], end(last, ground, l.height[i], this.rise, this.px)) - 64 * this.px / this.rise - 2 : this.closed(c, run, end, i);
               }

               run = end;
            }

            this.runAt[cx] = run;
         }
      }

      return from;
   }

   private int closed(Sides.Chunk c, int run, int end, int i) {
      Land l = this.land;
      int ground = l.ground[i];
      if (l.top[i] == 0 || run < end && c.runs[end - 1] == Sides.GAP) {
         return Land.NOTHING;
      }

      if (c == null && (l.top[i] & Surface.LEAVES) != 0) {
         int below = this.groundNear(i);
         int foot = below < 0 ? ground - 7 : l.ground[below];
         return foot > Land.LOWEST ? foot : Land.NOTHING;
      }

      int y = ground - 1;
      int from = ground;
      boolean open = false;
      for (run = Sides.below(c, run, end); run < end; run++) {
         int t = c.palette[c.runs[run] & 255];
         if (t == Sides.WATER && this.mapTops) {
            return open ? y : from;
         } else if (t == 0 || (t & Sides.CLEAR) != 0) {
            open = true;
         } else if (open) {
            from = y;
            open = false;
         }

         y -= c.runs[run] >> 8 & 255;
      }

      return open ? y : from;
   }

   static final int NO = 0;
   private static final int ON = 20;
   private static final int ON_HIGH = 6;
   static final int HOLE = 1;
   static final int UNKNOWN = 2;
   static final int BY_ROCK = 3;

   static int last(Land l, int x, int row) {
      if (l.height[(row + 1) * l.wide + x] != Land.NOTHING) {
         return NO;
      }

      Sides.Chunk south = l.sides[(row + 1 >> 4) * (l.wide >> 4) + (x >> 4)];
      if (south != null) {
         return south.rock(x & 15, row + 1 & 15) ? BY_ROCK : NO;
      }

      return (row & 15) != 15 || l.known(x, row + 1) ? HOLE : UNKNOWN;
   }

   static int back(Land l, int i, int k) {
      int back = (k & BEFORE + 1) == 0 ? k & BEFORE : BEFORE - (k & BEFORE);
      int j = i - back * l.wide;
      return l.ground[j] != Land.NOTHING && l.height[j] > l.ground[j] == l.height[i] > l.ground[i] ? back : 0;
   }

   static int on(int height, int rise, int px) {
      int line = (height - SEA) * rise / (64 * px) + 1;
      return line <= ON + 1 ? line : Math.max(ON_HIGH, 2 * ON - line);
   }

   static int end(int last, int ground, int height, int rise, int px) {
      return last == UNKNOWN ? height - SEA <= ON * 64 * px / rise ? SEA : height - on(height, rise, px) * 64 * px / rise : last == BY_ROCK ? height : Math.min(ground - 1, SEA - 3);
   }

   private static int highest(Land l, int row, int x0, int x1) {
      int most = Land.NOTHING;
      for (int i = row * l.wide + x0; i < row * l.wide + x1; i++) {
         most = Math.max(most, l.height[i]);
      }

      Sides.Chunk[] c = l.sides;
      for (int k = (row >> 4) * (l.wide >> 4) + (x0 >> 4); k <= (row >> 4) * (l.wide >> 4) + (x1 - 1 >> 4); k++) {
         if (c[k] != null && c[k].roof) {
            return Land.HIGHEST;
         }
      }

      return most;
   }

   void colours(Land land, int pixels, Style bare, Shader.Options options) {
      this.land = land;
      this.options = options;
      if (this.tints != options.tints()) {
         this.tints = options.tints();
         Arrays.fill(this.tintOf, 0);
      }

      if (bare != this.style || this.fineFor != pixels) {
         this.use(bare, pixels);
      }

      this.shadeHue(1.0F, 1.0F, 1.0F);
   }

   void at(int i, int x, int z) {
      this.at = i;
      this.wx = x;
      this.wz = z;
   }

   int deepWater(int column) {
      this.waterOf(this.tint(Look.TINT_WATER, column));
      return this.deep;
   }

   int iced(int bed, int d, int column) {
      if (this.waterFor != this.style) {
         this.useWater(this.style);
      }

      int own = Shader.multiply(this.options.water(), this.tint(Look.TINT_WATER, column));
      return this.ice(blend(times(bed, this.dim[d]), own, this.cover[d]), column, Daylight.LIT);
   }

   private void walk(int x, int z, int blocks, int from, int to) {
      Land l = this.land;
      int edge = this.rim / this.px;
      int x0 = x - edge - l.x;
      int x1 = x + blocks + edge - l.x;
      for (int row = to - 1; row >= from; row--) {
         int in = row & 15;
         if (in == 15 || row == to - 1) {
            for (int cx = x0 >> 4; cx <= x1 - 1 >> 4; cx++) {
               this.runAt[cx] = Sides.runsSouthOf(l.sides[(row >> 4) * (l.wide >> 4) + cx], in);
            }
         }

         this.wz = l.z + row;
         this.front = this.frontOf(row, z);
         for (int cx = x0 >> 4; cx <= x1 - 1 >> 4; cx++) {
            Sides.Chunk c = l.sides[(row >> 4) * (l.wide >> 4) + cx];
            int run = this.runAt[cx];
            for (int k = 0; k < 16; k++) {
               int wx = cx * 16 + k;
               int many = c == null ? 0 : c.count[in * 16 + k] & 255;
               if (wx >= x0 && wx < x1) {
                  this.column(wx, row, (wx - x0) * this.px, c, run, run + many);
               }

               run += many;
            }

            this.runAt[cx] = run;
         }
      }
   }

   private int row(int y) {
      return this.front - (y - SEA) * this.rise + 63 >> 6;
   }

   private void column(int x, int row, int p, Sides.Chunk c, int run, int end) {
      Land l = this.land;
      int i = row * l.wide + x;
      int ground = l.ground[i];
      if (ground == Land.NOTHING) {
         return;
      }

      int height = l.height[i];
      int weeds = run < end && (c.runs[run] & 255) == Sides.WEED ? c.runs[run++] >> 8 & 255 : 0;
      int roof = run < end && (c.runs[run] & 255) == Sides.RISE ? ground + (c.runs[run] >> 8 & 255) : Land.NOTHING;
      int last = this.rise > 0 ? last(l, x, row) : NO;
      if (last != NO) {
         this.low[x] = Math.min(this.low[x], Math.max(0, this.row(end(last, ground, height, this.rise, this.px))));
      }

      if (this.row(Math.max(roof, height)) - this.px >= this.low[x]) {
         return;
      }

      this.at = i;
      this.wx = l.x + x;
      this.px0 = p;
      if (this.tinted || this.deepened) {
         this.square = this.air.at(x, row);
      }

      if (last == UNKNOWN) {
         int front = this.front;
         this.lastRow = Math.max(this.lastRow, row + Math.max(0, height - SEA) * this.rise / (64 * this.px) + 2);
         for (int k = on(height, this.rise, this.px); k > 0; k--) {
            this.front = front + k * 64 * this.px;
            this.wz = l.z + row + k;
            this.at = i - back(l, i, k) * l.wide;
            this.tops(x, ground, height, weeds > 0 || roof != Land.NOTHING);
         }

         this.front = front;
         this.wz = l.z + row;
         this.at = i;
      }

      if (roof != Land.NOTHING) {
         run = this.roof(x, c, run + 1, end, roof, ground);
      }

      if (last >= UNKNOWN) {
         this.tops(x, ground, height, weeds > 0 || roof != Land.NOTHING);
         return;
      }

      if (this.mapTops) {
         this.mapTop(x, height, height > ground);
         if (height > ground) {
            this.waterWall(x, height, Math.min(height - 1, Math.max(ground, l.height[i + l.wide])));
         }

         this.below(x, c, run, end, ground, l.top[i]);
         return;
      }

      if (height > ground) {
         this.wetRows(x, this.row(height) - this.px, this.row(height), height, 0);
         int south = l.height[i + l.wide];
         if (south < height && south != Land.NOTHING) {
            this.wetRows(x, this.row(height), this.row(Math.max(south, ground)), height, FALLING);
         }

         if (weeds > 0) {
            this.weeds(x, ground, Math.min(height - 1, ground + weeds));
         }
      }

      this.top(x, ground, height, weeds > 0 || roof != Land.NOTHING);
      this.below(x, c, run, end, ground, l.top[i]);
   }

   private void tops(int x, int ground, int height, boolean coverDrawn) {
      if (this.mapTops) {
         this.mapTop(x, height, height > ground);
         return;
      }

      if (height > ground) {
         this.wetRows(x, this.row(height) - this.px, this.row(height), height, 0);
      }

      this.top(x, ground, height, coverDrawn);
   }

   private void below(int x, Sides.Chunk c, int run, int end, int ground, int top) {
      if (top == 0 || this.rise == 0 || this.row(ground) - this.px >= this.low[x]) {
         return;
      }

      if (c == null) {
         this.guess(x, ground, top);
      } else {
         this.sides(x, c, run, end, ground, top);
      }
   }

   private void drawn(int x, int a, int b) {
      int low = this.low[x];
      if (b >= low) {
         low = a;
      }

      int high = Math.min(this.high[x], a);
      while (low > high && this.full(low - 1)) {
         low--;
      }

      this.low[x] = low;
      this.high[x] = high;
   }

   private boolean full(int row) {
      int i = row * this.side + this.px0;
      for (int u = 0; u < this.px; u++) {
         if (this.colour[i + u] == 0) {
            return false;
         }
      }

      return true;
   }

   private void sides(int x, Sides.Chunk c, int run, int end, int ground, int top) {
      int y = ground;
      this.earth = this.earthAt(c, run, end);
      int last = this.under(top);
      boolean leaf = (top & Surface.LEAVES) != 0;
      this.wall(x, y, y - 1, this.sideColour(top), this.halfWayDown(top), leaf, (top & (Surface.GLOW | Surface.LAVA)) != 0, ground);
      y--;
      boolean open = false;
      for (; run < end && y > Land.LOWEST; run++) {
         if (this.row(y) - this.px >= this.low[x]) {
            return;
         }

         int n = c.runs[run] >> 8 & 255;
         int t = c.palette[c.runs[run] & 255];
         if (t == 0 && n == 0) {
            return;
         } else if (t == 0) {
            open = true;
         } else if (t == Sides.WATER && this.mapTops) {
            this.waterUnder(x, y, open, Math.max(Land.LOWEST, Sides.end(c, run, end, y)));
            return;
         } else if (t == Sides.WATER) {
            if (open) {
               this.wetRows(x, this.row(y) - this.px, this.row(y), y, 0);
               open = false;
            }

            this.wetRows(x, this.row(y), this.row(Math.max(Land.LOWEST, y - n)), y, FALLING);
            open = true;
         } else if ((t & Sides.CLEAR) != 0) {
            this.glassRows(x, this.row(y), this.row(Math.max(Land.LOWEST, y - n)), t);
            open = true;
         } else {
            boolean glow = (t & (Surface.GLOW | Surface.LAVA)) != 0;
            leaf = (t & Surface.LEAVES) != 0;
            int rgb = this.sideColour(t);
            this.earth = this.earthAt(c, run + 1, end);
            if (open) {
               this.lowerTop(x, y, rgb, leaf, glow);
            }

            this.wall(x, y, y - 1, rgb, open ? this.halfWayDown(t) : rgb, leaf, glow, open ? y : ground);
            this.wall(x, y - 1, Math.max(Land.LOWEST, y - n), rgb, rgb, leaf, glow, ground);
            last = this.under(t);
            open = false;
         }

         y -= n;
      }

      if (y > Land.LOWEST) {
         if (open) {
            this.lowerTop(x, y, last, false, false);
         }

         this.wall(x, y, Land.LOWEST, last, last, false, false, ground);
      }
   }

   private void guess(int x, int ground, int top) {
      this.earth = this.solid(this.land.earth, 0);
      int own = this.sideColour(top);
      boolean glow = (top & (Surface.GLOW | Surface.LAVA)) != 0;
      if ((top & Surface.LEAVES) != 0) {
         int below = this.groundNear(this.at);
         int foot = below < 0 ? ground - 7 : this.land.ground[below];
         int crown = Math.max(ground - 4, foot + 1);
         this.wall(x, ground, Math.max(Land.LOWEST, crown), own, own, true, false, ground);
         if (foot > Land.LOWEST && this.row(foot) - this.px < this.low[x]) {
            int t = below < 0 ? this.land.grass | Look.TINT_GRASS << 24 | 1 << 31 : this.land.top[below];
            this.lowerTop(x, foot, this.sideColour(t), false, false);
            this.wall(x, foot, foot - 1, this.sideColour(t), this.halfWayDown(t), false, false, ground);
            this.wall(x, foot - 1, Land.LOWEST, this.under(t), this.under(t), false, false, ground);
         }

         return;
      }

      this.wall(x, ground, ground - 1, own, this.halfWayDown(top), false, glow, ground);
      if ((top >> 24 & 7) == Look.TINT_GRASS) {
         this.wall(x, ground - 1, Math.max(Land.LOWEST, ground - 4), this.under(top), this.under(top), false, false, ground);
         this.wall(x, ground - 4, Land.LOWEST, this.solid(this.land.stone, 0), this.solid(this.land.stone, 0), false, false, ground);
      } else {
         this.wall(x, ground - 1, Land.LOWEST, own, own, false, glow, ground);
      }
   }

   private static final int[] LOOK = {0, 3, 3, 0, 0, -3, -3, 0, 5, 5, 5, -5, -5, 5, -5, -5, 0, 9, 9, 0, 0, -9, -9, 0};

   int groundNear(int i) {
      Land l = this.land;
      for (int k = 0; k < LOOK.length; k += 2) {
         int j = i + LOOK[k] * l.wide + LOOK[k + 1];
         if (l.ground[j] != Land.NOTHING && l.ground[j] == l.height[j] && (l.top[j] & Surface.LEAVES) == 0 && l.ground[j] < l.ground[i] - 2) {
            return j;
         }
      }

      return -1;
   }

   int tint(int kind, int i) {
      if (!this.options.biomeTint()) {
         return this.tint(kind, (short)-1);
      }

      Land l = this.land;
      short b = l.biome[i];
      int w = l.wide * 3;
      if (l.biome[i - 3] == b && l.biome[i + 3] == b && l.biome[i - w] == b && l.biome[i + w] == b) {
         return this.tint(kind, b);
      }

      int r = 0;
      int g = 0;
      int bl = 0;
      for (int k = -w; k <= w; k += w) {
         for (int m = -3; m <= 3; m += 3) {
            int c = this.tint(kind, l.biome[i + k + m]);
            r += c >> 16 & 255;
            g += c >> 8 & 255;
            bl += c & 255;
         }
      }

      return r / 9 << 16 | g / 9 << 8 | bl / 9;
   }

   private int tint(int kind, short biome) {
      int k = (biome + 1) * 8 + kind;
      if (k >= this.tintOf.length) {
         this.tintOf = Arrays.copyOf(this.tintOf, Math.max(k + 8, this.tintOf.length * 2));
      }

      int c = this.tintOf[k];
      if (c == 0) {
         c = 1 << 24 | this.tints.tint(biome, kind);
         this.tintOf[k] = c;
      }

      return c & 0xFFFFFF;
   }

   int tinted(int packed, int i) {
      int kind = packed >> 24 & 7;
      int c = packed & 0xFFFFFF;
      return kind == 0 ? c : times(c, this.tint(kind, i));
   }

   int halfWayDown(int packed) {
      int c = this.sideColour(packed);
      return this.earthTo > 0 && (packed >> 24 & 7) == Look.TINT_GRASS ? blend(c, this.under(packed), this.earthMix) : c;
   }

   int sideColour(int packed) {
      int c = this.tinted(packed, this.at);
      return (packed & Surface.LEAVES) != 0 && !this.mapTops ? c : this.solid(c, (packed >> 24 & 7) == Look.TINT_GRASS ? this.meadow() : 0);
   }

   int under(int packed) {
      return (packed >> 24 & 7) == Look.TINT_GRASS ? this.earth
         : (packed & Surface.LEAVES) != 0 ? this.solid(this.land.stone, 0) : this.sideColour(packed);
   }

   int earth;

   int earthAt(Sides.Chunk c, int run, int end) {
      int t = run < end ? c.palette[c.runs[run] & 255] : 0;
      boolean earth = t != 0 && t != Sides.WATER && (t & (Sides.CLEAR | Surface.LEAVES)) == 0 && (t >> 24 & 7) != Look.TINT_GRASS;
      return this.solid(earth ? this.tinted(t, this.at) : this.land.earth, 0);
   }

   int meadow() {
      return this.grass == 0.0F ? 0 : ((Patterns.LAND[(this.wz & Patterns.MASK) * Patterns.SIDE + (this.wx & Patterns.MASK)] & 255) >> 5) + 1;
   }

   int solid(int rgb, int meadow) {
      if (this.mapTops) {
         return Shader.saturate(rgb, this.saturation);
      }

      int key = rgb | meadow + 1 << 24;
      int slot = (key ^ key >>> 11 ^ key >>> 20) * 0x9E3779B1 >>> 21;
      if (this.toneKey[slot] == key) {
         return this.tone[slot];
      }

      int c = this.vivid(rgb, green(rgb) ? (this.saturation - 1.0F) * 0.15F + 1.0F : this.saturation, this.brightness);
      if (meadow != 0) {
         float v = (meadow - 4.5F) / 8.0F;
         float g = this.grass;
         c = times(c, 1.0F + (0.14F + v * 0.34F) * g, 1.0F + (0.12F + v * 0.13F) * g, 1.0F - v * 0.22F * g);
      }

      if ((c >> 16 & 255) > 222 && (c >> 8 & 255) > 222 && (c & 255) > 215) {
         c = times(c, 1.0F - 0.12F * this.snow, 1.0F - 0.11F * this.snow, 1.0F - 0.1F * this.snow);
      }

      this.toneKey[slot] = key;
      this.tone[slot] = c;
      return c;
   }

   private static boolean green(int c) {
      int g = c >> 8 & 255;
      return g > (c >> 16 & 255) * 1.04F && g > (c & 255) * 1.2F;
   }

   int vivid(int c, float saturation, float brightness) {
      float r = c >> 16 & 255;
      float g = c >> 8 & 255;
      float b = c & 255;
      float most = Math.max(r, Math.max(g, b));
      if (most == 0.0F) {
         return c;
      }

      if (this.even > 0.0F && saturation > 1.0F) {
         float own = 1.0F - Math.min(r, Math.min(g, b)) / most;
         saturation = 1.0F + (saturation - 1.0F) * (1.0F - this.even * own);
         brightness = 1.0F + (brightness - 1.0F) * (1.0F - this.even * most / 255.0F * 0.8F);
      }

      float v = Math.min(255.0F, most * brightness);
      return channel(v * (1.0F - (1.0F - r / most) * saturation)) << 16 | channel(v * (1.0F - (1.0F - g / most) * saturation)) << 8
         | channel(v * (1.0F - (1.0F - b / most) * saturation));
   }

   private static int channel(float v) {
      return (int)Math.max(0.0F, Math.min(255.0F, v));
   }

   private static float mix(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static int times(int a, int b) {
      return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
   }

   static int times(int c, float r, float g, float b) {
      return channel((c >> 16 & 255) * r) << 16 | channel((c >> 8 & 255) * g) << 8 | channel((c & 255) * b);
   }

   static int blend(int a, int b, int t) {
      int rb = (a & 0xFF00FF) * (256 - t) + (b & 0xFF00FF) * t >>> 8 & 0xFF00FF;
      int g = (a & 0xFF00) * (256 - t) + (b & 0xFF00) * t >>> 8 & 0xFF00;
      return rb | g;
   }

   static int hash(int x, int z) {
      int h = x * 0x2C1B3C6D ^ z * 0x297A2D39;
      h = (h ^ h >>> 15) * 0x5BD1E995;
      return (h ^ h >>> 13) & 255;
   }

   private long light(int c, float[] kinds, int kind, int lamps) {
      if (kind != Daylight.LIT) {
         this.hue();
      }

      if (this.glows && kind != Daylight.LIT && kinds != this.waterLight) {
         return this.light(this.inSun(c, kinds, kind), 1.0F, 1.0F, 1.0F, lamps);
      }

      return this.light(c, kinds[kind * 3], kinds[kind * 3 + 1], kinds[kind * 3 + 2], lamps);
   }

   private long light(int c, float[] kinds, int kind, int lamps, boolean glow) {
      if (!glow || this.glowShade == 1.0F || kind == Daylight.LIT) {
         return this.light(c, kinds, kind, lamps);
      }

      this.hue();
      return this.light(c, mix(kinds[0], kinds[kind * 3], this.glowShade), mix(kinds[1], kinds[kind * 3 + 1], this.glowShade),
         mix(kinds[2], kinds[kind * 3 + 2], this.glowShade), lamps);
   }

   private long light(int c, float fr, float fg, float fb, int lamps) {
      return this.light(c, fr, fg, fb, lamps, this.moonlit, this.roll);
   }

   private long light(int c, float fr, float fg, float fb, int lamps, float night, float knee) {
      float r = (c >> 16 & 255) * fr;
      float g = (c >> 8 & 255) * fg;
      float b = (c & 255) * fb;
      if (night > 0.0F) {
         float grey = (r + g + b) / 3.0F;
         float l = LAMPS[lamps];
         r = mix(r, (r * 0.75F + grey * 0.25F) * (this.moon[0] + l * 1.05F * this.lamp[0]), night);
         g = mix(g, (g * 0.8F + grey * 0.2F) * (this.moon[1] + l * 0.92F * this.lamp[1]), night);
         b = mix(b, b * (this.moon[2] + l * 0.78F * this.lamp[2]) + 14.0F, night);
      }

      float most = Math.max(r, Math.max(g, b));
      if (most > knee && knee < 255.0F) {
         float room = 255.0F - knee;
         float f = (knee + room * (1.0F - (float)Math.exp((knee - most) / room))) / most;
         r *= f;
         g *= f;
         b *= f;
      }

      return (long)(int)(r * 16.0F) << 32 | (long)((int)(g * 16.0F) << 16) | (int)(b * 16.0F);
   }

   private static final float[] LAMPS = new float[16];

   static {
      for (int i = 0; i < 16; i++) {
         LAMPS[i] = (float)(Math.pow(i / 15.0, 1.35) * 1.25);
      }
   }

   static int pixel(long light, int f) {
      int r = Math.min(255, (int)(light >>> 32) * f >>> 12);
      int g = Math.min(255, (int)(light >>> 16 & 0xFFFF) * f >>> 12);
      int b = Math.min(255, (int)(light & 0xFFFF) * f >>> 12);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private void mapTop(int x, int height, boolean wet) {
      int b = this.row(height);
      int a = b - this.px;
      int from = Math.max(a, 0);
      int to = Math.min(b, this.low[x]);
      if (from >= to) {
         return;
      }

      int c = this.tops[this.at];
      int light = this.shadows ? this.day.on(this.at, height, this.land.wide) : Daylight.LIT;
      if (wet && this.deepened) {
         c = 0xFF000000 | blend(c, this.air.deep[this.square], this.deepTint(Math.min(255, (height - this.land.ground[this.at]) * 4)));
      }

      boolean glow = (this.land.top[this.at] & (Surface.GLOW | Surface.LAVA)) != 0 && !wet;
      this.cut = this.lampMark(glow);
      this.kind = (byte)((glow ? LiveLand.GLOW | 15 : this.land.light[this.at] & 15) | ((this.land.top[this.at] & Surface.LEAVES) != 0 && !wet ? LiveLand.LEAF : 0));
      this.flat(x, a, from, to, height, c, this.shadows ? wet ? this.waterLight : this.sunlight : null, light);
      this.cut = -1;
      if (wet && this.marks) {
         this.mark(x, from, to, height, 0);
      }

      this.drawn(x, from, to);
   }

   private int cut = -1;

   private int lampMark(boolean glow) {
      return glow && this.hazed && !this.bare ? LAMP << 24 | 0xFFFFFF : -1;
   }

   private void flat(int x, int a, int from, int to, int height, int c, float[] kinds, int light) {
      int px = this.px;
      int n = Math.min(2, px);
      int high = this.high[x];
      short tall = (short)(height * 16);
      int at = from * this.side + this.px0;
      if (light == Daylight.LIT) {
         c = (kinds == null ? 0xFF000000 | c : this.inSun(c, kinds, 0)) & this.cut;
         for (int row = from; row < to; row++, at += this.side) {
            for (int u = 0; u < px; u++) {
               if (row < high || this.colour[at + u] == 0) {
                  this.colour[at + u] = c;
                  this.tall[at + u] = tall;
                  if (this.bare) {
                     this.kinds[at + u] = this.kind;
                  }
               }
            }
         }

         return;
      }

      for (int row = from; row < to; row++, at += this.side) {
         int v = (row - a) * n / px * n;
         for (int u = 0; u < px; u++) {
            if (row < high || this.colour[at + u] == 0) {
               this.colour[at + u] = this.inSun(c, kinds, light >> (v + u * n / px) * 2 & 3) & this.cut;
               this.tall[at + u] = tall;
            }
         }
      }
   }

   private int inSun(int c, float[] kinds, int kind) {
      if (kind != Daylight.LIT) {
         this.hue();
      }

      if (this.glows && kinds != this.waterLight) {
         float[] g = this.glowLight;
         return 0xFF000000 | channel((c >> 16 & 255) * kinds[kind * 3] + g[kind * 3]) << 16
            | channel((c >> 8 & 255) * kinds[kind * 3 + 1] + g[kind * 3 + 1]) << 8 | channel((c & 255) * kinds[kind * 3 + 2] + g[kind * 3 + 2]);
      }

      return 0xFF000000 | Math.min(255, (int)((c >> 16 & 255) * kinds[kind * 3])) << 16 | Math.min(255, (int)((c >> 8 & 255) * kinds[kind * 3 + 1])) << 8
         | Math.min(255, (int)((c & 255) * kinds[kind * 3 + 2]));
   }

   private void waterWall(int x, int height, int end) {
      int from = Math.max(0, this.row(height));
      int to = Math.min(this.low[x], this.row(end));
      this.kind = (byte)(this.land.light[this.at] & 15);
      if (from < to) {
         this.flat(x, from, from, to, height, times(this.tops[this.at], this.under * 0x010101), null, Daylight.LIT);
         this.drawn(x, from, to);
      }
   }

   private void waterUnder(int x, int y, boolean open, int end) {
      int c = Shader.scale(Shader.multiply(this.options.water(), this.tint(Look.TINT_WATER, this.at)), 0.95);
      this.kind = (byte)this.lampsUnder(y);
      int b = this.row(y);
      int from = Math.max(0, open ? b - this.px : b);
      int to = Math.min(b, this.low[x]);
      if (from < to) {
         this.flat(x, b - this.px, from, to, y, c, this.shadows ? this.waterLight : null,
            this.shadows ? this.day.on(this.at, y, this.land.wide) : Daylight.LIT);
         if (this.marks) {
            this.mark(x, from, to, y, 0);
         }

         this.drawn(x, from, to);
      }

      from = Math.max(0, b);
      to = Math.min(this.low[x], this.row(end));
      if (from < to) {
         this.flat(x, from, from, to, y, times(c, this.under * 0x010101), null, Daylight.LIT);
         this.drawn(x, from, to);
      }
   }

   private void mark(int x, int from, int to, int height, int mark) {
      this.anyWet = true;
      for (int row = from; row < to; row++) {
         int at = row * this.side + this.px0;
         for (int u = 0; u < this.px; u++) {
            if (this.colour[at + u] != 0 && this.wet[at + u] == 0 && this.tall[at + u] == height * 16) {
               this.wet[at + u] = this.at + 1 | mark;
               this.wetTall[at + u] = (short)height;
            }
         }
      }
   }

   private void top(int x, int ground, int height, boolean coverDrawn) {
      int b = this.row(ground);
      int a = b - this.px;
      int low = this.low[x];
      int from = Math.max(a, 0);
      int to = Math.min(b, low);
      if (from >= to) {
         return;
      }

      Land l = this.land;
      int i = this.at;
      boolean wet = height > ground;
      int t = this.options.contours() && !wet && contour(l, i) ? l.top[i] & 0xFF000000 | times(l.top[i] & 0xFFFFFF, 0.72F, 0.72F, 0.72F) : l.top[i];
      int cells = this.shadows ? this.day.on(i, height, l.wide) : Daylight.LIT;
      int lamps = l.light[i] & 15;
      if ((t & Surface.LEAVES) != 0) {
         this.crown(x, a, from, to, ground, t, cells, lamps);
         this.drawn(x, from, to);
         return;
      }

      int cover = coverDrawn ? 0 : l.cover[i];
      boolean plant = (t & Surface.PLANT) != 0 && !wet && cover != 0;
      int c = t == 0 ? 0x35507A : this.tinted(t, i);
      if (cover > 0 && !plant) {
         c = t == 0 && !wet ? this.tinted(cover, i) : blend(c, this.tinted(cover, i), (cover >> 27 & 15) * 17);
      }

      c = this.solid(c, (t >> 24 & 7) == Look.TINT_GRASS ? this.meadow() : 0);
      boolean glow = (t & (Surface.GLOW | Surface.LAVA)) != 0;
      if (glow) {
         c = this.glowing(c);
         lamps = 15;
      }

      int w = l.wide;
      int round = this.round(i, ground);
      float f = 1.0F;
      int big = 0;
      if (!wet && this.shaped) {
         int[] near = this.day.near;
         float slope = -((near(l, near, i, i + 3) - near(l, near, i, i - 3)) * this.sx + (near(l, near, i, i + 3 * w) - near(l, near, i, i - 3 * w)) * this.sz) * this.relief * 1.27F;
         f = 1.0F + Math.max(-0.22F, Math.min(0.15F, slope));
         float below = this.day.wide[i] * (1.0F / 225.0F) - height;
         big = below > 0.0F ? (int)(Math.min(6.0F, below) * 7.7F * this.corners) : 0;
      }

      if (!wet) {
         f *= this.steps(i, height);
      }

      int even = (int)(f * (256 - (this.grain >> 1) + (this.grain * hash(this.wx * 31 + ground - 1, this.wz * 17) >> 8)));
      int plants = plant ? this.vivid(this.tinted(cover, i), this.plantSaturation, this.plantBrightness) : 0;
      int back = this.edgeBack > 0 && cells == Daylight.LIT && !wet && l.ground[i - w] < ground && ends(l, i - w) ? a : -1;
      int edge = this.edgeFront > 0 && !wet && l.ground[i + w] < ground - 1 && ends(l, i + w) ? b - 1 : -1;
      int px = this.px;
      int n = Math.min(2, px);
      int plantFrom = plant ? b - this.plantRows : b;
      int high = this.high[x];
      short tall = (short)(ground * 16);
      round *= n * n;
      int lamp = this.lampMark(glow);
      int chance = plant && (cover >> 24 & 7) != 0 ? this.tufts : this.plants;
      long light = 0L;
      int kind = -1;
      for (int row = from; row < to; row++) {
         int at = row * this.side + this.px0;
         int v = (row - a) * n / px;
         for (int u = 0; u < px; u++) {
            if (row >= high && this.colour[at + u] != 0) {
               continue;
            }

            int cell = v * n + u * n / px;
            int dark = this.corner[round + cell];
            int k = even * (256 - Math.min(107, (dark & 0xFFFF) + big) - (dark >>> 16)) >> 8;
            int now = cells >> cell * 2 & 3;
            if (now != kind) {
               kind = now;
               light = this.light(c, this.sunlight, kind, lamps, glow);
            }

            int out;
            int edged = 0;
            if (row >= plantFrom && hash((this.wx * n + u * n / px) * 7, this.wz * n + v) < chance) {
               out = pixel(this.light(plants, this.sunlight, kind, lamps), k * 205 >> 8);
            } else {
               out = pixel(light, k);
               if (row == back) {
                  out = 0xFF000000 | blend(out, this.sunny, this.edgeBack);
                  edged = LiveLand.SUNNY;
               }

               if (row == edge) {
                  out = 0xFF000000 | blend(out, this.sunny, this.edgeFront);
               }
            }

            this.colour[at + u] = out & lamp;
            this.tall[at + u] = tall;
            if (this.bare) {
               this.kinds[at + u] = (byte)(lamps | (glow ? LiveLand.GLOW : 0) | edged);
            }
         }
      }

      this.drawn(x, from, to);
   }

   private static int near(Land l, int[] near, int i, int j) {
      return near[j] != 0 || ends(l, j) ? near[j] : near[i];
   }

   private static boolean ends(Land l, int i) {
      return l.ground[i] != Land.NOTHING || l.known(i % l.wide, i / l.wide);
   }

   static boolean contour(Land l, int i) {
      int band = l.ground[i] - 1 >> 3;
      int west = l.ground[i - 1];
      int north = l.ground[i - l.wide];
      return west != Land.NOTHING && west - 1 >> 3 != band || north != Land.NOTHING && north - 1 >> 3 != band;
   }

   int round(int i, int ground) {
      short[] g = this.land.ground;
      int w = this.land.wide;
      return (g[i - w] > ground ? 1 : 0) | (g[i + w] > ground ? 2 : 0) | (g[i + 1] > ground ? 4 : 0) | (g[i - 1] > ground ? 8 : 0)
         | (g[i - w + 1] > ground ? 16 : 0) | (g[i - w - 1] > ground ? 32 : 0) | (g[i + w + 1] > ground ? 64 : 0) | (g[i + w - 1] > ground ? 128 : 0);
   }

   private float steps(int i, int height) {
      if (this.rise > 0 || this.stepsNorth == 0.0F && this.stepsWest == 0.0F) {
         return 1.0F;
      }

      int north = this.land.height[i - this.land.wide];
      int west = this.land.height[i - 1];
      float f = (north == Land.NOTHING ? 0 : height - north) * this.stepsNorth + (west == Land.NOTHING ? 0 : height - west) * this.stepsWest;
      return 1.0F + Math.max(-this.stepsDark, Math.min(this.stepsBright, f));
   }

   int glowing(int c) {
      c = blend(c, this.vivid(c, 1.2F, 1.3F), this.glow);
      return this.night > 0.0F ? blend(c, 0xFFD98A, (int)(this.night * 110.0F)) : c;
   }

   private void crown(int x, int a, int from, int to, int ground, int packed, int cells, int lamps) {
      int tones = this.leafTones(this.tinted(packed, this.at));
      float facing = this.facing(this.at, ground - 1);
      int px = this.px;
      int n = Math.min(2, px);
      int high = this.high[x];
      short tall = (short)(ground * 16);
      int even = (int)(this.leafEven(ground - 1) * (this.land.height[this.at] > ground ? 1.0F : this.steps(this.at, ground)));
      int round = this.smooth > 0.0F ? this.round(this.at, ground) * n * n : 0;
      for (int row = from; row < to; row++) {
         int at = row * this.side + this.px0;
         int v = (row - a) * n / px * n;
         for (int u = 0; u < px; u++) {
            if (row < high || this.colour[at + u] == 0) {
               int cell = v + u * n / px;
               int k = even * (256 - (this.corner[round + cell] >>> 16)) >> 8;
               this.colour[at + u] = pixel(this.leaf(tones, facing, ground - 1, cells >> cell * 2 & 3, lamps), k);
               this.tall[at + u] = tall;
               if (this.bare) {
                  this.kinds[at + u] = (byte)(lamps | LiveLand.LEAF);
               }
            }
         }
      }
   }

   int leafEven(int y) {
      return (int)(this.leafLightness * (256.0F + this.leafGrain * (hash(this.wx * 31 + y * 7, this.wz * 17) - 128)));
   }

   long leaf(int tones, float facing, int y, int kind, int lamps) {
      float n = facing + (hash(this.wx * 3, y * 5 + this.wz * 7) - 128) * (0.42F / 256.0F);
      return this.light(this.leafTone[tones + (n < -0.18F ? 0 : n < 0.14F ? 1 : n < 0.48F ? 2 : n < 0.8F ? 3 : 4)], this.leafLight, kind, lamps);
   }

   int leafTones(int rgb) {
      int patch = this.leaves == 0.0F ? 0 : (Patterns.LAND[(this.wz & Patterns.MASK) * Patterns.SIDE + (this.wx & Patterns.MASK)] >> 8 & 255) >> 5;
      int key = rgb | patch + 1 << 24;
      int slot = (key ^ key >>> 11 ^ key >>> 20) * 0x9E3779B1 >>> 21;
      int to = slot * 5;
      if (this.leafKey[slot] == key) {
         return to;
      }

      this.leafKey[slot] = key;
      int m = this.vivid(rgb, 1.02F, 1.12F * this.brightness / 1.16F);
      int plain = this.vivid(rgb, (this.saturation - 1.0F) * 0.15F + 1.0F, this.brightness);
      float v = this.leaves == 0.0F ? 0.0F : (patch + 0.5F) / 8.0F - 0.5F;
      m = times(m, 1.08F + v * 0.32F, 1.08F + v * 0.11F, 1.08F - v * 0.27F);
      int[] tones = {
         times(m, 0.36F, 0.46F, 0.56F), times(m, 0.6F, 0.69F, 0.74F), m, times(m, 1.3F, 1.24F, 1.06F), times(m, 1.62F, 1.52F, 1.24F)
      };
      for (int k = 0; k < 5; k++) {
         this.leafTone[to + k] = Shader.mix(plain, tones[k], this.leaves);
      }

      return to;
   }

   float facing(int i, int y) {
      Land l = this.land;
      int w = l.wide;
      int e1 = this.leavesAt(i + 1, y);
      int e2 = this.leavesAt(i + 2, y);
      int w1 = this.leavesAt(i - 1, y);
      int w2 = this.leavesAt(i - 2, y);
      int s1 = this.leavesAt(i + w, y);
      int s2 = this.leavesAt(i + 2 * w, y);
      int n1 = this.leavesAt(i - w, y);
      int n2 = this.leavesAt(i - 2 * w, y);
      float gx = -5.0F * (e1 - w1 + 2 * (e2 - w2));
      float gz = -5.0F * (s1 - n1 + 2 * (s2 - n2));
      float gy = (25.0F / 9.0F) * (UP[this.leavesAt(i, y)] + UP[e1] + UP[e2] + UP[w1] + UP[w2] + UP[s1] + UP[s2] + UP[n1] + UP[n2]);
      return (gx * this.sx + gz * this.sz + gy * this.sy) / ((float)Math.sqrt(gx * gx + gy * gy + gz * gz) + 6.0F);
   }

   private int leavesAt(int i, int y) {
      return (this.land.top[i] & Surface.LEAVES) == 0 ? 0 : Math.max(0, Math.min(5, this.land.ground[i] - 1 - y + 3));
   }

   private static final float[] UP = {0.0F, 2.0F, 3.0F, 3.0F, 2.0F, 0.0F};

   private void lowerTop(int x, int y, int rgb, boolean leaf, boolean glow) {
      int b = this.row(y);
      int from = Math.max(b - this.px, 0);
      int to = Math.min(b, this.low[x]);
      if (from >= to) {
         return;
      }

      int cells = this.shadows ? this.day.on(this.at, y, this.land.wide) : Daylight.LIT;
      int lamps = this.lampsUnder(y);
      int under = (int)(this.under * this.covered(this.at, y));
      this.cut = this.lampMark(glow);
      this.kind = (byte)((glow ? LiveLand.GLOW | 15 : lamps) | (leaf ? LiveLand.LEAF : 0));
      if (this.mapTops) {
         int c = pixel(this.light(rgb, 1.0F, 1.0F, 1.0F, 0), under);
         this.flat(x, b - this.px, from, to, y, this.options.night() ? Shader.night(c, glow ? 15 : lamps) : c, this.sunlight, cells);
      } else {
         if (leaf) {
            rgb = this.leafTone[this.leafTones(rgb) + 1];
         }

         int f = under + (this.grain * hash(this.wx * 31 + y - 1, this.wz * 17) >> 8);
         int c = pixel(this.light(glow ? this.glowing(rgb) : rgb, 1.0F, 1.0F, 1.0F, glow ? 15 : lamps), f);
         this.flat(x, b - this.px, from, to, y, c, this.sunlight, cells);
      }

      this.cut = -1;
      this.drawn(x, from, to);
   }

   private float covered(int i, int y) {
      short[] height = this.land.height;
      if (this.coverShade == 0.0F || height[i] <= y + 1) {
         return 1.0F;
      }

      int over = 0;
      for (int k = -2; k <= 2; k++) {
         for (int m = -2; m <= 2; m++) {
            over += height[i + k * this.land.wide + m] > y + 1 ? 1 : 0;
         }
      }

      return 1.0F - this.coverShade * over / 25.0F;
   }

   private int lampsUnder(int y) {
      Land l = this.land;
      int south = this.at + l.wide;
      return Math.max(0, Math.max((l.light[south] & 15) - Math.abs(y - l.ground[south]), (l.light[this.at] & 15) - (l.ground[this.at] - y)));
   }

   private void wall(int x, int y, int end, int rgb, int half, boolean leaf, boolean glow, int top) {
      int from = Math.max(0, this.row(y));
      int to = Math.min(this.low[x], this.row(end));
      if (from >= to || y <= end) {
         return;
      }

      Land l = this.land;
      int south = this.at + l.wide;
      int ground = l.ground[south];
      boolean cornered = (this.corners > 0.0F || this.smooth > 0.0F) && !leaf;
      int west = cornered ? l.ground[south - 1] : Land.NOTHING;
      int east = cornered ? l.ground[south + 1] : Land.NOTHING;
      float covered = this.covered(south, y - 1);
      int lamp = this.lampMark(glow);
      int px = this.px;
      int n = Math.min(2, px);
      int high = this.high[x];
      boolean leafSouth = (l.top[south] & Surface.LEAVES) != 0;
      boolean painted = leaf && !this.mapTops;
      boolean sun = this.wallsLit;
      int still = sun || this.mapTops || !this.shadows ? Daylight.LIT : Daylight.DARK;
      int cell = (south / l.wide) * n * this.day.across + south % l.wide * n;
      int tones = painted ? this.leafTones(rgb) : 0;
      int block = Integer.MIN_VALUE;
      int part = -1;
      long lit = 0L;
      long shade = 0L;
      int even = 256;
      byte kind = 0;
      for (int row = from; row < to; row++) {
         int tall = SEA * 16 + (int)((long)(this.front - row * 64) * this.perRise >> 16);
         int by = Math.max(end, Math.min(y - 1, tall >> 4));
         int low = ((tall & 15) < 8 ? 1 : 0) | ((tall & 15) < this.earthTo ? 2 : 0);
         if (by != block || low != part) {
            block = by;
            part = low;
            int lamps = this.night > 0.0F || this.options.night() || this.bare ? glow ? 15 : this.lampsUnder(by) : 0;
            kind = (byte)(lamps | LiveLand.WALL | (leaf ? LiveLand.LEAF : 0) | (glow ? LiveLand.GLOW : 0));
            if (painted) {
               float facing = this.facing(this.at, by) - 0.1F;
               lit = this.leaf(tones, facing, by, still, lamps);
               shade = sun ? this.leaf(tones, facing, by, Daylight.DARK, lamps) : lit;
               even = this.leafEven(by) * this.roundLeafWall >> 8;
            } else {
               int c = low >= 2 ? half : rgb;
               c = glow && !this.mapTops ? this.glowing(c) : c;
               c = this.mapTops && this.options.night() ? Shader.night(c, lamps) : c;
               lit = this.light(c, this.wallLight, still, lamps, glow);
               shade = sun ? this.light(c, this.wallLight, Daylight.DARK, lamps, glow) : lit;
               even = leaf && (by < top - 1 || leafSouth && by == ground) ? this.leafWall : this.wall;
               even = even * (256 - (this.grain >> 1) + (this.grain * hash(this.wx * 31 + by, this.wz * 17) >> 8)) >> 8;
            }

            if (by == ground && (low & 1) == 1) {
               even = even * this.wallFoot >> 8;
            }

            even = (int)(even * covered);
         }

         int at = row * this.side + this.px0;
         for (int u = 0; u < px; u++) {
            if (row >= high && this.colour[at + u] != 0) {
               continue;
            }

            int side = u * n / px;
            int k = even;
            if (by < west) {
               k = k * (256 - this.westCorner[side]) >> 8;
            }

            if (by < east) {
               k = k * (256 - this.eastCorner[side]) >> 8;
            }

            this.colour[at + u] = pixel(sun && this.day.shaded(cell + side, south, tall) ? shade : lit, k) & lamp;
            this.tall[at + u] = (short)tall;
            if (this.bare) {
               this.kinds[at + u] = kind;
            }
         }
      }

      this.drawn(x, from, to);
   }

   private void wetRows(int x, int a, int b, int height, int mark) {
      int from = Math.max(0, a);
      int to = Math.min(b, this.low[x]);
      if (from >= to) {
         return;
      }

      if (mark == 0 && this.rise > 0 && this.waves) {
         this.mirror(this.at, height);
      }

      this.anyWet = true;
      int high = this.high[x];
      int value = this.at + 1 | mark;
      for (int row = from; row < to; row++) {
         int at = row * this.side + this.px0;
         for (int u = 0; u < this.px; u++) {
            if (this.wet[at + u] == 0 && (row < high || this.colour[at + u] == 0)) {
               this.wet[at + u] = value;
               this.wetTall[at + u] = (short)height;
            }
         }
      }
   }

   private void weeds(int x, int ground, int top) {
      int from = Math.max(0, this.row(top) - (this.rise == 0 ? this.px : 0));
      int to = Math.min(this.low[x], this.row(ground));
      if (from >= to) {
         return;
      }

      Land l = this.land;
      int kind = this.shadows ? this.day.on(this.at, l.height[this.at], l.wide) & 3 : Daylight.LIT;
      long light = this.light(this.vivid(this.tinted(l.cover[this.at], this.at), this.saturation, this.brightness), this.sunlight, kind, l.light[this.at] & 15);
      int wide = this.px > 4 ? Math.max(1, this.px / 4) : Math.max(1, this.px / 2);
      boolean any = false;
      for (int row = from; row < to; row++) {
         int tall = this.rise == 0 ? ground * 16 : SEA * 16 + (int)((long)(this.front - row * 64) * this.perRise >> 16);
         int at = row * this.side + this.px0;
         for (int u = 0; u < this.px; u++) {
            if (this.colour[at + u] == 0 && hash(this.wx * 7 + u / wide * 131, this.wz * 31 + (tall >> 5)) > 158) {
               this.colour[at + u] = pixel(light, 225 + (hash(this.wx, tall >> 4) >> 3));
               this.tall[at + u] = (short)tall;
               any = true;
            }
         }
      }

      if (any) {
         this.drawn(x, from, from);
      }
   }

   private int roof(int x, Sides.Chunk c, int run, int end, int y, int ground) {
      for (; run < end && y > ground; run++) {
         int n = c.runs[run] >> 8 & 255;
         int t = c.palette[c.runs[run] & 255];
         if (t != 0 && t != Sides.WATER) {
            this.glassRows(x, this.row(y) - this.px, this.row(y - n), t);
         }

         y -= n;
      }

      return run;
   }

   private void glassRows(int x, int a, int b, int packed) {
      int from = Math.max(0, a);
      int to = Math.min(b, this.low[x]);
      if (from >= to || this.glassMix == 0) {
         return;
      }

      int n = this.side * this.side;
      if (this.glass.length < n) {
         this.glass = new int[n];
      }

      this.anyGlass = true;
      int c = pixel(this.light(this.vivid(this.tinted(packed, this.at), 1.1F, 1.1F), 1.0F, 1.0F, 1.0F, this.land.light[this.at] & 15), 256);
      for (int row = from; row < to; row++) {
         int at = row * this.side + this.px0;
         for (int u = 0; u < this.px; u++) {
            if (this.glass[at + u] == 0 && this.colour[at + u] == 0) {
               this.glass[at + u] = c;
            }
         }
      }
   }

   private void glass(int x, int z) {
      int bx = x * this.px - this.rim;
      int bz = z * this.px - this.rim;
      for (int i = 0; i < this.side * this.side; i++) {
         if (this.glass[i] == 0 || this.colour[i] == 0) {
            continue;
         }

         int px = bx + i % this.side;
         int pz = bz + i / this.side;
         int[] to = this.wet[i] != 0 && !this.mapTops ? this.sea : this.colour;
         int c = blend(to[i], this.glass[i], this.glassMix);
         if (this.night < 0.5F && hash(Math.floorDiv(px, 3) + Math.floorDiv(pz, 3), Math.floorDiv(px + pz, this.px * 2)) > 204) {
            c = blend(c, 0xFFFFFF, 56);
         }

         to[i] = 0xFF000000 | c;
      }
   }

   private void mirror(int i, int height) {
      this.mirror[i] = this.mirrored(i, height);
      this.mirrorAt[i] = (short)height;
   }

   private int mirrored(int i, int height) {
      Land l = this.land;
      int up = (this.px * 64 << 8) / this.rise;
      int most = Math.min(Daylight.MARGIN - 14, (37 << 8) / up);
      if (this.day.shore[i] > (most + 2) * Daylight.STEP) {
         return 0;
      }

      for (int k = 1; k <= most; k++) {
         int j = i - k * l.wide;
         int y = height + (k * up >> 8);
         if (l.ground[j] < y || l.ground[j] == Land.NOTHING) {
            continue;
         }

         int t = l.top[j];
         int c;
         if ((t & Surface.LEAVES) != 0) {
            c = times(this.vivid(this.tinted(t, j), 1.05F, 0.95F), 0.65F, 0.72F, 0.76F);
         } else {
            boolean deep = (t >> 24 & 7) == Look.TINT_GRASS && l.ground[j] - y > 2;
            c = this.vivid(deep ? this.land.stone : this.tinted(t, j), 1.05F, 0.95F);
         }

         boolean lamp = (t & Surface.GLOW) != 0 && this.night > 0.5F;
         c = lamp ? 0xFFC36A : times(c, 0xCCE0FF);
         int strength = (int)((lamp ? 0.8F : 0.46F) * 256.0F * (1.0F - (float)k / (most + 1)) * (float)this.style.get(Style.MIRROR));
         return c | Math.min(255, strength) << 24;
      }

      return 0;
   }

   private final int[] through = new int[256];
   private final int[] own = new int[256];
   private final int[] deepness = new int[256];
   private final int[] cover = new int[256];
   private final int[] dim = new int[256];
   private final int[] deepTint = new int[256];
   private Style waterFor;

   private int deepTint(int depth) {
      if (this.waterFor != this.style) {
         this.useWater(this.style);
      }

      return this.deepTint[depth];
   }

   private void useWater(Style s) {
      this.waterFor = s;
      double clear = s.get(Style.CLEAR_WATER);
      for (int d = 0; d < 256; d++) {
         double way = d / 4.0 * 1.15 / Math.max(0.02, clear);
         int r = (int)(Math.exp(-way * 0.21) * 255.0);
         int g = (int)(Math.exp(-way * 0.078) * 255.0);
         int b = (int)(Math.exp(-way * 0.062) * 255.0);
         this.through[d] = r << 16 | g << 8 | b;
         this.own[d] = (int)((1.0 - Math.exp(-way * 0.1)) * 255.0) << 16 | (int)((255 - g) * 0.95) << 8 | 255 - b;
         this.deepness[d] = (int)(Math.min(1.0, way / 24.0) * 256.0);
         this.deepTint[d] = (int)(s.get(Style.DEEP_TINT) * Math.min(1.0, d / 4.0 / s.get(Style.DEEP_FROM)) * 256.0);
         this.cover[d] = (int)(Math.min(s.get(Style.WATER_COVER_MOST), s.get(Style.WATER_COVER) + d / 4.0 * s.get(Style.WATER_COVER_DEEPER)) * 256.0);
         this.dim[d] = (int)(Math.pow(1.0 - s.get(Style.WATER_DIM), d / 4.0 + 1.0) * 255.0) * 0x010101;
      }
   }

   private static int plus(int a, int b) {
      return Math.min(255, (a >> 16 & 255) + (b >> 16 & 255)) << 16 | Math.min(255, (a >> 8 & 255) + (b >> 8 & 255)) << 8
         | Math.min(255, (a & 255) + (b & 255));
   }

   private void water(int x, int z) {
      if (this.waterFor != this.style) {
         this.useWater(this.style);
      }

      for (int row = this.rim - 1; row <= this.side - this.rim; row++) {
         this.waterRow(x, z, row);
      }

      for (int i = 0; i < this.side * this.side; i++) {
         if (this.wet[i] != 0) {
            int t = this.tall[i];
            this.tall[i] = (short)(this.wetTall[i] * 16);
            this.wetTall[i] = t == EMPTY_HEIGHT ? (short)255 : (short)Math.max(0, Math.min(255, this.tall[i] - t >> 2));
         }
      }
   }

   private float plainLight;
   private float plainGrain;

   private void waterRow(int x, int z, int row) {
      int px = this.px;
      int side = this.side;
      Patterns.Waves waves = px < 4 ? Patterns.Small.WAVES : Patterns.Close.WAVES;
      float tallest = (float)this.style.get(Style.WAVES) * (px < 4 ? 1.65F : 1.5F);
      float lean = (float)this.style.get(Style.LEAN) * 2.2F;
      int plain = (int)Math.round(this.style.get(Style.PLAIN_WATER) * 256.0);
      this.plainGrain = (float)this.style.get(Style.WATER_GRAIN) / 8.0F;
      this.plainLight = ((float)this.style.get(Style.WATER_LIGHT) - (float)this.style.get(Style.WATER_GRAIN) * 0.5F) * 256.0F;
      int at = row * side;
      for (int p = this.rim - 1; p <= side - this.rim; p++) {
         int i = at + p;
         int w = this.wet[i];
         if (w == 0) {
            continue;
         }

         int c = (w & ~FALLING) - 1;
         if (this.bare && !this.ownBare && this.land.cover[c] >= 0) {
            if (this.colour[i] == 0) {
               this.waterOf(this.tint(Look.TINT_WATER, c));
               this.sea[i] = 0xFF000000 | this.deep;
            } else {
               this.sea[i] = 0xFF000000 | this.colour[i];
            }

            continue;
         }

         int height = this.wetTall[i];
         int hx = px == 1 ? (x + p - this.rim) * 2 : x * 2 + (p * 2 - this.rim * 2) / px - (p < this.rim ? 1 : 0);
         if ((w & FALLING) != 0) {
            int strand = Math.floorMod(Math.floorDiv((z * px + row - this.rim) * (px < 2 ? 2 : 1), Math.max(1, px >> 1)) + (hash(hx, 7) >> 2), 9);
            this.waterOf(this.tint(Look.TINT_WATER, c));
            int f = blend(times(this.shallow, 1.6F, 1.05F, 1.14F), this.colour[i], 51);
            this.sea[i] = this.inLight(blend(f, 0xFFFFFF, strand < 2 ? 179 : strand < 4 ? 90 : 20), c);
            continue;
         }

         int along = ((row - this.rim) * 64 + 32 + (height - SEA) * this.rise) * 2;
         int hz = z * 2 + Math.floorDiv(along, 64 * px);
         if (px == 1) {
            hz &= ~1;
         }

         if (plain < 256) {
            this.foamy = false;
            this.sea[i] = this.waterPixel(i, c, height, hx, hz, waves, tallest, lean, plain);
            if (this.ownBare) {
               this.kinds[i] = (byte)(this.kinds[i] & ~LiveLand.FOAM | (this.foamy ? LiveLand.FOAM : 0));
            }
         } else {
            int own = this.inLight(this.plainWater(i, c, height, hx, hz), c);
            this.sea[i] = this.land.cover[c] < 0 ? this.ice(own, c, this.sunOnWater(c, height, hx, hz)) : own;
         }
      }
   }

   private int bedAt(int i) {
      int c = this.colour[i];
      return c == 0 || !this.ownBare ? c
         : pixel(this.light(c, this.bedLight[0], this.bedLight[1], this.bedLight[2], this.land.light[(this.wet[i] & ~FALLING) - 1] & 15, this.night, this.knee),
            (this.kinds[i] & LiveLand.WALL) != 0 ? this.bedWall : 256);
   }

   private int plainWater(int i, int c, int height, int hx, int hz) {
      int bed = this.bedAt(i);
      int d = bed == 0 ? 255 : Math.max(0, Math.min(255, height * 4 - (this.tall[i] >> 2)));
      int uneven = (Patterns.SHORE[(hz >> 1 & Patterns.MASK) * Patterns.SIDE + (hx >> 1 & Patterns.MASK)] >>> 24) * 5 + hash(hx, hz) * 3;
      int own = pixel(this.light(Shader.multiply(this.options.water(), this.tint(Look.TINT_WATER, c)), 1.0F, 1.0F, 1.0F, 0), (int)(this.plainLight + this.plainGrain * uneven));
      return blend(times(bed, this.dim[d]), own, this.cover[d]);
   }

   private static int wave(Patterns.Waves w, int hx, int hz) {
      return w.first[(hz & Patterns.MASK) * Patterns.SIDE + (hx & Patterns.MASK)]
         + w.second[Math.floorMod(hz, Patterns.SECOND) * Patterns.SECOND + Math.floorMod(hx, Patterns.SECOND)];
   }

   private static float waveHeight(int w) {
      return ((w >>> 22) - 2 * Patterns.HEIGHT_ZERO) / Patterns.HEIGHT;
   }

   private static float slopeX(int w) {
      return ((w >>> 11 & 2047) - 2 * Patterns.SLOPE_ZERO) / Patterns.SLOPE;
   }

   private static float slopeZ(int w) {
      return ((w & 2047) - 2 * Patterns.SLOPE_ZERO) / Patterns.SLOPE;
   }

   private int waterPixel(int i, int c, int height, int hx, int hz, Patterns.Waves waves, float tallest, float lean, int plain) {
      Land l = this.land;
      int px = this.px;
      float open = this.day.open[c] * 0.2F;
      float amp = Math.max(0.0F, Math.min(1.0F, (open - 1.5F) / 16.0F)) * tallest;
      float h = 0.0F;
      float nx = 0.0F;
      float nz = 0.0F;
      int cover = l.cover[c];
      boolean covered = cover < 0;
      if (tallest > 0.0F && !covered) {
         if (amp > 0.0F) {
            int w = wave(waves, hx, hz);
            w = wave(waves, hx, hz + (int)(waveHeight(w) * amp * lean));
            h = waveHeight(w) * amp;
            nx = -slopeX(w) * amp * 1.5F;
            nz = -slopeZ(w) * amp * 1.5F;
         }

         float small = Math.min(1.0F, open / 3.0F) * 0.5F * tallest / 1.65F;
         int w = wave(waves, hx + 62, hz + 114);
         nx -= slopeX(w) * small;
         nz -= slopeZ(w) * small;
      }

      int far = this.rim - 1;
      int j = i + Math.max(-far, Math.min(far, Math.round(nx * px * 1.6F))) + Math.max(-far, Math.min(far, Math.round(nz * px * 1.6F))) * this.side;
      j = this.wet[j] == 0 ? i : j;
      int kind = this.sunOnWater(c, height, hx, hz);
      boolean sun = kind <= Daylight.MOSTLY;
      int bed = this.bedAt(j);
      int d = bed == 0 ? DEEP * 4 : Math.max(1, Math.min(255, height * 4 + (int)(h * 4.0F) - (this.tall[j] >> 2)));
      if (d < 72 && bed != 0 && this.style.get(Style.LIGHT_NET) > 0.0) {
         bed = blend(bed, 0xFFFBD0, this.net(j, d, hx, hz, sun));
      }

      this.waterOf(this.tint(Look.TINT_WATER, c));
      int own = blend(this.shallow, this.deep, this.deepness[d]);
      if (this.deepened) {
         own = blend(own, this.air.deep[this.air.at(c % l.wide, c / l.wide)], this.deepTint[d]);
      }

      int colour = plus(times(bed, this.through[d]), times(own, this.own[d]));

      float band = Math.max(-1.0F, Math.min(1.0F, (nx * this.sx + nz * this.sz) * 2.8F));
      int quarter = Math.round(band * 4.0F);
      if (quarter > 0) {
         colour = blend(colour, this.waveSun, quarter * (px < 4 ? 13 : 20));
      } else if (quarter < 0) {
         colour = blend(colour, this.waveBack, -quarter * (px < 4 ? 14 : 22));
      }

      if (h > 0.55F * amp && amp > 0.4F) {
         colour = blend(colour, this.waveCrest, 41);
      }

      if (this.rise > 0 && this.mirrorAt[c] != height) {
         this.mirror(c, height);
      }

      int land = this.rise > 0 ? this.mirror[c] : 0;
      boolean mirrored = land >>> 24 != 0;
      if (mirrored) {
         colour = blend(colour, land, land >>> 24);
      } else {
         colour = blend(colour, 0xCDEAF2, (int)(Math.min(0.38F, 0.05F + Math.max(0.0F, nz) * 0.5F) * 256.0F));
      }

      int spark = hash(hx, hz);
      if (kind != Daylight.LIT) {
         colour = this.inSun(colour, this.waterLight, kind);
      }

      if (sun && nx * this.sx + nz * this.sz > (px < 4 ? 0.48F : 0.34F) * 0.95F && spark > (px < 4 ? 220 : 200) && !mirrored && this.night < 0.5F) {
         colour = blend(colour, 0xFFFDF0, 218);
      }

      if (!covered) {
         colour = this.surf(colour, c, hx, hz, open);
      }

      if (plain > 0) {
         colour = blend(colour, this.plainWater(i, c, height, hx, hz), plain);
      }

      colour = this.inLight(colour, c);
      if (this.night >= 0.5F && !covered && nx * -0.5F + nz * -0.75F > 0.3F && spark > 215) {
         colour = blend(colour, 0xCFE0FF, 140);
      }

      return covered ? this.ice(colour, c, kind) : 0xFF000000 | colour;
   }

   private int ice(int colour, int c, int kind) {
      int cover = this.land.cover[c];
      if (this.tinted) {
         this.square = this.air.at(c % this.land.wide, c / this.land.wide);
      }

      int ice = pixel(this.light(this.vivid(this.tinted(cover, c), 1.1F, 1.1F), this.sunlight, kind, this.land.light[c] & 15), 256);
      return 0xFF000000 | blend(colour, ice, (cover >> 27 & 15) * 17);
   }

   private int sunOnWater(int c, int height, int hx, int hz) {
      int n = Math.min(2, this.px);
      return this.shadows ? this.day.on(c, height, this.land.wide) >> ((n == 1 ? 0 : (hz & 1) * 2 + (hx & 1)) * 2) & 3 : Daylight.LIT;
   }

   private int net(int j, int d, int hx, int hz, boolean sun) {
      int back = this.rise == 0 ? 0 : d * this.rise * 2 / (256 * this.px);
      int net = Patterns.NET[(hz - back & Patterns.MASK) * Patterns.SIDE + (hx & Patterns.MASK)] & 255;
      return net == 0 ? 0 : (int)Math.min(190.0F, net * NET_AT[d] * (sun ? 0.8F : 0.12F) * (float)this.style.get(Style.LIGHT_NET));
   }

   private static final float[] NET_AT = new float[256];

   static {
      for (int d = 0; d < 256; d++) {
         NET_AT[d] = (float)Math.exp(-d / 28.0);
      }
   }

   private int waterTint = -1;
   private int shallow;
   private int deep;
   private int waveSun;
   private int waveBack;
   private int waveCrest;

   private void waterOf(int tint) {
      if (tint == this.waterTint) {
         return;
      }

      this.waterTint = tint;
      this.shallow = times(tint, 1.254F, 1.636F, 0.86F);
      this.deep = times(tint, 0.46F, 0.78F, 0.605F);
      this.waveSun = times(this.shallow, 2.1F, 1.223F, 1.206F);
      this.waveBack = times(this.deep, 0.62F, 0.696F, 0.768F);
      this.waveCrest = times(this.shallow, 1.608F, 1.16F, 1.103F);
   }

   private boolean foamy;

   private int surf(int colour, int c, int hx, int hz, float open) {
      this.foamy = false;
      float strength = Math.min(1.0F, Math.max(0.0F, (open - 1.8F) / 1.5F)) * (float)this.style.get(Style.SURF);
      int shore = this.day.shore[c];
      if (strength <= 0.0F || shore > 60) {
         return colour;
      }

      int n = Patterns.SHORE[(hz >> 1 & Patterns.MASK) * Patterns.SIDE + (hx >> 1 & Patterns.MASK)];
      float d = shore * 0.2F - 0.5F - ((n & 255) / 255.0F - 0.35F) * 1.1F;
      if (d < 0.75F + 0.35F * SWELL[n >> 8 & 255] + (this.px < 4 ? 0.35F : 0.0F)) {
         this.foamy = strength > 0.5F;
         return blend(colour, 0xFFFBE8, (int)(220.0F * strength));
      }

      float spots = (n >>> 24) / 255.0F;
      for (int k = 0; k < 2; k++) {
         float f = k * 0.5F + (n >> 16 & 255) / 255.0F * 1.6F;
         f -= (int)f;
         float line = 7.5F * (1.0F - f) + 0.9F;
         if (Math.abs(d - line) < 0.28F + 0.35F * f && spots > 0.62F - 0.38F * f) {
            colour = blend(colour, 0xF6FCF4, (int)((0.25F + 0.6F * f) * strength * 256.0F));
         } else if (d > line && d < line + 1.2F && spots > 0.35F) {
            colour = blend(colour, 0xFFFFFF, (int)(25.0F * f * strength));
         }
      }

      return colour;
   }

   private static final float[] SWELL = new float[256];

   static {
      for (int i = 0; i < 256; i++) {
         SWELL[i] = (float)Math.sin(i / 255.0 * 9.0);
      }
   }

   private int inLight(int colour, int column) {
      return this.moonlit > 0.0F ? pixel(this.light(colour, 1.0F, 1.0F, 1.0F, (this.land.light[column] & 15) * 14 / 15), 256) : 0xFF000000 | colour;
   }

   private void finish(int firstColumn, int firstRow, int blocks, int step, int[] out) {
      int n = blocks * this.px;
      int ink = (int)(this.style.get(Style.INK) * 256.0);
      int drop = (int)Math.round(this.style.get(Style.INK_DROP) * 16.0);
      int[] curve = this.style.get(Style.CONTRAST) > 0.0 ? this.curve() : null;
      int[] row = step > 1 ? this.lineOf(n) : out;
      if (this.hazed && !this.bare) {
         this.useHaze();
      }

      for (int z = 0; z < n; z++) {
         int at = (z + this.rim) * this.side + this.rim;
         int to = step > 1 ? 0 : z * n;
         if (this.anyWet && !this.mapTops) {
            for (int x = 0; x < n; x++) {
               row[to + x] = this.wet[at + x] != 0 ? this.sea[at + x] : this.colour[at + x];
            }
         } else {
            System.arraycopy(this.colour, at, row, to, n);
         }

         if (ink > 0) {
            this.ink(at, row, to, n, ink, drop);
         }

         if (curve != null) {
            for (int x = to; x < to + n; x++) {
               int c = row[x];
               row[x] = c & 0xFF000000 | curve[c >> 16 & 255] << 16 | curve[c >> 8 & 255] << 8 | curve[c & 255];
            }
         }

         if (this.hazed && this.bare) {
            this.empty(firstColumn - this.land.x, firstRow - this.land.z + z / this.px, row, to, n);
         } else if (this.hazed) {
            this.haze(firstColumn - this.land.x, firstRow - this.land.z, z, at, row, to, n);
         }

         if (step > 1) {
            this.smaller(row, z, n, step, out);
         }
      }
   }

   private final int[] hazeAt = new int[Land.HIGHEST - Land.LOWEST + 1];

   private void useHaze() {
      for (int i = 0; i < this.hazeAt.length; i++) {
         int y = SEA + (i + Land.LOWEST - SEA) * this.land.scale;
         this.hazeAt[i] = Math.max(0, Math.min(256, (this.look.hazeTop - y) * 256 / this.look.hazeDeep));
      }
   }

   private void haze(int firstColumn, int firstRow, int z, int at, int[] row, int to, int n) {
      int px = this.px;
      int lamps = (int)Math.round(this.style.get(Style.HAZE_LAMPS) * 256.0);
      int chunk = -1;
      boolean known = false;
      int along = (firstRow * px + z) * 64 + 32;
      int shift = (px & px - 1) == 0 ? 6 + Integer.numberOfTrailingZeros(px) : 0;
      int[] hazeAt = this.hazeAt;
      int[] haze = this.air.haze;
      int[] fog = this.air.fog;
      for (int x = 0; x < n; x++) {
         int c = row[to + x];
         int column = firstColumn + x / px;
         if (c == 0) {
            if (!this.look.open && column >> 4 != chunk) {
               chunk = column >> 4;
               known = this.land.known(column, firstRow + z / px);
            }

            if (known) {
               row[to + x] = this.nothing(column, firstRow + z / px);
            }

            continue;
         }

         int tall = this.tall[at + x];
         int deep = hazeAt[Math.max(0, Math.min(hazeAt.length - 1, (tall >> 4) - Land.LOWEST))];
         if (deep != 0) {
            int from = along + ((tall - SEA * 16) * this.rise >> 4);
            from = shift > 0 ? from >> shift : from / (64 * px);
            int square = this.air.at(column, from);
            int much = haze[square] * deep >> 12;
            c = blend(c, fog[square], c >>> 24 == LAMP ? much * lamps >> 8 : much);
         }

         row[to + x] = 0xFF000000 | c;
      }
   }

   private void empty(int firstColumn, int landRow, int[] row, int to, int n) {
      int chunk = -1;
      boolean known = false;
      for (int x = 0; x < n && !this.look.open; x++) {
         int column = firstColumn + x / this.px;
         if (row[to + x] == 0 && column >> 4 != chunk) {
            chunk = column >> 4;
            known = this.land.known(column, landRow);
         }

         if (row[to + x] == 0 && known) {
            row[to + x] = this.nothing(column, landRow);
         }
      }
   }

   private int nothing(int column, int landRow) {
      int c = this.air.fog[this.air.at(column, landRow)];
      return 0xFF000000 | (this.look.ownSkybox() ? c : c & 0xF8F8F8);
   }

   private int[] line = new int[0];
   private int[] sums = new int[0];

   private int[] lineOf(int n) {
      if (this.line.length < n) {
         this.line = new int[n];
         this.sums = new int[n * 4];
      }

      return this.line;
   }

   private void smaller(int[] row, int z, int n, int step, int[] out) {
      int[] sum = this.sums;
      int small = n / step;
      if (z % step == 0) {
         Arrays.fill(sum, 0);
      }

      for (int x = 0; x < small * step; x++) {
         int c = row[x];
         if (c != 0) {
            int k = x / step * 4;
            sum[k] += c >> 16 & 255;
            sum[k + 1] += c >> 8 & 255;
            sum[k + 2] += c & 255;
            sum[k + 3]++;
         }
      }

      if (z % step == step - 1) {
         for (int x = 0; x < small; x++) {
            int k = x * 4;
            int many = sum[k + 3];
            out[z / step * small + x] = many * 2 < step * step ? 0
               : 0xFF000000 | sum[k] / many << 16 | sum[k + 1] / many << 8 | sum[k + 2] / many;
         }
      }
   }

   private void ink(int at, int[] row, int to, int n, int ink, int drop) {
      short[] tall = this.tall;
      int up = this.side;
      int line = this.style.rgb(Style.INK_COLOUR);
      for (int x = 0; x < n; x++) {
         int i = at + x;
         int h = tall[i];
         int most = Math.max(Math.max(tall[i - 1], tall[i + 1]), Math.max(tall[i - up], tall[i + up])) - h;
         if (most > drop && h != EMPTY_HEIGHT) {
            most = Math.max(Math.max(tall[i - 1], tall[i + 1]), Math.max(tall[i - up], h + (tall[i + up] - h) * 9 / 10)) - h;
            if (most > drop) {
               int m = Math.min(256, (most - drop + 16) * 4);
               int c = row[to + x];
               int dark = blend((c >> 16 & 255) * 77 >> 8 << 16 | (c >> 8 & 255) * 72 >> 8 << 8 | (c & 255) * 92 >> 8, line, 115);
               row[to + x] = 0xFF000000 | blend(c, dark, (90 + (141 * m >> 8)) * ink >> 8);
               if (this.bare && this.wet[i] == 0) {
                  this.kinds[i] &= ~LiveLand.SUNNY;
               }
            }
         }
      }
   }

   private int[] curve() {
      double power = 1.0 + this.style.get(Style.CONTRAST);
      int[] out = new int[256];
      for (int i = 0; i < 256; i++) {
         double v = i / 255.0;
         double middle = 0.36;
         v = v < middle ? middle * Math.pow(v / middle, power) : 1.0 - (1.0 - middle) * Math.pow((1.0 - v) / (1.0 - middle), power);
         out[i] = (int)Math.round(v * 255.0);
      }

      return out;
   }

   private void sheet(int blocks, int step, WaterSheet sheet) {
      int n = blocks * this.px / step;
      if (!this.anyWet) {
         sheet.nothing(n * n);
         return;
      }

      sheet.start(n * n);
      int cells = Math.min(2, this.px);
      for (int z = 0; z < n; z++) {
         int at = (z * step + this.rim) * this.side + this.rim;
         for (int x = 0; x < n; x++) {
            int i = at + x * step;
            int w = this.wet[i];
            if (w == 0) {
               continue;
            }

            int c = (w & ~FALLING) - 1;
            int height = this.mapTops ? this.wetTall[i] : this.tall[i] >> 4;
            boolean sun = !this.shadows || (this.day.on(c, height, this.land.wide) >> ((x * step % this.px * cells / this.px) * 2) & 3) <= Daylight.MOSTLY;
            int water = WaterSheet.WET | this.day.shore[c] * 8 / Daylight.STEP | (sun ? WaterSheet.SUN : 0)
               | ((w & FALLING) != 0 ? WaterSheet.FALL : 0) | (this.land.light[c] & 15) << 10 | (this.land.cover[c] < 0 ? WaterSheet.COVERED : 0);
            if (sheet.isMoving()) {
               int m = Motion.water(water, this.mapTops ? this.depthOf(c) : this.wetTall[i], this.day.open[c] / Daylight.STEP);
               if (m != 0) {
                  sheet.move(z * n + x, n * n, m);
               }
            } else {
               sheet.bed[z * n + x] = this.mapTops ? this.bedOf(c) : this.colour[i] & 0xFFFFFF | this.wetTall[i] << 24;
               sheet.water[z * n + x] = (short)water;
               sheet.any = true;
            }
         }
      }
   }

   private LiveLand live(int x, int z, int blocks) {
      int n = blocks * this.px;
      int[] out = new int[n * n];
      boolean plain = this.style.get(Style.PLAIN_WATER) >= 1.0;
      for (int row = 0; row < n; row++) {
         int at = (row + this.rim) * this.side + this.rim;
         for (int k = 0; k < n; k++) {
            int i = at + k;
            int tall = this.tall[i];
            if (this.colour[i] == 0 && this.wet[i] == 0) {
               continue;
            }

            int w = this.wet[i];
            int c = (w & ~FALLING) - 1;
            out[row * n + k] = w == 0 || this.land.cover[c] < 0 ? LiveLand.land(tall, w == 0 ? this.kinds[i] & 255 : this.land.light[c] & 15)
               : this.ownBare ? LiveLand.painted(tall >> 4, this.day.shore[c], this.mapTops ? this.depthOf(c) : this.wetTall[i], this.day.open[c] / Daylight.STEP,
                  this.land.light[c] & 15, (w & FALLING) != 0) | (this.mapTops || plain || (w & FALLING) != 0 ? 0 : this.kinds[i] & LiveLand.FOAM) << 16
               : LiveLand.water(tall >> 4, this.shoreNear(i, c), this.wetTall[i], this.land.light[c] & 15, (w & FALLING) != 0, this.day.shore[c], this.flow(c));
         }
      }

      return LiveLand.of(out, this.air(x, z, blocks), this.squares(x, z, blocks), this.land, x, z, blocks, this.px, this.style);
   }

   private int[] air(int x, int z, int blocks) {
      if (!this.aired() && !this.gameBare) {
         return new int[0];
      }

      int many = blocks / LiveLand.SQUARE;
      int wide = LiveLand.SQUARE * this.px;
      int[] out = new int[many * many * 2];
      for (int i = 0; i < many * many; i++) {
         int at = -1;
         for (int k = 0; k < wide * wide && at < 0; k++) {
            int j = (k + wide * wide / 2 + wide / 2) % (wide * wide);
            int p = (this.rim + i / many * wide + j / wide) * this.side + this.rim + i % many * wide + j % wide;
            at = this.colour[p] != 0 || this.wet[p] != 0 ? p : -1;
         }

         if (at >= 0) {
            int along = (at / this.side - this.rim) * 64 + 32 + ((this.tall[at] - SEA * 16) * this.rise >> 4);
            int row = Math.max(0, Math.min(this.land.deep - 1, z - this.land.z + Math.floorDiv(along, 64 * this.px)));
            int column = x - this.land.x + (at % this.side - this.rim) / this.px;
            if (this.gameBare) {
               row = Math.max(3, Math.min(this.land.deep - 4, row));
               out[i * 2] = LiveLand.fog(Shader.multiply(this.options.water(), this.tint(Look.TINT_WATER, row * this.land.wide + column)), 1.0);
               int w = this.wet[at];
               out[i * 2 + 1] = 0xFF000000 | (w == 0 ? 15 : Math.min(15, this.day.open[(w & ~FALLING) - 1] / Daylight.STEP));
               continue;
            }

            int square = this.air.at(column, row);
            out[i * 2] = LiveLand.fog(this.air.fog[square], this.hazed ? this.air.haze[square] / 4096.0 : 0.0);
            out[i * 2 + 1] = LiveLand.hue(this.air.tint, square * 3);
         }
      }

      return out;
   }

   private int[] squares(int x, int z, int blocks) {
      int many = blocks / LiveLand.SQUARE;
      int[] out = new int[many * many];
      Arrays.fill(out, LiveLand.NO_BIOME);
      for (int dz = 0; dz < many * LiveLand.SQUARE; dz++) {
         for (int dx = 0; dx < many * LiveLand.SQUARE; dx++) {
            int at = (this.rim + dz * this.px + this.px / 2) * this.side + this.rim + dx * this.px + this.px / 2;
            if (this.colour[at] == 0 && this.wet[at] == 0) {
               continue;
            }

            int along = (dz * this.px + this.px / 2) * 64 + 32 + ((this.tall[at] - SEA * 16) * this.rise >> 4);
            int row = Math.max(0, Math.min(this.land.deep - 1, z - this.land.z + Math.floorDiv(along, 64 * this.px)));
            int c = row * this.land.wide + x - this.land.x + dx;
            int to = dz / LiveLand.SQUARE * many + dx / LiveLand.SQUARE;
            int biome = this.land.biome[c];
            if (biome >= 0 && (LiveLand.biome(out[to]) < 0 || (dz & 3) == 2 && (dx & 3) == 2)) {
               out[to] = out[to] & ~LiveLand.NO_BIOME | biome;
            }

            if (this.land.height[c] == this.land.ground[c] && Surface.fireflies(this.land.light[c])) {
               out[to] |= LiveLand.FIREFLIES;
            }

            if ((this.land.top[c] & Surface.LAVA) != 0 && this.wet[at] == 0) {
               out[to] |= 1 << 16 + (dz & 3) * 4 + (dx & 3);
            }
         }
      }

      return out;
   }

   int flow(int c) {
      Land l = this.land;
      int own = Surface.level(l.light[c]);
      if (own == 0) {
         return 0;
      }

      int[] to = {0, 0};
      for (int k = 0; k < 8; k += 2) {
         int b = c + ROUND_Z[k] * l.wide + ROUND_X[k];
         if (b < 0 || b >= l.height.length || l.height[b] == Land.NOTHING) {
            continue;
         }

         int down = l.height[b] < l.height[c] ? 8 - own : l.height[b] > l.height[c] ? (l.height[b] != l.ground[b] ? -own : 0)
            : l.height[b] != l.ground[b] ? Surface.level(l.light[b]) - own : 0;
         to[0] += ROUND_X[k] * down;
         to[1] += ROUND_Z[k] * down;
      }

      return LiveLand.flow(to[0], to[1]);
   }

   private static final int[] ROUND_X = {1, 1, 0, -1, -1, -1, 0, 1};
   private static final int[] ROUND_Z = {0, 1, 1, 1, 0, -1, -1, -1};

   private int shoreNear(int i, int column) {
      if (this.day.shore[column] > 4 * Daylight.STEP) {
         return 0;
      }

      for (int r = 1; r <= 3; r++) {
         if (r * this.px % 2 != 0) {
            continue;
         }

         int step = r * this.px / 2;
         for (int k = 0; k < 8 && step > 0; k++) {
            int j = i + step * (ROUND_Z[k] * this.side + ROUND_X[k]);
            if (this.wet[j] == 0 && this.colour[j] != 0) {
               return r;
            }
         }
      }

      return 0;
   }

   private int bedOf(int column) {
      int t = this.land.top[column];
      return (t == 0 ? 0x1A2430 : this.solid(this.tinted(t, column), 0)) | this.depthOf(column) << 24;
   }

   private int depthOf(int column) {
      return Math.max(0, Math.min(255, (this.land.height[column] - this.land.ground[column]) * 4));
   }
}
