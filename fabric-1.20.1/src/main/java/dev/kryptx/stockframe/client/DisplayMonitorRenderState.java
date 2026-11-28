package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.ScreenFrame;
import net.minecraft.core.Direction;

/**
 * What the renderer needs for one frame, copied from the block entity on the render thread. (26.1 makes this a
 * BlockEntityRenderState; 1.21.1 has no such step, so the renderer fills one reused instance per frame.) The text itself
 * is a prepared {@link ScreenPlans.Plan}, rebuilt only when the screen changes (performance, v0.0.29).
 */
public class DisplayMonitorRenderState {

    public ScreenFrame frame = ScreenFrame.of(Direction.SOUTH, Direction.UP);
    public float faceOffset = 0.5F;
    public boolean origin = true;
    public int screenWidth = 1;
    public int screenHeight = 1;
    /** Phase G: the face colour (on Fabric always drawn: it is what makes the face glow, navy when none was chosen). */
    public boolean customBackground;
    public int background = LookColors.DEFAULT_FACE;
    /** The bezel colour, for the glowing frame strips (Fabric only; the other loaders' models glow by themselves). */
    public int bezel = LookColors.DEFAULT_BEZEL;
    /** The screen's text (origin only; null for the other blocks of a screen). */
    public ScreenPlans.Plan plan;
}
