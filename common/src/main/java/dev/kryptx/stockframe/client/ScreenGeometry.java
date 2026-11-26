package dev.kryptx.stockframe.client;

/** Shared screen measurements, so the renderer and the note click handler use exactly the same numbers. */
public final class ScreenGeometry {

    /** Bezel width in blocks (1 pixel of the 16x16 texture) around the outside of a screen. */
    public static final float BEZEL = 1F / 16F;

    private ScreenGeometry() {}
}
