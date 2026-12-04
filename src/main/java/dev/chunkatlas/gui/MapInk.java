package dev.chunkatlas.gui;

public final class MapInk {
   static final int NOT_MADE = 0xFF14161B;
   static final int SELECTED = 0x8FB8FF;
   static final int PASTE = 0xC8DCFF;
   static final int GONE = NOT_MADE & 0xFFFFFF;
   static final int DESELECT = 0xFF6B6B;
   static final int MATCH = 0xFFD84A;
   static final int KEPT = 0x7EE07E;
   static final int DIMMED = 0x0A0C10;
   static final int GUARD = 0x7EE07E;
   static final int GUARD_EDGE = 0x667EE07E;
   static final int SKIPPED = 0xFFD84A;
   static final int DRAG = 0x30000000;
   static final int BRUSH = 0x28000000;
   static final int GRID = 0x14FFFFFF;
   static final int GRID_EDIT = 0x1AFFFFFF;
   static final int REGIONS = 0x38FFFFFF;
   static final int REGIONS_EDIT = 0x52FFFFFF;
   static final int ASKED = 0x1AFFFFFF;
   static final int POINTED = 0xB0FFFFFF;
   static final int MEASURE = 0xFFFFD84A;
   static final int BORDER = 0xFFFF5555;
   public static final int INK = 0xFF000000;
   static final int PORTAL_SHADOW = 0x73000000;
   static final int MOB_EDGE = 0xF0101010;
   static final int WITHOUT_VALUE = 0x90101418;
   static final int WITHOUT = 0xFF2A2E36;
   static final int HEAT = 0xC0000000;
   static final int PICTURE_SPAWN = 0xFFD84A;
   static final int PICTURE_YOU = 0xFFFFFF;
   static final int SEED_DIM = 0xB8000000;
   static final int SLIME = 0xD058E05A;
   static final int FOUND = 0xFF8FB8FF;
   static final int STAR = 0xFFFFD84A;
   static final int STAR_LIGHT = 0xFFF6C0;
   static final int DEATH = 0xFF474F52;
   static final int ARROW = 0xFFFFFFFF;

   public static final int EDGE = 0xFFFFFFFF;
   static final int HELD = 0xEBFFFFFF;
   static final int PASTE_BAND = 0x28000000;
   static final int PASTE_RING = 0x66000000;
   static final int PASTE_BAND_EDGE = 0x40000000;
   static final int PASTE_HATCH = 0x1A000000;
   static final int PASTE_DOT = 0xB4000000;
   static final int SMALL_TERRAIN = 0x14000000;
   static final int SMALL_BARE = 0x90000000;
   static final int SMALL = 0x50000000;
   static final int SMALL_WARNED = 0x40000000;
   static final int SMALL_WARNED_DOT = 0xA0000000;
   static final int[] LEVELS = {0x5AD65A, 0xFFD84A, 0xE8903A, 0xA0A0A0};
   static final int[] REASONS = {0x8FB8FF, 0xFF7AD1, 0x2EC4A0, 0xC58FFF, 0xA0A0A0};
   static final int[] STEPS = {0x3A3A8A, 0x2E9A8A, 0x9AD04A, 0xF0D040, 0xE8603A};
   public static final int MINI_LIGHT = 0x80000000;
   public static final int MINI_GRID = 0x60000000;
   public static final int SAMPLE_WATER = 0x3B5FB5;
   public static final int SAMPLE_SAND = 0xD9CB8E;
   public static final int SAMPLE_STONE_DARK = 0x6A6A6A;
   public static final int SAMPLE_STONE = 0x7C7C7C;
   public static final int SAMPLE_GRASS_DARK = 0x4C7A33;
   public static final int SAMPLE_GRASS = 0x5C8A3A;

   private MapInk() {
   }
}
