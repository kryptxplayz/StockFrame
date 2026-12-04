package dev.kryptx.stockframe;

import dev.kryptx.stockframe.block.DisplayMonitorBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.FlatMonitorBlock;
import dev.kryptx.stockframe.block.FlatNoteScreenBlock;
import dev.kryptx.stockframe.block.NoteScreenBlock;
import dev.kryptx.stockframe.item.GuideBookItem;
import dev.kryptx.stockframe.item.LinkToolItem;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.GlobalPos;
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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Every block, item, block entity type, data component and creative tab the mod adds (Fabric 26.1.2: registered
 * straight into the vanilla registries from {@link #register()}, which the main entrypoint calls). Fields stay
 * Suppliers so the rest of the code reads them the same way as on the other loaders. 26.1 needs each block's and item's
 * registry key set in its properties before it is built (NeoForge's DeferredRegister does that by itself).
 */
public final class ModRegistry {

    public static final Supplier<DisplayMonitorBlock> DISPLAY_MONITOR = block("display_monitor", DisplayMonitorBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));
    public static final Supplier<BlockItem> DISPLAY_MONITOR_ITEM = blockItem("display_monitor", DISPLAY_MONITOR);

    /** Thin panel for walls, floors and ceilings. Registry name is permanent once shipped. */
    public static final Supplier<FlatMonitorBlock> FLAT_MONITOR = block("flat_monitor", FlatMonitorBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());
    public static final Supplier<BlockItem> FLAT_MONITOR_ITEM = blockItem("flat_monitor", FLAT_MONITOR);

    /** Note Screens: player-written content (signs, to-do lists). Registry names are permanent once shipped. */
    public static final Supplier<NoteScreenBlock> NOTE_SCREEN = block("note_screen", NoteScreenBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));
    public static final Supplier<BlockItem> NOTE_SCREEN_ITEM = blockItem("note_screen", NOTE_SCREEN);

    public static final Supplier<FlatNoteScreenBlock> FLAT_NOTE_SCREEN = block("flat_note_screen", FlatNoteScreenBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());
    public static final Supplier<BlockItem> FLAT_NOTE_SCREEN_ITEM = blockItem("flat_note_screen", FLAT_NOTE_SCREEN);

    public static final Supplier<LinkToolItem> LINK_TOOL = item("link_tool", LinkToolItem::new, properties -> properties.stacksTo(1));
    /** The StockFrame Guide (the built-in reader: GuideME has no Fabric release). */
    public static final Supplier<GuideBookItem> GUIDE_BOOK = item("guide_book", GuideBookItem::new, properties -> properties.stacksTo(1));

    public static final Supplier<BlockEntityType<DisplayMonitorBlockEntity>> DISPLAY_MONITOR_BE = registered(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, "display_monitor",
            FabricBlockEntityTypeBuilder.create(DisplayMonitorBlockEntity::new,
                    DISPLAY_MONITOR.get(), FLAT_MONITOR.get(), NOTE_SCREEN.get(), FLAT_NOTE_SCREEN.get()).build());

    /**
     * StockFrame's own creative tab, holding every block and item (v0.0.30; before that they were scattered over the
     * vanilla Functional Blocks and Tools tabs and hard to find). Registry name is permanent once shipped.
     */
    public static final Supplier<CreativeModeTab> TAB = registered(BuiltInRegistries.CREATIVE_MODE_TAB, "main",
            FabricCreativeModeTab.builder()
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
    public static final Supplier<DataComponentType<GlobalPos>> LINKED_STORAGE = registered(
            BuiltInRegistries.DATA_COMPONENT_TYPE, "linked_storage",
            DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    private ModRegistry() {}

    /** Called once from the main entrypoint: loading this class registers everything above (in field order). */
    public static void register() {
        StockFrame.LOGGER.debug("[{}] registered {} blocks", StockFrame.MODID, 4);
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(StockFrame.MODID, name);
    }

    private static <T extends Block> Supplier<T> block(
            String name, Function<BlockBehaviour.Properties, T> factory, UnaryOperator<BlockBehaviour.Properties> properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        return registered(BuiltInRegistries.BLOCK, name, factory.apply(properties.apply(BlockBehaviour.Properties.of().setId(key))));
    }

    private static Supplier<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return registered(BuiltInRegistries.ITEM, name, new BlockItem(block.get(), new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }

    private static <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory, UnaryOperator<Item.Properties> properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return registered(BuiltInRegistries.ITEM, name, factory.apply(properties.apply(new Item.Properties().setId(key))));
    }

    private static <R, T extends R> Supplier<T> registered(Registry<R> registry, String name, T value) {
        Registry.register(registry, id(name), value);
        return () -> value;
    }
}
