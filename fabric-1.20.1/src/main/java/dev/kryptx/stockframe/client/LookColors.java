package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/**
 * The colours behind {@link ScreenLook}'s dye ids (Phase G): backgrounds use the dye's own colour (wool, concrete),
 * text uses the dye's sign-text colour, both from vanilla's {@link DyeColor}. Identical in every version folder.
 */
public final class LookColors {

    /** The default screen face: the navy of the front textures (SCREEN in tools/gen_monitor_assets.py). */
    public static final int DEFAULT_FACE = 0xFF101A26;
    /** Default text is whichever of these reads better on the background (light on the default face). */
    public static final int LIGHT_TEXT = 0xFFD8DEE9;
    public static final int DARK_TEXT = 0xFF1D1D21;

    private LookColors() {}

    public static int background(int dye) {
        return dye == ScreenLook.DEFAULT ? DEFAULT_FACE : 0xFF000000 | rgb(DyeColor.byId(dye));
    }

    /** The text colour for {@code dye}; the default depends on the background so it always reads. */
    public static int text(int dye, int background) {
        return dye == ScreenLook.DEFAULT
                ? ScreenLook.pick(background, LIGHT_TEXT, DARK_TEXT)
                : 0xFF000000 | DyeColor.byId(dye).getTextColor();
    }

    /**
     * Note screens: the colour of text with no "&" code. The default is white (as before Phase G2), or dark on a light
     * background.
     */
    public static int noteText(int dye, int background) {
        return dye == ScreenLook.DEFAULT
                ? ScreenLook.pick(background, 0xFFFFFFFF, DARK_TEXT)
                : 0xFF000000 | DyeColor.byId(dye).getTextColor();
    }

    /**
     * Default casing tint (v0.0.28). The casing textures are grey ({@code casing_e*} / {@code casing_back_e*}, drawn
     * by tools/gen_monitor_assets.py since v0.0.32: smooth, edge lines only where a screen is not joined), so tinting
     * them with this gives the slate look and tinting them with a dye gives a dyed casing with the same edges and vents.
     */
    public static final int DEFAULT_CASING = 0xFF323946;
    /** Default bezel tints: the original slate (storage screens) and brass (note screens). */
    public static final int DEFAULT_BEZEL = 0xFF4C566A;
    public static final int DEFAULT_NOTE_BEZEL = 0xFFB08D4A;

    /** The casing tint: the dye's own colour (as wool and concrete), or the original slate. */
    public static int casing(int dye) {
        return dye == ScreenLook.DEFAULT ? DEFAULT_CASING : 0xFF000000 | rgb(DyeColor.byId(dye));
    }

    /** The bezel tint: the dye's own colour, or slate (storage screens) / brass (note screens). */
    public static int bezel(int dye, boolean noteScreen) {
        if (dye == ScreenLook.DEFAULT) {
            return noteScreen ? DEFAULT_NOTE_BEZEL : DEFAULT_BEZEL;
        }
        return 0xFF000000 | rgb(DyeColor.byId(dye));
    }

    /** "Light Blue", or "Default" (vanilla's own colour names). */
    public static Component name(int dye) {
        return dye == ScreenLook.DEFAULT
                ? Component.translatable("screen.stockframe.look.default")
                : Component.translatable("color.minecraft." + DyeColor.byId(dye).getName());
    }

    /** 1.20.1 hands dye colours out as floats (1.21: getTextureDiffuseColor() as an int): the same RGB as an int. */
    private static int rgb(DyeColor dye) {
        float[] c = dye.getTextureDiffuseColors();
        return Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
    }
}
