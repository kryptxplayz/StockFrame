package dev.kryptx.stockframe.client;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.guide.GuidePage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/**
 * The StockFrame Guide's BUILT-IN reader, for packs without GuideME (with GuideME the book opens GuideME's guide
 * instead). It reads the same Markdown pages GuideME uses ({@code assets/stockframe/guides/stockframe/stockframe_guide/*.md}, parsed by
 * {@link GuidePage}), so both show the same text: the pages on the left (in their navigation order), the page on the
 * right. The mouse wheel scrolls; clicking a page, or a line that links to one, opens it.
 */
public class GuideBookScreen extends Screen {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String FOLDER = "guides/stockframe/stockframe_guide";
    private static final int LIST_WIDTH = 124;
    /** Page list row: text only (Kryptx: icons there looked messy); all pages fit the smallest GUI, and the list scrolls. */
    private static final int ENTRY = 14;
    private static final int PAD = 8;
    private static final int HEADER = 22;
    private static final int LINE = 10;
    private static final int SCROLLBAR = 6;

    private static final int PANEL_COLOR = 0xF0101418;
    private static final int BORDER_COLOR = 0xFFB08D4A;
    private static final int TEXT_COLOR = 0xFFD8DEE9;
    private static final int DIM_COLOR = 0xFF8A93A6;
    private static final int SELECTED_COLOR = 0x50B08D4A;
    private static final int HOVER_COLOR = 0x30FFFFFF;
    private static final int TRACK_COLOR = 0xFF1E2630;
    // Text styles take RGB without alpha.
    private static final int HEADING_RGB = 0xE3BC6A;
    private static final int SUBHEADING_RGB = 0xF2F4F8;
    private static final int LINK_RGB = 0x7FD4E0;
    private static final int CODE_RGB = 0xA9BCD0;

    /** One laid-out line: text (or a row of icons), its indent, the page it links to (null if none) and its height. */
    private record Line(FormattedCharSequence text, int indent, List<ItemStack> icons, String link, int height) {}

    private final List<GuidePage> pages;
    private int current;
    private List<Line> lines = List.of();
    private int contentHeight;
    private int scroll;
    private int listScroll;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    public GuideBookScreen() {
        super(Component.translatable("item.stockframe.guide_book"));
        this.pages = loadPages();
    }

    /** Every English page of the guide, in navigation order (GuideME keeps translations in "_xx_xx" sub-folders). */
    public static List<GuidePage> loadPages() {
        List<GuidePage> found = new ArrayList<>();
        Map<ResourceLocation, Resource> resources = Minecraft.getInstance().getResourceManager()
                .listResources(FOLDER, id -> id.getPath().endsWith(".md"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation id = entry.getKey();
            String name = id.getPath().substring(FOLDER.length() + 1);
            if (!id.getNamespace().equals(GuidePage.NAMESPACE) || name.contains("/")) {
                continue;
            }
            try (InputStream in = entry.getValue().open()) {
                found.add(GuidePage.parse(name, new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (IOException e) {
                LOG.warn("StockFrame Guide: could not read page {}", id, e);
            }
        }
        found.sort(Comparator.comparingInt(GuidePage::position).thenComparing(GuidePage::id));
        return List.copyOf(found);
    }

    /** The page file names, in order (for the dev harness). */
    public List<String> pageIds() {
        return pages.stream().map(GuidePage::id).toList();
    }

    /** Opens a page by file name ("display-monitor.md"); false if the guide has no such page. */
    public boolean showPage(String id) {
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).id().equals(id)) {
                select(i);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 16, 460);
        panelHeight = Math.min(height - 16, 240);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        layoutPage();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- layout

    private int contentLeft() {
        return left + PAD + LIST_WIDTH + PAD;
    }

    private int contentRight() {
        return left + panelWidth - PAD - SCROLLBAR - 2;
    }

    private int bodyTop() {
        return top + HEADER;
    }

    private int bodyBottom() {
        return top + panelHeight - PAD;
    }

    private void layoutPage() {
        scroll = 0;
        List<Line> out = new ArrayList<>();
        if (!pages.isEmpty() && font != null) {
            int width = Math.max(40, contentRight() - contentLeft());
            for (GuidePage.Block block : pages.get(current).blocks()) {
                if (block instanceof GuidePage.Heading heading) {
                        if (!out.isEmpty()) {
                            out.add(spacer(6));
                        }
                        Style style = Style.EMPTY.withBold(true).withColor(heading.level() == 1 ? HEADING_RGB : SUBHEADING_RGB);
                        wrap(out, styled(heading.spans(), style), width, 0, null);
                        out.add(spacer(3));
                    } else if (block instanceof GuidePage.Paragraph paragraph) {
                        wrap(out, styled(paragraph.spans(), Style.EMPTY), width, 0, onlyLink(paragraph.spans()));
                        out.add(spacer(4));
                    } else if (block instanceof GuidePage.ListItem item) {
                        String marker = item.marker() + " ";
                        int indent = font.width(marker);
                        String link = onlyLink(item.spans());
                        List<FormattedCharSequence> wrapped = font.split(styled(item.spans(), Style.EMPTY), width - indent);
                        for (int i = 0; i < wrapped.size(); i++) {
                            FormattedCharSequence text = i == 0
                                    ? FormattedCharSequence.composite(Component.literal(marker).getVisualOrderText(), wrapped.get(0))
                                    : wrapped.get(i);
                            out.add(new Line(text, i == 0 ? 0 : indent, List.of(), link, LINE));
                        }
                        out.add(spacer(2));
                    } else if (block instanceof GuidePage.TableRow row) {
                        MutableComponent joined = Component.empty();
                        for (int i = 0; i < row.cells().size(); i++) {
                            if (i > 0) {
                                joined.append(Component.literal("  |  ").withStyle(Style.EMPTY.withColor(DIM_COLOR & 0xFFFFFF)));
                            }
                            joined.append(styled(row.cells().get(i), row.header() ? Style.EMPTY.withBold(true) : Style.EMPTY));
                        }
                        wrap(out, joined, width, 0, null);
                        out.add(spacer(2));
                    } else if (block instanceof GuidePage.Icons icons) {
                        List<ItemStack> stacks = new ArrayList<>();
                        for (String id : icons.ids()) {
                            ItemStack stack = stackOf(id);
                            if (!stack.isEmpty()) {
                                stacks.add(stack);
                            }
                        }
                        if (!stacks.isEmpty()) {
                            out.add(new Line(FormattedCharSequence.EMPTY, 0, List.copyOf(stacks), null, 20));
                            out.add(spacer(4));
                        }
                    }
            }
        }
        lines = out;
        contentHeight = out.stream().mapToInt(Line::height).sum();
    }

    private void wrap(List<Line> out, Component text, int width, int indent, String link) {
        for (FormattedCharSequence part : font.split(text, width - indent)) {
            out.add(new Line(part, indent, List.of(), link, LINE));
        }
    }

    private static Line spacer(int height) {
        return new Line(FormattedCharSequence.EMPTY, 0, List.of(), null, height);
    }

    private static MutableComponent styled(List<GuidePage.Span> spans, Style base) {
        MutableComponent out = Component.empty();
        for (GuidePage.Span span : spans) {
            Style style = base;
            if (span.bold()) {
                style = style.withBold(true);
            }
            if (span.code()) {
                style = style.withColor(CODE_RGB);
            }
            if (span.link() != null) {
                style = style.withColor(LINK_RGB).withUnderlined(true);
            }
            out.append(Component.literal(span.text()).withStyle(style));
        }
        return out;
    }

    /** The page a block links to when it has exactly one page link (then the whole block is clickable). */
    private static String onlyLink(List<GuidePage.Span> spans) {
        String found = null;
        for (GuidePage.Span span : spans) {
            String page = GuidePage.linkedPage(span.link());
            if (page != null) {
                if (found != null && !found.equals(page)) {
                    return null;
                }
                found = page;
            }
        }
        return found;
    }

    private static ItemStack stackOf(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(key);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (bodyBottom() - bodyTop()));
    }

    // ---------------------------------------------------------------- drawing

    /** 1.20.1's Screen.render() draws only the widgets: draw the dimmed world and the panel first, then them. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderPanel(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 1.21.1: drawn in renderBackground, after the (blurred) background and under the widgets, like the other screens. */
    private void renderPanel(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, BORDER_COLOR);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, PANEL_COLOR);
        graphics.drawString(font, title, left + PAD, top + 7, BORDER_COLOR, false);
        if (pages.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.stockframe.guide.empty"), left + PAD, top + HEADER, DIM_COLOR, false);
            return;
        }
        drawPageList(graphics, mouseX, mouseY);
        drawContent(graphics, mouseX, mouseY);
    }

    private void drawPageList(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + PAD;
        for (int i = listScroll; i < pages.size(); i++) {
            int y = bodyTop() + (i - listScroll) * ENTRY;
            if (y + ENTRY > bodyBottom()) {
                break;
            }
            boolean hovered = mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + ENTRY;
            if (i == current) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ENTRY, SELECTED_COLOR);
            } else if (hovered) {
                graphics.fill(x, y, x + LIST_WIDTH, y + ENTRY, HOVER_COLOR);
            }
            String name = pages.get(i).title();
            int room = LIST_WIDTH - 10;
            if (font.width(name) > room) {
                name = font.plainSubstrByWidth(name, room - font.width("..")).stripTrailing() + "..";
            }
            graphics.drawString(font, name, x + 4, y + 3, i == current ? TEXT_COLOR : DIM_COLOR, false);
        }
        if (pages.size() > visibleEntries()) {
            // A thin bar beside the list shows there is more to scroll to.
            int track = visibleEntries() * ENTRY;
            int bar = Math.max(8, track * visibleEntries() / pages.size());
            int barY = bodyTop() + (track - bar) * listScroll / Math.max(1, pages.size() - visibleEntries());
            graphics.fill(x + LIST_WIDTH - 2, barY, x + LIST_WIDTH, barY + bar, BORDER_COLOR);
        }
        graphics.fill(contentLeft() - PAD / 2 - 1, bodyTop(), contentLeft() - PAD / 2, bodyBottom(), TRACK_COLOR);
    }

    private void drawContent(GuiGraphics graphics, int mouseX, int mouseY) {
        int x0 = contentLeft();
        int x1 = contentRight();
        int y0 = bodyTop();
        int y1 = bodyBottom();
        graphics.enableScissor(x0, y0, x1, y1);
        int y = y0 - scroll;
        for (Line line : lines) {
            if (y + line.height() > y0 && y < y1) {
                if (line.link() != null && mouseX >= x0 && mouseX < x1 && mouseY >= y && mouseY < y + line.height()
                        && mouseY >= y0 && mouseY < y1) {
                    graphics.fill(x0 - 2, y - 1, x1, y + line.height() - 1, HOVER_COLOR);
                }
                if (!line.icons().isEmpty()) {
                    for (int i = 0; i < line.icons().size(); i++) {
                        graphics.renderItem(line.icons().get(i), x0 + i * 20, y + 2);
                    }
                } else {
                    graphics.drawString(font, line.text(), x0 + line.indent(), y, TEXT_COLOR, false);
                }
            }
            y += line.height();
        }
        graphics.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int track = y1 - y0;
            int bar = Math.max(16, track * track / (track + max));
            int barY = y0 + (track - bar) * scroll / max;
            int sx = left + panelWidth - PAD - SCROLLBAR;
            graphics.fill(sx, y0, sx + SCROLLBAR, y1, TRACK_COLOR);
            graphics.fill(sx, barY, sx + SCROLLBAR, barY + bar, BORDER_COLOR);
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && clickAt(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean clickAt(double mouseX, double mouseY) {
        int listX = left + PAD;
        if (mouseX >= listX && mouseX < listX + LIST_WIDTH && mouseY >= bodyTop() && mouseY < bodyBottom()) {
            int index = listScroll + (int) ((mouseY - bodyTop()) / ENTRY);
            if (index >= 0 && index < pages.size()) {
                select(index);
                return true;
            }
            return false;
        }
        if (mouseX >= contentLeft() && mouseX < contentRight() && mouseY >= bodyTop() && mouseY < bodyBottom()) {
            int y = bodyTop() - scroll;
            for (Line line : lines) {
                if (mouseY >= y && mouseY < y + line.height()) {
                    return line.link() != null && showPage(line.link());
                }
                y += line.height();
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (mouseY < bodyTop() || mouseY >= bodyBottom()) {
            return super.mouseScrolled(mouseX, mouseY, scrollY);
        }
        if (mouseX >= contentLeft() && mouseX < left + panelWidth) {
            scroll = Mth.clamp(scroll - (int) Math.round(scrollY * 20), 0, maxScroll());
            return true;
        }
        if (mouseX >= left + PAD && mouseX < left + PAD + LIST_WIDTH) {
            int step = scrollY > 0 ? -1 : scrollY < 0 ? 1 : 0;
            listScroll = Mth.clamp(listScroll + step, 0, Math.max(0, pages.size() - visibleEntries()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    /** Opens page {@code index} and scrolls the page list so it is in view. */
    private void select(int index) {
        current = index;
        if (current < listScroll) {
            listScroll = current;
        } else if (current >= listScroll + visibleEntries()) {
            listScroll = current - visibleEntries() + 1;
        }
        layoutPage();
    }

    private int visibleEntries() {
        return Math.max(1, (bodyBottom() - bodyTop()) / ENTRY);
    }

    /** Scrolls the page by {@code pixels} (for the dev harness). */
    public void scrollBy(int pixels) {
        scroll = Mth.clamp(scroll + pixels, 0, maxScroll());
    }
}
