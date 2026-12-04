package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DevTourTest {
   @TempDir
   Path dir;

   @Test
   void fileAloneDoesNotStartATour() throws Exception {
      Path folder = Files.createDirectories(this.dir.resolve(".chunkatlas"));
      Path file = folder.resolve("tour.txt");
      String text = "home=" + this.dir.resolve("tour-home") + "\n";
      Files.writeString(file, text);
      Path log = folder.resolve("tour.log");
      Files.writeString(log, "kept");
      String before = System.getProperty("chunkatlas.tour");
      String home = System.getProperty("chunkatlas.home");
      try {
         System.clearProperty("chunkatlas.tour");
         assertFalse(DevTour.wanted(this.dir));
         System.setProperty("chunkatlas.tour", "false");
         assertFalse(DevTour.wanted(this.dir));
         assertEquals(text, Files.readString(file));
         assertEquals("kept", Files.readString(log));
         assertEquals(home, System.getProperty("chunkatlas.home"));
      } finally {
         if (before == null) {
            System.clearProperty("chunkatlas.tour");
         } else {
            System.setProperty("chunkatlas.tour", before);
         }
      }
   }
}
