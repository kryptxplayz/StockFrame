package dev.kryptx.stockframe.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

/**
 * Everything one linked storage holds right now: item totals, fluid totals (mB) and its energy (FE). Built by
 * {@link StorageReader} once per refresh; turned into screen rows here.
 */
public record StorageSnapshot(
        Map<Item, Long> items, Map<Fluid, Long> fluids, boolean hasEnergy, long energy, long energyCapacity) {

    /** Auto-mode rows: energy first, then fluids, then items; each kind largest first (ties by id), capped. */
    public List<StockEntry> rows(int max) {
        List<StockEntry> rows = new ArrayList<>();
        if (hasEnergy) {
            rows.add(new StockEntry(ResourceKind.ENERGY, StorageReader.ENERGY_ID, energy, energyCapacity, ""));
        }
        Comparator<StockEntry> largestFirst = Comparator.comparingLong(StockEntry::amount).reversed();
        Comparator<StockEntry> order = largestFirst.thenComparing(entry -> entry.id().toString());
        fluids.entrySet().stream()
                .map(e -> new StockEntry(ResourceKind.FLUID, BuiltInRegistries.FLUID.getKey(e.getKey()), e.getValue(), 0, ""))
                .sorted(order)
                .forEach(rows::add);
        items.entrySet().stream()
                .map(e -> new StockEntry(ResourceKind.ITEM, BuiltInRegistries.ITEM.getKey(e.getKey()), e.getValue(), 0, ""))
                .sorted(order)
                .forEach(rows::add);
        return rows.size() > max ? List.copyOf(rows.subList(0, max)) : rows;
    }

    /** How much of one picked resource the storage holds (0 when it has none, e.g. not produced yet). */
    public long amountOf(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> items.getOrDefault(BuiltInRegistries.ITEM.get(id), 0L);
            case FLUID -> fluids.getOrDefault(BuiltInRegistries.FLUID.get(id), 0L);
            case ENERGY -> hasEnergy ? energy : 0L;
        };
    }

    /** Capacity to show next to a picked resource; only energy has a meaningful single capacity. */
    public long capacityOf(ResourceKind kind) {
        return kind == ResourceKind.ENERGY && hasEnergy ? energyCapacity : 0L;
    }
}
