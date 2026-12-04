package dev.kryptx.stockframe.storage;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import dev.kryptx.stockframe.Config;
import dev.kryptx.stockframe.StockFrame;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.item.ItemStack;

/**
 * Reads a storage block through NeoForge's STANDARD capabilities: items, fluids and energy. Anything that exposes them
 * works with no extra code: Functional Storage drawers and fluid drawers (via a Storage Controller or Controller Access
 * Point), Sophisticated Storage, chests, tanks, cauldrons, batteries and energy cells. Storage NETWORKS (AE2, Refined
 * Storage) and special resources (Mekanism chemicals, Ars Nouveau source) get dedicated adapters in later phases.
 */
public final class StorageReader {

    /** The id energy rows and picks use (energy has no registry entry of its own). */
    public static final ResourceLocation ENERGY_ID = new ResourceLocation(StockFrame.MODID, "energy");

    /** The id source rows and picks use (Ars Nouveau source is one pool, like energy; no registry entry). */
    public static final ResourceLocation SOURCE_ID = new ResourceLocation(StockFrame.MODID, "source");
    /** The id of the GregTech energy row (EU; Forge 1.20.1 only). */
    public static final ResourceLocation EU_ID = new ResourceLocation(StockFrame.MODID, "eu");
    /** GregTech CEu's mod id: the menu offers an EU row only when it is installed. */
    public static final String GTCEU = "gtceu";

    /** Ars Nouveau's mod id: the menu lists "Source" only when it is installed (never on 26.1.2). */
    public static final String ARS_NOUVEAU = "ars_nouveau";

    /** Network adapters (AE2, Refined Storage...), registered at startup only for installed mods. */
    private static final List<NetworkAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    /** Extra-resource readers (Mekanism chemicals...), merged into the standard reading; installed mods only. */
    private static final List<ResourceContributor> CONTRIBUTORS = new CopyOnWriteArrayList<>();

    /**
     * Mekanism 10.4 (the 1.20.1 version) keeps FOUR chemical registries, not 10.7's one: gases, infusion types, pigments
     * and slurries, and a gas and an infusion type can share a name ("carbon"). So a chemical row's id carries its type:
     * {@code mekanism:gas/hydrogen}, {@code mekanism:infuse_type/carbon}. The registries are found BY NAME through Forge,
     * so validating, naming and listing chemicals needs no Mekanism class (empty without Mekanism).
     */
    public static final List<String> CHEMICAL_TYPES = List.of("gas", "infuse_type", "pigment", "slurry");
    private static final ResourceLocation EMPTY_CHEMICAL_ID = new ResourceLocation("mekanism", "empty");

    private StorageReader() {}

    public static void registerAdapter(NetworkAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static void registerContributor(ResourceContributor contributor) {
        CONTRIBUTORS.add(contributor);
    }

    /** A chemical row's id (Mekanism; it has no Fabric 1.20.1 release, so nothing makes one here). */
    public static ResourceLocation chemicalId(String type, ResourceLocation chemical) {
        return new ResourceLocation(chemical.getNamespace(), type + "/" + chemical.getPath());
    }

    /** Mekanism chemicals: none on Fabric 1.20.1 (Mekanism has no Fabric release). */
    public static boolean isChemical(ResourceLocation id) {
        return false;
    }

    /** Every chemical id: none on Fabric 1.20.1. */
    public static List<ResourceLocation> chemicalIds() {
        return List.of();
    }

    /** True if the block is part of a known network or exposes items, fluids or energy: what the Linker accepts. */
    public static boolean hasAnyStorage(Level level, BlockPos pos) {
        for (NetworkAdapter adapter : ADAPTERS) {
            if (adapter.handles(level, pos)) {
                return true;
            }
        }
        for (ResourceContributor contributor : CONTRIBUTORS) {
            if (contributor.handles(level, pos)) {
                return true;
            }
        }
        if (findItems(level, pos) != null || findFluids(level, pos) != null) {
            return true;
        }
        for (ResourceContributor contributor : CONTRIBUTORS) {
            if (contributor.handles(level, pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@link #read} shared by every screen linked to the same storage within one refresh window (Config.refreshTicks):
     * 100 screens on one big network read it once, not 100 times (performance, v0.0.29; scene p1). A screen shows a
     * reading at most one window old, which it already did. Server thread only. Cleared when the server stops.
     */
    public static StorageSnapshot readShared(Level level, BlockPos pos) {
        long now = level.getGameTime();
        int window = Config.refreshTicks();
        SharedKey key = new SharedKey(level, pos.asLong());
        Shared hit = SHARED.get(key);
        if (hit != null && now >= hit.readAt() && now - hit.readAt() < window) {
            return hit.snapshot();
        }
        StorageSnapshot snapshot = read(level, pos);
        // Drop readings nobody asked for within their window, every 10 seconds (or at once if the map grows large), so
        // a storage that is no longer linked does not keep its last reading in memory.
        if (SHARED.size() >= 512 || now < lastPrune || now - lastPrune >= 200) {
            SHARED.values().removeIf(old -> now < old.readAt() || now - old.readAt() >= window);
            lastPrune = now;
        }
        SHARED.put(key, new Shared(snapshot, now));
        return snapshot;
    }

    /**
     * {@code snapshot.rows(max)}, worked out once per shared reading: every auto-mode screen on the same storage gets
     * the SAME list (performance, v0.0.29: 100 screens on one network picked their top rows 100 times a second).
     * A snapshot that did not come from {@link #readShared} for this position is simply asked directly.
     */
    public static List<StockEntry> sharedRows(Level level, BlockPos pos, StorageSnapshot snapshot, int max) {
        Shared hit = SHARED.get(new SharedKey(level, pos.asLong()));
        if (hit == null || hit.snapshot() != snapshot) {
            return snapshot.rows(max);
        }
        if (hit.rows == null || hit.rowsMax != max) {
            hit.rows = List.copyOf(snapshot.rows(max)); // shared by many screens: never mutable
            hit.rowsMax = max;
        }
        return hit.rows;
    }

    /** Forgets every shared reading (server stopping: no world is kept alive by this map). */
    public static void clearShared() {
        SHARED.clear();
    }

    /** Forgets the shared readings of one world (a dimension unloading). Server levels only (server thread). */
    public static void forgetLevel(net.minecraft.world.level.LevelAccessor level) {
        if (!level.isClientSide()) {
            SHARED.keySet().removeIf(key -> key.level() == level);
        }
    }

    private record SharedKey(Level level, long pos) {}

    /** One shared reading, plus its auto-mode rows once a screen asked for them. */
    private static final class Shared {
        private final StorageSnapshot snapshot;
        private final long readAt;
        private List<StockEntry> rows;
        private int rowsMax;

        Shared(StorageSnapshot snapshot, long readAt) {
            this.snapshot = snapshot;
            this.readAt = readAt;
        }

        StorageSnapshot snapshot() {
            return snapshot;
        }

        long readAt() {
            return readAt;
        }
    }

    private static final Map<SharedKey, Shared> SHARED = new HashMap<>();
    private static long lastPrune;

    /** Everything the block (or the network it belongs to) holds right now, or null if it has no storage at all. */
    public static StorageSnapshot read(Level level, BlockPos pos) {
        for (NetworkAdapter adapter : ADAPTERS) {
            if (adapter.handles(level, pos)) {
                StorageSnapshot snapshot = adapter.read(level, pos);
                if (snapshot != null) {
                    return snapshot;
                }
            }
        }
        Storage<ItemVariant> items = findItems(level, pos);
        Storage<FluidVariant> fluids = findFluids(level, pos);
        // Energy has no Fabric API standard: it is a contributor (Team Reborn Energy, when installed).
        StorageSnapshot snapshot = items == null && fluids == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                false, 0, 0);
        for (ResourceContributor contributor : CONTRIBUTORS) {
            if (contributor.handles(level, pos)) {
                StorageSnapshot extra = contributor.read(level, pos);
                if (extra != null) {
                    snapshot = snapshot == null ? extra : snapshot.merge(extra);
                }
            }
        }
        return snapshot;
    }

    /**
     * Items. A plain container (a vanilla chest, or a mod's crate with nothing registered, like Nautec's) is read with
     * EVERY slot ({@link InventoryStorage} with no side, as Forge's unsided view). Anything else: Fabric's item lookup,
     * first side that answers (on 1.20.1 the lookup's side may not be null; a storage block answers the same on every
     * side). Read only, never moved. A loot container that was never opened fills its loot when first read.
     */
    private static Storage<ItemVariant> findItems(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Container container) {
            return InventoryStorage.of(container, null);
        }
        for (Direction side : Direction.values()) {
            Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);
            if (storage != null) {
                return storage;
            }
        }
        return null;
    }

    /** Fluids: Fabric's fluid lookup, first side that answers (summing sides would count the same tanks twice). */
    private static Storage<FluidVariant> findFluids(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage != null) {
                return storage;
            }
        }
        return null;
    }

    /** Per item type across every view (one drawer can be several views; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(Storage<ItemVariant> storage) {
        Map<Item, Long> totals = new HashMap<>();
        for (StorageView<ItemVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                totals.merge(view.getResource().getItem(), view.getAmount(), Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB (Fabric counts droplets: 81,000 per bucket, so 81 per mB). */
    private static Map<Fluid, Long> fluidTotals(Storage<FluidVariant> storage) {
        Map<Fluid, Long> totals = new HashMap<>();
        long dropletsPerMb = FluidConstants.BUCKET / 1000;
        for (StorageView<FluidVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                totals.merge(view.getResource().getFluid(), view.getAmount() / dropletsPerMb, Long::sum);
            }
        }
        return totals;
    }
}
