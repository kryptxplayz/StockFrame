package dev.kryptx.stockframe.client;

import java.util.Locale;

/**
 * A readable name when the game only has a raw translation key.
 *
 * <p>Some items take their name from data on the stack (Apotheosis gems: one item, {@code apotheosis:gem}, whose
 * name comes from the gem stored on each stack). A screen row is one item id with no stack data, so asking the game
 * for that item's name returns the untranslated key ({@code item.apotheosis.gem}, seen on camera in Evo 2 EP11,
 * 2026-11-29). In that case we show the id's path in title case instead ({@code Gem}).
 */
public final class DisplayNames {

    private DisplayNames() {}

    /**
     * True when {@code name} is an untranslated key: no spaces, at least one dot, nothing but lowercase letters,
     * digits and {@code . _ - : /}. Real names have capitals or spaces ({@code Raw Iron}, {@code U-235}).
     */
    public static boolean looksLikeKey(String name) {
        if (name == null || name.isEmpty() || name.indexOf('.') < 0) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-' || c == ':' || c == '/';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** An id path in title case: {@code raw_gem_block} becomes {@code Raw Gem Block}, {@code ores/tin} {@code Ores Tin}. */
    public static String fromPath(String path) {
        StringBuilder out = new StringBuilder();
        for (String word : path.split("[_/\\-.]+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.length() > 0 ? out.toString() : path;
    }

    /** The game's name, unless it is a raw key: then the id's path in title case. */
    public static String readable(String gameName, String idPath) {
        return looksLikeKey(gameName) ? fromPath(idPath) : gameName;
    }
}
