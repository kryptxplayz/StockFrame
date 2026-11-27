package dev.kryptx.stockframe.guide;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One page of the StockFrame Guide, parsed for the BUILT-IN reader: the fallback used when GuideME is not installed.
 * GuideME reads the same Markdown files itself ({@code assets/stockframe/guides/stockframe/stockframe_guide/*.md}); this class reads the
 * subset those pages use, so both readers show the same text from one source.
 *
 * <p>Understood: the frontmatter's {@code navigation} title, position and icon; {@code #} headings; paragraphs; {@code *}
 * and {@code 1.} lists (indented continuation lines join the item); tables; {@code **bold**}, {@code `code`} and
 * {@code [text](page.md)} inline. GuideME tags: {@code <ItemImage>} and {@code <BlockImage>} become item icons (a
 * {@code <Row>} of them one row of icons); every other tag ({@code <RecipeFor>} and so on) is skipped, which is why the
 * pages also describe each recipe in words. Pure Java.
 */
public record GuidePage(String id, String title, int position, String icon, List<Block> blocks) {

    /** The guide's namespace: ids without one ({@code display_monitor}) mean {@code stockframe:display_monitor}. */
    public static final String NAMESPACE = "stockframe";

    public sealed interface Block permits Heading, Paragraph, ListItem, TableRow, Icons {}

    public record Heading(int level, List<Span> spans) implements Block {}

    public record Paragraph(List<Span> spans) implements Block {}

    /** A list entry; {@code marker} is "•" or the number with its dot ("1."). */
    public record ListItem(String marker, List<Span> spans) implements Block {}

    public record TableRow(List<List<Span>> cells, boolean header) implements Block {}

    /** Item or block ids to draw as icons, in a row. */
    public record Icons(List<String> ids) implements Block {}

    /** A run of text; {@code link} is the target page ("display-monitor.md") or null. */
    public record Span(String text, boolean bold, boolean code, String link) {}

    private static final Pattern IMAGE = Pattern.compile("<(?:ItemImage|BlockImage)\\b[^>]*\\bid=\"([^\"]+)\"");
    private static final Pattern NUMBERED = Pattern.compile("^(\\d+)\\.\\s+(.*)$");
    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\[([^\\]]+)\\]\\(([^)]+)\\)");

    /** Parses a page; {@code id} is its file name ("display-monitor.md"), the default title if the page has none. */
    public static GuidePage parse(String id, String source) {
        List<String> lines = new ArrayList<>(List.of(source.replace("\r", "").split("\n", -1)));
        String title = id;
        int position = Integer.MAX_VALUE;
        String icon = null;
        if (!lines.isEmpty() && lines.get(0).strip().equals("---")) {
            int end = 1;
            while (end < lines.size() && !lines.get(end).strip().equals("---")) {
                String line = lines.get(end).strip();
                if (line.startsWith("title:")) {
                    title = line.substring(6).strip();
                } else if (line.startsWith("position:")) {
                    try {
                        position = Integer.parseInt(line.substring(9).strip());
                    } catch (NumberFormatException ignored) {
                        // keep the default: the page sorts last
                    }
                } else if (line.startsWith("icon:")) {
                    icon = qualify(line.substring(5).strip());
                }
                end++;
            }
            lines = lines.subList(Math.min(end + 1, lines.size()), lines.size());
        }
        return new GuidePage(id, title, position, icon, blocks(lines));
    }

    private static List<Block> blocks(List<String> lines) {
        List<Block> blocks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        StringBuilder item = null;
        String marker = null;
        List<String> rowIcons = null;
        for (String raw : lines) {
            String line = raw.strip();
            boolean continuation = item != null && !line.isEmpty() && raw.startsWith("  ")
                    && !line.startsWith("* ") && !line.startsWith("- ") && !NUMBERED.matcher(line).matches();
            if (continuation) {
                item.append(' ').append(line);
                continue;
            }
            if (item != null) {
                blocks.add(new ListItem(marker, spans(item.toString())));
                item = null;
            }
            if (rowIcons != null) {
                if (line.startsWith("</Row")) {
                    blocks.add(new Icons(List.copyOf(rowIcons)));
                    rowIcons = null;
                } else {
                    Matcher image = IMAGE.matcher(line);
                    if (image.find()) {
                        rowIcons.add(qualify(image.group(1)));
                    }
                }
                continue;
            }
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("* ") || line.startsWith("- ")
                    || line.startsWith("|") || line.startsWith("<") || NUMBERED.matcher(line).matches()) {
                flush(paragraph, blocks);
            }
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("#")) {
                int level = 0;
                while (level < line.length() && line.charAt(level) == '#') {
                    level++;
                }
                blocks.add(new Heading(Math.min(level, 3), spans(line.substring(level).strip())));
            } else if (line.startsWith("* ") || line.startsWith("- ")) {
                marker = "•";
                item = new StringBuilder(line.substring(2).strip());
            } else if (NUMBERED.matcher(line).matches()) {
                Matcher numbered = NUMBERED.matcher(line);
                numbered.matches();
                marker = numbered.group(1) + ".";
                item = new StringBuilder(numbered.group(2));
            } else if (line.startsWith("|")) {
                table(line, blocks);
            } else if (line.startsWith("<Row")) {
                rowIcons = new ArrayList<>();
            } else if (line.startsWith("<")) {
                Matcher image = IMAGE.matcher(line);
                if (image.find()) {
                    blocks.add(new Icons(List.of(qualify(image.group(1)))));
                }
                // any other GuideME tag (RecipeFor, GameScene...) has no built-in rendering: skipped
            } else {
                if (!paragraph.isEmpty()) {
                    paragraph.append(' ');
                }
                paragraph.append(line);
            }
        }
        if (item != null) {
            blocks.add(new ListItem(marker, spans(item.toString())));
        }
        flush(paragraph, blocks);
        return List.copyOf(blocks);
    }

    private static void flush(StringBuilder paragraph, List<Block> blocks) {
        if (!paragraph.isEmpty()) {
            blocks.add(new Paragraph(spans(paragraph.toString())));
            paragraph.setLength(0);
        }
    }

    private static void table(String line, List<Block> blocks) {
        String body = line.strip();
        if (body.replace("|", "").replace("-", "").replace(":", "").isBlank()) {
            // the |---|---| line: it marks the row above as the header
            if (!blocks.isEmpty() && blocks.get(blocks.size() - 1) instanceof TableRow row) {
                blocks.set(blocks.size() - 1, new TableRow(row.cells(), true));
            }
            return;
        }
        if (body.startsWith("|")) {
            body = body.substring(1);
        }
        if (body.endsWith("|")) {
            body = body.substring(0, body.length() - 1);
        }
        List<List<Span>> cells = new ArrayList<>();
        for (String cell : body.split("\\|", -1)) {
            cells.add(spans(cell.strip()));
        }
        blocks.add(new TableRow(List.copyOf(cells), false));
    }

    /** Splits inline Markdown into spans: **bold**, `code` and [text](link); everything else is plain. */
    public static List<Span> spans(String text) {
        List<Span> spans = new ArrayList<>();
        Matcher matcher = INLINE.matcher(text);
        int at = 0;
        while (matcher.find()) {
            if (matcher.start() > at) {
                spans.add(new Span(text.substring(at, matcher.start()), false, false, null));
            }
            if (matcher.group(1) != null) {
                spans.add(new Span(matcher.group(1), true, false, null));
            } else if (matcher.group(2) != null) {
                spans.add(new Span(matcher.group(2), false, true, null));
            } else {
                spans.add(new Span(matcher.group(3), false, false, matcher.group(4)));
            }
            at = matcher.end();
        }
        if (at < text.length()) {
            spans.add(new Span(text.substring(at), false, false, null));
        }
        return List.copyOf(spans);
    }

    /** "display_monitor" -> "stockframe:display_monitor"; ids that have a namespace stay as they are. */
    public static String qualify(String id) {
        return id.contains(":") ? id : NAMESPACE + ":" + id;
    }

    /** The page a link points to ("../x/display-monitor.md#part" -> "display-monitor.md"), or null for other links. */
    public static String linkedPage(String link) {
        if (link == null) {
            return null;
        }
        String target = link;
        int hash = target.indexOf('#');
        if (hash >= 0) {
            target = target.substring(0, hash);
        }
        int slash = target.lastIndexOf('/');
        if (slash >= 0) {
            target = target.substring(slash + 1);
        }
        return target.endsWith(".md") ? target : null;
    }
}
