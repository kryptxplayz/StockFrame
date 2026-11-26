package dev.kryptx.stockframe.storage;

/**
 * What a screen row counts. Pure Java (no Minecraft classes) so amount formatting is unit-tested directly.
 *
 * <p>The declaration order is the display order in auto mode: energy first, then fluids, then items. Later phases add
 * CHEMICAL (Mekanism) and SOURCE (Ars Nouveau); append them, never reorder (saved data uses the name, packets the
 * ordinal).
 */
public enum ResourceKind {
    ENERGY(" FE"),
    FLUID(" mB"),
    ITEM("");

    private final String unit;

    ResourceKind(String unit) {
        this.unit = unit;
    }

    /**
     * The amount column: {@code 5048}, {@code 48,000 mB}, {@code 1.23M / 5M FE}. Energy shows its capacity when the
     * storage reports one; other kinds have no single meaningful capacity.
     */
    public String formatAmount(CountStyle style, long amount, long capacity) {
        String value = style.format(amount);
        // An infinite (creative) capacity adds nothing: "∞ FE" or "1.2M FE", never "... / ∞ FE".
        if (this == ENERGY && capacity > 0 && !CountStyle.isInfinite(capacity)) {
            return value + " / " + style.format(capacity) + unit;
        }
        return value + unit;
    }

    /** Unknown or missing names (old saves, bad packets) fall back to ITEM, the only kind before phase A. */
    public static ResourceKind parse(String name) {
        for (ResourceKind kind : values()) {
            if (kind.name().equals(name)) {
                return kind;
            }
        }
        return ITEM;
    }
}
