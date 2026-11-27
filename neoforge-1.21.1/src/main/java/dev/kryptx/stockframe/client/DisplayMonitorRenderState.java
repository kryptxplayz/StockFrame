package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.storage.CountStyle;
import java.util.List;
import net.minecraft.core.Direction;

/**
 * What the renderer needs for one frame, copied from the block entity on the render thread. (26.1 makes this a
 * BlockEntityRenderState; 1.21.1 has no such step, so the renderer builds one per frame, keeping the layout code shared
 * in shape with the 26.1.2 renderer.)
 */
public class DisplayMonitorRenderState {

    public ScreenFrame frame = ScreenFrame.of(Direction.SOUTH, Direction.UP);
    public float faceOffset = 0.5F;
    public boolean origin = true;
    public int screenWidth = 1;
    public int screenHeight = 1;
    public DisplayMonitorBlockEntity.Status status = DisplayMonitorBlockEntity.Status.NOT_LINKED;
    public CountStyle style = CountStyle.EXACT;
    /** Phase G colours: the face colour (drawn only when chosen), names, and status messages. */
    public boolean customBackground;
    public int background = LookColors.DEFAULT_FACE;
    public int nameColor = LookColors.LIGHT_TEXT;
    public int messageColor = 0xFFFFB347;
    public List<Row> rows = List.of();
    /** Note screens only (origin): the content to draw; null for storage screens. */
    public NoteContent notes;

    /** A display-ready row: localized item name and formatted amount. */
    public record Row(String name, String count, int countColor) {}
}
