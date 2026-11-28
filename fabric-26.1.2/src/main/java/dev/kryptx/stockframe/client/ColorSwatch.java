package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.ScreenLook;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * One colour in a row of swatches (Phase G): a click picks it, the picked one has a white ring, hovering names the
 * colour. "Default" is drawn as its actual default colour with a slash through it. Swatches sit edge to edge, so a row
 * has no gaps between click targets.
 */
public class ColorSwatch extends AbstractWidget {

    /** Width and height, ring included. */
    public static final int SIZE = 10;

    private static final int RING = 0xFF4C566A;
    private static final int RING_HOVER = 0xFFA0A8B8;
    private static final int RING_PICKED = 0xFFFFFFFF;
    private static final int SLASH = 0xFF8A93A6;

    private final int row;
    private final int color;
    private final IntSupplier fill;
    private final IntSupplier picked;
    private final IntConsumer onPick;

    /**
     * @param row    which setting this swatch belongs to (the screen's own numbering)
     * @param color  the {@link ScreenLook} colour it picks (a dye id or DEFAULT)
     * @param fill   the ARGB to draw (a supplier: "Default" text depends on the chosen background)
     * @param picked the row's current colour
     */
    public ColorSwatch(int x, int y, int row, int color, IntSupplier fill, IntSupplier picked, IntConsumer onPick) {
        super(x, y, SIZE, SIZE, LookColors.name(color));
        this.row = row;
        this.color = color;
        this.fill = fill;
        this.picked = picked;
        this.onPick = onPick;
        setTooltip(Tooltip.create(LookColors.name(color)));
    }

    public int row() {
        return row;
    }

    public int color() {
        return color;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPick.accept(color);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        int x = getX();
        int y = getY();
        int ring = picked.getAsInt() == color ? RING_PICKED : isHoveredOrFocused() ? RING_HOVER : RING;
        graphics.fill(x, y, x + SIZE, y + SIZE, ring);
        graphics.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, fill.getAsInt());
        if (color == ScreenLook.DEFAULT) {
            for (int i = 1; i < SIZE - 1; i++) {
                graphics.fill(x + i, y + SIZE - 1 - i, x + i + 1, y + SIZE - i, SLASH);
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
