package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.StockFrame;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * DEV ONLY (never in the jar). The dev mod's main entrypoint (both sides): registers a test block that exposes items and
 * fluids through Fabric's Transfer API with fixed contents, so the screenshot harness can check them without a storage
 * mod (lava sits in two tanks, iron in two slots, to test summing). Energy comes through Team Reborn Energy when it is
 * loaded ({@link DevEnergy}). Also registers the dev container ({@link DevContainer}).
 */
public final class DevBlocks implements ModInitializer {

    static final Block DEV_STORAGE = new Block(BlockBehaviour.Properties.of().strength(1F).setId(
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    Identifier.fromNamespaceAndPath(StockFrame.MODID, "dev_storage"))));

    // Built on FIRST USE (the same storages for every dev storage block).
    private static SimpleContainer items;
    private static Storage<FluidVariant> fluids;

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, Identifier.fromNamespaceAndPath(StockFrame.MODID, "dev_storage"), DEV_STORAGE);
        ItemStorage.SIDED.registerForBlocks((level, pos, state, blockEntity, side) -> ContainerStorage.of(items(), null), DEV_STORAGE);
        FluidStorage.SIDED.registerForBlocks((level, pos, state, blockEntity, side) -> fluids(), DEV_STORAGE);
        DevContainer.register();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("team_reborn_energy")) {
            DevEnergy.register();
        }
    }

    private static SimpleContainer items() {
        if (items == null) {
            items = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 40),
                    new ItemStack(Items.COPPER_INGOT, 64));
        }
        return items;
    }

    /**
     * Scene p1 (performance): one stack of EVERY registered item, counts 1..64, like a huge network. Returns how many
     * item types. Replaces the normal contents until the game restarts.
     */
    static int useBigContents() {
        List<ItemStack> stacks = new ArrayList<>();
        int i = 0;
        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR) {
                stacks.add(new ItemStack(item, 1 + (i++ % 64)));
            }
        }
        items = new SimpleContainer(stacks.toArray(new ItemStack[0]));
        return stacks.size();
    }

    /** Three read-only tanks (in Fabric's droplets: 81 per mB). */
    private static Storage<FluidVariant> fluids() {
        if (fluids == null) {
            fluids = new CombinedStorage<>(List.of(tank(Fluids.LAVA, 48_000), tank(Fluids.WATER, 3_000), tank(Fluids.LAVA, 2_000)));
        }
        return fluids;
    }

    private static SingleVariantStorage<FluidVariant> tank(Fluid fluid, long mb) {
        SingleVariantStorage<FluidVariant> tank = new SingleVariantStorage<>() {
            @Override
            protected FluidVariant getBlankVariant() {
                return FluidVariant.blank();
            }

            @Override
            protected long getCapacity(FluidVariant variant) {
                return 64_000 * (FluidConstants.BUCKET / 1000);
            }

            @Override
            protected boolean canInsert(FluidVariant variant) {
                return false;
            }

            @Override
            protected boolean canExtract(FluidVariant variant) {
                return false;
            }
        };
        tank.variant = FluidVariant.of(fluid);
        tank.amount = mb * (FluidConstants.BUCKET / 1000);
        return tank;
    }

    /** ItemVariant in the signature keeps the item lookup's type visible for readers of this harness. */
    @SuppressWarnings("unused")
    private static Storage<ItemVariant> itemView() {
        return ContainerStorage.of(items(), null);
    }
}
