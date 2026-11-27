package dev.kryptx.stockframe;

import dev.kryptx.stockframe.block.DisplayMonitorBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.FlatMonitorBlock;
import dev.kryptx.stockframe.block.FlatNoteScreenBlock;
import dev.kryptx.stockframe.block.NoteScreenBlock;
import dev.kryptx.stockframe.item.GuideBookItem;
import dev.kryptx.stockframe.item.LinkToolItem;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block, item, block entity type, data component and creative tab the mod adds. */
public final class ModRegistry {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StockFrame.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StockFrame.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, StockFrame.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, StockFrame.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StockFrame.MODID);

    public static final DeferredBlock<DisplayMonitorBlock> DISPLAY_MONITOR = BLOCKS.registerBlock(
            "display_monitor",
            DisplayMonitorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));

    public static final DeferredItem<BlockItem> DISPLAY_MONITOR_ITEM = ITEMS.registerSimpleBlockItem(DISPLAY_MONITOR);

    /** Thin panel for walls, floors and ceilings. Registry name is permanent once shipped. */
    public static final DeferredBlock<FlatMonitorBlock> FLAT_MONITOR = BLOCKS.registerBlock(
            "flat_monitor",
            FlatMonitorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredItem<BlockItem> FLAT_MONITOR_ITEM = ITEMS.registerSimpleBlockItem(FLAT_MONITOR);

    /** Note Screens: player-written content (signs, to-do lists). Registry names are permanent once shipped. */
    public static final DeferredBlock<NoteScreenBlock> NOTE_SCREEN = BLOCKS.registerBlock(
            "note_screen",
            NoteScreenBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));

    public static final DeferredItem<BlockItem> NOTE_SCREEN_ITEM = ITEMS.registerSimpleBlockItem(NOTE_SCREEN);

    public static final DeferredBlock<FlatNoteScreenBlock> FLAT_NOTE_SCREEN = BLOCKS.registerBlock(
            "flat_note_screen",
            FlatNoteScreenBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredItem<BlockItem> FLAT_NOTE_SCREEN_ITEM = ITEMS.registerSimpleBlockItem(FLAT_NOTE_SCREEN);

    public static final DeferredItem<LinkToolItem> LINK_TOOL =
            ITEMS.registerItem("link_tool", LinkToolItem::new, new Item.Properties().stacksTo(1));
    /** The StockFrame Guide (GuideME's guide when installed, else the built-in reader). */
    public static final DeferredItem<GuideBookItem> GUIDE_BOOK =
            ITEMS.registerItem("guide_book", GuideBookItem::new, new Item.Properties().stacksTo(1));

    public static final Supplier<BlockEntityType<DisplayMonitorBlockEntity>> DISPLAY_MONITOR_BE = BLOCK_ENTITIES.register(
            "display_monitor",
            () -> BlockEntityType.Builder.of(
                    DisplayMonitorBlockEntity::new, DISPLAY_MONITOR.get(), FLAT_MONITOR.get(), NOTE_SCREEN.get(), FLAT_NOTE_SCREEN.get())
                    .build(null));

    /**
     * StockFrame's own creative tab, holding every block and item (v0.0.30; before that they were scattered over the
     * vanilla Functional Blocks and Tools tabs and hard to find). Registry name is permanent once shipped.
     */
    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.stockframe"))
            .icon(() -> new ItemStack(DISPLAY_MONITOR_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(DISPLAY_MONITOR_ITEM.get());
                output.accept(FLAT_MONITOR_ITEM.get());
                output.accept(NOTE_SCREEN_ITEM.get());
                output.accept(FLAT_NOTE_SCREEN_ITEM.get());
                output.accept(LINK_TOOL.get());
                output.accept(GUIDE_BOOK.get());
            })
            .build());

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
        TABS.register(modEventBus);
    }
}
