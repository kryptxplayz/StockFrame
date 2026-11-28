package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.AbstractScreenBlock;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.network.SaveNotesPayload;
import dev.kryptx.stockframe.notes.NoteColors;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteSize;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import dev.kryptx.stockframe.network.ModNetwork;

/**
 * The note editor: one text box in the format of {@link NoteText}, made friendly for to-do lists:
 * <ul>
 *   <li><b>Checklist</b>: every line becomes a to-do, so players just type one item per line (no "[ ]" to learn).
 *       Flipping it re-formats the text so no item appears or disappears.</li>
 *   <li><b>+ Add to-do</b>: starts a new item line and puts the cursor there.</li>
 *   <li><b>Clear done</b>: removes ticked items.</li>
 *   <li><b>Centre text</b>: sign style.</li>
 *   <li><b>Size</b> (Phase G3): Fit (as big as the screen allows, no limit), Small, Medium, Large, Huge.</li>
 *   <li><b>B / U, Shadow, Font</b> (Phase G4): bold, underline, a drop shadow; the default font or Unifont.</li>
 *   <li><b>Background / Text</b> swatches (Phase G2): the screen's colours, with a preview; an "&amp;" code in the
 *       text still wins over the text colour.</li>
 * </ul>
 * Done sends the parsed content to the server, which sanitizes it.
 */
public class NoteEditScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    /** Fits Minecraft's smallest GUI (240 units tall at GUI scale 2 in an 854x480 window) with room to spare. */
    private static final int PANEL_HEIGHT = 232;
    /** Text box height (126 before the colour and style rows; about 11 lines). */
    private static final int EDITOR_HEIGHT = 102;
    /** The two legend lines, under the text box (the Checklist hint is now that box's tooltip). */
    private static final int LEGEND_TOP = 27 + EDITOR_HEIGHT + 6;
    /** The style row (Size, B, U, Shadow, Font), under the legend. */
    private static final int STYLE_TOP = LEGEND_TOP + 24;
    /** The two swatch rows, under the style row and above Centre text / Cancel / Done. */
    private static final int LOOK_TOP = STYLE_TOP + 22;
    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFFB08D4A;
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFF8A93A6;

    /** The two swatch rows, as {@link ColorSwatch#row()}. */
    public static final int ROW_BACKGROUND = 0;
    public static final int ROW_TEXT = 1;
    public static final int ROW_CASING = 2;
    public static final int ROW_BEZEL = 3;

    /** A preview line: the styled text (fitted to the preview) and its colour. */
    private record PreviewLine(Component text, int color) {}

    private final BlockPos pos;
    private String text;
    private boolean centered;
    private boolean checklist;
    private ScreenLook look;
    /** The colour part whose swatches show (v0.0.28): one of the ROW_ numbers. */
    private int part = ROW_BACKGROUND;
    private final List<ColorSwatch> swatches = new ArrayList<>();
    private int tabsEnd;
    private NoteSize size;
    private NoteStyle style;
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
        this.style = notes.style();
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = Math.max(0, (height - PANEL_HEIGHT) / 2);
        int right = left + PANEL_WIDTH - 8;

        // Top row: everything a to-do list needs, side by side.
        int rowY = top + 5;
        Component checklistLabel = Component.translatable("screen.stockframe.notes.checklist");
        Checkbox checklistBox = checkbox(checklistLabel, right - 150 - 10 - checkboxWidth(checklistLabel), rowY, checklist,
                this::setChecklist);
        checklistBox.setTooltip(Tooltip.create(Component.translatable("screen.stockframe.notes.checklist.tooltip")));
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
        // Colours (v0.0.28): tabs pick the part (Background, the text, Casing on full blocks, Bezel) and ONE swatch
        // row below shows Default + the 16 dyes for it, so four colours fit the height two rows used before.
        int[] parts = hasCasing() ? new int[] {ROW_BACKGROUND, ROW_TEXT, ROW_CASING, ROW_BEZEL}
                : new int[] {ROW_BACKGROUND, ROW_TEXT, ROW_BEZEL};
        if (!hasCasing() && part == ROW_CASING) {
            part = ROW_BACKGROUND;
        }
        int tabX = left + 8;
        for (int p : parts) {
            PartTab tab = addRenderableWidget(new PartTab(tabX, top + LOOK_TOP, partLabel(p), p, () -> part, this::selectPart));
            tabX += tab.getWidth() + 2;
        }
        tabsEnd = tabX;
        swatches.clear();
        for (int p : parts) {
            for (int color = ScreenLook.DEFAULT; color < ScreenLook.DYE_NAMES.size(); color++) {
                int c = color;
                int x = left + 8 + (color + 1) * ColorSwatch.SIZE;
                ColorSwatch swatch = addRenderableWidget(new ColorSwatch(x, top + LOOK_TOP + ColorSwatch.SIZE + 2, p, c,
                        () -> swatchFill(p, c), () -> partColor(p), picked -> {
                            look = withPart(p, picked);
                            refocusEditor = true;
                        }));
                swatch.visible = p == part;
                swatches.add(swatch);
            }
        }

        // Bottom row: the sign-style option, then Cancel / Done.
        int bottomY = top + PANEL_HEIGHT - 24;
        addRenderableWidget(checkbox(Component.translatable("screen.stockframe.notes.center"), left + 8, bottomY, centered,
                value -> centered = value));

        // Style row: Size (Phase G3), then B / U, Shadow and Font (Phase G4). Each hands the keyboard back.
        int styleY = top + STYLE_TOP;
        int styleX = left + 8;
        addRenderableWidget(Button.builder(sizeLabel(), button -> {
                    size = size.next();
                    button.setMessage(sizeLabel());
                    refocusEditor = true;
                })
                .bounds(styleX, styleY, 70, 16).build());
        styleX += 74;
        addToggle(styleX, styleY, 18, "screen.stockframe.notes.bold", Style.EMPTY.withBold(true),
                () -> style.bold(), () -> style = style.withBold(!style.bold()));
        addToggle(styleX + 20, styleY, 18, "screen.stockframe.notes.underline", Style.EMPTY.withUnderlined(true),
                () -> style.underline(), () -> style = style.withUnderline(!style.underline()));
        styleX += 42;
        addToggle(styleX, styleY, 56, "screen.stockframe.notes.shadow", Style.EMPTY,
                () -> style.shadow(), () -> style = style.withShadow(!style.shadow()));
        styleX += 60;
        addRenderableWidget(Button.builder(fontLabel(), button -> {
                    style = style.withTypeface(style.typeface().next());
                    button.setMessage(fontLabel());
                    refocusEditor = true;
                })
                .bounds(styleX, styleY, left + PANEL_WIDTH - 8 - styleX, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(right - 164, bottomY, 80, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> save())
                .bounds(right - 80, bottomY, 80, 18).build());

        setInitialFocus(editor);
    }

    /** 1.20.1 has no Checkbox.builder: a checkbox that reports its new value when pressed (box + label width). */
    private Checkbox checkbox(Component label, int x, int y, boolean selected, java.util.function.Consumer<Boolean> onChange) {
        return new Checkbox(x, y, checkboxWidth(label), 20, label, selected) {
            @Override
            public void onPress() {
                super.onPress();
                onChange.accept(selected());
            }
        };
    }

    private int checkboxWidth(Component label) {
        return 24 + font.width(label);
    }

    /** 1.20.1's Screen.render() draws only the widgets: draw the dimmed world and the panel first, then them. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderPanel(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 1.21.1: the panel goes after the (blurred) background and under the widgets (see MonitorConfigScreen). */
    private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, BORDER_COLOR);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, PANEL_COLOR);
        graphics.drawString(font, title, left + 8, top + 10, TITLE_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend2"), left + 8, top + LEGEND_TOP, HINT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend3"), left + 8, top + LEGEND_TOP + 11, HINT_COLOR, false);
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
        ModNetwork.sendToServer(new SaveNotesPayload(pos, NoteText.parse(text, centered, checklist).withSize(size).withStyle(style), look));
        onClose();
    }

    private Component sizeLabel() {
        return Component.translatable("screen.stockframe.notes.size", Component.translatable(size.translationKey()));
    }

    private Component fontLabel() {
        return Component.translatable("screen.stockframe.notes.font", Component.translatable(style.typeface().translationKey()));
    }

    /** A small on/off button (B, U, Shadow): its label is drawn in that style, yellow when on, grey when off. */
    private void addToggle(int x, int y, int width, String key, Style letter, BooleanSupplier on, Runnable flip) {
        addRenderableWidget(Button.builder(toggleLabel(key, letter, on.getAsBoolean()), button -> {
                    flip.run();
                    button.setMessage(toggleLabel(key, letter, on.getAsBoolean()));
                    refocusEditor = true;
                })
                .bounds(x, y, width, 16)
                .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                .build());
    }

    private static Component toggleLabel(String key, Style letter, boolean on) {
        return Component.translatable(key).withStyle(letter.withColor(on ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
    }

    /** False for a flat panel: it has a bezel but no casing to colour (v0.0.28). */
    private boolean hasCasing() {
        return !(net.minecraft.client.Minecraft.getInstance().level != null
                && net.minecraft.client.Minecraft.getInstance().level.getBlockState(pos).getBlock() instanceof AbstractScreenBlock block
                && !block.hasCasing());
    }

    /** Shows the swatch row of {@code picked} (the tabs' click). */
    private void selectPart(int picked) {
        part = picked;
        for (ColorSwatch swatch : swatches) {
            swatch.visible = swatch.row() == picked;
        }
        refocusEditor = true; // a tab click hands the keyboard back to the text box, like a swatch
    }

    private static Component partLabel(int which) {
        return Component.translatable(switch (which) {
            case ROW_BACKGROUND -> "screen.stockframe.look.background";
            case ROW_TEXT -> "screen.stockframe.look.text";
            case ROW_CASING -> "screen.stockframe.look.casing";
            default -> "screen.stockframe.look.bezel";
        });
    }

    /** What a swatch of {@code which} part shows for colour {@code c}. */
    private int swatchFill(int which, int c) {
        return switch (which) {
            case ROW_BACKGROUND -> LookColors.background(c);
            case ROW_TEXT -> LookColors.noteText(c, LookColors.background(look.background()));
            case ROW_CASING -> LookColors.casing(c);
            default -> LookColors.bezel(c, true);
        };
    }

    private int partColor(int which) {
        return switch (which) {
            case ROW_BACKGROUND -> look.background();
            case ROW_TEXT -> look.text();
            case ROW_CASING -> look.casing();
            default -> look.bezel();
        };
    }

    private ScreenLook withPart(int which, int c) {
        return switch (which) {
            case ROW_BACKGROUND -> look.withBackground(c);
            case ROW_TEXT -> look.withText(c);
            case ROW_CASING -> look.withCasing(c);
            default -> look.withBezel(c);
        };
    }

    /** Left edge of the preview: right of the swatch row and of the tabs, with room for the casing ring. */
    private int previewLeft() {
        return Math.max(left + 8 + (ScreenLook.DYE_NAMES.size() + 1) * ColorSwatch.SIZE, tabsEnd) + 8;
    }

    /** The colour rows' labels and a preview of the note's first lines in the chosen colours (swatches are widgets). */
    private void drawLook(GuiGraphics graphics) {
        int y = top + LOOK_TOP;
        int x0 = previewLeft();
        int x1 = left + PANEL_WIDTH - 8;
        int y1 = y + 2 * ColorSwatch.SIZE + 2;
        if (x1 - x0 < 40) {
            return; // a long translation of the labels left no room
        }
        int background = LookColors.background(look.background());
        if (hasCasing()) {
            graphics.fill(x0 - 2, y - 2, x1 + 2, y1 + 2, LookColors.casing(look.casing()));
        }
        graphics.fill(x0 - 1, y - 1, x1 + 1, y1 + 1, LookColors.bezel(look.bezel(), true));
        graphics.fill(x0, y, x1, y1, background);
        int rowY = y + 2;
        for (PreviewLine line : previewLines(LookColors.noteText(look.text(), background), background, x1 - x0 - 4)) {
            graphics.drawString(font, line.text(), x0 + 2, rowY, line.color(), style.shadow());
            rowY += 10;
        }
    }

    /**
     * Up to two lines as the screen will draw them (colours, style, ticks): the title, then the first non-blank lines;
     * a sample if the note is empty. Each is fitted to {@code maxWidth}.
     */
    private List<PreviewLine> previewLines(int textColor, int background, int maxWidth) {
        NoteContent content = NoteText.parse(text, centered, checklist);
        Style base = NoteFonts.style(style);
        List<PreviewLine> lines = new ArrayList<>();
        if (!content.title().isEmpty()) {
            Style titleStyle = base.withUnderlined(true);
            lines.add(new PreviewLine(NoteLayout.styled(fit(content.title(), titleStyle, maxWidth), titleStyle),
                    NoteColors.argb(content.titleColor(), textColor)));
        }
        for (NoteContent.Line line : content.lines()) {
            if (lines.size() >= 2) {
                break;
            }
            if (line.text().isEmpty()) {
                continue;
            }
            int color = NoteColors.argb(line.color(), textColor);
            Style lineStyle = base;
            if (line.checked()) {
                color = ScreenLook.blend(color, background, 0.45);
                lineStyle = base.withStrikethrough(true);
            }
            Component box = NoteLayout.prefixOf(line, lineStyle);
            lines.add(new PreviewLine(box.copy().append(NoteLayout.styled(
                    fit(line.text(), lineStyle, maxWidth - NoteLayout.drawnWidth(font, box)), lineStyle)), color));
        }
        if (lines.isEmpty()) {
            String sample = Component.translatable("screen.stockframe.look.sample").getString();
            lines.add(new PreviewLine(NoteLayout.styled(fit(sample, base, maxWidth), base), textColor));
        }
        return lines;
    }

    /** Shortens {@code value} to {@code maxWidth} measured in its style (bold and other fonts are wider). */
    private String fit(String value, Style valueStyle, int maxWidth) {
        if (NoteLayout.drawnWidth(font, NoteLayout.styled(value, valueStyle)) <= maxWidth) {
            return value;
        }
        int dots = NoteLayout.drawnWidth(font, NoteLayout.styled("..", valueStyle));
        return NoteLayout.headByDrawnWidth(font, value, valueStyle, Math.max(0, maxWidth - dots)).stripTrailing() + "..";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
