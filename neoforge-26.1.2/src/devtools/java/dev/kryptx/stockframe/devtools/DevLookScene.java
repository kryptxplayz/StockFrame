package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.client.ColorSwatch;
import dev.kryptx.stockframe.client.MonitorConfigScreen;
import dev.kryptx.stockframe.client.NoteEditScreen;
import dev.kryptx.stockframe.client.PartTab;
import dev.kryptx.stockframe.network.SaveMonitorConfigPayload;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteSize;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scenes {@code g1} (Phase G1: storage-screen colours), {@code g2} (Phase G2: note-screen colours),
 * {@code g3} (Phase G3: note text sizes) and {@code g4} (Phase G4: note text styles), identical in every version folder.
 *
 * <p>Four storage screens on the dev storage (items, fluids, energy) in different colours, day and night: black with
 * yellow names, white with default names (must turn dark; amounts darkened to stay readable), light blue with white
 * names, red with default names. The red one is then extended (the merged screen must stay red) and broken in two
 * (both pieces must stay red). The light blue one is reset to Default through the REAL Save packet (it must turn navy
 * again: a cleared value must reach clients), and a note screen is emptied (must show "empty", same reason). A far shot
 * checks the coloured sheet does not flicker against the face. Last, the menu: opened through the server, two swatches
 * clicked with real clicks, Done pressed, and the screen must show the new colours.
 */
final class DevLookScene {

    private DevLookScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos storage = new BlockPos(x - 2, y, z - 2);
        String monitor = "stockframe:display_monitor[facing=south]" + DevShots.link(storage);
        BlockPos a = new BlockPos(x, y + 2, z);           // 4x3
        BlockPos b = new BlockPos(x + 5, y + 2, z);       // 4x2
        BlockPos c = new BlockPos(x + 10, y + 2, z);      // 4x2
        BlockPos d = new BlockPos(x + 15, y + 2, z);      // 2x2, later 3x2, then split
        BlockPos note = new BlockPos(x + 5, y + 4, z);    // 4x1 note screen above B

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x + 6) + " " + (y - 1) + " " + (z + 8) + " " + (x + 10) + " " + (y - 1) + " " + (z + 10) + " minecraft:glass");
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor);
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor);
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 13) + " " + (y + 2) + " " + z + " " + monitor);
        shots.cmd("fill " + (x + 15) + " " + (y + 1) + " " + z + " " + (x + 16) + " " + (y + 2) + " " + z + " " + monitor);
        shots.cmd("fill " + (x + 5) + " " + (y + 4) + " " + z + " " + (x + 8) + " " + (y + 4) + " " + z
                + " stockframe:note_screen[facing=south]");
        shots.pause(10);
        List<SelectedItem> picks = List.of(
                new SelectedItem(ResourceKind.ENERGY, StorageReader.ENERGY_ID, "Power"),
                new SelectedItem(ResourceKind.FLUID, DevShots.id("lava"), ""),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("iron_ingot"), "Iron"));
        look(shots, a, List.of(), CountStyle.GROUPED, new ScreenLook(15, 4));   // black, yellow names, auto mode
        look(shots, b, picks, CountStyle.GROUPED, new ScreenLook(0, ScreenLook.DEFAULT));  // white, default names
        look(shots, c, picks, CountStyle.SHORT, new ScreenLook(3, 0));          // light blue, white names
        look(shots, d, picks, CountStyle.SHORT, new ScreenLook(14, ScreenLook.DEFAULT));   // red, default names
        shots.onServer(level -> {
            if (level.getBlockEntity(note) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(NoteText.parse("# To clear\nthis note is emptied below", false, false));
            }
        });

        shots.cmd("tp @s " + (x + 8) + ".5 " + y + " " + (z + 9) + ".5 180 0");
        shots.pause(60);
        shots.shot("g1-1-colours");
        shots.cmd("time set midnight");
        shots.pause(40);
        shots.shot("g1-2-night");
        shots.cmd("time set noon");

        // Merge: a third column on the red screen (blocks placed by command start with default colours).
        shots.cmd("fill " + (x + 17) + " " + (y + 1) + " " + z + " " + (x + 17) + " " + (y + 2) + " " + z + " " + monitor);
        shots.pause(10);
        logLook(shots, "red screen extended to 3x2", d);
        // Split: remove the top-left block. What remains must keep red in every piece.
        shots.cmd("setblock " + DevShots.at(d) + " minecraft:air");
        shots.pause(10);
        logLook(shots, "red screen after split, piece at bottom-left", d.below());
        logLook(shots, "red screen after split, piece at top-middle", d.east());
        // Reset C to Default through the real Save packet; empty the note screen.
        shots.sendToServer(new SaveMonitorConfigPayload(c, picks, CountStyle.SHORT, ScreenLook.DEFAULT_LOOK));
        shots.onServer(level -> {
            if (level.getBlockEntity(note) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(NoteContent.EMPTY);
            }
        });
        shots.pause(30);
        logLook(shots, "light blue screen reset to default", c);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(note) instanceof DisplayMonitorBlockEntity screen) {
                DevShots.LOG.info("[devshot] emptied note screen on the client: isEmpty={}", screen.getNotes().isEmpty());
            }
        });
        shots.shot("g1-3-merge-split-reset");

        // 32 blocks: far enough for depth precision to matter, near enough that flicker would show as stripes.
        shots.cmd("tp @s " + (x + 8) + ".5 " + y + " " + (z + 32) + ".5 180 0");
        shots.pause(40);
        shots.shot("g1-4-far");
        // Within reach of screen A: the server ignores a Save from a player out of reach (8.5 blocks).
        shots.cmd("tp @s " + (x + 2) + ".0 " + y + " " + (z + 5) + ".5 180 0");
        shots.pause(20);

        // The menu: shows black + yellow picked; click light blue background + Default names; Done.
        shots.openMenu(a);
        shots.pause(20);
        shots.shot("g1-5-menu");
        clickSwatch(shots, MonitorConfigScreen.ROW_BACKGROUND, 3);
        clickSwatch(shots, MonitorConfigScreen.ROW_NAMES, ScreenLook.DEFAULT);
        shots.pause(5);
        shots.shot("g1-6-menu-picked");
        shots.click("gui.done");
        shots.pause(30);
        logLook(shots, "screen A after the menu", a);
        shots.shot("g1-7-saved");

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 18) + " " + (y + 5) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /**
     * Scene {@code g2}: note screens in colour. A board (black, default text: white), a light board (white, default
     * text: must turn dark, ticked items fade towards white), a purple board with yellow text where "&" codes must still
     * win ("&f" stays white, "&a" green, "&c" red), a 6x1 doorway sign (black, yellow, centred) and a flat panel (green,
     * white). Day and night. Then a REAL click ticks a to-do on the light board (its colours must stay), and a real
     * sneak-click opens the editor on the black board: two swatches clicked (the text box must keep the keyboard),
     * Done, and the board must show the new colours.
     */
    static void planNotes(DevShots shots, BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        String note = "stockframe:note_screen[facing=south]";
        BlockPos board = new BlockPos(x, y + 2, z);
        BlockPos light = new BlockPos(x + 5, y + 2, z);
        BlockPos purple = new BlockPos(x + 10, y + 2, z);
        BlockPos sign = new BlockPos(x + 3, y + 5, z);
        BlockPos flat = new BlockPos(x + 15, y + 2, z);

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + note);
        shots.cmd("fill " + (x + 5) + " " + y + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + note);
        shots.cmd("fill " + (x + 10) + " " + y + " " + z + " " + (x + 13) + " " + (y + 2) + " " + z + " " + note);
        shots.cmd("fill " + (x + 3) + " " + (y + 5) + " " + z + " " + (x + 8) + " " + (y + 5) + " " + z + " " + note);
        shots.cmd("fill " + (x + 15) + " " + (y + 1) + " " + z + " " + (x + 16) + " " + (y + 2) + " " + z
                + " stockframe:flat_note_screen[orientation=south_up]");
        shots.pause(10);
        String coded = "# &6Oritech Room\n&a[ ] Restock fluxite\n[x] Fix the reactor\n[ ] &cCheck the pipes\nPlain note line\n&fWhite on purpose";
        notes(shots, board, NoteText.parse(coded, false, false), new ScreenLook(15, ScreenLook.DEFAULT));
        notes(shots, light, NoteText.parse("# Shopping list\n[ ] Glass\n[x] Coal\n[ ] Iron\nPlain note line", false, false),
                new ScreenLook(0, ScreenLook.DEFAULT));
        notes(shots, purple, NoteText.parse(coded, false, false), new ScreenLook(10, 4));
        notes(shots, sign, NoteText.parse("MAIN STORAGE", true, false), new ScreenLook(15, 4));
        notes(shots, flat, NoteText.parse("# Shopping\nGlass\nIron\n[x] Coal", false, true), new ScreenLook(13, 0));

        shots.cmd("tp @s " + (x + 8) + ".5 " + y + " " + (z + 10) + ".5 180 0");
        shots.pause(60);
        shots.shot("g2-1-notes");
        shots.cmd("time set midnight");
        shots.pause(40);
        shots.shot("g2-2-night");
        shots.cmd("time set noon");

        // Within reach of both boards (the server ignores clicks and saves from more than 8.5 blocks away).
        shots.cmd("tp @s " + (x + 4) + ".5 " + y + " " + (z + 6) + ".5 180 0");
        shots.pause(20);
        shots.action(() -> DevShots.clickNoteLine(light, 0, false)); // tick "Glass"
        shots.pause(30);
        logLook(shots, "light board after a to-do click", light);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(light) instanceof DisplayMonitorBlockEntity screen) {
                DevShots.LOG.info("[devshot] light board line 0 ticked on the client: {}", screen.originMonitor().getNotes().lines().get(0).checked());
            }
        });
        shots.shot("g2-3-ticked");

        shots.action(() -> DevShots.clickNoteLine(board, 0, true)); // sneak-click: the editor
        shots.pause(20);
        shots.shot("g2-4-editor");
        clickSwatch(shots, NoteEditScreen.ROW_BACKGROUND, 9); // cyan
        clickSwatch(shots, NoteEditScreen.ROW_TEXT, 15);      // black
        shots.action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            DevShots.LOG.info("[devshot] after the swatch clicks the text box has the keyboard: {}",
                    screen != null && screen.getFocused() instanceof MultiLineEditBox);
        });
        shots.pause(5);
        shots.shot("g2-5-editor-picked");
        shots.click("gui.done");
        shots.pause(30);
        logLook(shots, "black board after the editor", board);
        shots.shot("g2-6-saved");

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 18) + " " + (y + 6) + " " + (z + 11) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /**
     * Scene {@code g3}: note text sizes. Five 3x2 boards with the same note at Fit, Small, Medium, Large and Huge (the
     * Large one centred: it must sit in the middle vertically too), an 8x2 "STORAGE" doorway sign and a 6x1 "MAIN
     * STORAGE" sign, both Fit: their letters must fill the board. Then a REAL click on the centred Large board's second
     * to-do (the vertical offset must not shift which line is hit), and the editor: Size clicked twice (Fit, Small,
     * Medium), Done, and the Fit board must now be Medium.
     */
    static void planSizes(DevShots shots, BlockPos player) {
        int x = player.getX() - 10;
        int y = player.getY() + 40;
        int z = player.getZ();
        String note = "stockframe:note_screen[facing=south]";
        NoteSize[] sizes = NoteSize.values();
        BlockPos[] boards = new BlockPos[sizes.length];

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        for (int i = 0; i < sizes.length; i++) {
            int bx = x + 4 * i;
            boards[i] = new BlockPos(bx, y + 1, z);
            shots.cmd("fill " + bx + " " + y + " " + z + " " + (bx + 2) + " " + (y + 1) + " " + z + " " + note);
        }
        BlockPos storage = new BlockPos(x + 5, y + 4, z);
        BlockPos main = new BlockPos(x + 6, y + 7, z);
        shots.cmd("fill " + (x + 5) + " " + (y + 3) + " " + z + " " + (x + 12) + " " + (y + 4) + " " + z + " " + note);
        shots.cmd("fill " + (x + 6) + " " + (y + 7) + " " + z + " " + (x + 11) + " " + (y + 7) + " " + z + " " + note);
        shots.pause(10);
        for (int i = 0; i < sizes.length; i++) {
            String name = sizes[i].serializedName();
            String title = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            boolean centred = sizes[i] == NoteSize.LARGE;
            notes(shots, boards[i], NoteText.parse("# " + title + "\n[ ] Glass\n[ ] Iron", centred, false).withSize(sizes[i]),
                    ScreenLook.DEFAULT_LOOK);
        }
        notes(shots, storage, NoteText.parse("STORAGE", true, false), new ScreenLook(15, 4));
        notes(shots, main, NoteText.parse("MAIN STORAGE", true, false), new ScreenLook(12, 0));

        shots.cmd("tp @s " + (x + 9) + ".5 " + y + " " + (z + 12) + ".5 180 0");
        shots.pause(60);
        shots.shot("g3-1-sizes");

        // A real click on line 1 ("Iron") of the centred Large board, from within reach.
        BlockPos large = boards[NoteSize.LARGE.ordinal()];
        shots.cmd("tp @s " + (large.getX() + 1) + ".5 " + y + " " + (z + 5) + ".5 180 0");
        shots.pause(20);
        shots.action(() -> DevShots.clickNoteLine(large, 1, false));
        shots.pause(30);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(large) instanceof DisplayMonitorBlockEntity screen) {
                NoteContent content = screen.originMonitor().getNotes();
                DevShots.LOG.info("[devshot] Large board after clicking line 1: Glass ticked={}, Iron ticked={}",
                        content.lines().get(0).checked(), content.lines().get(1).checked());
            }
        });
        shots.shot("g3-2-ticked");

        // The editor on the Fit board: Size twice (Fit, Small, Medium), Done.
        BlockPos fit = boards[NoteSize.FIT.ordinal()];
        shots.cmd("tp @s " + (fit.getX() + 1) + ".5 " + y + " " + (z + 5) + ".5 180 0");
        shots.pause(20);
        shots.action(() -> DevShots.clickNoteLine(fit, 0, true));
        shots.pause(20);
        shots.click("screen.stockframe.notes.size");
        shots.click("screen.stockframe.notes.size");
        shots.pause(5);
        shots.shot("g3-3-editor");
        shots.click("gui.done");
        shots.pause(30);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(fit) instanceof DisplayMonitorBlockEntity screen) {
                DevShots.LOG.info("[devshot] Fit board after the editor: size={}", screen.originMonitor().getNotes().size());
            }
        });
        shots.shot("g3-4-saved");

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 20) + " " + (y + 9) + " " + (z + 13) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /**
     * Scene {@code g4}: note text styles. Four 3x2 boards (Bold; Underline; Shadow, white on light blue;
     * Uniform font), an 8x2 bold "STORAGE" doorway banner (yellow on black) and a 6x1 bold "MAIN
     * STORAGE" (black on brown). Day and night. Then a real click on the bold board's second to-do, and the editor on
     * the Underline board: B, Shadow and Font once (Uniform) with real clicks, Done, and the board must carry that
     * style. (A glow outline, italic and the enchanting runes were tried and dropped on Kryptx's call.)
     */
    static void planStyles(DevShots shots, BlockPos player) {
        int x = player.getX() - 10;
        int y = player.getY() + 40;
        int z = player.getZ();
        String note = "stockframe:note_screen[facing=south]";
        NoteStyle plain = NoteStyle.PLAIN;
        String[] titles = {"Bold", "Underline", "Shadow", "Uniform"};
        NoteStyle[] styles = {
            plain.withBold(true),
            plain.withUnderline(true),
            plain.withShadow(true),
            plain.withTypeface(NoteStyle.Typeface.UNIFORM),
        };
        ScreenLook[] looks = {ScreenLook.DEFAULT_LOOK, ScreenLook.DEFAULT_LOOK, new ScreenLook(3, 0), ScreenLook.DEFAULT_LOOK};
        BlockPos[] boards = new BlockPos[titles.length];

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        for (int i = 0; i < titles.length; i++) {
            int bx = x + 4 * i;
            boards[i] = new BlockPos(bx, y + 1, z);
            shots.cmd("fill " + bx + " " + y + " " + z + " " + (bx + 2) + " " + (y + 1) + " " + z + " " + note);
        }
        BlockPos banner = new BlockPos(x + 5, y + 4, z);
        BlockPos main = new BlockPos(x + 6, y + 7, z);
        shots.cmd("fill " + (x + 5) + " " + (y + 3) + " " + z + " " + (x + 12) + " " + (y + 4) + " " + z + " " + note);
        shots.cmd("fill " + (x + 6) + " " + (y + 7) + " " + z + " " + (x + 11) + " " + (y + 7) + " " + z + " " + note);
        shots.pause(10);
        for (int i = 0; i < titles.length; i++) {
            notes(shots, boards[i], NoteText.parse("# " + titles[i] + "\n[ ] Glass\n[ ] Iron", false, false).withStyle(styles[i]),
                    looks[i]);
        }
        NoteStyle bannerStyle = plain.withBold(true);
        notes(shots, banner, NoteText.parse("STORAGE", true, false).withStyle(bannerStyle), new ScreenLook(15, 4));
        notes(shots, main, NoteText.parse("MAIN STORAGE", true, false).withStyle(bannerStyle), new ScreenLook(12, 15));

        shots.cmd("tp @s " + (x + 9) + ".5 " + y + " " + (z + 12) + ".5 180 0");
        shots.pause(60);
        shots.shot("g4-1-styles");
        shots.cmd("time set midnight");
        shots.pause(40);
        shots.shot("g4-2-night");
        shots.cmd("time set noon");

        // A real click on line 1 ("Iron") of the bold board: bold text is wider, the layout must still hit the right row.
        BlockPos bold = boards[0];
        shots.cmd("tp @s " + (bold.getX() + 1) + ".5 " + y + " " + (z + 5) + ".5 180 0");
        shots.pause(20);
        shots.action(() -> DevShots.clickNoteLine(bold, 1, false));
        shots.pause(30);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(bold) instanceof DisplayMonitorBlockEntity screen) {
                NoteContent content = screen.originMonitor().getNotes();
                DevShots.LOG.info("[devshot] Bold board after clicking line 1: Glass ticked={}, Iron ticked={}, style kept={}",
                        content.lines().get(0).checked(), content.lines().get(1).checked(), content.style().bold());
            }
        });
        shots.shot("g4-3-ticked");

        // The editor on the Underline board: B on, Shadow on, Font x1 (Uniform), Done.
        BlockPos underlined = boards[1];
        shots.cmd("tp @s " + (underlined.getX() + 1) + ".5 " + y + " " + (z + 5) + ".5 180 0");
        shots.pause(20);
        shots.action(() -> DevShots.clickNoteLine(underlined, 0, true));
        shots.pause(20);
        shots.click("screen.stockframe.notes.bold");
        shots.click("screen.stockframe.notes.shadow");
        shots.click("screen.stockframe.notes.font");
        shots.action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            DevShots.LOG.info("[devshot] after the style clicks the text box has the keyboard: {}",
                    screen != null && screen.getFocused() instanceof MultiLineEditBox);
        });
        shots.pause(5);
        shots.shot("g4-4-editor");
        shots.click("gui.done");
        shots.pause(30);
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(underlined) instanceof DisplayMonitorBlockEntity screen) {
                DevShots.LOG.info("[devshot] Underline board after the editor: {}", screen.originMonitor().getNotes().style());
            }
        });
        shots.shot("g4-5-saved");

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 20) + " " + (y + 9) + " " + (z + 13) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static void notes(DevShots shots, BlockPos origin, NoteContent content, ScreenLook look) {
        shots.onServer(level -> {
            if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(content, look);
            }
        });
    }

    private static void look(DevShots shots, BlockPos origin, List<SelectedItem> picks, CountStyle style, ScreenLook look) {
        shots.onServer(level -> {
            if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureScreen(picks, style, look);
            }
        });
    }

    /** Logs what the CLIENT's copy of the screen at {@code pos} holds (so it checks the sync, not just the server). */
    private static void logLook(DevShots shots, String what, BlockPos pos) {
        shots.action(() -> {
            if (Minecraft.getInstance().level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
                DisplayMonitorBlockEntity origin = monitor.originMonitor();
                ScreenLook look = origin.getLook();
                DevShots.LOG.info("[devshot] {}: screen {}x{} at {}, background={}, text={}", what, origin.getScreenWidth(),
                        origin.getScreenHeight(), origin.getBlockPos(), ScreenLook.name(look.background()), ScreenLook.name(look.text()));
            } else {
                DevShots.LOG.warn("[devshot] {}: no monitor at {}", what, pos);
            }
        });
    }

    /** A real click on the menu's swatch for {@code color} in swatch row {@code row}. */
    static void clickSwatch(DevShots shots, int row, int color) {
        shots.action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen == null) {
                DevShots.LOG.warn("[devshot] no screen open to click a swatch");
                return;
            }
            // v0.0.28: the menus show one swatch row at a time; a real click on its tab first, as a player would.
            for (GuiEventListener child : screen.children()) {
                if (child instanceof PartTab tab && tab.part() == row) {
                    DevShots.clickAt(screen, tab.getX() + tab.getWidth() / 2.0, tab.getY() + tab.getHeight() / 2.0);
                }
            }
            for (GuiEventListener child : screen.children()) {
                if (child instanceof ColorSwatch swatch && swatch.row() == row && swatch.color() == color && swatch.visible) {
                    double cx = swatch.getX() + swatch.getWidth() / 2.0;
                    double cy = swatch.getY() + swatch.getHeight() / 2.0;
                    boolean handled = DevShots.clickAt(screen, cx, cy);
                    DevShots.LOG.info("[devshot] clicked swatch row {} colour {} at ({}, {}): handled={}", row,
                            ScreenLook.name(color), cx, cy, handled);
                    return;
                }
            }
            DevShots.LOG.warn("[devshot] no swatch row {} colour {}", row, color);
        });
    }
}
