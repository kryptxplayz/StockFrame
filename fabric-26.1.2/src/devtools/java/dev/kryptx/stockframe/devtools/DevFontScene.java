package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.client.NoteFonts;
import dev.kryptx.stockframe.client.NoteLayout;
import dev.kryptx.stockframe.client.ScreenGeometry;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.fabricmc.loader.api.FabricLoader;

/**
 * DEV ONLY. Scene {@code j1}: Kryptx's sign from Potter's server (2026-11-27), a 7x1 Note Screen reading "MOUNTAIN SIDE",
 * centred, Fit. On his client the bold Default version overflowed the board and the bold Uniform one sat small and left
 * of centre. Four boards: Default bold, Uniform bold (top row), Default plain, Uniform plain (bottom row). For each style
 * it logs the width the layout measures ({@code Font.width(Component)}) and the width of what is drawn
 * ({@code Font.width(FormattedCharSequence)}): they must match. Run with and without {@code -Pemojiful}.
 */
final class DevFontScene {

    private DevFontScene() {}

    private static final String TEXT = "MOUNTAIN SIDE";

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        NoteStyle[] styles = {
            new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT),
            new NoteStyle(true, false, false, NoteStyle.Typeface.UNIFORM),
            new NoteStyle(false, false, false, NoteStyle.Typeface.DEFAULT),
            new NoteStyle(false, false, false, NoteStyle.Typeface.UNIFORM),
        };
        BlockPos[] origins = {
            new BlockPos(x, y + 3, z), new BlockPos(x + 9, y + 3, z),
            new BlockPos(x, y + 1, z), new BlockPos(x + 9, y + 1, z),
        };
        shots.cmd("time set noon");
        shots.cmd("weather clear");
        for (BlockPos o : origins) {
            shots.cmd("fill " + o.getX() + " " + o.getY() + " " + z + " " + (o.getX() + 6) + " " + o.getY() + " " + z
                    + " stockframe:note_screen[facing=south]");
        }
        shots.pause(10);
        shots.onServer(level -> {
            for (int i = 0; i < origins.length; i++) {
                if (level.getBlockEntity(origins[i]) instanceof DisplayMonitorBlockEntity screen) {
                    screen.configureNotes(NoteText.parse(TEXT, true, false).withStyle(styles[i]), new ScreenLook(11, 0));
                }
            }
        });
        shots.action(() -> {
            Font font = Minecraft.getInstance().font;
            DevShots.LOG.info("[devshot] j1 Emojiful loaded: {}", FabricLoader.getInstance().isModLoaded("emojiful"));
            // The 7x1 board's text area, as DisplayMonitorRenderer computes it.
            float areaWidth = 7 - 2 * ScreenGeometry.BEZEL;
            float areaHeight = 1 - 2 * ScreenGeometry.BEZEL;
            for (NoteStyle s : styles) {
                Style style = NoteFonts.style(s);
                Component c = NoteLayout.styled(TEXT, style);
                int drawn = font.width(c.getVisualOrderText()); // what really gets drawn
                NoteContent content = NoteText.parse(TEXT, true, false).withStyle(s);
                NoteLayout layout = NoteLayout.compute(content, areaWidth, areaHeight, font);
                float widthUnits = areaWidth / layout.scale();
                float left = (widthUnits - NoteLayout.width(font, content.lines().get(0), style)) / 2F; // centred, as drawn
                boolean fits = left >= 0F && left + drawn <= widthUnits + 0.01F;
                boolean measuredRight = NoteLayout.width(font, content.lines().get(0), style) == drawn;
                DevShots.LOG.info("[devshot] j1 {} bold={} font={}: Font.width(Component)={} (Emojiful breaks this one), drawn {},"
                        + " layout measures {}, text spans {}..{} of {} -> {}", TEXT, s.bold(), s.typeface(), font.width(c), drawn,
                        NoteLayout.width(font, content.lines().get(0), style), left, left + drawn, widthUnits,
                        fits && measuredRight ? "PASS" : "FAIL");
            }
        });
        shots.cmd("tp @s " + (x + 7) + ".5 " + (y + 1) + " " + (z + 13) + ".5 180 0");
        shots.pause(60);
        shots.shot("j1-1-signs");

        shots.cmd("fill " + (x - 1) + " " + y + " " + z + " " + (x + 16) + " " + (y + 4) + " " + z + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }
}
