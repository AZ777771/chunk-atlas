package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecentSeedsTest {
   @Test
   void newestFirstWithNoDuplicates() {
      List<String> list = RecentSeeds.with(List.of("1", "2", "3"), "2");
      assertEquals(List.of("2", "1", "3"), list);
      assertEquals(List.of("9", "2", "1", "3"), RecentSeeds.with(list, " 9 "));
   }

   @Test
   void atMostEight() {
      List<String> list = List.of();
      for (int i = 1; i <= 12; i++) {
         list = RecentSeeds.with(list, Integer.toString(i));
      }

      assertEquals(8, list.size());
      assertEquals("12", list.get(0));
      assertEquals("5", list.get(7));
   }

   @Test
   void blankChangesNothing() {
      assertEquals(List.of("1"), RecentSeeds.with(List.of("1"), "  "));
      assertEquals(List.of("1"), RecentSeeds.with(List.of("1"), null));
   }

   @Test
   void parseDropsBlanksRepeatsAndExtras() {
      assertEquals(List.of("a", "b"), RecentSeeds.parse("a\n\n b \na\n"));
      assertEquals(8, RecentSeeds.parse("1\n2\n3\n4\n5\n6\n7\n8\n9\n10\n").size());
   }

   @Test
   void savedAndForgotten(@TempDir Path home) {
      assertTrue(RecentSeeds.load(home).isEmpty());
      RecentSeeds.remember(home, "-42");
      RecentSeeds.remember(home, "cactus");
      assertEquals(List.of("cactus", "-42"), RecentSeeds.load(home));
      RecentSeeds.forget(home);
      assertTrue(RecentSeeds.load(home).isEmpty());
      assertTrue(!Files.exists(home.resolve("recent_seeds.txt")));
   }

   @Test
   void aWordAndItsNumberAreOneEntryKeptAsTypedFirst() {
      List<String> list = RecentSeeds.with(List.of(), "cactus");
      list = RecentSeeds.with(list, Long.toString(SeedMapSettings.parseSeed("cactus")));
      assertEquals(List.of("cactus"), list);
      list = RecentSeeds.with(List.of("7", "042"), "42");
      assertEquals(List.of("042", "7"), list);
      assertEquals(List.of("042"), RecentSeeds.parse("042\n42\n"));
   }

   @Test
   void aFileThatCannotBeReadIsSetAsideNotOverwritten(@TempDir Path home) throws Exception {
      byte[] bad = {'1', '2', '\n', (byte)0xFF, (byte)0xFE, '\n', '9', '\n'};
      Files.write(home.resolve("recent_seeds.txt"), bad);
      assertTrue(RecentSeeds.load(home).isEmpty());
      assertTrue(!Files.exists(home.resolve("recent_seeds.txt")));
      assertTrue(java.util.Arrays.equals(bad, Files.readAllBytes(home.resolve("recent_seeds.txt.broken"))));
      assertEquals(List.of("5"), RecentSeeds.remember(home, "5"));
      assertTrue(java.util.Arrays.equals(bad, Files.readAllBytes(home.resolve("recent_seeds.txt.broken"))));
      assertTrue(!Files.exists(home.resolve("recent_seeds.txt.tmp")));
   }
}
