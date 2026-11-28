package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code j2}: is centred note text really centred? Kryptx's "MOUNTAIN SIDE" sign (2026-11-27) sat a
 * little high and a little left. A 7x1 Note Screen (his sign) and a 4x2 one with two lines of different widths, each
 * photographed straight on from 3.5 blocks, in every style: a red background sheet (exactly the text area) and white
 * text, so {@code tools/measure_centring.py} can find both and print the four gaps. Identical in every version folder.
 */
final class DevCentreScene {

    private DevCentreScene() {}

    private static final NoteStyle[] STYLES = {
        new NoteStyle(false, false, false, NoteStyle.Typeface.DEFAULT),
        new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT),
        new NoteStyle(false, false, false, NoteStyle.Typeface.UNIFORM),
        new NoteStyle(true, false, false, NoteStyle.Typeface.UNIFORM),
        new NoteStyle(false, false, true, NoteStyle.Typeface.DEFAULT),
        new NoteStyle(true, true, false, NoteStyle.Typeface.DEFAULT),
    };
    private static final String[] NAMES = {"default", "default-bold", "uniform", "uniform-bold", "default-shadow", "default-bold-underline"};
    /** Red background sheet (the text area, exactly) and white text: easy to tell apart in a screenshot. */
    private static final ScreenLook LOOK = new ScreenLook(14, 0);

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 3;
        int y = player.getY() + 40;
        int z = player.getZ() - 10;
        shots.cmd("time set noon");
        shots.cmd("weather clear");
        board(shots, "wide", new BlockPos(x, y, z), 7, 1, "MOUNTAIN SIDE");
        board(shots, "two", new BlockPos(x + 12, y, z), 4, 2, "MOUNTAIN\nSIDE");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /** One board, {@code width} x {@code height} blocks with its top-left at {@code topLeft}, shot in every style. */
    private static void board(DevShots shots, String name, BlockPos topLeft, int width, int height, String text) {
        int bottom = topLeft.getY() - height + 1;
        shots.cmd("fill " + topLeft.getX() + " " + bottom + " " + topLeft.getZ() + " " + (topLeft.getX() + width - 1) + " "
                + topLeft.getY() + " " + topLeft.getZ() + " stockframe:note_screen[facing=south]");
        shots.pause(10);
        // Straight on: eye level with the board's centre (eye height 1.62), 3.5 blocks in front of its face.
        double cx = topLeft.getX() + width / 2.0;
        double cy = bottom + height / 2.0 - 1.62;
        double cz = topLeft.getZ() + 1 + 3.5;
        shots.cmd("tp @s " + cx + " " + cy + " " + cz + " 180 0");
        for (int i = 0; i < STYLES.length; i++) {
            NoteStyle style = STYLES[i];
            shots.onServer(level -> {
                if (level.getBlockEntity(topLeft) instanceof DisplayMonitorBlockEntity screen) {
                    screen.configureNotes(NoteText.parse(text, true, false).withStyle(style), LOOK);
                }
            });
            shots.pause(20);
            shots.shot("j2-" + name + "-" + NAMES[i]);
        }
        shots.cmd("fill " + topLeft.getX() + " " + bottom + " " + topLeft.getZ() + " " + (topLeft.getX() + width - 1) + " "
                + topLeft.getY() + " " + topLeft.getZ() + " minecraft:air");
    }
}
