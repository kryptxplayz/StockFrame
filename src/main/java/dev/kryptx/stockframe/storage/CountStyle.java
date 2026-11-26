package dev.kryptx.stockframe.storage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * How a screen writes amounts. Chosen per screen in the item-picking menu. Pure Java (no Minecraft classes) so it is
 * unit-tested directly.
 *
 * <ul>
 *   <li>{@link #EXACT}: {@code 92732} (Potter's example), then {@code 1.25M} / {@code 3.4B} from a million.</li>
 *   <li>{@link #GROUPED}: {@code 92,732}, then the same millions/billions.</li>
 *   <li>{@link #SHORT}: {@code 92.7K}, {@code 1.25M}; exact below 1,000.</li>
 * </ul>
 */
public enum CountStyle {
    EXACT,
    GROUPED,
    SHORT;

    /**
     * Amounts at or above this are "infinite": creative blocks report {@code Long.MAX_VALUE} (Refined Storage's creative
     * controller does), and 9.2 quintillion as digits is both meaningless and so wide it shrinks a whole screen.
     */
    public static final long INFINITE = Long.MAX_VALUE / 2;

    public static boolean isInfinite(long count) {
        return count >= INFINITE;
    }

    public String format(long count) {
        if (count < 0) {
            return "-" + format(-count);
        }
        if (isInfinite(count)) {
            return "∞";
        }
        if (count >= 1_000_000_000_000_000L) {
            return scaled(count, 1_000_000_000_000_000L, "Q");
        }
        if (count >= 1_000_000_000_000L) {
            return scaled(count, 1_000_000_000_000L, "T");
        }
        if (count >= 1_000_000_000L) {
            return scaled(count, 1_000_000_000L, "B");
        }
        if (count >= 1_000_000L) {
            return scaled(count, 1_000_000L, "M");
        }
        return switch (this) {
            case EXACT -> Long.toString(count);
            case GROUPED -> String.format(Locale.ROOT, "%,d", count);
            case SHORT -> count < 1_000L ? Long.toString(count) : scaled(count, 1_000L, "K");
        };
    }

    public CountStyle next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String translationKey() {
        return "screen.stockframe.count_style." + name().toLowerCase(Locale.ROOT);
    }

    /** Unknown or missing names fall back to EXACT (old saves, bad packets). */
    public static CountStyle parse(String name) {
        for (CountStyle style : values()) {
            if (style.name().equals(name)) {
                return style;
            }
        }
        return EXACT;
    }

    /** Three significant digits at most: 5.05K, 92.7K, 927K, 1.25M. Trailing zeros are trimmed (1K, not 1.00K). */
    private static String scaled(long count, long unit, String suffix) {
        long whole = count / unit;
        int decimals = whole < 10 ? 2 : whole < 100 ? 1 : 0;
        // Exact decimal maths (doubles turn 1,150,000 into "1.14M"), rounded DOWN so a screen never claims more than
        // the storage holds (999,999 -> 999K, not 1000K).
        BigDecimal value = BigDecimal.valueOf(count).divide(BigDecimal.valueOf(unit), decimals, RoundingMode.FLOOR);
        return value.stripTrailingZeros().toPlainString() + suffix;
    }
}
