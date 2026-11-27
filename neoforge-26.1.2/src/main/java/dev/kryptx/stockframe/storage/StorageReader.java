package dev.kryptx.stockframe.storage;

import dev.kryptx.stockframe.StockFrame;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

/**
 * Reads a storage block through NeoForge's STANDARD capabilities: items, fluids and energy. Anything that exposes them
 * works with no extra code: Functional Storage drawers and fluid drawers (via a Storage Controller or Controller Access
 * Point), Sophisticated Storage, chests, tanks, cauldrons, batteries and energy cells. Storage NETWORKS (AE2, Refined
 * Storage) and special resources (Mekanism chemicals, Ars Nouveau source) get dedicated adapters in later phases.
 */
public final class StorageReader {

    /** The id energy rows and picks use (energy has no registry entry of its own). */
    public static final Identifier ENERGY_ID = Identifier.fromNamespaceAndPath(StockFrame.MODID, "energy");

    /** The id source rows and picks use (Ars Nouveau source is one pool, like energy; no registry entry). */
    public static final Identifier SOURCE_ID = Identifier.fromNamespaceAndPath(StockFrame.MODID, "source");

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
    public static final Identifier CHEMICAL_REGISTRY_ID = Identifier.fromNamespaceAndPath("mekanism", "chemical");
    private static final Identifier EMPTY_CHEMICAL_ID = Identifier.fromNamespaceAndPath("mekanism", "empty");

    private StorageReader() {}

    public static void registerAdapter(NetworkAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static void registerContributor(ResourceContributor contributor) {
        CONTRIBUTORS.add(contributor);
    }

    /** True for a real (non-empty) Mekanism chemical id; false without Mekanism. */
    public static boolean isChemical(Identifier id) {
        Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(CHEMICAL_REGISTRY_ID);
        return registry != null && !EMPTY_CHEMICAL_ID.equals(id) && registry.containsKey(id);
    }

    /** Every chemical id, for the menu's "everything" list (empty without Mekanism). */
    public static List<Identifier> chemicalIds() {
        Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(CHEMICAL_REGISTRY_ID);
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
                || find(Capabilities.Fluid.BLOCK, level, pos) != null
                || find(Capabilities.Energy.BLOCK, level, pos) != null;
    }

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
        ResourceHandler<ItemResource> items = findItems(level, pos);
        ResourceHandler<FluidResource> fluids = find(Capabilities.Fluid.BLOCK, level, pos);
        EnergyHandler energy = find(Capabilities.Energy.BLOCK, level, pos);
        StorageSnapshot snapshot = items == null && fluids == null && energy == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                energy != null,
                energy == null ? 0 : energy.getAmountAsLong(),
                energy == null ? 0 : energy.getCapacityAsLong());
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
    private static ResourceHandler<ItemResource> findItems(Level level, BlockPos pos) {
        ResourceHandler<ItemResource> handler = find(Capabilities.Item.BLOCK, level, pos);
        if (handler == null && level.getBlockEntity(pos) instanceof Container container) {
            handler = VanillaContainerWrapper.of(container);
        }
        return handler;
    }

    /** The unsided view first, then each face; null if the block has none. */
    private static <T> T find(BlockCapability<T, Direction> capability, Level level, BlockPos pos) {
        T handler = level.getCapability(capability, pos, null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = level.getCapability(capability, pos, side);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /** Per item type across every slot (one drawer can be several slots; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(ResourceHandler<ItemResource> handler) {
        Map<Item, Long> totals = new HashMap<>();
        for (int index = 0; index < handler.size(); index++) {
            ItemResource resource = handler.getResource(index);
            long amount = handler.getAmountAsLong(index);
            if (!resource.isEmpty() && amount > 0) {
                totals.merge(resource.getItem(), amount, Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB. */
    private static Map<Fluid, Long> fluidTotals(ResourceHandler<FluidResource> handler) {
        Map<Fluid, Long> totals = new HashMap<>();
        for (int index = 0; index < handler.size(); index++) {
            FluidResource resource = handler.getResource(index);
            long amount = handler.getAmountAsLong(index);
            if (!resource.isEmpty() && amount > 0) {
                totals.merge(resource.getFluid(), amount, Long::sum);
            }
        }
        return totals;
    }
}
