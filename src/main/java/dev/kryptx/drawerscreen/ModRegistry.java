package dev.kryptx.drawerscreen;

import dev.kryptx.drawerscreen.block.DisplayMonitorBlock;
import dev.kryptx.drawerscreen.block.DisplayMonitorBlockEntity;
import dev.kryptx.drawerscreen.item.LinkToolItem;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block, item, block entity type and data component the mod adds. */
public final class ModRegistry {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DrawerScreen.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DrawerScreen.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DrawerScreen.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, DrawerScreen.MODID);

    public static final DeferredBlock<DisplayMonitorBlock> DISPLAY_MONITOR = BLOCKS.registerBlock(
            "display_monitor",
            DisplayMonitorBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));

    public static final DeferredItem<BlockItem> DISPLAY_MONITOR_ITEM = ITEMS.registerSimpleBlockItem(DISPLAY_MONITOR);

    public static final DeferredItem<LinkToolItem> LINK_TOOL =
            ITEMS.registerItem("link_tool", LinkToolItem::new, properties -> properties.stacksTo(1));

    public static final Supplier<BlockEntityType<DisplayMonitorBlockEntity>> DISPLAY_MONITOR_BE = BLOCK_ENTITIES.register(
            "display_monitor",
            () -> new BlockEntityType<>(DisplayMonitorBlockEntity::new, DISPLAY_MONITOR.get()));

    /** The storage block a Link Tool has recorded: dimension + position. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINKED_STORAGE =
            COMPONENTS.registerComponentType(
                    "linked_storage",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    private ModRegistry() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
    }
}
