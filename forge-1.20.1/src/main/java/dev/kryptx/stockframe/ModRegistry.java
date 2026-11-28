package dev.kryptx.stockframe;

import dev.kryptx.stockframe.block.DisplayMonitorBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.FlatMonitorBlock;
import dev.kryptx.stockframe.block.FlatNoteScreenBlock;
import dev.kryptx.stockframe.block.NoteScreenBlock;
import dev.kryptx.stockframe.item.GuideBookItem;
import dev.kryptx.stockframe.item.LinkToolItem;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Every block, item, block entity type and creative tab the mod adds. 1.20.1 has no data components: the Linker keeps
 * its recorded storage in the stack's NBT ({@link LinkToolItem#linked}).
 */
public final class ModRegistry {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, StockFrame.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, StockFrame.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StockFrame.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StockFrame.MODID);

    public static final RegistryObject<DisplayMonitorBlock> DISPLAY_MONITOR = BLOCKS.register("display_monitor",
            () -> new DisplayMonitorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F)
                    .sound(SoundType.METAL)));

    public static final RegistryObject<BlockItem> DISPLAY_MONITOR_ITEM = blockItem("display_monitor", DISPLAY_MONITOR);

    /** Thin panel for walls, floors and ceilings. Registry name is permanent once shipped. */
    public static final RegistryObject<FlatMonitorBlock> FLAT_MONITOR = BLOCKS.register("flat_monitor",
            () -> new FlatMonitorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F)
                    .sound(SoundType.METAL).noOcclusion()));

    public static final RegistryObject<BlockItem> FLAT_MONITOR_ITEM = blockItem("flat_monitor", FLAT_MONITOR);

    /** Note Screens: player-written content (signs, to-do lists). Registry names are permanent once shipped. */
    public static final RegistryObject<NoteScreenBlock> NOTE_SCREEN = BLOCKS.register("note_screen",
            () -> new NoteScreenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F)
                    .sound(SoundType.METAL)));

    public static final RegistryObject<BlockItem> NOTE_SCREEN_ITEM = blockItem("note_screen", NOTE_SCREEN);

    public static final RegistryObject<FlatNoteScreenBlock> FLAT_NOTE_SCREEN = BLOCKS.register("flat_note_screen",
            () -> new FlatNoteScreenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F)
                    .sound(SoundType.METAL).noOcclusion()));

    public static final RegistryObject<BlockItem> FLAT_NOTE_SCREEN_ITEM = blockItem("flat_note_screen", FLAT_NOTE_SCREEN);

    public static final RegistryObject<LinkToolItem> LINK_TOOL =
            ITEMS.register("link_tool", () -> new LinkToolItem(new Item.Properties().stacksTo(1)));
    /** The StockFrame Guide (GuideME's guide when installed, else the built-in reader). */
    public static final RegistryObject<GuideBookItem> GUIDE_BOOK =
            ITEMS.register("guide_book", () -> new GuideBookItem(new Item.Properties().stacksTo(1)));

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

    private ModRegistry() {}

    private static RegistryObject<BlockItem> blockItem(String name, RegistryObject<? extends Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        TABS.register(modEventBus);
    }
}
