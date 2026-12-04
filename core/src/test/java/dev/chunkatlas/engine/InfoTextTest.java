package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class InfoTextTest {
   private static int width(String s) {
      return s.length() * 6;
   }

   @Test
   void autoScaleGrowsWithTheMapWhenTheTextFits() {
      assertEquals(0.5F, InfoText.autoScale(50, 40), 0.001F);
      assertEquals(0.75F, InfoText.autoScale(80, 40), 0.001F);
      assertEquals(1.0F, InfoText.autoScale(110, 40), 0.001F);
      assertEquals(1.5F, InfoText.autoScale(200, 40), 0.001F);
   }

   @Test
   void autoScaleStepsDownUntilTheLongestLineFits() {
      assertEquals(1.0F, InfoText.autoScale(110, 100), 0.001F);
      assertEquals(0.75F, InfoText.autoScale(110, 140), 0.001F);
      assertEquals(0.5F, InfoText.autoScale(110, 300), 0.001F);
   }

   @Test
   void aLineThatFitsStaysOneLine() {
      assertEquals(List.of("12, 64, -30"), InfoText.wrap("12, 64, -30", 100, InfoTextTest::width));
   }

   @Test
   void aLongLineWrapsAtASpaceOntoASecondLine() {
      List<String> out = InfoText.wrap("1234, 64, -5678", 60, InfoTextTest::width);
      assertEquals(List.of("1234, 64,", "-5678"), out);
      for (String line : out) {
         assertTrue(width(line) <= 60, line);
      }
   }

   @Test
   void aSeparatorIsNotLeftDangling() {
      assertEquals(List.of("Lush Caves", "Day 12"), InfoText.wrap("Lush Caves · Day 12", 70, InfoTextTest::width));
   }

   @Test
   void aWordTooLongForTheRoomIsCutAtTheRoom() {
      List<String> out = InfoText.wrap("abcdefghijklmnop", 60, InfoTextTest::width);
      assertEquals(List.of("abcdefghij", "klmnop"), out);
   }

   private static int five(float scale) {
      return InfoText.boxHeight(5, scale);
   }

   @Test
   void fixedMapAndFiveLinesFitAShortScreen() {
      float scale = InfoText.fitScale(InfoText.autoScale(180, 40), 180, 240, InfoTextTest::five);
      assertEquals(1.0F, scale, 0.001F);
      assertTrue(180 + five(scale) <= 240);
   }

   @Test
   void enlargedMapAndFiveLinesFit() {
      float scale = InfoText.fitScale(InfoText.autoScale(177, 40), 177, 240, InfoTextTest::five);
      assertTrue(177 + five(scale) <= 240);
   }

   @Test
   void largeTextSettingStepsDownToFit() {
      float scale = InfoText.fitScale(1.5F, 180, 240, InfoTextTest::five);
      assertEquals(1.0F, scale, 0.001F);
   }

   @Test
   void roomyScreenKeepsTheScaleItHasToday() {
      assertEquals(1.5F, InfoText.fitScale(1.5F, 180, 480, InfoTextTest::five), 0.001F);
      assertEquals(0.75F, InfoText.fitScale(0.75F, 180, 480, InfoTextTest::five), 0.001F);
   }

   @Test
   void mapShrinksWhenEvenTheSmallestTextDoesNotFit() {
      float scale = InfoText.fitScale(1.5F, 200, 150, InfoTextTest::five);
      assertEquals(0.5F, scale, 0.001F);
      int box = InfoText.fitBox(200, 150, five(scale));
      assertTrue(box + five(scale) <= 150);
   }

   private static int ten(float scale) {
      return InfoText.boxHeight(10, scale);
   }

   @Test
   void tenLinesFitAShortScreenAtEveryMapSize() {
      for (int box : new int[]{80, 110, 140, 180}) {
         for (float wanted : InfoText.STEPS) {
            float scale = InfoText.fitScale(wanted, box, 240, InfoTextTest::ten);
            int map = InfoText.fitBox(box, 240, ten(scale));
            assertTrue(map + ten(scale) <= 240, box + " at " + wanted);
         }
      }
   }

   @Test
   void tenLinesStepTheTextDownOnAShortScreen() {
      assertEquals(1.0F, InfoText.fitScale(1.5F, 110, 240, InfoTextTest::ten), 0.001F);
   }
}
