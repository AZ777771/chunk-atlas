package dev.chunkatlas.minimap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PartialConfigTest {
   @Test
   void twoFieldsAreReadAndTheRestIsDefault() {
      Config c = Config.fromText("{\"size\":\"LARGE\",\"opacity\":0.5}");
      assertEquals(Config.Size.LARGE, c.size);
      assertEquals(0.5F, c.opacity);
      Config expected = new Config();
      expected.size = Config.Size.LARGE;
      expected.opacity = 0.5F;
      assertEquals(expected.toText(), c.toText());
   }

   @Test
   void anUnknownFieldIsIgnored() {
      Config c = Config.fromText("{\"size\":\"LARGE\",\"someFutureThing\":{\"a\":1}}");
      Config expected = new Config();
      expected.size = Config.Size.LARGE;
      assertEquals(expected.toText(), c.toText());
   }

   @Test
   void anEmptyFileOrEmptyObjectIsAllDefaults() {
      assertNull(Config.fromText(""));
      assertNotNull(Config.fromText("{}"));
      assertEquals(new Config().toText(), Config.fromText("{}").toText());
   }
}
