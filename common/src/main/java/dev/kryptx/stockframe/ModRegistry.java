package dev.kryptx.stockframe;

import dev.kryptx.stockframe.block.DisplayMonitorBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.FlatMonitorBlock;
import dev.kryptx.stockframe.block.FlatNoteScreenBlock;
import dev.kryptx.stockframe.block.NoteScreenBlock;
import dev.kryptx.stockframe.item.GuideBookItem;
import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.platform.Services;
import dev.kryptx.stockframe.platform.services.RegistrationHelper;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;

/**
 * Every block, item, block entity type, data component and creative tab the mod adds, registered through the loader
 * (see {@link RegistrationHelper}). Registry names are permanent once shipped: changing one deletes that block from
 * every world.
 */
public final class ModRegistry {

    private static final RegistrationHelper REGISTER = Services.REGISTRATION;

    public static final Supplier<DisplayMonitorBlock> DISPLAY_MONITOR = REGISTER.block("display_monitor",
            DisplayMonitorBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));
    public static final Supplier<BlockItem> DISPLAY_MONITOR_ITEM = REGISTER.blockItem("display_monitor", DISPLAY_MONITOR);

    /** Thin panel for walls, floors and ceilings. */
    public static final Supplier<FlatMonitorBlock> FLAT_MONITOR = REGISTER.block("flat_monitor",
            FlatMonitorBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());
    public static final Supplier<BlockItem> FLAT_MONITOR_ITEM = REGISTER.blockItem("flat_monitor", FLAT_MONITOR);

    /** Note Screens: player-written content (signs, to-do lists). */
    public static final Supplier<NoteScreenBlock> NOTE_SCREEN = REGISTER.block("note_screen",
            NoteScreenBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.METAL));
    public static final Supplier<BlockItem> NOTE_SCREEN_ITEM = REGISTER.blockItem("note_screen", NOTE_SCREEN);

    public static final Supplier<FlatNoteScreenBlock> FLAT_NOTE_SCREEN = REGISTER.block("flat_note_screen",
            FlatNoteScreenBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.METAL).noOcclusion());
    public static final Supplier<BlockItem> FLAT_NOTE_SCREEN_ITEM = REGISTER.blockItem("flat_note_screen", FLAT_NOTE_SCREEN);

    /** The Monitor Linker. Each loader makes its own (it must act BEFORE the clicked block reacts: see LinkToolItem). */
    public static final Supplier<LinkToolItem> LINK_TOOL = REGISTER.item("link_tool",
            Services.PLATFORM::newLinkTool, properties -> properties.stacksTo(1));
    /** The StockFrame Guide (GuideME's guide when installed, else the built-in reader). */
    public static final Supplier<GuideBookItem> GUIDE_BOOK = REGISTER.item("guide_book",
            GuideBookItem::new, properties -> properties.stacksTo(1));

    public static final Supplier<BlockEntityType<DisplayMonitorBlockEntity>> DISPLAY_MONITOR_BE = REGISTER.blockEntity(
            "display_monitor", DisplayMonitorBlockEntity::new,
            List.of(DISPLAY_MONITOR, FLAT_MONITOR, NOTE_SCREEN, FLAT_NOTE_SCREEN));

    /** StockFrame's own creative tab, holding every block and item. */
    public static final Supplier<CreativeModeTab> TAB = REGISTER.creativeTab("main",
            Component.translatable("itemGroup.stockframe"),
            () -> new ItemStack(DISPLAY_MONITOR_ITEM.get()),
            List.of(DISPLAY_MONITOR_ITEM, FLAT_MONITOR_ITEM, NOTE_SCREEN_ITEM, FLAT_NOTE_SCREEN_ITEM, LINK_TOOL, GUIDE_BOOK));

    /** The storage block a Monitor Linker has recorded: dimension + position. */
    public static final Supplier<DataComponentType<GlobalPos>> LINKED_STORAGE = REGISTER.dataComponent("linked_storage",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    private ModRegistry() {}

    /** Loads this class, which registers everything above in field order. Each loader calls it once, at startup. */
    public static void init() {
    }
}
