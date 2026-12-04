package dev.kryptx.stockframe.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScreenLookTest {

    // Vanilla DyeColor texture colours (the screen backgrounds) and the renderer's own colours.
    private static final int WHITE_BG = 0xFFF9FFFE;
    private static final int YELLOW_BG = 0xFFFED83D;
    private static final int LIGHT_BLUE_BG = 0xFF3AB3DA;
    private static final int BLACK_BG = 0xFF1D1D21;
    private static final int DEFAULT_FACE = 0xFF101A26;
    private static final int LIGHT_TEXT = 0xFFD8DEE9;
    private static final int DARK_TEXT = 0xFF1D1D21;
    private static final int ITEM_AMOUNT = 0xFF5CE1E6;
    private static final int ENERGY_AMOUNT = 0xFFFFD166;

    @Test
    void outOfRangeColoursBecomeDefault() {
        ScreenLook look = new ScreenLook(16, -7);
        assertEquals(ScreenLook.DEFAULT, look.background());
        assertEquals(ScreenLook.DEFAULT, look.text());
        assertTrue(look.isDefault());
        assertEquals(3, new ScreenLook(3, 15).background());
        assertEquals(15, new ScreenLook(3, 15).text());
    }

    @Test
    void coloursAreSavedByDyeName() {
        assertEquals("light_blue", ScreenLook.name(3));
        assertEquals("black", ScreenLook.name(15));
        assertEquals("default", ScreenLook.name(ScreenLook.DEFAULT));
        assertEquals(3, ScreenLook.parse("light_blue"));
        assertEquals(ScreenLook.DEFAULT, ScreenLook.parse("default"));
        assertEquals(ScreenLook.DEFAULT, ScreenLook.parse("no_such_colour"));
        for (int i = 0; i < 16; i++) {
            assertEquals(i, ScreenLook.parse(ScreenLook.name(i)));
        }
    }

    @Test
    void defaultTextIsLightOnDarkAndDarkOnLight() {
        assertEquals(LIGHT_TEXT, ScreenLook.pick(DEFAULT_FACE, LIGHT_TEXT, DARK_TEXT));
        assertEquals(LIGHT_TEXT, ScreenLook.pick(BLACK_BG, LIGHT_TEXT, DARK_TEXT));
        assertEquals(DARK_TEXT, ScreenLook.pick(WHITE_BG, LIGHT_TEXT, DARK_TEXT));
        assertEquals(DARK_TEXT, ScreenLook.pick(YELLOW_BG, LIGHT_TEXT, DARK_TEXT));
        assertEquals(DARK_TEXT, ScreenLook.pick(LIGHT_BLUE_BG, LIGHT_TEXT, DARK_TEXT));
    }

    @Test
    void amountsKeepTheirColourWhenAlreadyReadable() {
        // The default screen must look exactly as before colours could be picked.
        assertEquals(ITEM_AMOUNT, ScreenLook.readableOn(ITEM_AMOUNT, DEFAULT_FACE));
        assertEquals(ENERGY_AMOUNT, ScreenLook.readableOn(ENERGY_AMOUNT, BLACK_BG));
    }

    @Test
    void amountsAreDarkenedOnLightBackgroundsUntilReadable() {
        for (int amount : new int[] {ITEM_AMOUNT, ENERGY_AMOUNT}) {
            for (int background : new int[] {WHITE_BG, YELLOW_BG}) {
                int shade = ScreenLook.readableOn(amount, background);
                assertTrue(ScreenLook.contrast(shade, background) >= ScreenLook.MIN_CONTRAST,
                        Integer.toHexString(amount) + " on " + Integer.toHexString(background));
                assertTrue(ScreenLook.luminance(shade) < ScreenLook.luminance(amount), "must get darker, not lighter");
            }
        }
    }

    @Test
    void blendKeepsAlphaAndEnds() {
        assertEquals(0xFF5CE1E6, ScreenLook.blend(0xFF5CE1E6, 0xFF000000, 0));
        assertEquals(0xFF000000, ScreenLook.blend(0xFF5CE1E6, 0xFF000000, 1));
        assertEquals(0x80000000, ScreenLook.blend(0x80FFFFFF, 0xFF000000, 1));
    }

    @Test
    void contrastIsWcag() {
        assertEquals(21.0, ScreenLook.contrast(0xFF000000, 0xFFFFFFFF), 0.01);
        assertEquals(1.0, ScreenLook.contrast(0xFF3AB3DA, 0xFF3AB3DA), 0.0001);
    }

    @Test
    void casingAndBezelAreKeptByEveryChangeAndDefaultUntilSet() {
        ScreenLook twoColours = new ScreenLook(15, 4);
        assertEquals(ScreenLook.DEFAULT, twoColours.casing());
        assertEquals(ScreenLook.DEFAULT, twoColours.bezel());
        ScreenLook dyed = twoColours.withCasing(14).withBezel(11);
        assertEquals(new ScreenLook(15, 4, 14, 11), dyed);
        assertEquals(new ScreenLook(0, 4, 14, 11), dyed.withBackground(0));
        assertEquals(new ScreenLook(15, 5, 14, 11), dyed.withText(5));
        assertEquals(ScreenLook.DEFAULT, new ScreenLook(-1, -1, 99, -5).casing());
        assertEquals(ScreenLook.DEFAULT, new ScreenLook(-1, -1, 99, -5).bezel());
        assertTrue(ScreenLook.DEFAULT_LOOK.isDefault());
        assertFalse(ScreenLook.DEFAULT_LOOK.withBezel(0).isDefault());
        assertFalse(ScreenLook.DEFAULT_LOOK.withCasing(15).isDefault());
    }
}
