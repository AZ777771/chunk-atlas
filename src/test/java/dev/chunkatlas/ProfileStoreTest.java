package dev.chunkatlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProfileStoreTest {
   private static Path home;

   @BeforeAll
   static void home() throws IOException {
      home = Files.createTempDirectory("profile-store");
      System.setProperty("chunkatlas.home", home.toString());
      ProfileStore.reload();
   }

   private static Path file(String name) {
      return home.resolve("profiles").resolve(name + ".profile");
   }

   @Test
   void aSavedProfileIsOneFileAndReadsBack() {
      Map<String, String> options = Map.of("s.map.unexplored", "2", "m.shape", "\"CIRCLE\"");
      assertTrue(ProfileStore.save("Tour", options));
      assertTrue(Files.isRegularFile(file("Tour")));
      assertEquals(options, ProfileStore.saved().get("Tour"));
   }

   @Test
   void savingAgainInAnotherLetterCaseReplacesTheSameProfile() throws IOException {
      assertTrue(ProfileStore.save("Same", Map.of("s.map.unexplored", "1")));
      assertEquals("Same", ProfileStore.existing("sAME"));
      assertTrue(ProfileStore.save("sAME", Map.of("s.map.unexplored", "2")));
      assertEquals("2", ProfileStore.saved().get("Same").get("s.map.unexplored"));
      assertFalse(ProfileStore.saved().containsKey("sAME"));
      try (var all = Files.list(home.resolve("profiles"))) {
         assertEquals(1, all.filter(p -> p.getFileName().toString().toLowerCase().startsWith("same")).count());
      }
   }

   @Test
   void anUnreadableFileIsSkippedAndLeftWhereItIs() throws IOException {
      assertTrue(ProfileStore.save("Good", Map.of("s.map.unexplored", "2")));
      Files.writeString(file("Broken"), "this is not a profile");
      Files.writeString(file("Vanilla"), vanillaText());
      Files.write(file("Bytes"), new byte[]{(byte)0xC3, (byte)0x28, 0, 1});
      ProfileStore.reload();
      assertTrue(ProfileStore.saved().containsKey("Good"));
      assertNull(ProfileStore.saved().get("Broken"));
      assertNull(ProfileStore.saved().get("Vanilla"));
      assertNull(ProfileStore.saved().get("Bytes"));
      assertTrue(Files.exists(file("Broken")));
      assertTrue(Files.exists(file("Vanilla")));
      assertTrue(Files.exists(file("Bytes")));
   }

   private static String vanillaText() {
      return dev.chunkatlas.engine.Profiles.toText(Map.of("s.map.unexplored", "2"));
   }

   @Test
   void deletingRemovesOnlyThatFile() {
      assertTrue(ProfileStore.save("One", Map.of("s.map.unexplored", "1")));
      assertTrue(ProfileStore.save("Two", Map.of("s.map.unexplored", "2")));
      assertTrue(ProfileStore.delete("One"));
      assertFalse(Files.exists(file("One")));
      assertTrue(Files.exists(file("Two")));
      assertEquals(List.of(true, false), List.of(ProfileStore.saved().containsKey("Two"), ProfileStore.saved().containsKey("One")));
   }

   @Test
   void aProfileFileWithAMissingOptionStillLoadsWithWhatItHas() throws IOException {
      Files.createDirectories(home.resolve("profiles"));
      Files.writeString(file("Older"), dev.chunkatlas.engine.Profiles.FILE_MARK + "\ns.map.unexplored=2\n");
      ProfileStore.reload();
      assertEquals(Map.of("s.map.unexplored", "2"), ProfileStore.saved().get("Older"));
   }
}
