package dev.kryptx.stockframe.block;

import java.util.List;

/**
 * A screen's colours (Phase G): a background and a text colour, each {@link #DEFAULT} or one of Minecraft's 16 dye
 * colours, by dye id (0 white ... 15 black: the order of vanilla's {@code DyeColor}, which never changes). Storage
 * screens colour item NAMES with the text colour; amounts keep their kind's colour (Kryptx's call, 2026-11-26).
 *
 * <p>Pure Java so the readability rules are unit-tested; the actual RGB values come from vanilla's {@code DyeColor} in
 * each version folder. Any out-of-range colour becomes {@link #DEFAULT}, so a record built from a packet is already
 * safe to store.
 */
public record ScreenLook(int background, int text, int casing, int bezel) {

    public static final int DEFAULT = -1;
    public static final ScreenLook DEFAULT_LOOK = new ScreenLook(DEFAULT, DEFAULT);
    /** Vanilla's dye names in id order ({@code DyeColor.getName()}); colours are saved by these names. */
    public static final List<String> DYE_NAMES = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    /**
     * Least contrast (WCAG ratio) kept between an automatic colour and its background. 3:1 is WCAG's minimum for large
     * text; screen text is drawn large and full-bright, so this keeps amounts readable without changing their hue
     * more than needed.
     */
    public static final double MIN_CONTRAST = 3.0;

    public ScreenLook {
        background = clamp(background);
        text = clamp(text);
        casing = clamp(casing);
        bezel = clamp(bezel);
    }

    /** Background and text only; casing and bezel stay {@link #DEFAULT} (slate, or brass for note bezels). */
    public ScreenLook(int background, int text) {
        this(background, text, DEFAULT, DEFAULT);
    }

    public static int clamp(int color) {
        return color >= 0 && color < DYE_NAMES.size() ? color : DEFAULT;
    }

    public boolean isDefault() {
        return background == DEFAULT && text == DEFAULT && casing == DEFAULT && bezel == DEFAULT;
    }

    public ScreenLook withBackground(int color) {
        return new ScreenLook(color, text, casing, bezel);
    }

    public ScreenLook withText(int color) {
        return new ScreenLook(background, color, casing, bezel);
    }

    /**
     * The block's casing (v0.0.28, Kryptx: "fully customizable"): full blocks only, a flat panel has no casing to
     * colour. Drawn as a tint over a grey casing texture; {@link #DEFAULT} is the original slate.
     */
    public ScreenLook withCasing(int color) {
        return new ScreenLook(background, text, color, bezel);
    }

    /** The thin frame around the screen face (every screen block); {@link #DEFAULT} is slate, or brass on notes. */
    public ScreenLook withBezel(int color) {
        return new ScreenLook(background, text, casing, color);
    }

    /** The saved name of a colour: a dye name, or "default". */
    public static String name(int color) {
        int clamped = clamp(color);
        return clamped == DEFAULT ? "default" : DYE_NAMES.get(clamped);
    }

    /** The colour a saved name stands for; "default" and unknown names read as {@link #DEFAULT}. */
    public static int parse(String name) {
        return DYE_NAMES.indexOf(name); // -1 = DEFAULT when absent
    }

    // ---------------------------------------------------------------- readability

    /** WCAG relative luminance (0 black ... 1 white) of an ARGB colour; alpha is ignored. */
    public static double luminance(int argb) {
        return 0.2126 * linear((argb >> 16) & 0xFF) + 0.7152 * linear((argb >> 8) & 0xFF) + 0.0722 * linear(argb & 0xFF);
    }

    /** WCAG contrast ratio of two colours: 1 (identical) to 21 (black on white). */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Whichever of {@code light} and {@code dark} reads better on {@code background} (the "Default" text colour). */
    public static int pick(int background, int light, int dark) {
        return contrast(light, background) >= contrast(dark, background) ? light : dark;
    }

    /**
     * {@code color}, or the nearest shade of it that keeps {@link #MIN_CONTRAST} on {@code background}: blended in 10%
     * steps towards black (on light backgrounds) or white (on dark ones). Used for amounts and status messages, whose
     * colours are ours, never for a colour the player picked.
     */
    public static int readableOn(int color, int background) {
        if (contrast(color, background) >= MIN_CONTRAST) {
            return color;
        }
        int target = contrast(0xFF000000, background) >= contrast(0xFFFFFFFF, background) ? 0xFF000000 : 0xFFFFFFFF;
        int shade = color;
        for (int step = 1; step <= 10 && contrast(shade, background) < MIN_CONTRAST; step++) {
            shade = blend(color, target, step / 10.0);
        }
        return shade;
    }

    /** {@code from} moved {@code amount} (0..1) of the way to {@code to}, channel by channel; alpha from {@code from}. */
    public static int blend(int from, int to, double amount) {
        int r = channel(from >> 16, to >> 16, amount);
        int g = channel(from >> 8, to >> 8, amount);
        int b = channel(from, to, amount);
        return (from & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int channel(int from, int to, double amount) {
        int a = from & 0xFF;
        int b = to & 0xFF;
        return (int) Math.round(a + (b - a) * amount);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
