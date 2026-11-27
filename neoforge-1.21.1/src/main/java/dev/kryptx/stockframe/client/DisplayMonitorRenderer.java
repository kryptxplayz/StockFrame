package dev.kryptx.stockframe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteColors;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.storage.StockEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Draws a whole screen from its top-left (origin) monitor; the other monitors of the screen draw nothing.
 *
 * <p>Auto-layout: the text is made as large as possible while every row still fits, spilling into up to
 * {@link #MAX_COLUMNS} columns on wide screens. If even the smallest text cannot fit everything, it shows as many rows
 * as fit and shortens long names. Text is full-bright so the screen reads in the dark.
 */
public class DisplayMonitorRenderer implements BlockEntityRenderer<DisplayMonitorBlockEntity> {

    /** Packed light for "fully lit" (block 15, sky 15), the same value glowing sign text uses. */
    private static final int FULL_BRIGHT = 15728880;
    /** Font units per row: the 9-unit font line plus 1 unit of spacing. */
    private static final int ROW_HEIGHT = 10;
    /** Bezel width in blocks (1 pixel of the 16x16 texture) around the outside of a screen. */
    private static final float BEZEL = ScreenGeometry.BEZEL;
    /** Pushes the text just off the face so it never z-fights with the block texture. */
    private static final float FACE_OFFSET = 0.0025F;
    /**
     * A chosen background is a coloured sheet this far in front of the face (0.16 of a pixel: invisible, but enough
     * depth for it never to flicker against the face texture at a distance); the text moves forward by the same amount.
     */
    private static final float BACKGROUND_OFFSET = 0.01F;
    /** Smallest text: 8 rows on a single block (the milestone 1 size). Largest: rows about half a block tall. */
    private static final float MIN_SCALE = (14F / 16F) / (8 * ROW_HEIGHT);
    private static final float MAX_SCALE = 0.045F;
    private static final int MAX_COLUMNS = 4;
    /** Font units between a name and its amount, and padding inside each column. */
    private static final int NAME_GAP = 6;
    private static final int PADDING = 2;
    /** Space between columns, in blocks. */
    private static final float COLUMN_GAP = 0.25F;

    private static final int STATUS_COLOR = 0xFFFFB347;

    private final Font font;

    public DisplayMonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(
            DisplayMonitorBlockEntity monitor, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!monitor.isOrigin()) {
            return; // only the top-left monitor draws its screen
        }
        draw(extract(monitor), poseStack, buffers);
    }

    /** Copies what one frame needs from the block entity (26.1: extractRenderState). */
    private DisplayMonitorRenderState extract(DisplayMonitorBlockEntity monitor) {
        DisplayMonitorRenderState state = new DisplayMonitorRenderState();
        state.frame = monitor.frame();
        state.faceOffset = monitor.faceOffset();
        state.origin = monitor.isOrigin();
        state.screenWidth = monitor.getScreenWidth();
        state.screenHeight = monitor.getScreenHeight();
        state.status = monitor.getStatus();
        state.style = monitor.getCountStyle();
        state.notes = state.origin && monitor.isNoteScreen() ? monitor.getNotes() : null;
        // Colours: names in the chosen colour; amounts and messages keep their own colour unless it would not read on
        // the background (then a darker or lighter shade of it).
        ScreenLook look = monitor.getLook();
        state.customBackground = look.background() != ScreenLook.DEFAULT;
        state.background = LookColors.background(look.background());
        state.nameColor = state.notes != null
                ? LookColors.noteText(look.text(), state.background)   // note text with no "&" code
                : LookColors.text(look.text(), state.background);      // item names
        state.messageColor = ScreenLook.readableOn(STATUS_COLOR, state.background);
        if (!state.origin) {
            state.rows = List.of();
            return state;
        }
        List<StockEntry> entries = monitor.getEntries();
        List<String> names = new ArrayList<>(entries.size());
        for (StockEntry entry : entries) {
            names.add(displayName(entry));
        }
        List<Integer> order = new ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            order.add(i);
        }
        if (monitor.getSelection().isEmpty()) {
            // Auto mode: energy, source, fluids, chemicals, items; each largest first; equal amounts alphabetically in THIS
            // player's language (the server only knows ids, so it cannot do this part).
            order.sort(Comparator.<Integer>comparingInt(i -> entries.get(i).kind().displayOrder())
                    .thenComparingLong(i -> -entries.get(i).amount())
                    .thenComparing(i -> names.get(i), String.CASE_INSENSITIVE_ORDER));
        }
        List<DisplayMonitorRenderState.Row> rows = new ArrayList<>(order.size());
        for (int i : order) {
            StockEntry entry = entries.get(i);
            rows.add(new DisplayMonitorRenderState.Row(
                    names.get(i),
                    entry.kind().formatAmount(state.style, entry.amount(), entry.capacity()),
                    ScreenLook.readableOn(ResourceDisplay.amountColor(entry.kind()), state.background)));
        }
        state.rows = rows;
        return state;
    }

    @Override
    public AABB getRenderBoundingBox(DisplayMonitorBlockEntity monitor) {
        return monitor.screenBounds();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    /** Draws the whole screen (26.1: submit). */
    private void draw(DisplayMonitorRenderState state, PoseStack poseStack, MultiBufferSource collector) {
        if (!state.origin) {
            return;
        }
        float areaWidth = state.screenWidth - 2 * BEZEL;
        float areaHeight = state.screenHeight - 2 * BEZEL;

        poseStack.pushPose();
        // Origin block centre -> turn so local +X = screen right, +Y = screen top, +Z = front (works for walls, floors
        // and ceilings) -> step onto the screen face -> top-left of the whole screen.
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(orientation(state.frame));
        poseStack.translate(-0.5F + BEZEL, 0.5F - BEZEL, state.faceOffset + FACE_OFFSET);
        if (state.customBackground) {
            drawBackground(collector, poseStack, state.background, areaWidth, areaHeight);
            poseStack.translate(0F, 0F, BACKGROUND_OFFSET); // the text stays just in front of the coloured sheet
        }

        if (state.notes != null) {
            drawNotes(collector, poseStack, state, areaWidth, areaHeight);
        } else if (state.status != DisplayMonitorBlockEntity.Status.OK) {
            drawMessage(collector, poseStack, Component.translatable(state.status.translationKey()), state.messageColor, areaWidth, areaHeight);
        } else if (state.rows.isEmpty()) {
            drawMessage(collector, poseStack, Component.translatable("screen.stockframe.empty"), state.messageColor, areaWidth, areaHeight);
        } else {
            drawRows(collector, poseStack, state, areaWidth, areaHeight);
        }
        poseStack.popPose();
    }

    private void drawRows(
            MultiBufferSource collector, PoseStack poseStack, DisplayMonitorRenderState state, float areaWidth, float areaHeight) {
        int count = state.rows.size();
        int nameWidth = 0;
        int amountWidth = 0;
        for (DisplayMonitorRenderState.Row row : state.rows) {
            nameWidth = Math.max(nameWidth, font.width(row.name()));
            amountWidth = Math.max(amountWidth, font.width(row.count()));
        }
        int rowUnits = PADDING + nameWidth + NAME_GAP + amountWidth + PADDING;

        // Pick the column count that allows the biggest text with every row visible.
        float scale = 0;
        int columns = 1;
        for (int c = 1; c <= MAX_COLUMNS; c++) {
            int rowsPerColumn = (count + c - 1) / c;
            float byHeight = areaHeight / (rowsPerColumn * ROW_HEIGHT);
            float byWidth = (areaWidth - (c - 1) * COLUMN_GAP) / (c * rowUnits);
            float candidate = Math.min(Math.min(byHeight, byWidth), MAX_SCALE);
            if (candidate > scale + 1e-6F) {
                scale = candidate;
                columns = c;
            }
        }
        if (scale < MIN_SCALE) {
            // Everything cannot fit legibly: use the smallest text, as many columns as fit, and shorten names.
            scale = MIN_SCALE;
            columns = Math.max(1, Math.min(MAX_COLUMNS, (int) ((areaWidth + COLUMN_GAP) / (rowUnits * scale + COLUMN_GAP))));
        }
        // The epsilon matters: when the scale was chosen so the rows fill the height exactly, float rounding gives
        // 8.9999995 rows and the last row (found missing in a screenshot) would be dropped.
        int rowsFit = Math.max(1, (int) Math.floor(areaHeight / (ROW_HEIGHT * scale) + 1e-3F));
        int rowsPerColumn = Math.min(rowsFit, (count + columns - 1) / columns);
        float columnWidthUnits = (areaWidth - (columns - 1) * COLUMN_GAP) / columns / scale;
        float columnStepUnits = columnWidthUnits + COLUMN_GAP / scale;

        poseStack.pushPose();
        // Centre the block of rows vertically when it does not fill the screen (a few items on a tall wall).
        float usedHeight = rowsPerColumn * ROW_HEIGHT * scale;
        if (usedHeight < areaHeight) {
            poseStack.translate(0F, -(areaHeight - usedHeight) / 2F, 0F);
        }
        poseStack.scale(scale, -scale, scale);
        for (int i = 0; i < count; i++) {
            int column = i / rowsPerColumn;
            int line = i % rowsPerColumn;
            if (column >= columns) {
                break;
            }
            drawRow(collector, poseStack, state.rows.get(i), column * columnStepUnits, line * ROW_HEIGHT + 1, columnWidthUnits, state.nameColor);
        }
        poseStack.popPose();
    }

    private void drawRow(
            MultiBufferSource collector, PoseStack poseStack, DisplayMonitorRenderState.Row row, float x, float y, float width, int nameColor) {
        int amountWidth = font.width(row.count());
        float amountX = x + width - PADDING - amountWidth;
        // +0.01: when the scale was chosen so the widest row fits EXACTLY, float rounding gives e.g. 114.999 and the
        // (int) cast would shave a unit off, cutting the last letters of a name that fits (found on a note sign).
        String name = fit(row.name(), (int) (amountX - x - PADDING - NAME_GAP + 0.01F));
        text(collector, poseStack, x + PADDING, y, FormattedCharSequence.forward(name, Style.EMPTY), nameColor);
        text(collector, poseStack, amountX, y, FormattedCharSequence.forward(row.count(), Style.EMPTY), row.countColor());
    }

    /**
     * A note screen: centred underlined title, then text and to-do lines (☐ / ☑; ticked ones dimmed and struck through),
     * left-aligned or centred (sign style), in the note's style (bold, underline, font) and an optional drop
     * shadow. Layout from {@link NoteLayout}, the same one the click handler uses.
     */
    private void drawNotes(MultiBufferSource collector, PoseStack poseStack, DisplayMonitorRenderState state, float areaWidth, float areaHeight) {
        NoteContent notes = state.notes;
        if (notes.isEmpty()) {
            drawMessage(collector, poseStack, Component.translatable("screen.stockframe.notes.empty"), state.messageColor, areaWidth, areaHeight);
            return;
        }
        NoteLayout layout = NoteLayout.compute(notes, areaWidth, areaHeight, font);
        float scale = layout.scale();
        float widthUnits = areaWidth / scale;
        int maxText = (int) (widthUnits - 2 * NoteLayout.PADDING + 0.01F); // see drawRow: exact fits must not lose a unit
        Style base = NoteFonts.style(notes.style()); // bold, underline, font (Phase G4)
        poseStack.pushPose();
        poseStack.translate(0F, -layout.top(), 0F); // a centred (sign) note is centred vertically too
        poseStack.scale(scale, -scale, scale);
        int row = 0;
        if (layout.hasTitle()) {
            Style titleStyle = base.withUnderlined(true);
            Component title = NoteLayout.styled(fit(notes.title(), titleStyle, maxText), titleStyle);
            float x = (widthUnits - NoteLayout.drawnWidth(font, title)) / 2F;
            noteText(collector, poseStack, x, 1, title.getVisualOrderText(), NoteColors.argb(notes.titleColor(), state.nameColor), notes.style());
            row++;
        }
        for (NoteContent.Line line : notes.lines()) {
            if (row >= layout.rowsFit()) {
                break;
            }
            Style style = line.checked() ? base.withStrikethrough(true) : base;
            Component box = NoteLayout.prefixOf(line, style);
            Component shown = box.copy().append(NoteLayout.styled(fit(line.text(), style, maxText - NoteLayout.drawnWidth(font, box)), style));
            float x = notes.centered() ? (widthUnits - NoteLayout.drawnWidth(font, shown)) / 2F : NoteLayout.PADDING;
            int color = NoteColors.argb(line.color(), state.nameColor); // an "&" code wins over the screen colour
            if (line.checked()) {
                color = ScreenLook.blend(color, state.background, 0.45); // fade towards the background
            }
            noteText(collector, poseStack, x, row * layout.rowHeight() + 1, shown.getVisualOrderText(), color, notes.style());
            row++;
        }
        poseStack.popPose();
    }

    /**
     * The chosen background: one full-bright quad over the whole face inside the bezel, behind the text. Drawn from
     * the text's top-left corner, so it sits {@link #BACKGROUND_OFFSET} in front of the face.
     */
    private static void drawBackground(MultiBufferSource buffers, PoseStack poseStack, int color, float width, float height) {
        float z = BACKGROUND_OFFSET - FACE_OFFSET;
        VertexConsumer buffer = buffers.getBuffer(RenderType.textBackground());
        PoseStack.Pose pose = poseStack.last();
        // Counter-clockwise as seen from the front: top-left, bottom-left, bottom-right, top-right.
        buffer.addVertex(pose, 0F, 0F, z).setColor(color).setLight(FULL_BRIGHT);
        buffer.addVertex(pose, 0F, -height, z).setColor(color).setLight(FULL_BRIGHT);
        buffer.addVertex(pose, width, -height, z).setColor(color).setLight(FULL_BRIGHT);
        buffer.addVertex(pose, width, 0F, z).setColor(color).setLight(FULL_BRIGHT);
    }

    /** A status line, centred, as large as the screen allows within the text size limits. */
    private void drawMessage(MultiBufferSource collector, PoseStack poseStack, Component message, int color, float areaWidth, float areaHeight) {
        FormattedCharSequence line = message.getVisualOrderText();
        int width = Math.max(1, font.width(line) + 2 * PADDING);
        float scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.min(areaWidth / width, areaHeight / ROW_HEIGHT)));
        poseStack.pushPose();
        poseStack.scale(scale, -scale, scale);
        float x = (areaWidth / scale - font.width(line)) / 2F;
        float y = (areaHeight / scale - font.lineHeight) / 2F;
        text(collector, poseStack, x, y, line, color);
        poseStack.popPose();
    }

    private void text(MultiBufferSource buffers, PoseStack poseStack, float x, float y, FormattedCharSequence line, int color) {
        font.drawInBatch(line, x, y, color, false, poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
    }

    /**
     * Note text, with a drop shadow when the note asks for one (Phase G4). BOLD text is drawn a second time a tenth of a
     * unit to the right: 1.21.1 draws bold as two copies of each letter one unit apart, edge to edge, and at doorway-sign
     * sizes the shared edge shows as a 1-pixel crack through the strokes (scene g4). 26.1 draws bold letters 0.1 unit
     * fatter instead, so it has no crack and needs no second pass.
     */
    private void noteText(MultiBufferSource buffers, PoseStack poseStack, float x, float y, FormattedCharSequence line, int color,
            NoteStyle style) {
        font.drawInBatch(line, x, y, color, style.shadow(), poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
        if (style.bold()) {
            font.drawInBatch(line, x + 0.1F, y, color, false, poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
        }
    }

    /**
     * Rotation whose local axes are the screen's right (X), top (Y) and front (Z). For a wall monitor facing south this
     * is the identity, matching the milestone 1-4 renderer (which rotated by -facing.toYRot()).
     */
    private static Quaternionf orientation(ScreenFrame frame) {
        Vec3i r = frame.right().getNormal();
        Vec3i t = frame.top().getNormal();
        Vec3i f = frame.front().getNormal();
        // JOML's Matrix3f constructor takes COLUMNS: column 0 = where local X goes, 1 = local Y, 2 = local Z.
        Matrix3f basis = new Matrix3f(
                r.getX(), r.getY(), r.getZ(),
                t.getX(), t.getY(), t.getZ(),
                f.getX(), f.getY(), f.getZ());
        return new Quaternionf().setFromNormalized(basis);
    }

    /** Like {@link #fit(String, int)}, measured in a note's style (bold and other fonts change widths). */
    private String fit(String text, Style style, int maxWidth) {
        if (NoteLayout.drawnWidth(font, NoteLayout.styled(text, style)) <= maxWidth) {
            return text;
        }
        int dots = NoteLayout.drawnWidth(font, NoteLayout.styled("..", style));
        return NoteLayout.headByDrawnWidth(font, text, style, Math.max(0, maxWidth - dots)).stripTrailing() + "..";
    }

    /** Shortens a name to {@code maxWidth} font units, ending in ".." when cut. */
    private String fit(String name, int maxWidth) {
        if (font.width(name) <= maxWidth) {
            return name;
        }
        String cut = font.plainSubstrByWidth(name, Math.max(0, maxWidth - font.width("..")));
        return cut.stripTrailing() + "..";
    }

    /** The player's custom label if they set one, otherwise the resource's name in this player's language. */
    private static String displayName(StockEntry entry) {
        if (!entry.label().isBlank()) {
            return entry.label();
        }
        return ResourceDisplay.name(entry.kind(), entry.id());
    }

}
