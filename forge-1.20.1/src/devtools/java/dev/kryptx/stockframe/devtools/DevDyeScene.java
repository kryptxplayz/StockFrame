package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.client.MonitorConfigScreen;
import dev.kryptx.stockframe.client.NoteEditScreen;
import dev.kryptx.stockframe.client.PartTab;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * DEV ONLY. Scene {@code k1} (v0.0.28, Kryptx: casing and bezel "fully customizable" with dyes), identical in every
 * version folder. Every check logs "[devshot] k1 PASS ..." or "[devshot] k1 FAIL ...".
 *
 * <ol>
 *   <li>Rendering: two rows of Display Monitors with the 16 casing colours (bezel default), then a row of defaults and
 *   mixes: Display Monitor, Note Screen (brass bezel), dyed casing + bezel on both, Flat Monitor and Flat Note Screen
 *   default and with a dyed bezel. Day and night.</li>
 *   <li>REAL dye uses through the server's use-item path: red dye on the FRONT of a merged 2x1 screen dyes its bezel,
 *   blue on its TOP dyes its casing; both must reach EVERY block on the client (casing and bezel are drawn per block).
 *   Lime on a flat panel's side dyes its bezel (a flat has no casing). In survival a dye is used up; the same colour again
 *   uses nothing.</li>
 * </ol>
 */
final class DevDyeScene {

    private DevDyeScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        String monitor = "stockframe:display_monitor[facing=south]";
        String note = "stockframe:note_screen[facing=south]";
        String flat = "stockframe:flat_monitor[orientation=south_up]";
        String flatNote = "stockframe:flat_note_screen[orientation=south_up]";
        int d = ScreenLook.DEFAULT;

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        for (int i = 0; i < 16; i++) {
            BlockPos at = new BlockPos(x + 2 * (i % 8), y + (i < 8 ? 4 : 2), z);
            shots.cmd("setblock " + DevShots.at(at) + " " + monitor);
        }
        String[] mixes = {monitor, note, monitor, note, flat, flat, flatNote, flatNote};
        ScreenLook[] mixLooks = {
            ScreenLook.DEFAULT_LOOK, ScreenLook.DEFAULT_LOOK, new ScreenLook(d, d, 15, 14), new ScreenLook(d, d, 0, 11),
            ScreenLook.DEFAULT_LOOK, new ScreenLook(d, d, d, 5), ScreenLook.DEFAULT_LOOK, new ScreenLook(d, d, d, 2),
        };
        for (int i = 0; i < mixes.length; i++) {
            shots.cmd("setblock " + (x + 2 * i) + " " + y + " " + z + " " + mixes[i]);
        }
        // For the dye uses: a merged 2x1 screen, a flat panel and a single monitor (survival test), away from the grid.
        BlockPos merged = new BlockPos(x + 20, y + 2, z);
        BlockPos flatPanel = new BlockPos(x + 20, y, z);
        BlockPos single = new BlockPos(x + 23, y, z);
        shots.cmd("fill " + merged.getX() + " " + merged.getY() + " " + z + " " + (merged.getX() + 1) + " " + merged.getY() + " " + z + " " + monitor);
        shots.cmd("setblock " + DevShots.at(flatPanel) + " " + flat);
        shots.cmd("setblock " + DevShots.at(single) + " " + monitor);
        shots.pause(10);
        shots.onServer(level -> {
            for (int i = 0; i < 16; i++) {
                look(level, new BlockPos(x + 2 * (i % 8), y + (i < 8 ? 4 : 2), z), new ScreenLook(d, d, i, d));
            }
            for (int i = 0; i < mixes.length; i++) {
                look(level, new BlockPos(x + 2 * i, y, z), mixLooks[i]);
            }
        });
        shots.cmd("tp @s " + (x + 7) + ".5 " + (y + 1) + " " + (z + 11) + ".5 180 8");
        shots.pause(60);
        shots.shot("k1-1-colours");
        shots.cmd("time set midnight");
        shots.pause(40);
        shots.shot("k1-2-night");
        shots.cmd("time set noon");

        // REAL dye uses.
        BlockPos mergedRight = merged.east();
        shots.onServer(level -> {
            dye(level, merged, Direction.SOUTH, new ItemStack(Items.RED_DYE));    // the front: bezel
            dye(level, mergedRight, Direction.UP, new ItemStack(Items.BLUE_DYE)); // the top, other block: casing
            dye(level, flatPanel, Direction.EAST, new ItemStack(Items.LIME_DYE)); // a flat's side: bezel
            server(level, "both blocks of the merged screen", merged, 11, 14);
            server(level, "both blocks of the merged screen", mergedRight, 11, 14);
            server(level, "the flat panel (bezel only)", flatPanel, d, 5);
            // Survival: one dye used; the same colour again uses nothing.
            ServerPlayer p = player(level);
            p.setGameMode(GameType.SURVIVAL);
            ItemStack yellow = new ItemStack(Items.YELLOW_DYE, 2);
            dye(level, single, Direction.SOUTH, yellow);
            int afterFirst = yellow.getCount();
            dye(level, single, Direction.SOUTH, yellow);
            p.setGameMode(GameType.CREATIVE);
            result(afterFirst == 1 && yellow.getCount() == 1,
                    "survival: 2 dyes -> " + afterFirst + " after dyeing, " + yellow.getCount() + " after the same colour again (want 1, 1)");
        });
        shots.pause(20);
        shots.action(() -> {
            client("merged screen, left block", merged, 11, 14);
            client("merged screen, right block", mergedRight, 11, 14);
            client("flat panel", flatPanel, d, 5);
        });
        shots.cmd("tp @s " + (x + 23) + ".5 " + (y + 3) + " " + (z + 7) + ".5 160 15");
        shots.pause(30);
        shots.shot("k1-3-dyed");

        // REAL menu clicks: the storage menu on a full monitor has four tabs; Casing -> red, Bezel -> lime, Done.
        BlockPos menuMonitor = new BlockPos(x + 2 * 7, y + 4, z); // the gray-casing monitor (casing 7), bezel default
        shots.cmd("tp @s " + menuMonitor.getX() + ".5 " + (y + 3) + " " + (z + 4) + ".5 180 0");
        shots.pause(10);
        shots.openMenu(menuMonitor);
        shots.pause(20);
        shots.action(() -> tabs("storage menu on a full monitor", 4));
        DevLookScene.clickSwatch(shots, MonitorConfigScreen.ROW_CASING, 14);
        DevLookScene.clickSwatch(shots, MonitorConfigScreen.ROW_BEZEL, 5);
        shots.pause(5);
        shots.shot("k1-4-menu");
        shots.click("gui.done");
        shots.pause(30);
        shots.onServer(level -> server(level, "after the storage menu", menuMonitor, 14, 5));
        // The note editor on a FLAT note screen: no Casing tab (a flat has none); Bezel -> cyan, Done.
        BlockPos flatNoteBoard = new BlockPos(x + 2 * 6, y, z);
        shots.cmd("tp @s " + flatNoteBoard.getX() + ".5 " + (y - 1) + " " + (z + 4) + ".5 180 0");
        shots.pause(10);
        shots.action(() -> DevShots.clickNoteLine(flatNoteBoard, 0, true));
        shots.pause(20);
        shots.action(() -> tabs("note editor on a flat note screen", 3));
        DevLookScene.clickSwatch(shots, NoteEditScreen.ROW_BEZEL, 9);
        shots.pause(5);
        shots.shot("k1-5-note-editor");
        shots.click("gui.done");
        shots.pause(30);
        shots.onServer(level -> server(level, "after the note editor (flat)", flatNoteBoard, d, 9));

        shots.cmd("fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 26) + " " + (y + 5) + " " + (z + 1) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /** The open menu must show {@code want} part tabs (4 on full blocks, 3 on flat panels: no Casing). */
    private static void tabs(String where, int want) {
        int tabs = 0;
        if (Minecraft.getInstance().screen != null) {
            for (GuiEventListener child : Minecraft.getInstance().screen.children()) {
                if (child instanceof PartTab) {
                    tabs++;
                }
            }
        }
        result(tabs == want, where + ": " + tabs + " colour tabs (want " + want + ")");
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().get(0);
    }

    private static void look(ServerLevel level, BlockPos pos, ScreenLook look) {
        if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
            monitor.setScreenLook(look);
        }
    }

    /** A real right-click with {@code dye} on {@code face} of the block at {@code pos}. */
    private static void dye(ServerLevel level, BlockPos pos, Direction face, ItemStack dye) {
        ServerPlayer p = player(level);
        p.setItemInHand(InteractionHand.MAIN_HAND, dye);
        Vec3 hitAt = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        p.gameMode.useItemOn(p, level, dye, InteractionHand.MAIN_HAND, new BlockHitResult(hitAt, face, pos, false));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static void server(ServerLevel level, String what, BlockPos pos, int casing, int bezel) {
        ScreenLook look = level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity m ? m.getLook() : null;
        check("server: " + what + " at " + pos.toShortString(), look, casing, bezel);
    }

    private static void client(String what, BlockPos pos, int casing, int bezel) {
        ScreenLook look = Minecraft.getInstance().level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity m ? m.getLook() : null;
        check("client: " + what, look, casing, bezel);
    }

    private static void check(String what, ScreenLook look, int casing, int bezel) {
        boolean pass = look != null && look.casing() == casing && look.bezel() == bezel;
        result(pass, what + ": casing " + (look == null ? "?" : ScreenLook.name(look.casing())) + ", bezel "
                + (look == null ? "?" : ScreenLook.name(look.bezel())) + " (want " + ScreenLook.name(casing) + ", " + ScreenLook.name(bezel) + ")");
    }

    private static void result(boolean pass, String message) {
        DevShots.LOG.info("[devshot] k1 {} {}", pass ? "PASS" : "FAIL", message);
    }
}
