package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.block.AbstractScreenBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.storage.StockEntry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.loader.api.FabricLoader;

/**
 * DEV ONLY. Scene {@code i1} (v0.0.25: Kryptx's two reports from his LP world, 2026-11-27), identical in every version
 * folder. Every check logs "[devshot] i1 PASS ..." or "[devshot] i1 FAIL ...".
 *
 * <ol>
 *   <li>Sneak-placing keeps a screen on its own, like crouch-placing a chest. REAL placements through the server's
 *   use-item path (the one a right-click takes), sneaking or not: A (by command) | B (sneaking) | C | D (normal).
 *   Expected: A alone, B alone and standalone, C and D one 2x1 screen (C must not join B).</li>
 *   <li>The Linker records a plain container with no item capability (Nautec's crates): a REAL Linker use on
 *   {@code dev_container} must record it and open NO menu; a real Linker use on B then links it, and B must list the
 *   container's items. With Nautec in the dev run (26.1.2, {@code -Pnautec}) the same on a real {@code nautec:crate}
 *   and screen E.</li>
 * </ol>
 */
final class DevPlaceScene {

    private DevPlaceScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 4;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos a = new BlockPos(x, y, z);
        BlockPos b = a.east();
        BlockPos c = b.east();
        BlockPos d = c.east();
        BlockPos e = new BlockPos(x + 5, y, z);
        BlockPos storage = new BlockPos(x, y, z - 2);
        BlockPos chest = new BlockPos(x + 1, y, z - 2);
        BlockPos crate = new BlockPos(x + 5, y, z - 2);
        boolean nautec = FabricLoader.getInstance().isModLoaded("nautec");

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        // Stone under B, C and D: each placement clicks the top of the stone below its spot.
        shots.cmd("fill " + (x + 1) + " " + (y - 1) + " " + z + " " + (x + 3) + " " + (y - 1) + " " + z + " minecraft:stone");
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        shots.cmd("setblock " + DevShots.at(chest) + " stockframe:dev_container");
        shots.cmd("setblock " + DevShots.at(a) + " stockframe:display_monitor[facing=south]" + DevShots.link(storage));
        if (nautec) {
            shots.cmd("setblock " + DevShots.at(crate) + " nautec:crate");
            shots.cmd("setblock " + DevShots.at(e) + " stockframe:display_monitor[facing=south]");
        }
        shots.pause(10);
        shots.onServer(level -> {
            fill(level, chest, new ItemStack(Items.DIAMOND, 5), new ItemStack(Items.EMERALD, 12), new ItemStack(Items.EMERALD, 20));
            if (nautec) {
                fill(level, crate, new ItemStack(Items.PRISMARINE_SHARD, 40), new ItemStack(Items.KELP, 9));
            }
            place(level, b, true);
            place(level, c, false);
            place(level, d, false);
        });
        shots.pause(5);
        shots.onServer(level -> {
            screen(level, "A stays alone", a, 1, 1, false);
            screen(level, "B (sneak-placed) stays alone", b, 1, 1, true);
            screen(level, "C (normal) did not join B, joined D", c, 2, 1, false);
            screen(level, "D (normal) joined C", d, 2, 1, false);
            linkWithTool(level, "plain container (no item capability)", chest, b);
            if (level.getBlockEntity(c) instanceof DisplayMonitorBlockEntity monitor) {
                monitor.linkScreen(storage);
            }
            if (nautec) {
                linkWithTool(level, "Nautec crate", crate, e);
            }
        });
        shots.pause(60); // screens read their storage once a second
        shots.onServer(level -> {
            lists(level, "B lists the plain container", b, List.of("diamond=5", "emerald=32"));
            if (nautec) {
                lists(level, "E lists the Nautec crate", e, List.of("prismarine_shard=40", "kelp=9"));
            }
        });
        shots.cmd("tp @s " + (x + 3) + ".5 " + (y - 1) + " " + (z + 6) + ".5 180 0");
        shots.pause(40);
        shots.shot("i1-1-screens");

        shots.cmd("fill " + (x - 1) + " " + (y - 1) + " " + (z - 3) + " " + (x + 6) + " " + (y + 1) + " " + (z + 1) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().get(0);
    }

    private static void fill(ServerLevel level, BlockPos pos, ItemStack... stacks) {
        if (level.getBlockEntity(pos) instanceof Container container) {
            for (int slot = 0; slot < stacks.length; slot++) {
                container.setItem(slot, stacks[slot]);
            }
        } else {
            result(false, "no Container at " + pos + ": " + level.getBlockState(pos));
        }
    }

    /** A real placement of a Display Monitor on top of the block below {@code target}, looking north (it faces south). */
    private static void place(ServerLevel level, BlockPos target, boolean sneaking) {
        ServerPlayer p = player(level);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.DISPLAY_MONITOR_ITEM.get(), 4));
        p.setYRot(180F);
        p.setXRot(0F);
        p.setShiftKeyDown(sneaking);
        BlockPos below = target.below();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
        InteractionResult used = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        DevShots.LOG.info("[devshot] i1 placed at {} sneaking={}: {} -> {}", target, sneaking, used, level.getBlockState(target));
    }

    private static void screen(ServerLevel level, String what, BlockPos pos, int width, int height, boolean standalone) {
        if (!(level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor)) {
            result(false, what + ": no monitor at " + pos);
            return;
        }
        boolean isStandalone = level.getBlockState(pos).getValue(AbstractScreenBlock.STANDALONE);
        int w = monitor.getScreenWidth();
        int h = monitor.getScreenHeight();
        result(w == width && h == height && isStandalone == standalone,
                what + ": screen " + w + "x" + h + " (want " + width + "x" + height + "), standalone=" + isStandalone);
    }

    /** Real Linker use on the storage (must record it, open no menu), then on the monitor (must link it). */
    private static void linkWithTool(ServerLevel level, String what, BlockPos storage, BlockPos monitor) {
        ServerPlayer p = player(level);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.LINK_TOOL.get()));
        p.setShiftKeyDown(false);
        InteractionResult onStorage = use(level, p, storage);
        GlobalPos stored = dev.kryptx.stockframe.item.LinkToolItem.linked(p.getMainHandItem());
        result(stored != null && stored.pos().equals(storage), "Linker recorded the " + what + " (" + onStorage + ")");
        result(p.containerMenu == p.inventoryMenu, "using the Linker on the " + what + " opened no menu");
        p.closeContainer();
        use(level, p, monitor);
        BlockPos linked = level.getBlockEntity(monitor) instanceof DisplayMonitorBlockEntity m ? m.getLinkedPos() : null;
        result(storage.equals(linked), "the screen at " + monitor + " is linked to the " + what);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static InteractionResult use(ServerLevel level, ServerPlayer p, BlockPos target) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(target).add(0, 0, 0.5), Direction.SOUTH, target, false);
        return p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** The screen's rows must hold each "path=amount" (ids by path, any namespace). */
    private static void lists(ServerLevel level, String what, BlockPos pos, List<String> want) {
        List<String> rows = level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity m
                ? m.getEntries().stream().map(DevPlaceScene::row).toList()
                : List.of();
        result(rows.containsAll(want), what + ": " + rows + " (want " + want + ")");
    }

    private static String row(StockEntry entry) {
        return entry.id().getPath() + "=" + entry.amount();
    }

    private static void result(boolean pass, String message) {
        DevShots.LOG.info("[devshot] i1 {} {}", pass ? "PASS" : "FAIL", message);
    }
}
