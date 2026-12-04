package dev.kryptx.stockframe.platform.services;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers StockFrame's blocks, items and the rest in the loader's own way (NeoForge: deferred registers; Fabric:
 * straight into the vanilla registries). Every method returns a Supplier, read the same way on every loader. The
 * registry names are permanent once shipped: changing one deletes that block from every world.
 */
public interface RegistrationHelper {

    <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
                                        UnaryOperator<BlockBehaviour.Properties> properties);

    /** The block's item (named like the block, using the block's name and description). */
    Supplier<BlockItem> blockItem(String name, Supplier<? extends Block> block);

    <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory,
                                      UnaryOperator<Item.Properties> properties);

    <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name, BlockEntityFactory<T> factory,
                                                                     List<Supplier<? extends Block>> blocks);

    /**
     * A creative tab holding {@code items}, in order. The loader fills it: vanilla keeps the tab's item list type
     * (CreativeModeTab.Output) protected, and only the loaders open it up.
     */
    Supplier<CreativeModeTab> creativeTab(String name, Component title, Supplier<ItemStack> icon,
                                          List<Supplier<? extends Item>> items);

    <T> Supplier<DataComponentType<T>> dataComponent(String name, UnaryOperator<DataComponentType.Builder<T>> builder);

    /** How a block entity is made: the same shape as its constructor. */
    @FunctionalInterface
    interface BlockEntityFactory<T extends BlockEntity> {
        T create(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state);
    }
}
