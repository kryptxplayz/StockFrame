package dev.kryptx.stockframe.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.kryptx.stockframe.guide.GuidePage.Heading;
import dev.kryptx.stockframe.guide.GuidePage.Icons;
import dev.kryptx.stockframe.guide.GuidePage.ListItem;
import dev.kryptx.stockframe.guide.GuidePage.Paragraph;
import dev.kryptx.stockframe.guide.GuidePage.Span;
import dev.kryptx.stockframe.guide.GuidePage.TableRow;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class GuidePageTest {

    private static final String PAGE = """
            ---
            navigation:
              title: Display Monitor
              icon: display_monitor
              position: 20
            item_ids:
            - display_monitor
            ---

            # Display Monitor

            <BlockImage id="display_monitor" scale="4" />

            The screen shows **rows** of names
            and amounts. See [the Linker](monitor-linker.md).

            * First item that goes on
              over two lines.
            * Second with `code`.

            1. Craft it.
            2. Place it.

            <Row>
              <BlockImage id="display_monitor" scale="3" />
              <ItemImage id="minecraft:paper" scale="2" />
            </Row>

            <RecipeFor id="display_monitor" />

            | Storage | 1.21.1 |
            | --- | --- |
            | Chests | Yes |
            """;

    @Test
    void readsTheFrontmatter() {
        GuidePage page = GuidePage.parse("display-monitor.md", PAGE);
        assertEquals("Display Monitor", page.title());
        assertEquals(20, page.position()); // the sample's icon line is GuideME's and is ignored here
    }

    @Test
    void readsEveryBlockInOrder() {
        List<GuidePage.Block> blocks = GuidePage.parse("display-monitor.md", PAGE).blocks();
        assertEquals(new Heading(1, List.of(new Span("Display Monitor", false, false, null))), blocks.get(0));
        assertEquals(new Icons(List.of("stockframe:display_monitor")), blocks.get(1));
        Paragraph paragraph = assertInstanceOf(Paragraph.class, blocks.get(2));
        assertEquals(List.of(
                new Span("The screen shows ", false, false, null),
                new Span("rows", true, false, null),
                new Span(" of names and amounts. See ", false, false, null),
                new Span("the Linker", false, false, "monitor-linker.md"),
                new Span(".", false, false, null)), paragraph.spans());
        assertEquals(new ListItem("•", List.of(new Span("First item that goes on over two lines.", false, false, null))),
                blocks.get(3));
        assertEquals(new ListItem("•", List.of(new Span("Second with ", false, false, null), new Span("code", false, true, null),
                new Span(".", false, false, null))), blocks.get(4));
        assertEquals("1.", assertInstanceOf(ListItem.class, blocks.get(5)).marker());
        assertEquals("2.", assertInstanceOf(ListItem.class, blocks.get(6)).marker());
        assertEquals(new Icons(List.of("stockframe:display_monitor", "minecraft:paper")), blocks.get(7));
        TableRow header = assertInstanceOf(TableRow.class, blocks.get(8)); // RecipeFor was skipped
        assertTrue(header.header());
        assertEquals(2, header.cells().size());
        TableRow row = assertInstanceOf(TableRow.class, blocks.get(9));
        assertEquals(List.of(new Span("Chests", false, false, null)), row.cells().get(0));
        assertEquals(10, blocks.size());
    }

    @Test
    void aPageWithoutFrontmatterIsNamedByItsFile() {
        GuidePage page = GuidePage.parse("notes.md", "Just text.");
        assertEquals("notes.md", page.title());
        assertEquals(Integer.MAX_VALUE, page.position());
        assertEquals(List.of(new Paragraph(List.of(new Span("Just text.", false, false, null)))), page.blocks());
    }

    @Test
    void linksPointAtPages() {
        assertEquals("display-monitor.md", GuidePage.linkedPage("display-monitor.md"));
        assertEquals("display-monitor.md", GuidePage.linkedPage("../x/display-monitor.md#recipe"));
        assertNull(GuidePage.linkedPage("https://example.com"));
        assertNull(GuidePage.linkedPage(null));
    }

    /**
     * Every real guide page parses, has a title and a position, links only to pages that exist, and declares no
     * navigation icon (Kryptx: icons in a page list look messy; GuideME draws the frontmatter icon in its sidebar).
     */
    @Test
    void theShippedGuideIsComplete() throws IOException {
        Path folder = Path.of(System.getProperty("user.dir")).getParent()
                .resolve("common/src/main/resources/assets/stockframe/guides/stockframe/stockframe_guide");
        List<Path> files;
        try (Stream<Path> stream = Files.list(folder)) {
            files = stream.filter(p -> p.toString().endsWith(".md")).sorted().toList();
        }
        assertTrue(files.size() >= 10, "pages found: " + files.size());
        List<String> names = files.stream().map(p -> p.getFileName().toString()).toList();
        for (Path file : files) {
            assertTrue(!hasNavigationIcon(read(file)), file + " declares a navigation icon");
            GuidePage page = GuidePage.parse(file.getFileName().toString(), read(file));
            assertTrue(page.position() != Integer.MAX_VALUE, file + " has no position");
            assertTrue(!page.title().endsWith(".md"), file + " has no title");
            for (GuidePage.Block block : page.blocks()) {
                for (Span span : spansOf(block)) {
                    String target = GuidePage.linkedPage(span.link());
                    if (span.link() != null) {
                        assertTrue(target != null && names.contains(target), file + " links to a missing page: " + span.link());
                    }
                    assertTrue(!span.text().contains("—"), file + " has an em-dash");
                }
            }
        }
    }

    @Test
    void theIconCheckCanFail() {
        assertTrue(hasNavigationIcon(PAGE));
        assertTrue(!hasNavigationIcon(PAGE.replace("  icon: display_monitor\n", "")));
        assertTrue(!hasNavigationIcon("No frontmatter.\nicon: in the body is just text"));
    }

    /** True if the page's frontmatter (between the first two "---" lines) has an {@code icon:} line. */
    private static boolean hasNavigationIcon(String source) {
        List<String> lines = List.of(source.replace("\r", "").split("\n", -1));
        if (lines.isEmpty() || !lines.get(0).strip().equals("---")) {
            return false;
        }
        for (int i = 1; i < lines.size() && !lines.get(i).strip().equals("---"); i++) {
            if (lines.get(i).strip().startsWith("icon:")) {
                return true;
            }
        }
        return false;
    }

    /** An instanceof chain, not a pattern switch: shared code also compiles for 1.20.1 (Java 17). */
    private static List<Span> spansOf(GuidePage.Block block) {
        if (block instanceof Heading heading) {
            return heading.spans();
        } else if (block instanceof Paragraph paragraph) {
            return paragraph.spans();
        } else if (block instanceof ListItem item) {
            return item.spans();
        } else if (block instanceof TableRow row) {
            return row.cells().stream().flatMap(List::stream).toList();
        }
        return List.of(); // Icons
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
