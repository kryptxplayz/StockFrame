package dev.kryptx.drawerscreen.client;

import dev.kryptx.drawerscreen.network.OpenMonitorConfigPayload;
import dev.kryptx.drawerscreen.network.SaveMonitorConfigPayload;
import dev.kryptx.drawerscreen.storage.CountStyle;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import dev.kryptx.drawerscreen.storage.StockEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The item-picking menu. Left: what can be added (the linked storage, or every item in the game). Right: what the
 * screen shows, in order, with optional labels. Nothing picked = the screen shows everything, largest first.
 * Done sends the picks to the server, which validates them.
 */
public class MonitorConfigScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    private static final int PANEL_HEIGHT = 224;
    private static final int ROW = 18;
    private static final int LIST_WIDTH = 160;

    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFF4C566A;
    private static final int LIST_COLOR = 0xFF0B1016;
    private static final int HOVER_COLOR = 0x30FFFFFF;
    private static final int SELECTED_COLOR = 0x5544AACC;
    private static final int TEXT_COLOR = 0xFFD8DEE9;
    private static final int DIM_COLOR = 0xFF8A93A6;
    private static final int COUNT_COLOR = 0xFF5CE1E6;
    private static final int TITLE_COLOR = 0xFFFFFFFF;

    private enum Source { STORAGE, ALL_ITEMS }

    /** A pick being edited: mutable so the label box can change it in place. */
    private static final class Pick {
        final Identifier item;
        String label;

        Pick(Identifier item, String label) {
            this.item = item;
            this.label = label;
        }
    }

    /** A row in the left list. */
    private record Candidate(Identifier item, String name, long count, boolean inStorage) {}

    private final BlockPos pos;
    private final boolean linked;
    private final BlockPos linkedPos;
    private final List<StockEntry> available;
    private final Map<Identifier, Long> storageCounts = new HashMap<>();
    private final List<Pick> picks = new ArrayList<>();

    private CountStyle style;
    private Source source = Source.STORAGE;
    private String search = "";
    private List<Candidate> candidates = List.of();
    private List<Candidate> allItemsCache;
    private int leftScroll;
    private int rightScroll;
    private int selectedPick = -1;

    private int left;
    private int top;
    private EditBox searchBox;
    private EditBox labelBox;
    private Button sourceButton;

    public MonitorConfigScreen(OpenMonitorConfigPayload data) {
        super(Component.translatable("screen.drawerscreen.config.title"));
        this.pos = data.pos();
        this.linked = data.linked();
        this.linkedPos = data.linkedPos();
        this.available = data.available();
        this.style = data.style();
        for (StockEntry entry : available) {
            storageCounts.put(entry.item(), entry.count());
        }
        for (SelectedItem pick : data.selection()) {
            picks.add(new Pick(pick.item(), pick.label()));
        }
        refilter();
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        int leftX = left + 8;
        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;

        searchBox = new EditBox(font, leftX, top + 30, LIST_WIDTH, 16, Component.translatable("screen.drawerscreen.config.search"));
        searchBox.setHint(Component.translatable("screen.drawerscreen.config.search"));
        searchBox.setMaxLength(64);
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value;
            leftScroll = 0;
            refilter();
        });
        addRenderableWidget(searchBox);

        sourceButton = Button.builder(sourceLabel(), button -> {
                    source = source == Source.STORAGE ? Source.ALL_ITEMS : Source.STORAGE;
                    button.setMessage(sourceLabel());
                    leftScroll = 0;
                    refilter();
                })
                .bounds(leftX, top + 50, LIST_WIDTH, 16)
                .build();
        addRenderableWidget(sourceButton);

        int buttonY = top + 156;
        int third = (LIST_WIDTH - 4) / 3;
        addRenderableWidget(Button.builder(Component.translatable("screen.drawerscreen.config.up"), b -> move(-1))
                .bounds(rightX, buttonY, third, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.drawerscreen.config.down"), b -> move(1))
                .bounds(rightX + third + 2, buttonY, third, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.drawerscreen.config.remove"), b -> removeSelected())
                .bounds(rightX + 2 * (third + 2), buttonY, LIST_WIDTH - 2 * (third + 2), 16).build());

        labelBox = new EditBox(font, rightX, top + 176, LIST_WIDTH, 16, Component.translatable("screen.drawerscreen.config.label"));
        labelBox.setHint(Component.translatable("screen.drawerscreen.config.label"));
        labelBox.setMaxLength(SelectedItem.MAX_LABEL_LENGTH);
        labelBox.setValue(selectedPick >= 0 ? picks.get(selectedPick).label : "");
        labelBox.setResponder(value -> {
            if (selectedPick >= 0 && selectedPick < picks.size()) {
                picks.get(selectedPick).label = value;
            }
        });
        addRenderableWidget(labelBox);

        int bottomY = top + PANEL_HEIGHT - 24;
        addRenderableWidget(Button.builder(Component.translatable("screen.drawerscreen.config.clear"), b -> {
                    picks.clear();
                    selectPick(-1);
                })
                .bounds(left + 8, bottomY, 60, 18).build());
        addRenderableWidget(Button.builder(Component.translatable(style.translationKey()), button -> {
                    style = style.next();
                    button.setMessage(Component.translatable(style.translationKey()));
                })
                .bounds(left + 72, bottomY, 92, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + PANEL_WIDTH - 8 - 164, bottomY, 80, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> save())
                .bounds(left + PANEL_WIDTH - 8 - 80, bottomY, 80, 18).build());

        setInitialFocus(searchBox);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, BORDER_COLOR);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, PANEL_COLOR);

        graphics.text(font, title, left + 8, top + 7, TITLE_COLOR, false);
        Component status = linked
                ? Component.translatable("screen.drawerscreen.config.linked", linkedPos.getX() + ", " + linkedPos.getY() + ", " + linkedPos.getZ())
                : Component.translatable("screen.drawerscreen.config.not_linked");
        graphics.text(font, status, left + 8, top + 18, DIM_COLOR, false);

        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;
        graphics.text(font, Component.translatable("screen.drawerscreen.config.on_screen", picks.size()), rightX, top + 34, TEXT_COLOR, false);

        drawCandidates(graphics, mouseX, mouseY);
        drawPicks(graphics, mouseX, mouseY, rightX);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawCandidates(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = left + 8;
        int y0 = leftListTop();
        int y1 = leftListBottom();
        graphics.fill(x, y0, x + LIST_WIDTH, y1, LIST_COLOR);
        if (candidates.isEmpty()) {
            String key = source == Source.STORAGE && available.isEmpty()
                    ? "screen.drawerscreen.config.storage_empty"
                    : "screen.drawerscreen.config.no_match";
            drawWrapped(graphics, Component.translatable(key), x + 4, y0 + 4, LIST_WIDTH - 8);
            return;
        }
        graphics.enableScissor(x, y0, x + LIST_WIDTH, y1);
        int visible = (y1 - y0) / ROW + 1;
        for (int i = leftScroll; i < Math.min(candidates.size(), leftScroll + visible); i++) {
            Candidate candidate = candidates.get(i);
            int y = y0 + (i - leftScroll) * ROW;
            boolean picked = indexOfPick(candidate.item()) >= 0;
            if (mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + ROW && mouseY < y1) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, HOVER_COLOR);
            }
            graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(candidate.item())), x + 1, y + 1);
            String count = candidate.inStorage() ? Long.toString(candidate.count()) : "";
            int countWidth = font.width(count);
            String name = fit(candidate.name(), LIST_WIDTH - 22 - countWidth - 6);
            graphics.text(font, name, x + 20, y + 5, picked ? DIM_COLOR : TEXT_COLOR, false);
            if (!count.isEmpty()) {
                graphics.text(font, count, x + LIST_WIDTH - 3 - countWidth, y + 5, COUNT_COLOR, false);
            }
        }
        graphics.disableScissor();
    }

    private void drawPicks(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x) {
        int y0 = rightListTop();
        int y1 = rightListBottom();
        graphics.fill(x, y0, x + LIST_WIDTH, y1, LIST_COLOR);
        if (picks.isEmpty()) {
            drawWrapped(graphics, Component.translatable("screen.drawerscreen.config.auto_hint"), x + 4, y0 + 4, LIST_WIDTH - 8);
            return;
        }
        graphics.enableScissor(x, y0, x + LIST_WIDTH, y1);
        int visible = (y1 - y0) / ROW + 1;
        for (int i = rightScroll; i < Math.min(picks.size(), rightScroll + visible); i++) {
            Pick pick = picks.get(i);
            int y = y0 + (i - rightScroll) * ROW;
            if (i == selectedPick) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, SELECTED_COLOR);
            } else if (mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + ROW && mouseY < y1) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, HOVER_COLOR);
            }
            graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(pick.item)), x + 1, y + 1);
            String name = pick.label.isBlank() ? itemName(pick.item) : pick.label;
            graphics.text(font, fit((i + 1) + ". " + name, LIST_WIDTH - 24), x + 20, y + 5, TEXT_COLOR, false);
        }
        graphics.disableScissor();
    }

    private void drawWrapped(GuiGraphicsExtractor graphics, Component text, int x, int y, int width) {
        int line = 0;
        for (var part : font.split(text, width)) {
            graphics.text(font, part, x, y + line * 10, DIM_COLOR, false);
            line++;
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        int leftX = left + 8;
        if (mx >= leftX && mx < leftX + LIST_WIDTH && my >= leftListTop() && my < leftListBottom()) {
            int index = leftScroll + (int) ((my - leftListTop()) / ROW);
            if (index >= 0 && index < candidates.size()) {
                addPick(candidates.get(index).item());
            }
            return true;
        }
        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;
        if (mx >= rightX && mx < rightX + LIST_WIDTH && my >= rightListTop() && my < rightListBottom()) {
            int index = rightScroll + (int) ((my - rightListTop()) / ROW);
            selectPick(index >= 0 && index < picks.size() ? index : -1);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
        int leftX = left + 8;
        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;
        if (mouseX >= leftX && mouseX < leftX + LIST_WIDTH && mouseY >= leftListTop() && mouseY < leftListBottom()) {
            leftScroll = Mth.clamp(leftScroll + step, 0, Math.max(0, candidates.size() - rowsIn(leftListTop(), leftListBottom())));
            return true;
        }
        if (mouseX >= rightX && mouseX < rightX + LIST_WIDTH && mouseY >= rightListTop() && mouseY < rightListBottom()) {
            rightScroll = Mth.clamp(rightScroll + step, 0, Math.max(0, picks.size() - rowsIn(rightListTop(), rightListBottom())));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- actions

    private void addPick(Identifier item) {
        int existing = indexOfPick(item);
        if (existing >= 0) {
            selectPick(existing);
            return;
        }
        if (picks.size() >= SelectedItem.MAX_SELECTED) {
            return;
        }
        picks.add(new Pick(item, ""));
        selectPick(picks.size() - 1);
        int rows = rowsIn(rightListTop(), rightListBottom());
        rightScroll = Math.max(0, picks.size() - rows);
    }

    private void move(int delta) {
        int target = selectedPick + delta;
        if (selectedPick < 0 || target < 0 || target >= picks.size()) {
            return;
        }
        Pick moved = picks.remove(selectedPick);
        picks.add(target, moved);
        selectPick(target);
    }

    private void removeSelected() {
        if (selectedPick < 0 || selectedPick >= picks.size()) {
            return;
        }
        picks.remove(selectedPick);
        selectPick(Math.min(selectedPick, picks.size() - 1));
    }

    private void selectPick(int index) {
        selectedPick = index;
        if (labelBox != null) {
            labelBox.setValue(index >= 0 ? picks.get(index).label : "");
        }
    }

    private void save() {
        List<SelectedItem> selection = new ArrayList<>();
        for (Pick pick : picks) {
            selection.add(new SelectedItem(pick.item, pick.label.strip()));
        }
        ClientPacketDistributor.sendToServer(new SaveMonitorConfigPayload(pos, selection, style));
        onClose();
    }

    // ---------------------------------------------------------------- data

    private void refilter() {
        String query = search.strip().toLowerCase(Locale.ROOT);
        List<Candidate> pool;
        if (source == Source.STORAGE) {
            pool = new ArrayList<>();
            for (StockEntry entry : available) {
                pool.add(new Candidate(entry.item(), itemName(entry.item()), entry.count(), true));
            }
        } else {
            pool = allItems();
        }
        if (query.isEmpty()) {
            candidates = pool;
        } else {
            List<Candidate> matches = new ArrayList<>();
            for (Candidate candidate : pool) {
                if (candidate.name().toLowerCase(Locale.ROOT).contains(query) || candidate.item().toString().contains(query)) {
                    matches.add(candidate);
                }
            }
            candidates = matches;
        }
    }

    /** Every item in the game (built once, sorted by name), marked with the storage count where it has some. */
    private List<Candidate> allItems() {
        if (allItemsCache == null) {
            List<Candidate> all = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) {
                    continue;
                }
                Identifier id = BuiltInRegistries.ITEM.getKey(item);
                Long count = storageCounts.get(id);
                all.add(new Candidate(id, itemName(id), count == null ? 0 : count, count != null));
            }
            all.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            allItemsCache = all;
        }
        return allItemsCache;
    }

    private int indexOfPick(Identifier item) {
        for (int i = 0; i < picks.size(); i++) {
            if (picks.get(i).item.equals(item)) {
                return i;
            }
        }
        return -1;
    }

    private Component sourceLabel() {
        return Component.translatable(source == Source.STORAGE
                ? "screen.drawerscreen.config.source_storage"
                : "screen.drawerscreen.config.source_all");
    }

    private static String itemName(Identifier id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName().getString();
    }

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width(".."))).stripTrailing() + "..";
    }

    private int leftListTop() {
        return top + 70;
    }

    private int leftListBottom() {
        return top + PANEL_HEIGHT - 30;
    }

    private int rightListTop() {
        return top + 46;
    }

    private int rightListBottom() {
        return top + 152;
    }

    private static int rowsIn(int y0, int y1) {
        return Math.max(1, (y1 - y0) / ROW);
    }
}
