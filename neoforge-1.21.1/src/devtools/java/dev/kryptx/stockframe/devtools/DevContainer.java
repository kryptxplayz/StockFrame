package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.StockFrame;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * DEV ONLY (never in the jar). {@code stockframe:dev_container}: a 27-slot chest that is a plain vanilla
 * {@code Container} with NO item capability registered, the situation of Nautec's crates (2026-11-27: the Linker opened
 * the crate instead of recording it). Scene {@code i1} checks StockFrame reads it anyway, in every version, without
 * needing Nautec.
 */
final class DevContainer {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StockFrame.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, StockFrame.MODID);

    static final DeferredBlock<Box> BLOCK = BLOCKS.registerBlock("dev_container", Box::new, BlockBehaviour.Properties.of().strength(1F));
    static final Supplier<BlockEntityType<Chest>> TYPE = TYPES.register("dev_container",
            () -> BlockEntityType.Builder.of(Chest::new, BLOCK.get()).build(null));

    private DevContainer() {}

    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        TYPES.register(modEventBus);
    }

    static final class Box extends Block implements EntityBlock {
        Box(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Chest(pos, state);
        }
    }

    static final class Chest extends BaseContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

        Chest(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        @Override
        protected Component getDefaultName() {
            return Component.literal("Dev container");
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
            return ChestMenu.threeRows(containerId, inventory, this);
        }

        @Override
        public int getContainerSize() {
            return 27;
        }
    }
}
