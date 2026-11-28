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

/**
 * DEV ONLY (never in the jar). {@code stockframe:dev_container}: a 27-slot block entity that is a plain vanilla
 * {@code Container} with NO item capability, the situation of Nautec's crates (2026-11-27: the Linker opened the crate
 * instead of recording it). Scene {@code i1} checks StockFrame reads it anyway, in every version. On Fabric it is
 * a bare BlockEntity + Container: Fabric reads a plain Container through its own fallback, and so does StockFrame.
 */
final class DevContainer {

    static final Box BLOCK = new Box(BlockBehaviour.Properties.of().strength(1F).setId(
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(StockFrame.MODID, "dev_container"))));
    static final Supplier<BlockEntityType<Chest>> TYPE = () -> Holder.type;

    private DevContainer() {}

    /** Holds the type once registered (the block entity constructor asks for it). */
    private static final class Holder {
        static BlockEntityType<Chest> type;
    }

    static void register() {
        net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(StockFrame.MODID, "dev_container"), BLOCK);
        Holder.type = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(StockFrame.MODID, "dev_container"),
                net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(Chest::new, BLOCK).build());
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
