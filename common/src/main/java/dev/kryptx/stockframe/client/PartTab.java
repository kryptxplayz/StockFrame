package dev.kryptx.stockframe.client;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * One tab above the colour swatches (v0.0.28): Background, Names or Text, Casing (full blocks only), Bezel. The menus
 * show ONE swatch row, for the picked tab, so four colours fit in the height two rows used before. The picked tab is
 * white and underlined.
 */
public class PartTab extends AbstractWidget {

    public static final int HEIGHT = ColorSwatch.SIZE;
    private static final int PICKED = 0xFFFFFFFF;
    private static final int HOVER = 0xFFD0D6E0;
    private static final int IDLE = 0xFF8A93A6;

    private final int part;
    private final IntSupplier picked;
    private final IntConsumer onPick;

    /** @param part the screen's own number for this colour (its ColorSwatch rows use the same numbers) */
    public PartTab(int x, int y, Component label, int part, IntSupplier picked, IntConsumer onPick) {
        super(x, y, Minecraft.getInstance().font.width(label) + 6, HEIGHT, label);
        this.part = part;
        this.picked = picked;
        this.onPick = onPick;
    }

    public int part() {
        return part;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPick.accept(part);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        boolean on = picked.getAsInt() == part;
        int color = on ? PICKED : isHoveredOrFocused() ? HOVER : IDLE;
        graphics.text(Minecraft.getInstance().font, getMessage(), getX() + 3, getY() + 1, color, false);
        if (on) {
            graphics.fill(getX() + 2, getY() + HEIGHT - 1, getX() + getWidth() - 2, getY() + HEIGHT, PICKED);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
