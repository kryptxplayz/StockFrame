package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.platform.services.RegistrationHelper;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * NeoForge's side of {@link RegistrationHelper}: deferred registers, handed to NeoForge by {@link #register} from the
 * mod constructor (after {@code ModRegistry.init()} has filled them).
 */
public final class NeoForgeRegistrationHelper implements RegistrationHelper {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StockFrame.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StockFrame.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, StockFrame.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, StockFrame.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StockFrame.MODID);

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
        TABS.register(modEventBus);
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
                                               UnaryOperator<BlockBehaviour.Properties> properties) {
        return BLOCKS.registerBlock(name, factory, properties.apply(BlockBehaviour.Properties.of()));
    }

    @Override
    public Supplier<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        return ITEMS.registerSimpleBlockItem(name, block);
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory,
                                             UnaryOperator<Item.Properties> properties) {
        return ITEMS.registerItem(name, factory, properties.apply(new Item.Properties()));
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name, BlockEntityFactory<T> factory,
                                                                            List<Supplier<? extends Block>> blocks) {
        return BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(factory::create,
                blocks.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    }

    @Override
    public Supplier<CreativeModeTab> creativeTab(String name, Component title, Supplier<ItemStack> icon,
                                                 List<Supplier<? extends Item>> items) {
        return TABS.register(name, () -> CreativeModeTab.builder()
                .title(title)
                .icon(icon)
                .displayItems((parameters, output) -> items.forEach(item -> output.accept(item.get())))
                .build());
    }

    @Override
    public <T> Supplier<DataComponentType<T>> dataComponent(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
        return COMPONENTS.registerComponentType(name, builder);
    }
}
