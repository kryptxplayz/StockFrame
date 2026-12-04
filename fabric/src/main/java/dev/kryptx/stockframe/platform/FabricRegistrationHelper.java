package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.platform.services.RegistrationHelper;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Fabric's side of {@link RegistrationHelper}: straight into the vanilla registries, at once (ModRegistry's fields are
 * set when StockFrameFabric loads it).
 */
public final class FabricRegistrationHelper implements RegistrationHelper {

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, name);
    }

    private static <R, T extends R> Supplier<T> registered(Registry<R> registry, String name, T value) {
        Registry.register(registry, id(name), value);
        return () -> value;
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
                                               UnaryOperator<BlockBehaviour.Properties> properties) {
        return registered(BuiltInRegistries.BLOCK, name, factory.apply(properties.apply(BlockBehaviour.Properties.of())));
    }

    @Override
    public Supplier<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        return registered(BuiltInRegistries.ITEM, name, new BlockItem(block.get(), new Item.Properties()));
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory,
                                             UnaryOperator<Item.Properties> properties) {
        return registered(BuiltInRegistries.ITEM, name, factory.apply(properties.apply(new Item.Properties())));
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name, BlockEntityFactory<T> factory,
                                                                            List<Supplier<? extends Block>> blocks) {
        return registered(BuiltInRegistries.BLOCK_ENTITY_TYPE, name, BlockEntityType.Builder.of(factory::create,
                blocks.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    }

    @Override
    public Supplier<CreativeModeTab> creativeTab(String name, Component title, Supplier<ItemStack> icon,
                                                 List<Supplier<? extends Item>> items) {
        return registered(BuiltInRegistries.CREATIVE_MODE_TAB, name, FabricItemGroup.builder()
                .title(title)
                .icon(icon)
                .displayItems((parameters, output) -> items.forEach(item -> output.accept(item.get())))
                .build());
    }

    @Override
    public <T> Supplier<DataComponentType<T>> dataComponent(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
        return registered(BuiltInRegistries.DATA_COMPONENT_TYPE, name, builder.apply(DataComponentType.builder()).build());
    }
}
