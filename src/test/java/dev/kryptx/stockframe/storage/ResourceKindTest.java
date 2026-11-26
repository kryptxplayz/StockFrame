package dev.kryptx.stockframe.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResourceKindTest {

    @Test
    void itemsHaveNoUnit() {
        assertEquals("5048", ResourceKind.ITEM.formatAmount(CountStyle.EXACT, 5048, 0));
        assertEquals("5,048", ResourceKind.ITEM.formatAmount(CountStyle.GROUPED, 5048, 0));
    }

    @Test
    void fluidsAreInMillibuckets() {
        assertEquals("48000 mB", ResourceKind.FLUID.formatAmount(CountStyle.EXACT, 48_000, 0));
        assertEquals("48,000 mB", ResourceKind.FLUID.formatAmount(CountStyle.GROUPED, 48_000, 0));
        assertEquals("48K mB", ResourceKind.FLUID.formatAmount(CountStyle.SHORT, 48_000, 0));
        assertEquals("2.5M mB", ResourceKind.FLUID.formatAmount(CountStyle.EXACT, 2_500_000, 0));
    }

    @Test
    void energyShowsCapacityWhenKnown() {
        assertEquals("1.23M / 5M FE", ResourceKind.ENERGY.formatAmount(CountStyle.EXACT, 1_234_567, 5_000_000));
        assertEquals("1.23M FE", ResourceKind.ENERGY.formatAmount(CountStyle.EXACT, 1_234_567, 0));
        assertEquals("80,000 / 100,000 FE", ResourceKind.ENERGY.formatAmount(CountStyle.GROUPED, 80_000, 100_000));
    }

    @Test
    void infiniteEnergyShowsJustInfinity() {
        assertEquals("∞ FE", ResourceKind.ENERGY.formatAmount(CountStyle.EXACT, Long.MAX_VALUE, Long.MAX_VALUE));
        assertEquals("1.23M FE", ResourceKind.ENERGY.formatAmount(CountStyle.EXACT, 1_234_567, Long.MAX_VALUE));
    }

    @Test
    void fluidsNeverShowACapacity() {
        // A storage's fluid capacity is shared between fluids, so a per-fluid capacity would be misleading.
        assertEquals("100 mB", ResourceKind.FLUID.formatAmount(CountStyle.EXACT, 100, 64_000));
    }

    @Test
    void parseFallsBackToItem() {
        assertEquals(ResourceKind.FLUID, ResourceKind.parse("FLUID"));
        assertEquals(ResourceKind.ITEM, ResourceKind.parse("CHEMICAL")); // not added yet
        assertEquals(ResourceKind.ITEM, ResourceKind.parse(""));
    }

    @Test
    void displayOrderIsEnergyFluidsItems() {
        assertEquals(0, ResourceKind.ENERGY.ordinal());
        assertEquals(1, ResourceKind.FLUID.ordinal());
        assertEquals(2, ResourceKind.ITEM.ordinal());
    }
}
