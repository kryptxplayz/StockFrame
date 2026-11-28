package dev.kryptx.stockframe.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

/**
 * Everything one linked storage holds right now: item totals, fluid totals (mB), its energy (FE), Mekanism chemical
 * totals (mB, by chemical id), Ars Nouveau source (one pool with a capacity, like energy) and GregTech energy (EU,
 * one pool with a capacity; Forge 1.20.1 only). Chemicals and source are
 * only ever filled on 1.21.1. Built by {@link StorageReader} once per refresh; turned into
 * screen rows here. Same code in every version folder (only the registry API names differ).
 */
public record StorageSnapshot(
        Map<Item, Long> items,
        Map<Fluid, Long> fluids,
        boolean hasEnergy,
        long energy,
        long energyCapacity,
        Map<ResourceLocation, Long> chemicals,
        boolean hasSource,
        long source,
        long sourceCapacity,
        boolean hasEu,
        long eu,
        long euCapacity) {

    /** A storage with only items, fluids and energy (every reader except the Mekanism and Ars ones). */
    public StorageSnapshot(Map<Item, Long> items, Map<Fluid, Long> fluids, boolean hasEnergy, long energy, long energyCapacity) {
        this(items, fluids, hasEnergy, energy, energyCapacity, Map.of(), false, 0, 0, false, 0, 0);
    }

    /** Only chemicals: what the Mekanism reader adds to a block. */
    public static StorageSnapshot ofChemicals(Map<ResourceLocation, Long> chemicals) {
        return new StorageSnapshot(Map.of(), Map.of(), false, 0, 0, chemicals, false, 0, 0, false, 0, 0);
    }

    /** Only source: what the Ars Nouveau reader adds to a block. */
    public static StorageSnapshot ofSource(long source, long sourceCapacity) {
        return new StorageSnapshot(Map.of(), Map.of(), false, 0, 0, Map.of(), true, source, sourceCapacity, false, 0, 0);
    }

    /** Only GregTech energy (EU): what the GregTech reader adds to a block. */
    public static StorageSnapshot ofEu(long eu, long euCapacity) {
        return new StorageSnapshot(Map.of(), Map.of(), false, 0, 0, Map.of(), false, 0, 0, true, eu, euCapacity);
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
                sum(chemicals, other.chemicals),
                hasSource || other.hasSource,
                source + other.source,
                sourceCapacity + other.sourceCapacity,
                hasEu || other.hasEu,
                eu + other.eu,
                euCapacity + other.euCapacity);
    }

    /** Auto-mode rows: energy, source, fluids, chemicals, items; each kind largest first (ties by id), capped. */
    public List<StockEntry> rows(int max) {
        List<StockEntry> rows = new ArrayList<>();
        if (hasEnergy) {
            rows.add(new StockEntry(ResourceKind.ENERGY, StorageReader.ENERGY_ID, energy, energyCapacity, ""));
        }
        if (hasEu) {
            rows.add(new StockEntry(ResourceKind.EU, StorageReader.EU_ID, eu, euCapacity, ""));
        }
        if (hasSource) {
            rows.add(new StockEntry(ResourceKind.SOURCE, StorageReader.SOURCE_ID, source, sourceCapacity, ""));
        }
        addLargest(rows, max, fluids, ResourceKind.FLUID, fluid -> BuiltInRegistries.FLUID.getKey(fluid)); // lambdas: the registry is only touched when an id is needed
        addLargest(rows, max, chemicals, ResourceKind.CHEMICAL, id -> id);
        addLargest(rows, max, items, ResourceKind.ITEM, item -> BuiltInRegistries.ITEM.getKey(item));
        return rows.size() > max ? List.copyOf(rows.subList(0, max)) : rows;
    }

    /** One candidate row while picking the largest: its id (looked up only when it can make the cut) and amount. */
    private record Candidate(ResourceLocation id, long amount) {}

    /** Largest amount first; equal amounts by id (namespace, then path). Same order as before v0.0.29, but without
     * building an id string per comparison. */
    static final Comparator<Candidate> BEST_FIRST = Comparator.comparingLong(Candidate::amount).reversed()
            .thenComparing(c -> c.id().getNamespace()).thenComparing(c -> c.id().getPath());

    /**
     * Appends the largest entries of one kind, only as many as still fit under {@code max}. Performance (v0.0.29,
     * Kryptx: "I don't want this to drop TPS"): a bounded heap keeps the {@code room} best, so a huge network costs
     * n log(room) and an id lookup only for entries that can still make the cut, instead of a StockEntry, an id string
     * and a full sort for every entry (scene p1, 2,355 item types: one refresh went from 958 us to the number in
     * CLAUDE.md).
     */
    private static <K> void addLargest(List<StockEntry> rows, int max, Map<K, Long> amounts, ResourceKind kind,
                                       java.util.function.Function<K, ResourceLocation> idOf) {
        int room = max - rows.size();
        if (room <= 0 || amounts.isEmpty()) {
            return;
        }
        // The heap's head is the WORST kept candidate, so a better one replaces it.
        java.util.PriorityQueue<Candidate> kept = new java.util.PriorityQueue<>(room + 1, BEST_FIRST.reversed());
        for (Map.Entry<K, Long> entry : amounts.entrySet()) {
            long amount = entry.getValue();
            if (kept.size() == room && amount < kept.peek().amount()) {
                continue; // cannot make the cut: no id lookup, no allocation
            }
            Candidate candidate = new Candidate(idOf.apply(entry.getKey()), amount);
            if (kept.size() < room) {
                kept.add(candidate);
            } else if (BEST_FIRST.compare(candidate, kept.peek()) < 0) {
                kept.poll();
                kept.add(candidate);
            }
        }
        List<Candidate> best = new ArrayList<>(kept);
        best.sort(BEST_FIRST);
        for (Candidate candidate : best) {
            rows.add(new StockEntry(kind, candidate.id(), candidate.amount(), 0, ""));
        }
    }

    /** How much of one picked resource the storage holds (0 when it has none, e.g. not produced yet). */
    public long amountOf(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> items.getOrDefault(BuiltInRegistries.ITEM.get(id), 0L);
            case FLUID -> fluids.getOrDefault(BuiltInRegistries.FLUID.get(id), 0L);
            case ENERGY -> hasEnergy ? energy : 0L;
            case CHEMICAL -> chemicals.getOrDefault(id, 0L);
            case SOURCE -> hasSource ? source : 0L;
            case EU -> hasEu ? eu : 0L;
        };
    }

    /** Capacity to show next to a picked resource; only the single pools (energy, source) have a meaningful one. */
    public long capacityOf(ResourceKind kind) {
        return switch (kind) {
            case ENERGY -> hasEnergy ? energyCapacity : 0L;
            case SOURCE -> hasSource ? sourceCapacity : 0L;
            case EU -> hasEu ? euCapacity : 0L;
            default -> 0L;
        };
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
