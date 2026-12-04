package dev.kryptx.stockframe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The repository's public pages follow the public text rules: no em or en dashes and no emoji. Every branch has a
 * README and common/README.md; main (the branch with the ROADMAP) also has the CHANGELOG and the GitHub issue forms.
 * A written rule is not enforcement; this test is.
 */
class PublicTextTest {

    /** The repository root: tests run in a loader folder, one level below it. */
    private static final Path ROOT = Path.of(System.getProperty("user.dir")).getParent();

    @Test
    void publicPagesUseNoDashesOrEmoji() throws IOException {
        List<Path> files = new ArrayList<>(List.of(ROOT.resolve("README.md"), ROOT.resolve("common/README.md")));
        if (Files.exists(ROOT.resolve("ROADMAP.md"))) {
            files.add(ROOT.resolve("ROADMAP.md"));
            files.add(ROOT.resolve("CHANGELOG.md"));
            try (Stream<Path> forms = Files.list(ROOT.resolve(".github/ISSUE_TEMPLATE"))) {
                forms.filter(p -> p.toString().endsWith(".yml")).sorted().forEach(files::add);
            }
            assertTrue(files.size() >= 6, "public pages found: " + files);
        }
        for (Path file : files) {
            assertTrue(Files.exists(file), file + " is missing");
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String problem = problem(lines.get(i));
                assertEquals(null, problem, file.getFileName() + ":" + (i + 1) + " has " + problem);
            }
        }
    }

    @Test
    void theCheckCanFail() {
        assertEquals("an em dash", problem("Screens — and signs"));
        assertEquals("an en dash", problem("1.20.1–1.21.1"));
        assertEquals("an emoji", problem("Shipped 🎉"));
        assertEquals("an emoji", problem("Done ✅"));
        assertEquals(null, problem("Plain text with a hyphen-minus, \"quotes\" and ... dots."));
    }

    /** What breaks the public text rules on this line, or null if nothing does. */
    private static String problem(String line) {
        if (line.indexOf('—') >= 0) {
            return "an em dash";
        }
        if (line.indexOf('–') >= 0) {
            return "an en dash";
        }
        boolean emoji = line.codePoints().anyMatch(c -> (c >= 0x1F000 && c <= 0x1FAFF) || (c >= 0x2600 && c <= 0x27BF)
                || c == 0xFE0F);
        return emoji ? "an emoji" : null;
    }
}
