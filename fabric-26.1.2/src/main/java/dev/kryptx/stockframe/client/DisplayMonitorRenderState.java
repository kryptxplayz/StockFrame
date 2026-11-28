package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.ScreenFrame;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;

/**
 * What the renderer needs for one frame, copied from the block entity on the render thread. The text itself is a
 * prepared {@link ScreenPlans.Plan}, rebuilt only when the screen changes (performance, v0.0.29).
 */
public class DisplayMonitorRenderState extends BlockEntityRenderState {

    public ScreenFrame frame = ScreenFrame.of(Direction.SOUTH, Direction.UP);
    public float faceOffset = 0.5F;
    public boolean origin = true;
    public int screenWidth = 1;
    public int screenHeight = 1;
    /** Phase G: the face colour, drawn only when one was chosen. */
    public boolean customBackground;
    public int background = LookColors.DEFAULT_FACE;
    /** The screen's text (origin only; null for the other blocks of a screen). */
    public ScreenPlans.Plan plan;
}
