package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.AbstractScreenBlock;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.network.OpenMonitorConfigPayload;
import dev.kryptx.stockframe.network.SaveMonitorConfigPayload;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StockEntry;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import dev.kryptx.stockframe.network.ModNetwork;

/**
 * The picking menu. Left: what can be added (what the linked storage holds now, or everything in the game: every item,
 * every fluid and energy). Right: what the screen shows, in order, with optional labels. Nothing picked = the screen
 * shows everything (energy, fluids, items; largest first). Bottom: the screen's background and name colours (Phase G),
 * with a preview. Done sends it all to the server, which validates it.
 */
public class MonitorConfigScreen extends Screen {

    private static final int PANEL_WIDTH = 344;
    private static final int PANEL_HEIGHT = 230; // the smallest GUI is 240 tall
    private static final int ROW = 18;
    private static final int LIST_WIDTH = 160;

    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFF4C566A;
    private static final int LIST_COLOR = 0xFF0B1016;
    private static final int HOVER_COLOR = 0x30FFFFFF;
    private static final int SELECTED_COLOR = 0x5544AACC;
    private static final int TEXT_COLOR = 0xFFD8DEE9;
    private static final int DIM_COLOR = 0xFF8A93A6;
    private static final int TITLE_COLOR = 0xFFFFFFFF;

    private enum Source { STORAGE, EVERYTHING }

    /** The two swatch rows (Phase G), as {@link ColorSwatch#row()}. */
    public static final int ROW_BACKGROUND = 0;
    public static final int ROW_NAMES = 1;
    public static final int ROW_CASING = 2;
    public static final int ROW_BEZEL = 3;

    /** A preview line: a name, its amount and the amount's kind (for its colour). */
    private record PreviewRow(String name, String amount, ResourceKind kind) {}

    /** A pick being edited: mutable so the label box can change it in place. */
    private static final class Pick {
        final ResourceKind kind;
        final ResourceLocation id;
        String label;

        Pick(ResourceKind kind, ResourceLocation id, String label) {
            this.kind = kind;
            this.id = id;
            this.label = label;
        }
    }

    /** A row in the left list. */
    private record Candidate(ResourceKind kind, ResourceLocation id, String name, long amount, boolean inStorage) {}

    private final BlockPos pos;
    private final boolean linked;
    private final BlockPos linkedPos;
    private final List<StockEntry> available;
    private final Map<String, Long> storageAmounts = new HashMap<>();
    private final List<Pick> picks = new ArrayList<>();

    private CountStyle style;
    private ScreenLook look;
    /** The colour part whose swatches show (v0.0.28): one of the ROW_ numbers. */
    private int part = ROW_BACKGROUND;
    private final List<ColorSwatch> swatches = new ArrayList<>();
    private int tabsEnd;
    private Source source = Source.STORAGE;
    private String search = "";
    private List<Candidate> candidates = List.of();
    private List<Candidate> everythingCache;
    private int leftScroll;
    private int rightScroll;
    private int selectedPick = -1;

    private int left;
    private int top;
    private EditBox searchBox;
    private EditBox labelBox;

    public MonitorConfigScreen(OpenMonitorConfigPayload data) {
        super(Component.translatable("screen.stockframe.config.title"));
        this.pos = data.pos();
        this.linked = data.linked();
        this.linkedPos = data.linkedPos();
        this.available = data.available();
        this.style = data.style();
        this.look = data.look();
        for (StockEntry entry : available) {
            storageAmounts.put(key(entry.kind(), entry.id()), entry.amount());
        }
        for (SelectedItem pick : data.selection()) {
            picks.add(new Pick(pick.kind(), pick.item(), pick.label()));
        }
        refilter();
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        int leftX = left + 8;
        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;

        searchBox = new EditBox(font, leftX, top + 30, LIST_WIDTH, 16, Component.translatable("screen.stockframe.config.search"));
        searchBox.setHint(Component.translatable("screen.stockframe.config.search"));
        searchBox.setMaxLength(64);
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value;
            leftScroll = 0;
            refilter();
        });
        addRenderableWidget(searchBox);

        addRenderableWidget(Button.builder(sourceLabel(), button -> {
                    source = source == Source.STORAGE ? Source.EVERYTHING : Source.STORAGE;
                    button.setMessage(sourceLabel());
                    leftScroll = 0;
                    refilter();
                })
                .bounds(leftX, top + 50, LIST_WIDTH, 16)
                .build());

        int buttonY = top + 130;
        int third = (LIST_WIDTH - 4) / 3;
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.config.up"), b -> move(-1))
                .bounds(rightX, buttonY, third, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.config.down"), b -> move(1))
                .bounds(rightX + third + 2, buttonY, third, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.config.remove"), b -> removeSelected())
                .bounds(rightX + 2 * (third + 2), buttonY, LIST_WIDTH - 2 * (third + 2), 16).build());

        labelBox = new EditBox(font, rightX, top + 150, LIST_WIDTH, 16, Component.translatable("screen.stockframe.config.label"));
        labelBox.setHint(Component.translatable("screen.stockframe.config.label"));
        labelBox.setMaxLength(SelectedItem.MAX_LABEL_LENGTH);
        labelBox.setValue(selectedPick >= 0 ? picks.get(selectedPick).label : "");
        labelBox.setResponder(value -> {
            if (selectedPick >= 0 && selectedPick < picks.size()) {
                picks.get(selectedPick).label = value;
            }
        });
        addRenderableWidget(labelBox);

        // Colours (v0.0.28): tabs pick the part (Background, the text, Casing on full blocks, Bezel) and ONE swatch
        // row below shows Default + the 16 dyes for it, so four colours fit the height two rows used before.
        int[] parts = hasCasing() ? new int[] {ROW_BACKGROUND, ROW_NAMES, ROW_CASING, ROW_BEZEL}
                : new int[] {ROW_BACKGROUND, ROW_NAMES, ROW_BEZEL};
        if (!hasCasing() && part == ROW_CASING) {
            part = ROW_BACKGROUND;
        }
        int tabX = left + 8;
        for (int p : parts) {
            PartTab tab = addRenderableWidget(new PartTab(tabX, lookTop(), partLabel(p), p, () -> part, this::selectPart));
            tabX += tab.getWidth() + 2;
        }
        tabsEnd = tabX;
        swatches.clear();
        for (int p : parts) {
            for (int color = ScreenLook.DEFAULT; color < ScreenLook.DYE_NAMES.size(); color++) {
                int c = color;
                int x = left + 8 + (color + 1) * ColorSwatch.SIZE;
                ColorSwatch swatch = addRenderableWidget(new ColorSwatch(x, lookTop() + ColorSwatch.SIZE + 2, p, c,
                        () -> swatchFill(p, c), () -> partColor(p), picked -> {
                            look = withPart(p, picked);
                        }));
                swatch.visible = p == part;
                swatches.add(swatch);
            }
        }

        int bottomY = top + PANEL_HEIGHT - 24;
        addRenderableWidget(Button.builder(Component.translatable("screen.stockframe.config.clear"), b -> {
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

    /** 1.20.1's Screen.render() draws only the widgets: draw the dimmed world and the panel first, then them. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderPanel(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * 1.21.1's render() draws the background, then the widgets; the panel and lists go here, after the (blurred)
     * background and under the widgets, the same order as the 26.1.2 version.
     */
    private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, BORDER_COLOR);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, PANEL_COLOR);

        graphics.drawString(font, title, left + 8, top + 7, TITLE_COLOR, false);
        Component status = linked
                ? Component.translatable("screen.stockframe.config.linked", linkedPos.getX() + ", " + linkedPos.getY() + ", " + linkedPos.getZ())
                : Component.translatable("screen.stockframe.config.not_linked");
        graphics.drawString(font, status, left + 8, top + 18, DIM_COLOR, false);

        int rightX = left + PANEL_WIDTH - 8 - LIST_WIDTH;
        graphics.drawString(font, Component.translatable("screen.stockframe.config.on_screen", picks.size()), rightX, top + 34, TEXT_COLOR, false);

        drawCandidates(graphics, mouseX, mouseY);
        drawPicks(graphics, mouseX, mouseY, rightX);
        drawLook(graphics);
    }

    private void drawCandidates(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + 8;
        int y0 = leftListTop();
        int y1 = leftListBottom();
        graphics.fill(x, y0, x + LIST_WIDTH, y1, LIST_COLOR);
        if (candidates.isEmpty()) {
            String key = source == Source.STORAGE && available.isEmpty()
                    ? "screen.stockframe.config.storage_empty"
                    : "screen.stockframe.config.no_match";
            drawWrapped(graphics, Component.translatable(key), x + 4, y0 + 4, LIST_WIDTH - 8);
            return;
        }
        graphics.enableScissor(x, y0, x + LIST_WIDTH, y1);
        int visible = (y1 - y0) / ROW + 1;
        for (int i = leftScroll; i < Math.min(candidates.size(), leftScroll + visible); i++) {
            Candidate candidate = candidates.get(i);
            int y = y0 + (i - leftScroll) * ROW;
            boolean picked = indexOfPick(candidate.kind(), candidate.id()) >= 0;
            if (mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + ROW && mouseY < y1) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ROW, HOVER_COLOR);
            }
            graphics.renderItem(ResourceDisplay.icon(candidate.kind(), candidate.id()), x + 1, y + 1);
            // Short style keeps the column narrow: "48K mB", "1.23M FE".
            String amount = candidate.inStorage() ? candidate.kind().formatAmount(CountStyle.SHORT, candidate.amount(), 0) : "";
            int amountWidth = font.width(amount);
            String name = fit(candidate.name(), LIST_WIDTH - 22 - amountWidth - 6);
            graphics.drawString(font, name, x + 20, y + 5, picked ? DIM_COLOR : TEXT_COLOR, false);
            if (!amount.isEmpty()) {
                graphics.drawString(font, amount, x + LIST_WIDTH - 3 - amountWidth, y + 5, ResourceDisplay.amountColor(candidate.kind()), false);
            }
        }
        graphics.disableScissor();
    }

    private void drawPicks(GuiGraphics graphics, int mouseX, int mouseY, int x) {
        int y0 = rightListTop();
        int y1 = rightListBottom();
        graphics.fill(x, y0, x + LIST_WIDTH, y1, LIST_COLOR);
        if (picks.isEmpty()) {
            drawWrapped(graphics, Component.translatable("screen.stockframe.config.auto_hint"), x + 4, y0 + 4, LIST_WIDTH - 8);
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
            graphics.renderItem(ResourceDisplay.icon(pick.kind, pick.id), x + 1, y + 1);
            String name = pick.label.isBlank() ? ResourceDisplay.name(pick.kind, pick.id) : pick.label;
            graphics.drawString(font, fit((i + 1) + ". " + name, LIST_WIDTH - 24), x + 20, y + 5, TEXT_COLOR, false);
        }
        graphics.disableScissor();
    }

    /** The colour rows' labels and a preview of the screen with the chosen colours (the swatches are widgets). */
    private void drawLook(GuiGraphics graphics) {
        int y = lookTop();
        int x0 = previewLeft();
        int x1 = left + PANEL_WIDTH - 8;
        int y0 = y;
        int y1 = y + 2 * ColorSwatch.SIZE + 2;
        if (x1 - x0 < 40) {
            return; // a long translation of the labels left no room
        }
        int background = LookColors.background(look.background());
        if (hasCasing()) {
            graphics.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, LookColors.casing(look.casing()));
        }
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, LookColors.bezel(look.bezel(), false));
        graphics.fill(x0, y0, x1, y1, background);
        int nameColor = LookColors.text(look.text(), background);
        List<PreviewRow> rows = previewRows();
        int rowY = rows.size() == 1 ? (y0 + y1 - 8) / 2 : y0 + 2;
        for (PreviewRow row : rows) {
            int amountWidth = font.width(row.amount());
            graphics.drawString(font, fit(row.name(), x1 - x0 - 4 - amountWidth - 4), x0 + 2, rowY, nameColor, false);
            graphics.drawString(font, row.amount(), x1 - 2 - amountWidth, rowY,
                    ScreenLook.readableOn(ResourceDisplay.amountColor(row.kind()), background), false);
            rowY += 10;
        }
    }

    private void drawWrapped(GuiGraphics graphics, Component text, int x, int y, int width) {
        int line = 0;
        for (var part : font.split(text, width)) {
            graphics.drawString(font, part, x, y + line * 10, DIM_COLOR, false);
            line++;
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        int leftX = left + 8;
        if (mx >= leftX && mx < leftX + LIST_WIDTH && my >= leftListTop() && my < leftListBottom()) {
            int index = leftScroll + (int) ((my - leftListTop()) / ROW);
            if (index >= 0 && index < candidates.size()) {
                Candidate candidate = candidates.get(index);
                addPick(candidate.kind(), candidate.id());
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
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
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- actions

    private void addPick(ResourceKind kind, ResourceLocation id) {
        int existing = indexOfPick(kind, id);
        if (existing >= 0) {
            selectPick(existing);
            return;
        }
        if (picks.size() >= SelectedItem.MAX_SELECTED) {
            return;
        }
        picks.add(new Pick(kind, id, ""));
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
            selection.add(new SelectedItem(pick.kind, pick.id, pick.label.strip()));
        }
        ModNetwork.sendToServer(new SaveMonitorConfigPayload(pos, selection, style, look));
        onClose();
    }

    // ---------------------------------------------------------------- data

    private void refilter() {
        String query = search.strip().toLowerCase(Locale.ROOT);
        List<Candidate> pool;
        if (source == Source.STORAGE) {
            pool = new ArrayList<>();
            for (StockEntry entry : available) {
                pool.add(new Candidate(entry.kind(), entry.id(), ResourceDisplay.name(entry.kind(), entry.id()), entry.amount(), true));
            }
        } else {
            pool = everything();
        }
        if (query.isEmpty()) {
            candidates = pool;
        } else {
            List<Candidate> matches = new ArrayList<>();
            for (Candidate candidate : pool) {
                if (candidate.name().toLowerCase(Locale.ROOT).contains(query) || candidate.id().toString().contains(query)) {
                    matches.add(candidate);
                }
            }
            candidates = matches;
        }
    }

    /**
     * Energy, Ars source, every source fluid, every Mekanism chemical and every item in the game (built once, each group sorted by name), marked with the
     * storage amount where the linked storage has some. This is how a player picks something before it is produced.
     */
    private List<Candidate> everything() {
        if (everythingCache == null) {
            List<Candidate> all = new ArrayList<>();
            all.add(candidate(ResourceKind.ENERGY, StorageReader.ENERGY_ID));
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(StorageReader.GTCEU)) {
                all.add(candidate(ResourceKind.EU, StorageReader.EU_ID));
            }
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(StorageReader.ARS_NOUVEAU)) {
                all.add(candidate(ResourceKind.SOURCE, StorageReader.SOURCE_ID));
            }
            List<Candidate> fluids = new ArrayList<>();
            for (Fluid fluid : BuiltInRegistries.FLUID) {
                if (fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState())) {
                    fluids.add(candidate(ResourceKind.FLUID, BuiltInRegistries.FLUID.getKey(fluid)));
                }
            }
            fluids.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            all.addAll(fluids);
            List<Candidate> chemicals = new ArrayList<>();
            for (var id : StorageReader.chemicalIds()) { // Mekanism only; empty otherwise
                chemicals.add(candidate(ResourceKind.CHEMICAL, id));
            }
            chemicals.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            all.addAll(chemicals);
            List<Candidate> items = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item != Items.AIR) {
                    items.add(candidate(ResourceKind.ITEM, BuiltInRegistries.ITEM.getKey(item)));
                }
            }
            items.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
            all.addAll(items);
            everythingCache = all;
        }
        return everythingCache;
    }

    private Candidate candidate(ResourceKind kind, ResourceLocation id) {
        Long amount = storageAmounts.get(key(kind, id));
        return new Candidate(kind, id, ResourceDisplay.name(kind, id), amount == null ? 0 : amount, amount != null);
    }

    private int indexOfPick(ResourceKind kind, ResourceLocation id) {
        for (int i = 0; i < picks.size(); i++) {
            Pick pick = picks.get(i);
            if (pick.kind == kind && pick.id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static String key(ResourceKind kind, ResourceLocation id) {
        return kind + "|" + id;
    }

    private Component sourceLabel() {
        return Component.translatable(source == Source.STORAGE
                ? "screen.stockframe.config.source_storage"
                : "screen.stockframe.config.source_all");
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
        return lookTop() - 6;
    }

    private int rightListTop() {
        return top + 46;
    }

    private int rightListBottom() {
        return top + 126;
    }

    /** Top of the two swatch rows (background, then names), above the bottom buttons. */
    private int lookTop() {
        return top + 174;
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
    }

    private static Component partLabel(int which) {
        return Component.translatable(switch (which) {
            case ROW_BACKGROUND -> "screen.stockframe.look.background";
            case ROW_NAMES -> "screen.stockframe.look.names";
            case ROW_CASING -> "screen.stockframe.look.casing";
            default -> "screen.stockframe.look.bezel";
        });
    }

    /** What a swatch of {@code which} part shows for colour {@code c}. */
    private int swatchFill(int which, int c) {
        return switch (which) {
            case ROW_BACKGROUND -> LookColors.background(c);
            case ROW_NAMES -> LookColors.text(c, LookColors.background(look.background()));
            case ROW_CASING -> LookColors.casing(c);
            default -> LookColors.bezel(c, false);
        };
    }

    private int partColor(int which) {
        return switch (which) {
            case ROW_BACKGROUND -> look.background();
            case ROW_NAMES -> look.text();
            case ROW_CASING -> look.casing();
            default -> look.bezel();
        };
    }

    private ScreenLook withPart(int which, int c) {
        return switch (which) {
            case ROW_BACKGROUND -> look.withBackground(c);
            case ROW_NAMES -> look.withText(c);
            case ROW_CASING -> look.withCasing(c);
            default -> look.withBezel(c);
        };
    }

    /** Left edge of the preview: right of the swatch row and of the tabs, with room for the casing ring. */
    private int previewLeft() {
        return Math.max(left + 8 + (ScreenLook.DYE_NAMES.size() + 1) * ColorSwatch.SIZE, tabsEnd) + 8;
    }

    /** Up to two lines as the screen will show them: the first picks, else what the storage holds, else a sample. */
    private List<PreviewRow> previewRows() {
        List<PreviewRow> rows = new ArrayList<>();
        for (Pick pick : picks.subList(0, Math.min(2, picks.size()))) {
            Long amount = storageAmounts.get(key(pick.kind, pick.id));
            String name = pick.label.isBlank() ? ResourceDisplay.name(pick.kind, pick.id) : pick.label.strip();
            rows.add(new PreviewRow(name, pick.kind.formatAmount(style, amount == null ? 0 : amount, 0), pick.kind));
        }
        if (picks.isEmpty()) {
            for (StockEntry entry : available.subList(0, Math.min(2, available.size()))) {
                rows.add(new PreviewRow(ResourceDisplay.name(entry.kind(), entry.id()),
                        entry.kind().formatAmount(style, entry.amount(), 0), entry.kind()));
            }
        }
        if (rows.isEmpty()) {
            rows.add(new PreviewRow(ResourceDisplay.name(ResourceKind.ITEM, BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT)),
                    style.format(1234), ResourceKind.ITEM));
        }
        return rows;
    }

    private static int rowsIn(int y0, int y1) {
        return Math.max(1, (y1 - y0) / ROW);
    }
}
