package dev.kryptx.stockframe.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

/**
 * Everything one linked storage holds right now: item totals, fluid totals (mB), its energy (FE) and Mekanism chemical
 * totals (mB, by chemical id; only ever filled on 1.21.1). Built by {@link StorageReader} once per refresh; turned into
 * screen rows here. Same code in every version folder (only the registry API names differ).
 */
public record StorageSnapshot(
        Map<Item, Long> items,
        Map<Fluid, Long> fluids,
        boolean hasEnergy,
        long energy,
        long energyCapacity,
        Map<ResourceLocation, Long> chemicals) {

    /** A storage without chemicals (every reader except the Mekanism one). */
    public StorageSnapshot(Map<Item, Long> items, Map<Fluid, Long> fluids, boolean hasEnergy, long energy, long energyCapacity) {
        this(items, fluids, hasEnergy, energy, energyCapacity, Map.of());
    }

    /** Only chemicals: what the Mekanism reader adds to a block. */
    public static StorageSnapshot ofChemicals(Map<ResourceLocation, Long> chemicals) {
        return new StorageSnapshot(Map.of(), Map.of(), false, 0, 0, chemicals);
    }

    /**
     * This storage plus {@code other}: one block read by the standard capabilities AND an optional mod's reader (a
     * Mekanism machine's energy and fluids plus its chemical tanks). Totals add up.
     */
    public StorageSnapshot merge(StorageSnapshot other) {
        return new StorageSnapshot(
                sum(items, other.items),
                sum(fluids, other.fluids),
                hasEnergy || other.hasEnergy,
                energy + other.energy,
                energyCapacity + other.energyCapacity,
                sum(chemicals, other.chemicals));
    }

    /** Auto-mode rows: energy, fluids, chemicals, items; each kind largest first (ties by id), capped. */
    public List<StockEntry> rows(int max) {
        List<StockEntry> rows = new ArrayList<>();
        if (hasEnergy) {
            rows.add(new StockEntry(ResourceKind.ENERGY, StorageReader.ENERGY_ID, energy, energyCapacity, ""));
        }
        Comparator<StockEntry> largestFirst = Comparator.comparingLong(StockEntry::amount).reversed();
        Comparator<StockEntry> order = largestFirst.thenComparing(entry -> entry.id().toString());
        Stream.of(
                        fluids.entrySet().stream().map(e -> new StockEntry(
                                ResourceKind.FLUID, BuiltInRegistries.FLUID.getKey(e.getKey()), e.getValue(), 0, "")),
                        chemicals.entrySet().stream().map(e -> new StockEntry(
                                ResourceKind.CHEMICAL, e.getKey(), e.getValue(), 0, "")),
                        items.entrySet().stream().map(e -> new StockEntry(
                                ResourceKind.ITEM, BuiltInRegistries.ITEM.getKey(e.getKey()), e.getValue(), 0, "")))
                .forEach(kind -> kind.sorted(order).forEach(rows::add));
        return rows.size() > max ? List.copyOf(rows.subList(0, max)) : rows;
    }

    /** How much of one picked resource the storage holds (0 when it has none, e.g. not produced yet). */
    public long amountOf(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> items.getOrDefault(BuiltInRegistries.ITEM.get(id), 0L);
            case FLUID -> fluids.getOrDefault(BuiltInRegistries.FLUID.get(id), 0L);
            case ENERGY -> hasEnergy ? energy : 0L;
            case CHEMICAL -> chemicals.getOrDefault(id, 0L);
        };
    }

    /** Capacity to show next to a picked resource; only energy has a meaningful single capacity. */
    public long capacityOf(ResourceKind kind) {
        return kind == ResourceKind.ENERGY && hasEnergy ? energyCapacity : 0L;
    }

    private static <K> Map<K, Long> sum(Map<K, Long> a, Map<K, Long> b) {
        if (b.isEmpty()) {
            return a;
        }
        if (a.isEmpty()) {
            return b;
        }
        Map<K, Long> out = new HashMap<>(a);
        b.forEach((key, amount) -> out.merge(key, amount, Long::sum));
        return out;
    }
}
