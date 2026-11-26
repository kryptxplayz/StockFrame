package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.network.SaveNotesPayload;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The note editor: one text box in the simple format of {@link NoteText} (# title, [ ] to-do, [x] done, &amp;a colours),
 * a "centre text" switch for sign-style boards, and a legend. Done sends the parsed content to the server, which
 * sanitizes it.
 */
public class NoteEditScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    private static final int PANEL_HEIGHT = 230;
    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFFB08D4A;
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFF8A93A6;

    private final BlockPos pos;
    private String text;
    private boolean centered;
    private int left;
    private int top;
    private MultiLineEditBox editor;
    private Checkbox centerBox;

    public NoteEditScreen(BlockPos pos, NoteContent notes) {
        super(Component.translatable("screen.stockframe.notes.title"));
        this.pos = pos;
        this.text = NoteText.format(notes).stripTrailing();
        this.centered = notes.centered();
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;

        editor = MultiLineEditBox.builder()
                .setX(left + 8)
                .setY(top + 22)
                .setPlaceholder(Component.translatable("screen.stockframe.notes.placeholder"))
                .build(font, PANEL_WIDTH - 16, 138, Component.translatable("screen.stockframe.notes.title"));
        editor.setLineLimit(NoteContent.MAX_LINES + 1);
        editor.setCharacterLimit((NoteContent.MAX_LINES + 1) * (NoteContent.MAX_LINE_LENGTH + 8));
        editor.setValue(text, true);
        editor.setValueListener(value -> text = value);
        addRenderableWidget(editor);

        centerBox = Checkbox.builder(Component.translatable("screen.stockframe.notes.center"), font)
                .pos(left + 8, top + PANEL_HEIGHT - 26)
                .selected(centered)
                .onValueChange((box, value) -> centered = value)
                .build();
        addRenderableWidget(centerBox);

        int bottomY = top + PANEL_HEIGHT - 26;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + PANEL_WIDTH - 8 - 164, bottomY, 80, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> save())
                .bounds(left + PANEL_WIDTH - 8 - 80, bottomY, 80, 18).build());

        setInitialFocus(editor);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, BORDER_COLOR);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, PANEL_COLOR);
        graphics.text(font, title, left + 8, top + 8, TITLE_COLOR, false);
        graphics.text(font, Component.translatable("screen.stockframe.notes.legend1"), left + 8, top + 166, HINT_COLOR, false);
        graphics.text(font, Component.translatable("screen.stockframe.notes.legend2"), left + 8, top + 177, HINT_COLOR, false);
        graphics.text(font, Component.translatable("screen.stockframe.notes.legend3"), left + 8, top + 188, HINT_COLOR, false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void save() {
        ClientPacketDistributor.sendToServer(new SaveNotesPayload(pos, NoteText.parse(text, centered)));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
