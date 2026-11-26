package dev.kryptx.stockframe.notes;

import java.util.ArrayList;
import java.util.List;

/**
 * The editor's plain-text format, both ways. Pure Java (unit-tested).
 *
 * <pre>
 * # Oritech Room          title (the first "# " line only)
 * &amp;a[ ] Restock fluxite    to-do, green (&amp;0-&amp;f colour codes, before or after the marker)
 * [x] Fix the reactor     to-do, ticked
 * Just a note             plain text
 * </pre>
 *
 * Blank lines are kept (they space a board out). Anything beyond the limits is cut, never rejected.
 */
public final class NoteText {

    private NoteText() {}

    public static NoteContent parse(String text, boolean centered) {
        String title = "";
        int titleColor = NoteContent.DEFAULT_COLOR;
        boolean haveTitle = false;
        List<NoteContent.Line> lines = new ArrayList<>();
        String[] raw = text.replace("\r", "").split("\n", -1);
        int end = raw.length;
        while (end > 0 && raw[end - 1].isBlank()) {
            end--; // trailing blank lines carry no meaning
        }
        for (int i = 0; i < end && lines.size() < NoteContent.MAX_LINES; i++) {
            String line = raw[i].strip();
            int color = NoteContent.DEFAULT_COLOR;
            int[] leading = new int[] {-1};
            line = stripColor(line, leading);
            if (leading[0] >= 0) {
                color = leading[0];
            }
            if (!haveTitle && line.startsWith("# ")) {
                String rest = stripColor(line.substring(2).strip(), leading);
                title = rest;
                titleColor = leading[0] >= 0 ? leading[0] : color;
                haveTitle = true;
                continue;
            }
            boolean todo = false;
            boolean checked = false;
            if (line.startsWith("[ ]") || line.startsWith("[]")) {
                todo = true;
                line = line.substring(line.indexOf(']') + 1).strip();
            } else if (line.startsWith("[x]") || line.startsWith("[X]")) {
                todo = true;
                checked = true;
                line = line.substring(3).strip();
            }
            int[] after = new int[] {-1};
            line = stripColor(line, after);
            if (after[0] >= 0) {
                color = after[0];
            }
            lines.add(new NoteContent.Line(todo, checked, color, line));
        }
        return new NoteContent(title, titleColor, centered, lines).sanitized();
    }

    /** Back to editor text; parse(format(c)) == c for any sanitized content. */
    public static String format(NoteContent content) {
        StringBuilder out = new StringBuilder();
        if (!content.title().isEmpty()) {
            out.append("# ").append(colorPrefix(content.titleColor())).append(content.title()).append('\n');
        }
        for (NoteContent.Line line : content.lines()) {
            out.append(colorPrefix(line.color()));
            if (line.todo()) {
                out.append(line.checked() ? "[x] " : "[ ] ");
            }
            out.append(line.text()).append('\n');
        }
        return out.toString();
    }

    private static String colorPrefix(int color) {
        return color == NoteContent.DEFAULT_COLOR ? "" : "&" + NoteColors.code(color);
    }

    /** Removes leading "&x" colour codes; the last one wins and is reported in {@code found[0]}. */
    private static String stripColor(String line, int[] found) {
        String rest = line;
        while (rest.length() >= 2 && rest.charAt(0) == '&' && NoteColors.fromCode(rest.charAt(1)) >= 0) {
            found[0] = NoteColors.fromCode(rest.charAt(1));
            rest = rest.substring(2).stripLeading();
        }
        return rest;
    }
}
