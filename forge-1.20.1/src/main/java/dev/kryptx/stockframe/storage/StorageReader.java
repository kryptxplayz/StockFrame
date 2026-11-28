package dev.kryptx.stockframe.storage;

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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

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

    /** Ars Nouveau's mod id: the menu lists "Source" only when it is installed (never on 26.1.2). */
    public static final String ARS_NOUVEAU = "ars_nouveau";

    /** Network adapters (AE2, Refined Storage...), registered at startup only for installed mods. */
    private static final List<NetworkAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    /** Extra-resource readers (Mekanism chemicals...), merged into the standard reading; installed mods only. */
    private static final List<ResourceContributor> CONTRIBUTORS = new CopyOnWriteArrayList<>();

    /**
     * Mekanism's chemical registry, found BY NAME so that validating, naming and listing chemicals needs no Mekanism
     * class (null without Mekanism, so always on 26.1.2, where Mekanism does not exist).
     */
    public static final ResourceLocation CHEMICAL_REGISTRY_ID = new ResourceLocation("mekanism", "chemical");
    private static final ResourceLocation EMPTY_CHEMICAL_ID = new ResourceLocation("mekanism", "empty");

    private StorageReader() {}

    public static void registerAdapter(NetworkAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static void registerContributor(ResourceContributor contributor) {
        CONTRIBUTORS.add(contributor);
    }

    /** True for a real (non-empty) Mekanism chemical id; false without Mekanism. */
    public static boolean isChemical(ResourceLocation id) {
        Registry<?> registry = BuiltInRegistries.REGISTRY.get(CHEMICAL_REGISTRY_ID);
        return registry != null && !EMPTY_CHEMICAL_ID.equals(id) && registry.containsKey(id);
    }

    /** Every chemical id, for the menu's "everything" list (empty without Mekanism). */
    public static List<ResourceLocation> chemicalIds() {
        Registry<?> registry = BuiltInRegistries.REGISTRY.get(CHEMICAL_REGISTRY_ID);
        if (registry == null) {
            return List.of();
        }
        return registry.keySet().stream().filter(id -> !EMPTY_CHEMICAL_ID.equals(id)).toList();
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
        return findItems(level, pos) != null
                || find(ForgeCapabilities.FLUID_HANDLER, level, pos) != null
                || find(ForgeCapabilities.ENERGY, level, pos) != null;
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
        IItemHandler items = findItems(level, pos);
        IFluidHandler fluids = find(ForgeCapabilities.FLUID_HANDLER, level, pos);
        IEnergyStorage energy = find(ForgeCapabilities.ENERGY, level, pos);
        StorageSnapshot snapshot = items == null && fluids == null && energy == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                energy != null,
                energy == null ? 0 : energy.getEnergyStored(),
                energy == null ? 0 : energy.getMaxEnergyStored());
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
     * Items: the item capability (unsided first, then each face), else the slots of a plain vanilla container.
     * Some mods' chests are plain containers with NO item capability registered (Nautec's crates, found 2026-11-27:
     * the Linker opened the crate instead of recording it). Hoppers reach those through vanilla's Container; NeoForge's
     * capability lookup does not. They are read the way NeoForge wraps vanilla chests. Read only, never moved. A loot
     * container that was never opened fills its loot when first read, as it would for a hopper.
     */
    private static IItemHandler findItems(Level level, BlockPos pos) {
        IItemHandler handler = find(ForgeCapabilities.ITEM_HANDLER, level, pos);
        if (handler == null && level.getBlockEntity(pos) instanceof Container container) {
            handler = new InvWrapper(container);
        }
        return handler;
    }

    /** The unsided view first, then each face; null if the block has none (Forge 1.20.1: capabilities live on the BE). */
    private static <T> T find(Capability<T> capability, Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return null;
        }
        T handler = blockEntity.getCapability(capability, null).resolve().orElse(null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = blockEntity.getCapability(capability, side).resolve().orElse(null);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /** Per item type across every slot (one drawer can be several slots; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(IItemHandler handler) {
        Map<Item, Long> totals = new HashMap<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot); // a drawer slot reports its whole count, above 64 too
            if (!stack.isEmpty()) {
                totals.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB. */
    private static Map<Fluid, Long> fluidTotals(IFluidHandler handler) {
        Map<Fluid, Long> totals = new HashMap<>();
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (!stack.isEmpty()) {
                totals.merge(stack.getFluid(), (long) stack.getAmount(), Long::sum);
            }
        }
        return totals;
    }
}
