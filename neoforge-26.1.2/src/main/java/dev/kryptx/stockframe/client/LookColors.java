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
        return dye == ScreenLook.DEFAULT ? DEFAULT_FACE : 0xFF000000 | DyeColor.byId(dye).getTextureDiffuseColor();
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

    /** "Light Blue", or "Default" (vanilla's own colour names). */
    public static Component name(int dye) {
        return dye == ScreenLook.DEFAULT
                ? Component.translatable("screen.stockframe.look.default")
                : Component.translatable("color.minecraft." + DyeColor.byId(dye).getName());
    }
}
