package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.StockFrame;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * DEV ONLY (never in the jar). {@code stockframe:dev_container}: a 27-slot block entity that is a plain vanilla
 * {@code Container} with NO item capability, the situation of Nautec's crates (2026-11-27: the Linker opened the crate
 * instead of recording it). Scene {@code i1} checks StockFrame reads it anyway, in every version. On Forge 1.20.1 it is
 * a bare BlockEntity + Container: Forge's BaseContainerBlockEntity would add an item capability by itself.
 */
final class DevContainer {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, StockFrame.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StockFrame.MODID);

    static final RegistryObject<Box> BLOCK = BLOCKS.register("dev_container", () -> new Box(BlockBehaviour.Properties.of().strength(1F)));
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

    static final class Chest extends BlockEntity implements Container {
        private final NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

        Chest(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        @Override
        public int getContainerSize() {
            return items.size();
        }

        @Override
        public boolean isEmpty() {
            return items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
            setChanged();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            items.clear();
        }
    }
}
