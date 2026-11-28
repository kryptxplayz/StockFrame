package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteColors;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.StockEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Performance (v0.0.29, Kryptx: "I don't want this to cause heavy resource load"): everything a screen's text needs
 * (localized names, formatted amounts, order, fitted text, the layout and every position) worked out ONCE and reused
 * every frame until the screen's content, size, colours, number style or language change. Before, every visible screen
 * redid all of it every frame (scene p1: 100 screens of a 2,355-item storage took the client from 1,447 to 122 FPS).
 * Each frame now only submits the prepared text. Same file in every version folder; the renderers only draw the ops.
 *
 * <p>Content is compared by IDENTITY: the block entity replaces its entries list / note content whenever an update
 * arrives, so an unchanged screen costs a handful of field comparisons per frame.
 */
public final class ScreenPlans {

    /** One piece of text: position in font units (after the plan's scale), text, colour, drop shadow, bold note text. */
    public record Op(float x, float y, FormattedCharSequence text, int color, boolean shadow, boolean bold) {}

    /** The text of one screen: moved down by {@code offsetY} blocks, then drawn at {@code scale}. */
    public record Plan(float offsetY, float scale, List<Op> ops) {}

    /** Font units per row: the 9-unit font line plus 1 unit of spacing. */
    private static final int ROW_HEIGHT = 10;
    private static final float BEZEL = ScreenGeometry.BEZEL;
    /** Smallest text: 8 rows on a single block (the milestone 1 size). Largest: rows about half a block tall. */
    private static final float MIN_SCALE = (14F / 16F) / (8 * ROW_HEIGHT);
    private static final float MAX_SCALE = 0.045F;
    private static final int MAX_COLUMNS = 4;
    /** Font units between a name and its amount, and padding inside each column. */
    private static final int NAME_GAP = 6;
    private static final int PADDING = 2;
    /** Height of the default font's capital letters, in font units (the font line is 9). */
    private static final int CAPITAL_HEIGHT = 7;
    /** Space between columns, in blocks. */
    private static final float COLUMN_GAP = 0.25F;
    private static final int STATUS_COLOR = 0xFFFFB347;

    private final Font font;
    private final Map<DisplayMonitorBlockEntity, Cached> cache = new WeakHashMap<>();

    public ScreenPlans(Font font) {
        this.font = font;
    }

    /** What a plan was built from; any change rebuilds it. */
    private record Cached(Object content, DisplayMonitorBlockEntity.Status status, CountStyle style, boolean auto,
                          String language, int width, int height, ScreenLook look, Plan plan) {

        boolean matches(Object content, DisplayMonitorBlockEntity.Status status, CountStyle style, boolean auto,
                        String language, int width, int height, ScreenLook look) {
            return this.content == content && this.status == status && this.style == style && this.auto == auto
                    && this.width == width && this.height == height && this.look.equals(look) && this.language.equals(language);
        }
    }

    /** The plan for the screen whose origin is {@code monitor}: cached, rebuilt only when one of its inputs changed. */
    public Plan plan(DisplayMonitorBlockEntity monitor) {
        boolean note = monitor.isNoteScreen();
        Object content = note ? monitor.getNotes() : monitor.getEntries();
        DisplayMonitorBlockEntity.Status status = monitor.getStatus();
        CountStyle style = monitor.getCountStyle();
        boolean auto = monitor.getSelection().isEmpty();
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        int width = monitor.getScreenWidth();
        int height = monitor.getScreenHeight();
        ScreenLook look = monitor.getLook();
        Cached cached = cache.get(monitor);
        if (cached != null && cached.matches(content, status, style, auto, language, width, height, look)) {
            return cached.plan();
        }
        Plan plan = build(note, content, status, style, auto, width, height, look);
        cache.put(monitor, new Cached(content, status, style, auto, language, width, height, look, plan));
        return plan;
    }

    private Plan build(boolean note, Object content, DisplayMonitorBlockEntity.Status status, CountStyle style, boolean auto,
                       int width, int height, ScreenLook look) {
        float areaWidth = width - 2 * BEZEL;
        float areaHeight = height - 2 * BEZEL;
        int background = LookColors.background(look.background());
        int messageColor = ScreenLook.readableOn(STATUS_COLOR, background);
        if (note) {
            NoteContent notes = (NoteContent) content;
            if (notes.isEmpty()) {
                return message(Component.translatable("screen.stockframe.notes.empty"), messageColor, areaWidth, areaHeight);
            }
            return notes(notes, LookColors.noteText(look.text(), background), background, areaWidth, areaHeight);
        }
        if (status != DisplayMonitorBlockEntity.Status.OK) {
            return message(Component.translatable(status.translationKey()), messageColor, areaWidth, areaHeight);
        }
        @SuppressWarnings("unchecked")
        List<Row> rows = rows((List<StockEntry>) content, style, auto, background);
        if (rows.isEmpty()) {
            return message(Component.translatable("screen.stockframe.empty"), messageColor, areaWidth, areaHeight);
        }
        return rows(rows, LookColors.text(look.text(), background), areaWidth, areaHeight);
    }

    /** A display-ready row: localized name, formatted amount, its colour. */
    private record Row(String name, String count, int countColor) {}

    private static List<Row> rows(List<StockEntry> entries, CountStyle style, boolean auto, int background) {
        List<String> names = new ArrayList<>(entries.size());
        for (StockEntry entry : entries) {
            names.add(displayName(entry));
        }
        List<Integer> order = new ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            order.add(i);
        }
        if (auto) {
            // Auto mode: energy, source, fluids, chemicals, items; each largest first; equal amounts alphabetically in THIS
            // player's language (the server only knows ids, so it cannot do this part).
            order.sort(Comparator.<Integer>comparingInt(i -> entries.get(i).kind().displayOrder())
                    .thenComparingLong(i -> -entries.get(i).amount())
                    .thenComparing(i -> names.get(i), String.CASE_INSENSITIVE_ORDER));
        }
        List<Row> rows = new ArrayList<>(order.size());
        for (int i : order) {
            StockEntry entry = entries.get(i);
            rows.add(new Row(names.get(i), entry.kind().formatAmount(style, entry.amount(), entry.capacity()),
                    ScreenLook.readableOn(ResourceDisplay.amountColor(entry.kind()), background)));
        }
        return rows;
    }

    /** Auto-layout: the biggest text with every row visible, in up to MAX_COLUMNS columns; else the smallest text. */
    private Plan rows(List<Row> rows, int nameColor, float areaWidth, float areaHeight) {
        int count = rows.size();
        int nameWidth = 0;
        int amountWidth = 0;
        for (Row row : rows) {
            nameWidth = Math.max(nameWidth, font.width(row.name()));
            amountWidth = Math.max(amountWidth, font.width(row.count()));
        }
        int rowUnits = PADDING + nameWidth + NAME_GAP + amountWidth + PADDING;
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
        // Centre the block of rows vertically when it does not fill the screen (a few items on a tall wall).
        float usedHeight = rowsPerColumn * ROW_HEIGHT * scale;
        float offsetY = usedHeight < areaHeight ? (areaHeight - usedHeight) / 2F : 0F;

        List<Op> ops = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int column = i / rowsPerColumn;
            if (column >= columns) {
                break;
            }
            Row row = rows.get(i);
            float x = column * columnStepUnits;
            float y = (i % rowsPerColumn) * ROW_HEIGHT + 1;
            int rowAmountWidth = font.width(row.count());
            float amountX = x + columnWidthUnits - PADDING - rowAmountWidth;
            // +0.01: when the scale was chosen so the widest row fits EXACTLY, float rounding gives e.g. 114.999 and the
            // (int) cast would shave a unit off, cutting the last letters of a name that fits (found on a note sign).
            String name = fit(row.name(), (int) (amountX - x - PADDING - NAME_GAP + 0.01F));
            ops.add(new Op(x + PADDING, y, FormattedCharSequence.forward(name, Style.EMPTY), nameColor, false, false));
            ops.add(new Op(amountX, y, FormattedCharSequence.forward(row.count(), Style.EMPTY), row.countColor(), false, false));
        }
        return new Plan(offsetY, scale, List.copyOf(ops));
    }

    /**
     * A note screen: centred underlined title, then text and to-do lines (ticked ones dimmed and struck through),
     * left-aligned or centred (sign style), in the note's style and an optional drop shadow. Layout from
     * {@link NoteLayout}, the same one the click handler uses.
     */
    private Plan notes(NoteContent notes, int textColor, int background, float areaWidth, float areaHeight) {
        NoteLayout layout = NoteLayout.compute(notes, areaWidth, areaHeight, font);
        float scale = layout.scale();
        float widthUnits = areaWidth / scale;
        int maxText = (int) (widthUnits - 2 * NoteLayout.PADDING + 0.01F); // exact fits must not lose a unit
        Style base = NoteFonts.style(notes.style()); // bold, underline, font (Phase G4)
        boolean shadow = notes.style().shadow();
        boolean bold = notes.style().bold();
        // Centred (sign style): the capitals sit in the middle of the rows, not the font line (NoteLayout).
        float top = 1 + (notes.centered() ? NoteLayout.capitalsNudge(notes.style().typeface()) : 0F);
        List<Op> ops = new ArrayList<>();
        int row = 0;
        if (layout.hasTitle()) {
            Style titleStyle = base.withUnderlined(true);
            Component title = NoteLayout.styled(fit(notes.title(), titleStyle, maxText), titleStyle);
            float x = (widthUnits - NoteLayout.letterWidth(font, title)) / 2F;
            ops.add(new Op(x, top, title.getVisualOrderText(), NoteColors.argb(notes.titleColor(), textColor), shadow, bold));
            row++;
        }
        for (NoteContent.Line line : notes.lines()) {
            if (row >= layout.rowsFit()) {
                break;
            }
            Style style = line.checked() ? base.withStrikethrough(true) : base;
            Component box = NoteLayout.prefixOf(line, style);
            Component shown = box.copy().append(NoteLayout.styled(fit(line.text(), style, maxText - NoteLayout.drawnWidth(font, box)), style));
            float x = notes.centered() ? (widthUnits - NoteLayout.letterWidth(font, shown)) / 2F : NoteLayout.PADDING;
            int color = NoteColors.argb(line.color(), textColor); // an "&" code wins over the screen colour
            if (line.checked()) {
                color = ScreenLook.blend(color, background, 0.45); // fade towards the background
            }
            ops.add(new Op(x, row * layout.rowHeight() + top, shown.getVisualOrderText(), color, shadow, bold));
            row++;
        }
        return new Plan(layout.top(), scale, List.copyOf(ops));
    }

    /**
     * A status line, centred, as large as the screen allows within the text size limits. Its letters are centred:
     * the drawn width less the empty unit after the last letter, and the 7-unit capitals, not the 9-unit font line.
     */
    private Plan message(Component message, int color, float areaWidth, float areaHeight) {
        FormattedCharSequence line = message.getVisualOrderText();
        int width = Math.max(1, font.width(line) + 2 * PADDING);
        float scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.min(areaWidth / width, areaHeight / ROW_HEIGHT)));
        float x = (areaWidth / scale - Math.max(0, font.width(line) - 1)) / 2F;
        float y = (areaHeight / scale - CAPITAL_HEIGHT) / 2F;
        return new Plan(0F, scale, List.of(new Op(x, y, line, color, false, false)));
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
