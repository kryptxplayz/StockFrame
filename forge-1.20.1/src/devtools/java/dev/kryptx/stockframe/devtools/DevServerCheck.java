package dev.kryptx.stockframe.devtools;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.block.DisplayMonitorBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.notes.NoteText;
import dev.kryptx.stockframe.storage.StockEntry;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;

/**
 * DEV ONLY (never in the jar). The dedicated-server check: {@code gradlew :<folder>:runDevserver} starts a REAL dedicated
 * server in {@code run-server/}. A client-only class reached from common code would crash it at startup, which no
 * client run can show. Once started it builds a chest holding 40 iron ingots, a 2-block Display Monitor linked to it and
 * a Note Screen, lets the server tick, then checks on the server side that the monitors merged into one screen, that
 * the screen reads the chest (status OK, 40 iron), that both blocks keep the screen's colours and that the note was stored. Logs "[servercheck] PASS" or
 * "[servercheck] FAIL: ...", clears the blocks and stops the server. Inert unless {@code -Dstockframe.servercheck}.
 */
@Mod.EventBusSubscriber(modid = StockFrame.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.DEDICATED_SERVER)
public final class DevServerCheck {

    /** Forge 1.20.1 has no server-only {@code @Mod}: built by Forge's annotation scan while the mod is constructed. */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    @SuppressWarnings("removal")
    public static void construct(net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent event) {
        new DevServerCheck(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
    }

    private static final Logger LOG = LogUtils.getLogger();
    /** Spawn-area chunk (0, 0), force-loaded for the check; high enough to be clear of any terrain. */
    private static final BlockPos CHEST = new BlockPos(2, 120, 2);
    private static final BlockPos LEFT = new BlockPos(2, 120, 4);
    private static final BlockPos RIGHT = new BlockPos(3, 120, 4);
    private static final BlockPos NOTE = new BlockPos(2, 120, 6);
    /** Two refreshes at the default refresh rate (20 ticks), plus margin. */
    private static final int CHECK_AFTER_TICKS = 70;
    /** Black background, yellow names. */
    private static final ScreenLook LOOK = new ScreenLook(15, 4);
    /** The note screen's colours (Phase G2): green background, white text. */
    private static final ScreenLook NOTE_LOOK = new ScreenLook(13, 0);
    /** The note's text style (Phase G4): bold, shadow, Unifont. */
    private static final dev.kryptx.stockframe.notes.NoteStyle NOTE_STYLE = dev.kryptx.stockframe.notes.NoteStyle.PLAIN
            .withBold(true).withShadow(true)
            .withTypeface(dev.kryptx.stockframe.notes.NoteStyle.Typeface.UNIFORM);

    private int ticksSinceBuild = -1;

    public DevServerCheck(IEventBus modEventBus) {
        if (System.getProperty("stockframe.servercheck") == null) {
            return;
        }
        LOG.info("[servercheck] armed");
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> build(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                tick(event.getServer());
            }
        });
    }

    private void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setChunkForced(0, 0, true);
        level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(CHEST) instanceof Container chest) {
            chest.setItem(0, new ItemStack(Items.IRON_INGOT, 40));
        }
        var monitor = ModRegistry.DISPLAY_MONITOR.get().defaultBlockState().setValue(DisplayMonitorBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(LEFT, monitor);
        level.setBlockAndUpdate(RIGHT, monitor); // touching, same facing: must join into one 2x1 screen
        if (level.getBlockEntity(LEFT) instanceof DisplayMonitorBlockEntity screen) {
            screen.linkScreen(CHEST);
            screen.configureScreen(List.of(), CountStyle.EXACT, LOOK); // Phase G colours: must reach every block
        }
        level.setBlockAndUpdate(NOTE, ModRegistry.NOTE_SCREEN.get().defaultBlockState().setValue(DisplayMonitorBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(NOTE) instanceof DisplayMonitorBlockEntity note) {
            note.configureNotes(NoteText.parse("# Server check\n[ ] works on a dedicated server", false, false)
                    .withSize(dev.kryptx.stockframe.notes.NoteSize.LARGE).withStyle(NOTE_STYLE), NOTE_LOOK);
        }
        LOG.info("[servercheck] built chest, 2 monitors and a note screen; Linker would accept the chest: {}",
                StorageReader.hasAnyStorage(level, CHEST));
        ticksSinceBuild = 0;
    }

    private void tick(MinecraftServer server) {
        if (ticksSinceBuild < 0 || ++ticksSinceBuild < CHECK_AFTER_TICKS) {
            return;
        }
        ticksSinceBuild = -1;
        ServerLevel level = server.overworld();
        List<String> failures = new ArrayList<>();
        if (level.getBlockEntity(LEFT) instanceof DisplayMonitorBlockEntity left) {
            DisplayMonitorBlockEntity origin = left.originMonitor();
            if (origin.getScreenWidth() * origin.getScreenHeight() != 2) {
                failures.add("monitors did not merge (screen " + origin.getScreenWidth() + "x" + origin.getScreenHeight() + ")");
            }
            if (origin.getStatus() != DisplayMonitorBlockEntity.Status.OK) {
                failures.add("screen status " + origin.getStatus());
            }
            long iron = origin.getEntries().stream()
                    .filter(entry -> entry.id().getPath().equals("iron_ingot"))
                    .mapToLong(StockEntry::amount)
                    .sum();
            if (iron != 40) {
                failures.add("screen reads " + iron + " iron ingots, expected 40 (rows " + origin.getEntries() + ")");
            }
            for (BlockPos pos : List.of(LEFT, RIGHT)) {
                if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity member && !LOOK.equals(member.getLook())) {
                    failures.add("colours at " + pos + " are " + member.getLook() + ", expected " + LOOK);
                }
            }
        } else {
            failures.add("no monitor block entity at " + LEFT);
        }
        if (!(level.getBlockEntity(NOTE) instanceof DisplayMonitorBlockEntity note) || note.getNotes().lines().size() != 1) {
            failures.add("note screen content not stored");
        } else if (!NOTE_LOOK.equals(note.getLook())) {
            failures.add("note colours are " + note.getLook() + ", expected " + NOTE_LOOK);
        } else if (note.getNotes().size() != dev.kryptx.stockframe.notes.NoteSize.LARGE) {
            failures.add("note size is " + note.getNotes().size() + ", expected LARGE");
        } else if (!NOTE_STYLE.equals(note.getNotes().style())) {
            failures.add("note style is " + note.getNotes().style() + ", expected " + NOTE_STYLE);
        }
        if (failures.isEmpty()) {
            LOG.info("[servercheck] PASS: the screen merged, linked and reads 40 iron on a dedicated server, both blocks keep the colours; the note, its colours, size and style are stored");
        } else {
            LOG.error("[servercheck] FAIL: {}", String.join("; ", failures));
        }
        for (BlockPos pos : List.of(NOTE, RIGHT, LEFT, CHEST)) {
            if (pos.equals(CHEST) && level.getBlockEntity(CHEST) instanceof Container chest) {
                chest.clearContent(); // no item drop
            }
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        level.setChunkForced(0, 0, false);
        LOG.info("[servercheck] done, stopping the server");
        server.halt(false);
    }
}
