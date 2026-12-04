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
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * DEV ONLY (never in the jar). A test block that exposes items, fluids AND energy through the standard capabilities
 * with fixed contents, so the screenshot harness can check every resource kind without installing an energy or tank
 * mod. Contents are chosen to test summing: lava sits in two tanks, iron in two slots.
 */
final class DevBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StockFrame.MODID);

    static final DeferredBlock<Block> DEV_STORAGE = BLOCKS.registerSimpleBlock("dev_storage", properties -> properties.strength(1F));

    private DevBlocks() {}

    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        DevContainer.register(modEventBus);
        modEventBus.addListener(DevBlocks::registerCapabilities);
    }

    // Built on FIRST USE, not at registration: RegisterCapabilitiesEvent fires before item data components are bound,
    // and creating an ItemStack/FluidStack then throws "Components not bound yet" (it crashed mod loading once).
    private static ItemStacksResourceHandler items;
    private static FluidStacksResourceHandler fluids;
    private static SimpleEnergyHandler energy;

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, blockEntity, side) -> items(), DEV_STORAGE.get());
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, blockEntity, side) -> fluids(), DEV_STORAGE.get());
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, blockEntity, side) -> energy(), DEV_STORAGE.get());
    }

    private static ItemStacksResourceHandler items() {
        if (items == null) {
            items = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY,
                    new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 40), new ItemStack(Items.COPPER_INGOT, 64)));
        }
        return items;
    }

    private static FluidStacksResourceHandler fluids() {
        if (fluids == null) {
            fluids = new FluidStacksResourceHandler(NonNullList.of(FluidStack.EMPTY,
                    new FluidStack(Fluids.LAVA, 48_000), new FluidStack(Fluids.WATER, 3_000), new FluidStack(Fluids.LAVA, 2_000)), 64_000);
        }
        return fluids;
    }

    /**
     * Scene {@code logo}: replaces the contents with the logo's numbers (iron 92,732, gold 4,210, lava 32,000 mB). Each
     * devshot run plays ONE scene, so no other scene sees these.
     */
    static void useLogoContents() {
        NonNullList<ItemStack> stacks = NonNullList.create();
        addStacks(stacks, Items.IRON_INGOT, 92_732);
        addStacks(stacks, Items.GOLD_INGOT, 4_210);
        items = new ItemStacksResourceHandler(stacks);
        fluids = new FluidStacksResourceHandler(NonNullList.of(FluidStack.EMPTY, new FluidStack(Fluids.LAVA, 32_000)), 64_000);
        energy = new SimpleEnergyHandler(5_000_000, 0, 0, 0);
    }

    /**
     * Scene {@code p1} (performance): one stack of EVERY registered item (counts 1..64 repeating, so many amounts tie),
     * like a huge late-game network. Returns how many item types that is.
     */
    static int useBigContents() {
        NonNullList<ItemStack> stacks = NonNullList.create();
        int i = 0;
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item != Items.AIR) {
                stacks.add(new ItemStack(item, 1 + (i++ % 64)));
            }
        }
        items = new ItemStacksResourceHandler(stacks);
        return stacks.size();
    }

    private static void addStacks(NonNullList<ItemStack> stacks, net.minecraft.world.item.Item item, int total) {
        for (int left = total; left > 0; left -= 64) {
            stacks.add(new ItemStack(item, Math.min(64, left)));
        }
    }

    private static SimpleEnergyHandler energy() {
        if (energy == null) {
            energy = new SimpleEnergyHandler(5_000_000, 0, 0, 1_234_567);
        }
        return energy;
    }
}
