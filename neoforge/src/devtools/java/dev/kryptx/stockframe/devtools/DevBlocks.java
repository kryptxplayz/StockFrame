package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.StockFrame;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.List;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * DEV ONLY (never in the jar). A test block that exposes items, fluids AND energy through the standard capabilities
 * with fixed contents, so the screenshot harness can check every resource kind without installing an energy or tank
 * mod. Contents are chosen to test summing: lava sits in two tanks, iron in two slots.
 */
final class DevBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StockFrame.MODID);

    static final DeferredBlock<Block> DEV_STORAGE = BLOCKS.registerSimpleBlock("dev_storage", BlockBehaviour.Properties.of().strength(1F));

    private DevBlocks() {}

    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        DevContainer.register(modEventBus);
        modEventBus.addListener(DevBlocks::registerCapabilities);
    }

    // Built on FIRST USE, not at registration: RegisterCapabilitiesEvent fires before item data components are bound,
    // and creating an ItemStack/FluidStack then throws "Components not bound yet" (it crashed mod loading once).
    private static ItemStackHandler items;
    private static IFluidHandler fluids;
    private static EnergyStorage energy;

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) -> items(), DEV_STORAGE.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, blockEntity, side) -> fluids(), DEV_STORAGE.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, blockEntity, side) -> energy(), DEV_STORAGE.get());
    }

    private static ItemStackHandler items() {
        if (items == null) {
            items = new ItemStackHandler(NonNullList.of(ItemStack.EMPTY,
                    new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 40), new ItemStack(Items.COPPER_INGOT, 64)));
        }
        return items;
    }

    /**
     * Scene p1 (performance): one stack of EVERY registered item, counts 1..64, like a huge network. Returns how many
     * item types. Replaces the normal contents until the game restarts.
     */
    static int useBigContents() {
        NonNullList<ItemStack> stacks = NonNullList.create();
        int i = 0;
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item != Items.AIR) {
                stacks.add(new ItemStack(item, 1 + (i++ % 64)));
            }
        }
        items = new ItemStackHandler(stacks);
        return stacks.size();
    }

    /** Three read-only tanks (1.21.1 has no ready-made multi-tank handler). */
    private static IFluidHandler fluids() {
        if (fluids == null) {
            List<FluidStack> tanks = List.of(
                    new FluidStack(Fluids.LAVA, 48_000), new FluidStack(Fluids.WATER, 3_000), new FluidStack(Fluids.LAVA, 2_000));
            fluids = new IFluidHandler() {
                @Override
                public int getTanks() {
                    return tanks.size();
                }

                @Override
                public FluidStack getFluidInTank(int tank) {
                    return tanks.get(tank);
                }

                @Override
                public int getTankCapacity(int tank) {
                    return 64_000;
                }

                @Override
                public boolean isFluidValid(int tank, FluidStack stack) {
                    return false;
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    return 0;
                }

                @Override
                public FluidStack drain(FluidStack resource, FluidAction action) {
                    return FluidStack.EMPTY;
                }

                @Override
                public FluidStack drain(int maxDrain, FluidAction action) {
                    return FluidStack.EMPTY;
                }
            };
        }
        return fluids;
    }

    private static EnergyStorage energy() {
        if (energy == null) {
            energy = new EnergyStorage(5_000_000, 0, 0, 1_234_567);
        }
        return energy;
    }
}
