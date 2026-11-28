package dev.kryptx.stockframe.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResourceKindTest {

    @Test
    void chemicalsAreInMillibucketsLikeFluids() {
        assertEquals("64000 mB", ResourceKind.CHEMICAL.formatAmount(CountStyle.EXACT, 64_000, 0));
        assertEquals("64K mB", ResourceKind.CHEMICAL.formatAmount(CountStyle.SHORT, 64_000, 0));
        // A tank capacity is not shown: only energy has one meaningful capacity per storage.
        assertEquals("64,000 mB", ResourceKind.CHEMICAL.formatAmount(CountStyle.GROUPED, 64_000, 128_000));
    }

    @Test
    void sourceShowsCapacityLikeEnergy() {
        assertEquals("4,200 / 10,000", ResourceKind.SOURCE.formatAmount(CountStyle.GROUPED, 4_200, 10_000));
        assertEquals("4.2K / 10K", ResourceKind.SOURCE.formatAmount(CountStyle.SHORT, 4_200, 10_000));
        assertEquals("4200", ResourceKind.SOURCE.formatAmount(CountStyle.EXACT, 4_200, 0));
    }

    @Test
    void displayOrderIsEnergySourceFluidsChemicalsItems() {
        java.util.List<ResourceKind> sorted = new java.util.ArrayList<>(java.util.List.of(ResourceKind.values()));
        sorted.sort(java.util.Comparator.comparingInt(ResourceKind::displayOrder)); // stable: FE before EU (both 0)
        assertEquals(java.util.List.of(ResourceKind.ENERGY, ResourceKind.EU, ResourceKind.SOURCE, ResourceKind.FLUID,
                ResourceKind.CHEMICAL, ResourceKind.ITEM), sorted);
    }

    @Test
    void newKindsAreAppendedSoOrdinalsNeverMove() {
        // Packets send the ordinal: moving an existing kind would turn one client's fluids into another's energy.
        assertEquals(0, ResourceKind.ENERGY.ordinal());
        assertEquals(1, ResourceKind.FLUID.ordinal());
        assertEquals(2, ResourceKind.ITEM.ordinal());
        assertEquals(3, ResourceKind.CHEMICAL.ordinal());
        assertEquals(4, ResourceKind.SOURCE.ordinal());
        assertEquals(5, ResourceKind.EU.ordinal());
        assertEquals(ResourceKind.CHEMICAL, ResourceKind.parse("CHEMICAL"));
        assertEquals(ResourceKind.SOURCE, ResourceKind.parse("SOURCE"));
        assertEquals(ResourceKind.EU, ResourceKind.parse("EU"));
    }

    @Test
    void gregTechEnergyIsInEuWithItsCapacity() {
        assertEquals("1,000 / 16,000 EU", ResourceKind.EU.formatAmount(CountStyle.GROUPED, 1_000, 16_000));
        assertEquals("2.5M EU", ResourceKind.EU.formatAmount(CountStyle.SHORT, 2_500_000, 0));
        assertEquals("∞ EU", ResourceKind.EU.formatAmount(CountStyle.EXACT, Long.MAX_VALUE, Long.MAX_VALUE));
    }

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
        assertEquals(ResourceKind.ITEM, ResourceKind.parse("NOT_A_KIND")); // e.g. a save from a newer version
        assertEquals(ResourceKind.ITEM, ResourceKind.parse(""));
    }
}
