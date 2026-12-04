package dev.kryptx.stockframe.storage;

/**
 * What a screen row counts. Pure Java (no Minecraft classes) so amount formatting is unit-tested directly.
 *
 * <p>New kinds are APPENDED, never inserted or reordered: saved data uses the name, packets the ordinal. The order on
 * screen (auto mode) is {@link #displayOrder()}: energy (FE, then EU), source, fluids, chemicals, items.
 */
public enum ResourceKind {
    ENERGY(" FE", 0),
    FLUID(" mB", 2),
    ITEM("", 4),
    /** Mekanism chemicals (gases, infusions, pigments, slurries), counted in mB like fluids. 1.21.1 only. */
    CHEMICAL(" mB", 3),
    /**
     * Ars Nouveau source: one pool with a capacity, like energy (a Source Jar holds up to 10,000). No unit: source has
     * only one, and the row is already named "Source" (a unit read "Source 4200 / 10000 Source"). 1.21.1 only.
     */
    SOURCE("", 1),
    /**
     * GregTech CEu energy, in GregTech's own unit: one pool with a capacity, like FE. Forge 1.20.1 only (the version
     * All the Mods 9 Expert, a GregTech pack, runs); converting it to FE would show numbers GregTech players never see.
     */
    EU(" EU", 0);

    private final String unit;
    private final int displayOrder;

    ResourceKind(String unit, int displayOrder) {
        this.unit = unit;
        this.displayOrder = displayOrder;
    }

    /** Where rows of this kind go in auto mode: lower first (energy, source, fluids, chemicals, items). */
    public int displayOrder() {
        return displayOrder;
    }

    /**
     * The amount column: {@code 5048}, {@code 48,000 mB}, {@code 1.23M / 5M FE}. Energy and source show their capacity
     * when the storage reports one (each is ONE pool per storage); other kinds have no single meaningful capacity.
     */
    public String formatAmount(CountStyle style, long amount, long capacity) {
        String value = style.format(amount);
        // An infinite (creative) capacity adds nothing: "∞ FE" or "1.2M FE", never "... / ∞ FE".
        if ((this == ENERGY || this == EU || this == SOURCE) && capacity > 0 && !CountStyle.isInfinite(capacity)) {
            return value + " / " + style.format(capacity) + unit;
        }
        return value + unit;
    }

    /** Unknown or missing names (old saves, bad packets) fall back to ITEM, the only kind in the first versions. */
    public static ResourceKind parse(String name) {
        for (ResourceKind kind : values()) {
            if (kind.name().equals(name)) {
                return kind;
            }
        }
        return ITEM;
    }
}
