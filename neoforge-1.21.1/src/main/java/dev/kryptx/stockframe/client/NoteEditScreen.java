package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.network.SaveNotesPayload;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The note editor: one text box in the format of {@link NoteText}, made friendly for to-do lists:
 * <ul>
 *   <li><b>Checklist</b>: every line becomes a to-do, so players just type one item per line (no "[ ]" to learn).
 *       Flipping it re-formats the text so no item appears or disappears.</li>
 *   <li><b>+ Add to-do</b>: starts a new item line and puts the cursor there.</li>
 *   <li><b>Clear done</b>: removes ticked items.</li>
 *   <li><b>Centre text</b>: sign style.</li>
 * </ul>
 * Done sends the parsed content to the server, which sanitizes it.
 */
public class NoteEditScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    /** Fits Minecraft's smallest GUI (240 units tall at GUI scale 2 in an 854x480 window) with room to spare. */
    private static final int PANEL_HEIGHT = 222;
    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFFB08D4A;
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFF8A93A6;

    private final BlockPos pos;
    private String text;
    private boolean centered;
    private boolean checklist;
    private int left;
    private int top;
    private MultiLineEditBox editor;
    /** Set by "+ Add to-do": a mouse click focuses the clicked button AFTER its action runs, so focus moves back here. */
    private boolean refocusEditor;

    public NoteEditScreen(BlockPos pos, NoteContent notes) {
        super(Component.translatable("screen.stockframe.notes.title"));
        this.pos = pos;
        this.text = NoteText.format(notes).stripTrailing();
        this.centered = notes.centered();
        this.checklist = notes.checklist();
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

        editor = new MultiLineEditBox(font, left + 8, top + 27, PANEL_WIDTH - 16, 126,
                Component.translatable("screen.stockframe.notes.placeholder"),
                Component.translatable("screen.stockframe.notes.title"));
        // 1.21.1's text box has no line limit; the character limit holds it, and parsing keeps MAX_LINES lines.
        editor.setCharacterLimit((NoteContent.MAX_LINES + 1) * (NoteContent.MAX_LINE_LENGTH + 8));
        editor.setValue(text);
        editor.setValueListener(value -> text = value);
        addRenderableWidget(editor);

        // Bottom row: the sign-style option, then Cancel / Done.
        int bottomY = top + PANEL_HEIGHT - 24;
        addRenderableWidget(Checkbox.builder(Component.translatable("screen.stockframe.notes.center"), font)
                .pos(left + 8, bottomY)
                .selected(centered)
                .onValueChange((box, value) -> centered = value)
                .build());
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
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend1"), left + 8, top + 159, HINT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend2"), left + 8, top + 170, HINT_COLOR, false);
        graphics.drawString(font, Component.translatable("screen.stockframe.notes.legend3"), left + 8, top + 181, HINT_COLOR, false);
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
        PacketDistributor.sendToServer(new SaveNotesPayload(pos, NoteText.parse(text, centered, checklist)));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
