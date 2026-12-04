package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFilesTest {
   @TempDir
   Path dir;

   @Test
   void theRuleForEachCase() {
      assertEquals(SettingsFiles.Action.MOVE, SettingsFiles.decide(true, false, true, false, false));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(false, true, true, false, false));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(true, true, true, false, false));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(false, false, true, false, false));
      assertEquals(SettingsFiles.Action.SKIP, SettingsFiles.decide(true, false, false, false, false));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(true, true, false, false, false));
      assertEquals(SettingsFiles.Action.MOVE, SettingsFiles.decide(true, true, true, true, false));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(true, true, true, true, true));
      assertEquals(SettingsFiles.Action.NOTHING, SettingsFiles.decide(true, true, false, true, false));
   }

   @Test
   void anEmptyNewFileGivesWayToAnOldOneWithContent() throws Exception {
      Path old = Files.writeString(this.dir.resolve("old.json"), "{\"a\":1}");
      Path fresh = Files.writeString(this.dir.resolve("new.json"), "");
      assertTrue(SettingsFiles.moveOnce(old, fresh, s -> {
      }));
      assertEquals("{\"a\":1}", Files.readString(fresh));
      assertFalse(Files.exists(old));
      Path emptyOld = Files.writeString(this.dir.resolve("old2.json"), "");
      Path emptyNew = Files.writeString(this.dir.resolve("new2.json"), "");
      assertFalse(SettingsFiles.moveOnce(emptyOld, emptyNew, s -> {
      }));
      assertTrue(Files.exists(emptyOld));
   }

   @Test
   void aCopyGoesThroughATemporaryFileAndAnOldLeftoverIsRemoved() throws Exception {
      Path old = Files.writeString(this.dir.resolve("old.json"), "whole content");
      Path fresh = this.dir.resolve("out").resolve("new.json");
      Files.createDirectories(fresh.getParent());
      SettingsFiles.copyInto(old, fresh);
      assertEquals("whole content", Files.readString(fresh));
      assertFalse(Files.exists(fresh.resolveSibling("new.json.tmp")));
      Path other = this.dir.resolve("out").resolve("other.json");
      Path half = Files.writeString(this.dir.resolve("out").resolve("other.json.tmp"), "who");
      Path old2 = Files.writeString(this.dir.resolve("old2.json"), "whole content");
      assertTrue(SettingsFiles.moveOnce(old2, other, s -> {
      }));
      assertEquals("whole content", Files.readString(other));
      assertFalse(Files.exists(half));
      Path profiles = Files.createDirectories(this.dir.resolve("p"));
      Path leftover = Files.writeString(profiles.resolve("X.profile.tmp"), "who");
      SettingsFiles.moveProfiles(this.dir.resolve("none"), profiles, s -> {
      });
      assertFalse(Files.exists(leftover));
   }

   @Test
   void anOldSymbolicLinkIsCopiedAndTheLinkStays() throws Exception {
      Path target = Files.writeString(this.dir.resolve("real.json"), "linked content");
      Path old = this.dir.resolve("old.json");
      try {
         Files.createSymbolicLink(old, target);
      } catch (java.io.IOException | UnsupportedOperationException e) {
         org.junit.jupiter.api.Assumptions.abort("no symbolic links here");
      }

      Path fresh = this.dir.resolve("new").resolve("minimap.json");
      assertTrue(SettingsFiles.moveOnce(old, fresh, s -> {
      }));
      assertEquals("linked content", Files.readString(fresh));
      assertFalse(Files.isSymbolicLink(fresh));
      assertTrue(Files.isSymbolicLink(old));
      assertEquals("linked content", Files.readString(target));
   }

   @Test
   void theLogNamesNoPath() throws Exception {
      Path old = Files.createDirectory(this.dir.resolve("old.properties"));
      List<String> log = new ArrayList<>();
      SettingsFiles.moveOnce(old, this.dir.resolve("x").resolve("new.properties"), log::add);
      Path blocker = Files.writeString(this.dir.resolve("blocker"), "x");
      Path old2 = Files.writeString(this.dir.resolve("old2.properties"), "a");
      SettingsFiles.moveOnce(old2, blocker.resolve("new.properties"), log::add);
      assertEquals(2, log.size());
      for (String line : log) {
         assertFalse(line.contains(this.dir.toString()), line);
         assertFalse(line.replace(SettingsFiles.FOLDER + "/", "").contains("/"), line);
      }
   }

   @Test
   void anOldFileIsMovedOnce() throws Exception {
      Path old = Files.writeString(this.dir.resolve("old.json"), "{\"a\":1}");
      Path fresh = this.dir.resolve("config").resolve("chunkatlas").resolve("minimap.json");
      List<String> log = new ArrayList<>();
      assertTrue(SettingsFiles.moveOnce(old, fresh, log::add));
      assertEquals("{\"a\":1}", Files.readString(fresh));
      assertFalse(Files.exists(old));
      assertFalse(SettingsFiles.moveOnce(old, fresh, log::add));
      assertTrue(log.isEmpty());
   }

   @Test
   void theNewFileWinsAndTheOldIsLeftAlone() throws Exception {
      Path old = Files.writeString(this.dir.resolve("old.json"), "old");
      Path fresh = Files.writeString(this.dir.resolve("new.json"), "new");
      assertFalse(SettingsFiles.moveOnce(old, fresh, s -> {
      }));
      assertEquals("new", Files.readString(fresh));
      assertEquals("old", Files.readString(old));
   }

   @Test
   void neitherFileIsNothing() {
      assertFalse(SettingsFiles.moveOnce(this.dir.resolve("a"), this.dir.resolve("b"), s -> {
      }));
      assertFalse(Files.exists(this.dir.resolve("b")));
   }

   @Test
   void anOldFileThatCannotBeReadIsLeftAndSaidOnce() throws Exception {
      Path old = Files.createDirectory(this.dir.resolve("old.properties"));
      Path fresh = this.dir.resolve("new.properties");
      List<String> log = new ArrayList<>();
      assertFalse(SettingsFiles.moveOnce(old, fresh, log::add));
      assertTrue(Files.isDirectory(old));
      assertFalse(Files.exists(fresh));
      assertEquals(1, log.size());
   }

   @Test
   void everyOldProfileMovesAndANewOneOfTheSameNameStays() throws Exception {
      Path oldDir = Files.createDirectories(this.dir.resolve("home").resolve("profiles"));
      Files.writeString(oldDir.resolve("A.profile"), "old a");
      Files.writeString(oldDir.resolve("B.profile"), "old b");
      Path newDir = Files.createDirectories(this.dir.resolve("config").resolve("profiles"));
      Files.writeString(newDir.resolve("B.profile"), "new b");
      SettingsFiles.moveProfiles(oldDir, newDir, s -> {
      });
      assertEquals("old a", Files.readString(newDir.resolve("A.profile")));
      assertEquals("new b", Files.readString(newDir.resolve("B.profile")));
      assertEquals("old b", Files.readString(oldDir.resolve("B.profile")));
      assertFalse(Files.exists(oldDir.resolve("A.profile")));
   }
}
