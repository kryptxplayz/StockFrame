package dev.kryptx.stockframe.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DisplayNamesTest {

    @Test
    void theApotheosisGemKeyFromEp11BecomesGem() {
        assertTrue(DisplayNames.looksLikeKey("item.apotheosis.gem"));
        assertEquals("Gem", DisplayNames.readable("item.apotheosis.gem", "gem"));
    }

    @Test
    void otherRawKeysAreCaught() {
        assertTrue(DisplayNames.looksLikeKey("block.somemod.raw_thing"));
        assertTrue(DisplayNames.looksLikeKey("fluid_type.somemod.goo"));
        assertTrue(DisplayNames.looksLikeKey("item.mod-name.thing_2"));
    }

    @Test
    void realNamesPassThroughUnchanged() {
        for (String name : new String[] {"Raw Iron", "Diamond", "U-235", "Block of Coal", "Industrial Coolant",
                "Timeworn Fabric", "item", "Godforged Pearl", "Mk. II Drill", "1.5x Booster", ""}) {
            assertFalse(DisplayNames.looksLikeKey(name), name);
            assertEquals(name, DisplayNames.readable(name, "whatever"));
        }
    }

    @Test
    void pathsBecomeTitleCase() {
        assertEquals("Gem", DisplayNames.fromPath("gem"));
        assertEquals("Raw Gem Block", DisplayNames.fromPath("raw_gem_block"));
        assertEquals("Ores Tin", DisplayNames.fromPath("ores/tin"));
        assertEquals("Thing 2", DisplayNames.fromPath("thing_2"));
        assertEquals("_", DisplayNames.fromPath("_"));
    }
}
