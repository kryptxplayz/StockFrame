package dev.kryptx.stockframe.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Auto-mode rows (v0.0.29 performance): the bounded top-k selection must give exactly what a full sort + cut gives,
 * ties included. Chemicals are keyed by id, so this needs no registries.
 */
class StorageSnapshotTest {

    private static List<StockEntry> reference(Map<ResourceLocation, Long> amounts, int max) {
        List<StockEntry> all = new ArrayList<>();
        amounts.forEach((id, amount) -> all.add(new StockEntry(ResourceKind.CHEMICAL, id, amount, 0, "")));
        all.sort(Comparator.comparingLong(StockEntry::amount).reversed()
                .thenComparing((StockEntry e) -> e.id().getNamespace()).thenComparing(e -> e.id().getPath()));
        return all.size() > max ? all.subList(0, max) : all;
    }

    @Test
    void topRowsMatchAFullSortWithTies() {
        Random random = new Random(42);
        String[] namespaces = {"a", "ab", "mod", "zeta"};
        for (int round = 0; round < 20; round++) {
            Map<ResourceLocation, Long> amounts = new HashMap<>();
            int size = 1 + random.nextInt(3000);
            for (int i = 0; i < size; i++) {
                ResourceLocation id = new ResourceLocation(namespaces[random.nextInt(namespaces.length)], "thing_" + i);
                amounts.put(id, (long) (1 + random.nextInt(round % 2 == 0 ? 5 : 100_000))); // even rounds: many ties
            }
            for (int max : new int[] {1, 7, 64, 500, 5000}) {
                assertEquals(reference(amounts, max), StorageSnapshot.ofChemicals(amounts).rows(max), "size " + size + ", max " + max);
            }
        }
    }

    @Test
    void energyComesFirstAndCountsTowardsTheCap() {
        Map<ResourceLocation, Long> amounts = Map.of(new ResourceLocation("m", "x"), 5L, new ResourceLocation("m", "y"), 9L);
        StorageSnapshot snapshot = new StorageSnapshot(Map.of(), Map.of(), true, 100, 1000, amounts, false, 0, 0, false, 0, 0);
        List<StockEntry> rows = snapshot.rows(2);
        assertEquals(ResourceKind.ENERGY, rows.get(0).kind());
        assertEquals("y", rows.get(1).id().getPath());
        assertEquals(2, rows.size());
    }

    @Test
    void gregTechEnergyIsAnEuRowAfterFeWithItsCapacity() {
        StorageSnapshot snapshot = new StorageSnapshot(Map.of(), Map.of(), true, 100, 1000)
                .merge(StorageSnapshot.ofEu(1_000, 16_000));
        java.util.List<StockEntry> rows = snapshot.rows(64);
        assertEquals(ResourceKind.ENERGY, rows.get(0).kind());
        assertEquals(ResourceKind.EU, rows.get(1).kind());
        assertEquals(1_000, rows.get(1).amount());
        assertEquals(16_000, rows.get(1).capacity());
        assertEquals(1_000, snapshot.amountOf(ResourceKind.EU, StorageReader.EU_ID));
        assertEquals(16_000, snapshot.capacityOf(ResourceKind.EU));
    }
}
