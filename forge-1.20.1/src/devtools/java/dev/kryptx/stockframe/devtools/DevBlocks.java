package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.StockFrame;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * DEV ONLY (never in the jar). A test block that exposes items, fluids AND energy through the standard capabilities
 * with fixed contents, so the screenshot harness can check every resource kind without installing an energy or tank
 * mod. Contents are chosen to test summing: lava sits in two tanks, iron in two slots. Forge 1.20.1 capabilities live
 * on block entities, so the block has a small one that hands out the shared handlers.
 */
final class DevBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, StockFrame.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StockFrame.MODID);

    static final RegistryObject<Block> DEV_STORAGE =
            BLOCKS.register("dev_storage", () -> new StorageBlock(BlockBehaviour.Properties.of().strength(1F)));
    static final Supplier<BlockEntityType<StorageEntity>> DEV_STORAGE_TYPE = TYPES.register("dev_storage",
            () -> BlockEntityType.Builder.of(StorageEntity::new, DEV_STORAGE.get()).build(null));

    private DevBlocks() {}

    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        TYPES.register(modEventBus);
        DevContainer.register(modEventBus);
    }

    static final class StorageBlock extends Block implements EntityBlock {
        StorageBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new StorageEntity(pos, state);
        }
    }

    static final class StorageEntity extends BlockEntity {
        StorageEntity(BlockPos pos, BlockState state) {
            super(DEV_STORAGE_TYPE.get(), pos, state);
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.ITEM_HANDLER) {
                return LazyOptional.of(DevBlocks::items).cast();
            }
            if (capability == ForgeCapabilities.FLUID_HANDLER) {
                return LazyOptional.of(DevBlocks::fluids).cast();
            }
            if (capability == ForgeCapabilities.ENERGY) {
                return LazyOptional.of(DevBlocks::energy).cast();
            }
            return super.getCapability(capability, side);
        }
    }

    // Built on FIRST USE (the same handlers for every dev storage block).
    private static ItemStackHandler items;
    private static IFluidHandler fluids;
    private static EnergyStorage energy;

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

    /** Three read-only tanks (Forge has no ready-made multi-tank handler). */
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
