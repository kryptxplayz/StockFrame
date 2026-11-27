package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.network.SaveNotesPayload;
import dev.kryptx.stockframe.notes.NoteColors;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteSize;
import dev.kryptx.stockframe.notes.NoteText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The note editor: one text box in the format of {@link NoteText}, made friendly for to-do lists:
 * <ul>
 *   <li><b>Checklist</b>: every line becomes a to-do, so players just type one item per line (no "[ ]" to learn).
 *       Flipping it re-formats the text so no item appears or disappears.</li>
 *   <li><b>+ Add to-do</b>: starts a new item line and puts the cursor there.</li>
 *   <li><b>Clear done</b>: removes ticked items.</li>
 *   <li><b>Centre text</b>: sign style.</li>
 *   <li><b>Size</b> (Phase G3): Fit (as big as the screen allows, no limit), Small, Medium, Large, Huge.</li>
 *   <li><b>Background / Text</b> swatches (Phase G2): the screen's colours, with a preview; an "&amp;" code in the
 *       text still wins over the text colour.</li>
 * </ul>
 * Done sends the parsed content to the server, which sanitizes it.
 */
public class NoteEditScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    /** Fits Minecraft's smallest GUI (240 units tall at GUI scale 2 in an 854x480 window) with room to spare. */
    private static final int PANEL_HEIGHT = 230;
    /** Text box height (126 before the colour rows; still about 11 lines). */
    private static final int EDITOR_HEIGHT = 103;
    /** First legend line, under the text box. */
    private static final int LEGEND_TOP = 27 + EDITOR_HEIGHT + 6;
    /** The two swatch rows, under the legend and above Cancel / Done. */
    private static final int LOOK_TOP = LEGEND_TOP + 38;
    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFFB08D4A;
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFF8A93A6;

    /** The two swatch rows, as {@link ColorSwatch#row()}. */
    public static final int ROW_BACKGROUND = 0;
    public static final int ROW_TEXT = 1;

    /** A preview line: text, its style (title underline, ticked strike-through) and colour. */
    private record PreviewLine(String text, Style style, int color) {}

    private final BlockPos pos;
    private String text;
    private boolean centered;
    private boolean checklist;
    private ScreenLook look;
    private NoteSize size;
    private int left;
    private int top;
    private MultiLineEditBox editor;
    /** Set by "+ Add to-do": a mouse click focuses the clicked button AFTER its action runs, so focus moves back here. */
    private boolean refocusEditor;

    public NoteEditScreen(BlockPos pos, NoteContent notes, ScreenLook look) {
        super(Component.translatable("screen.stockframe.notes.title"));
        this.pos = pos;
        this.text = NoteText.format(notes).stripTrailing();
        this.centered = notes.centered();
        this.checklist = notes.checklist();
        this.look = look;
        this.size = notes.size();
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = Math.max(0, (height - PANEL_HEIGHT) / 2);
        int right = left + PANEL_WIDTH - 8;

        // Top row: everything a to-do list needs, side by side.
        int rowY = top + 5;
        Checkbox checklistBox = Checkbox.builder(Component.translatable("screen.stockframe.notes.checklist"), font)
                .selected(checklist)
                .onValueChange((box, value) -> setChecklist(value))
                .build();
        checklistBox.setPosition(right - 150 - 10 - checklistBox.getWidth(), rowY);
        addRenderableWidget(checklistBox);
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.notes.add_todo"), b -> addTodo())
                .bounds(right - 150, rowY, 80, 17).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.notes.clear_done"), b -> clearDone())
                .bounds(right - 66, rowY, 66, 17).build());

        editor = new MultiLineEditBox(font, left + 8, top + 27, PANEL_WIDTH - 16, EDITOR_HEIGHT,
                Component.translatable("screen.stockframe.notes.placeholder"),
                Component.translatable("screen.stockframe.notes.title"));
        // 1.21.1's text box has no line limit; the character limit holds it, and parsing keeps MAX_LINES lines.
        editor.setCharacterLimit((NoteContent.MAX_LINES + 1) * (NoteContent.MAX_LINE_LENGTH + 8));
        editor.setValue(text);
        editor.setValueListener(value -> text = value);
        addRenderableWidget(editor);

        // Colours: Default + the 16 dyes, for the background and for text without an "&" code. Picking one hands the
        // keyboard straight back to the text box (refocusEditor), so typing carries on.
        int swatchX = left + 8 + lookLabelWidth();
        for (int color = ScreenLook.DEFAULT; color < ScreenLook.DYE_NAMES.size(); color++) {
            int c = color;
            int x = swatchX + (color + 1) * ColorSwatch.SIZE;
            addRenderableWidget(new ColorSwatch(x, top + LOOK_TOP, ROW_BACKGROUND, c, () -> LookColors.background(c),
                    () -> look.background(), picked -> {
                        look = look.withBackground(picked);
                        refocusEditor = true;
                    }));
            addRenderableWidget(new ColorSwatch(x, top + LOOK_TOP + ColorSwatch.SIZE + 2, ROW_TEXT, c,
                    () -> LookColors.noteText(c, LookColors.background(look.background())), () -> look.text(), picked -> {
                        look = look.withText(picked);
                        refocusEditor = true;
                    }));
        }

        // Bottom row: the sign-style option, then Cancel / Done.
        int bottomY = top + PANEL_HEIGHT - 24;
        Checkbox centerBox = addRenderableWidget(Checkbox.builder(Component.translatable("screen.stockframe.notes.center"), font)
                .pos(left + 8, bottomY)
                .selected(centered)
                .onValueChange((box, value) -> centered = value)
                .build());
        // Text size (Phase G3), between Centre text and Cancel: each click steps Fit, Small, Medium, Large, Huge.
        int sizeX = centerBox.getX() + centerBox.getWidth() + 6;
        addRenderableWidget(Button.builder(sizeLabel(), button -> {
                    size = size.next();
                    button.setMessage(sizeLabel());
                })
                .bounds(sizeX, bottomY, Math.max(40, right - 164 - 6 - sizeX), 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(right - 164, bottomY, 80, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> save())
                .bounds(right - 80, bottomY, 80, 18).build());

        setInitialFocus(editor);
    }

    /** 1.21.1: the panel goes after the (blurred) background and under the widgets (see MonitorConfigScreen). */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, BORDER_COLOR);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, PANEL_COLOR);
        graphics.drawString(font, title, left + 8, top + 10, TITLE_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend1"), left + 8, top + LEGEND_TOP, HINT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend2"), left + 8, top + LEGEND_TOP + 11, HINT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend3"), left + 8, top + LEGEND_TOP + 22, HINT_COLOR, false);
        drawLook(graphics);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (refocusEditor) {
            refocusEditor = false;
            setFocused(editor);
        }
        return handled;
    }

    /** New item line at the end, with the cursor on it; in checklist mode a plain new line is already a to-do. */
    private void addTodo() {
        String base = text.stripTrailing();
        text = (base.isEmpty() ? "" : base + "\n") + (checklist ? "" : "[ ] ");
        editor.setValue(text); // puts the cursor at the end
        setFocused(editor);          // keyboard press (Enter on the button)
        refocusEditor = true;        // mouse press: see mouseClicked
    }

    /** Removes ticked items, keeping everything else exactly as written. */
    private void clearDone() {
        text = NoteText.format(NoteText.parse(text, centered, checklist).withoutDone()).stripTrailing();
        editor.setValue(text);
    }

    /** Re-formats the text for the new mode so every item stays an item (markers appear or disappear). */
    private void setChecklist(boolean on) {
        NoteContent current = NoteText.parse(text, centered, checklist);
        checklist = on;
        text = NoteText.format(current.withChecklist(on)).stripTrailing();
        editor.setValue(text);
    }

    private void save() {
        PacketDistributor.sendToServer(new SaveNotesPayload(pos, NoteText.parse(text, centered, checklist).withSize(size), look));
        onClose();
    }

    private Component sizeLabel() {
        return Component.translatable("screen.stockframe.notes.size", Component.translatable(size.translationKey()));
    }

    private int lookLabelWidth() {
        return Math.max(font.width(Component.translatable("screen.stockframe.look.background")),
                font.width(Component.translatable("screen.stockframe.look.text"))) + 6;
    }

    /** The colour rows' labels and a preview of the note's first lines in the chosen colours (swatches are widgets). */
    private void drawLook(GuiGraphics graphics) {
        int y = top + LOOK_TOP;
        graphics.drawString(font, Component.translatable("screen.stockframe.look.background"), left + 8, y + 1, TITLE_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.look.text"), left + 8, y + ColorSwatch.SIZE + 3, TITLE_COLOR, false);
        int x0 = left + 8 + lookLabelWidth() + (ScreenLook.DYE_NAMES.size() + 1) * ColorSwatch.SIZE + 6;
        int x1 = left + PANEL_WIDTH - 8;
        int y1 = y + 2 * ColorSwatch.SIZE + 2;
        if (x1 - x0 < 40) {
            return; // a long translation of the labels left no room
        }
        int background = LookColors.background(look.background());
        graphics.fill(x0 - 1, y - 1, x1 + 1, y1 + 1, BORDER_COLOR);
        graphics.fill(x0, y, x1, y1, background);
        int rowY = y + 2;
        for (PreviewLine line : previewLines(LookColors.noteText(look.text(), background), background)) {
            graphics.drawString(font, Component.literal(fit(line.text(), x1 - x0 - 4)).withStyle(line.style()), x0 + 2, rowY, line.color(), false);
            rowY += 10;
        }
    }

    /** Up to two lines as the screen will draw them: the title, then the first non-blank lines; a sample if empty. */
    private List<PreviewLine> previewLines(int textColor, int background) {
        NoteContent content = NoteText.parse(text, centered, checklist);
        List<PreviewLine> lines = new ArrayList<>();
        if (!content.title().isEmpty()) {
            lines.add(new PreviewLine(content.title(), Style.EMPTY.withUnderlined(true), NoteColors.argb(content.titleColor(), textColor)));
        }
        for (NoteContent.Line line : content.lines()) {
            if (lines.size() >= 2) {
                break;
            }
            if (line.text().isEmpty()) {
                continue;
            }
            int color = NoteColors.argb(line.color(), textColor);
            if (line.checked()) {
                color = ScreenLook.blend(color, background, 0.45);
            }
            lines.add(new PreviewLine(NoteLayout.prefix(line) + line.text(),
                    line.checked() ? Style.EMPTY.withStrikethrough(true) : Style.EMPTY, color));
        }
        if (lines.isEmpty()) {
            lines.add(new PreviewLine(Component.translatable("screen.stockframe.look.sample").getString(), Style.EMPTY, textColor));
        }
        return lines;
    }

    private String fit(String value, int maxWidth) {
        if (font.width(value) <= maxWidth) {
            return value;
        }
        return font.plainSubstrByWidth(value, Math.max(0, maxWidth - font.width(".."))).stripTrailing() + "..";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
