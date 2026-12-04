package dev.kryptx.stockframe.client;

/** Shared screen measurements, so the renderer and the note click handler use exactly the same numbers. */
public final class ScreenGeometry {

    /**
     * Bezel width in blocks around the outside of a screen: 1 pixel of the 32x32 front texture, half a vanilla pixel
     * (the old 1/16 bezel looked thick, so it was halved). tools/gen_monitor_assets.py draws the same width.
     */
    public static final float BEZEL = 1F / 32F;

    private ScreenGeometry() {}
}
