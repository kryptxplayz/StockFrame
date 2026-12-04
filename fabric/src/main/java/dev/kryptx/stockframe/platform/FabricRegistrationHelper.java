package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.platform.services.RegistrationHelper;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
 * set when StockFrameFabric loads it). 26.1 needs each block's and item's registry key in its properties before it is
 * built (NeoForge's deferred registers do that by themselves).
 */
public final class FabricRegistrationHelper implements RegistrationHelper {

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(StockFrame.MODID, name);
    }

    private static <R, T extends R> Supplier<T> registered(Registry<R> registry, String name, T value) {
        Registry.register(registry, id(name), value);
        return () -> value;
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
                                               UnaryOperator<BlockBehaviour.Properties> properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        return registered(BuiltInRegistries.BLOCK, name, factory.apply(properties.apply(BlockBehaviour.Properties.of().setId(key))));
    }

    @Override
    public Supplier<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return registered(BuiltInRegistries.ITEM, name,
                new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory,
                                             UnaryOperator<Item.Properties> properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return registered(BuiltInRegistries.ITEM, name, factory.apply(properties.apply(new Item.Properties().setId(key))));
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name, BlockEntityFactory<T> factory,
                                                                            List<Supplier<? extends Block>> blocks) {
        return registered(BuiltInRegistries.BLOCK_ENTITY_TYPE, name, FabricBlockEntityTypeBuilder.create(factory::create,
                blocks.stream().map(Supplier::get).toArray(Block[]::new)).build());
    }

    @Override
    public Supplier<CreativeModeTab> creativeTab(String name, Component title, Supplier<ItemStack> icon,
                                                 List<Supplier<? extends Item>> items) {
        return registered(BuiltInRegistries.CREATIVE_MODE_TAB, name, FabricCreativeModeTab.builder()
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
