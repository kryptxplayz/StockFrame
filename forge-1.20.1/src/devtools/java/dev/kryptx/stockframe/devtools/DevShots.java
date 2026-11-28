package dev.kryptx.stockframe.devtools;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import dev.kryptx.stockframe.notes.NoteText;
import dev.kryptx.stockframe.notes.NoteInteractions;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.client.ClientNoteInteractions;
import dev.kryptx.stockframe.network.SaveMonitorConfigPayload;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import dev.kryptx.stockframe.network.ModNetwork;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.Logger;

/**
 * DEV ONLY (the {@code devtools} source set is never packed into the mod jar).
 *
 * <p>Started by {@code gradlew runDevshot}, which launches straight into the dev test world with
 * {@code -Dstockframe.devshot=<scene>}. It builds a test scene high above the player with commands, takes screenshots
 * into {@code run/screenshots/}, removes the scene again and closes the game. Without the system property it does
 * nothing at all, so it is inert in the normal {@code runClient}.
 */
@Mod.EventBusSubscriber(modid = StockFrame.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DevShots {

    static final Logger LOG = LogUtils.getLogger();
    private static final java.util.function.Consumer<Object> SEND = ModNetwork::sendToServer;

    /**
     * Forge 1.20.1 has no client-only {@code @Mod}: the devtools source set is part of the mod in dev, so this
     * annotated subscriber is found by Forge's scan and builds the harness while the mod is being constructed.
     */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    @SuppressWarnings("removal")
    public static void construct(net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent event) {
        new DevShots(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
    }

    private sealed interface Step permits Command, Action, Wait, Shot, Quit {}

    private record Command(String text) implements Step {}

    /** Arbitrary code on the client thread (e.g. send a packet, poke the open screen). */
    private record Action(Runnable run) implements Step {}

    private record Wait(int ticks) implements Step {}

    private record Shot(String name) implements Step {}

    private record Quit() implements Step {}

    private final String scene;
    private final Deque<Step> steps = new ArrayDeque<>();
    private int inWorldTicks;
    private int waitTicks;
    private boolean planned;
    private boolean silenced;
    private boolean worldRequested;

    /**
     * The 1.20.1 dev test world. A newer version's world cannot be opened by 1.20.1, so the harness
     * makes its own: superflat, creative, cheats on, peaceful, no mob spawning; then reopens it on every later run.
     */
    static final String TEST_WORLD = "Test World Mod Test";

    public DevShots(IEventBus modEventBus) {
        // The dev test block is always registered in dev runs (devtools never ships), so test worlds stay loadable.
        DevBlocks.register(modEventBus);
        this.scene = System.getProperty("stockframe.devshot");
        if (scene == null) {
            return;
        }
        LOG.info("[devshot] armed, scene '{}'", scene);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                tick();
            }
        });
    }

    /**
     * Dev runs are SILENT (Kryptx's ask, 2026-11-26: the title music and the first-launch narrator every run): master
     * volume and music 0, narrator off, the first-launch accessibility screen skipped. Saved to the run folder's
     * options.txt, so the next run starts silent before this code runs. Dev runs only: devtools never ships.
     */
    private static void silence(Minecraft mc) {
        mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
        mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(0.0);
        mc.options.narrator().set(net.minecraft.client.NarratorStatus.OFF);
        mc.options.onboardAccessibility = false;
        mc.options.save();
        LOG.info("[devshot] sound and narrator off (saved to options.txt)");
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!silenced) {
            silenced = true;
            silence(mc);
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.level == null) {
            // Wait for resource loading to finish, then open (or the first time, create) the test world.
            boolean atMenu = mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen;
            if (!worldRequested && mc.getOverlay() == null && atMenu) {
                worldRequested = true;
                openTestWorld(mc);
            }
            return;
        }
        if (mc.player == null || server == null) {
            return;
        }
        if (!planned) {
            if (++inWorldTicks < 60) {
                return; // let the world settle after loading
            }
            plan(mc.player.blockPosition());
            planned = true;
            mc.options.hideGui = true;
        }
        // Scenes are built 40 blocks up and the player is teleported next to them: keep them flying (creative) so they
        // never fall away from the scene. Set EVERY tick: the game turns flight off while the player stands on the
        // ground (as they do before the first teleport). A fall also takes the player out of reach of the server's
        // interaction checks (found on the first 1.21.1 run: the to-do click was silently refused).
        if (mc.player.getAbilities().mayfly && !mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities(); // tells the server
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        Step step = steps.poll();
        if (step == null) {
            return;
        }
        // Java 17 (1.20.1): no pattern matching in switch, so an instanceof chain.
        if (step instanceof Command command) {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (player != null) {
                server.execute(() -> server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command.text()));
            }
        } else if (step instanceof Action action) {
            action.run().run();
        } else if (step instanceof Wait wait) {
            waitTicks = wait.ticks();
        } else if (step instanceof Shot shot) {
            // The render target holds the last drawn frame; the HUD has been hidden since planning (F1 state is
            // not saved to options.txt, so this does not change the player's settings).
            LOG.info("[devshot] {}: player at {} yaw {} pitch {} flying={}", shot.name(), mc.player.position(),
                    mc.player.getYRot(), mc.player.getXRot(), mc.player.getAbilities().flying);
            Screenshot.grab(mc.gameDirectory, shot.name() + ".png", mc.getMainRenderTarget(),
                    message -> LOG.info("[devshot] {} -> {}", shot.name(), message.getString()));
            waitTicks = 10;
        } else if (step instanceof Quit) {
            LOG.info("[devshot] done, closing the client");
            mc.stop();
        }
    }

    private void plan(BlockPos player) {
        switch (scene) {
            case "m2" -> planM2(player);
            case "m3" -> planM3(player);
            case "m4" -> planM4(player);
            case "a" -> planPhaseA(player);
            case "d" -> planPhaseD(player);
            case "e" -> planPhaseE(player);
            case "g1" -> DevLookScene.plan(this, player);
            case "g2" -> DevLookScene.planNotes(this, player);
            case "g3" -> DevLookScene.planSizes(this, player);
            case "g4" -> DevLookScene.planStyles(this, player);
            case "h1" -> DevGuideScene.plan(this, player);
            case "i1" -> DevPlaceScene.plan(this, player);
            case "j1" -> DevFontScene.plan(this, player);
            case "j2" -> DevCentreScene.plan(this, player);
            case "k1" -> DevDyeScene.plan(this, player);
            case "p1" -> DevPerfScene.plan(this, player);
            case "v2" -> DevLinkerScene.plan(this, player);
            case "t1" -> DevTabScene.plan(this, player);
            case "g5" -> {
                if (ModList.get().isLoaded("gtceu")) {
                    DevGtScene.plan(this, player); // the only reference; DevGtScene holds every GregTech type
                } else {
                    LOG.warn("[devshot] scene 'g5' needs GregTech CEu, which is not loaded");
                }
            }
            case "f3" -> {
                if (ModList.get().isLoaded("mekanism")) {
                    DevMekanismScene.plan(this, player); // the only reference; DevMekanismScene holds every Mekanism type
                } else {
                    LOG.warn("[devshot] scene 'f3' needs Mekanism, which is not loaded");
                }
            }
            case "f4" -> {
                if (ModList.get().isLoaded("ars_nouveau")) {
                    DevArsScene.plan(this, player); // the only reference; DevArsScene holds every Ars type
                } else {
                    LOG.warn("[devshot] scene 'f4' needs Ars Nouveau, which is not loaded");
                }
            }
            case "b" -> {
                if (ModList.get().isLoaded("ae2")) {
                    DevAe2Scene.plan(this, player); // the only reference; DevAe2Scene holds every AE2 type
                } else {
                    LOG.warn("[devshot] scene 'b' needs AE2, which is not loaded");
                }
            }
            default -> LOG.warn("[devshot] unknown scene '{}', nothing to do", scene);
        }
    }

    /**
     * Phase D: flat panels on a wall, a floor and a ceiling, each merged from several blocks (so a wrong orientation
     * shows as seams, a misplaced face or mirrored text), plus a full monitor touching the wall panel (they must stay
     * separate screens). One screenshot per surface, taken from where a player would read it.
     */
    private void planPhaseD(BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos storage = new BlockPos(x - 2, y, z - 2);
        String flat = "stockframe:flat_monitor[orientation=";
        String link = link(storage);

        cmd("time set noon");
        cmd("weather clear");
        cmd("setblock " + at(storage) + " stockframe:dev_storage");
        // Wall: 3x2 panel facing south, and a full monitor touching its right edge (must NOT join it).
        cmd("fill " + x + " " + (y + 1) + " " + z + " " + (x + 2) + " " + (y + 2) + " " + z + " " + flat + "south_up]" + link);
        cmd("setblock " + (x + 3) + " " + (y + 1) + " " + z + " stockframe:display_monitor[facing=south]" + link);
        // Floor: 3x2 panel facing up, top pointing north (read standing south of it, looking down).
        cmd("fill " + (x + 6) + " " + y + " " + (z + 2) + " " + (x + 8) + " " + y + " " + (z + 3) + " " + flat + "up_north]" + link);
        // Ceiling: 3x2 panel facing down, top pointing south (read standing below it facing north, looking up).
        cmd("fill " + (x + 12) + " " + (y + 5) + " " + (z + 1) + " " + (x + 14) + " " + (y + 5) + " " + (z + 2) + " " + flat + "down_south]" + link);
        // Places to stand.
        cmd("setblock " + (x + 1) + " " + y + " " + (z + 5) + " minecraft:glass");
        cmd("setblock " + (x + 7) + " " + (y + 3) + " " + (z + 6) + " minecraft:glass");
        cmd("setblock " + (x + 13) + " " + y + " " + (z + 4) + " minecraft:glass");
        pause(10);
        configure(new BlockPos(x, y + 2, z), List.of(), CountStyle.EXACT);

        cmd("tp @s " + (x + 2) + ".0 " + (y + 1) + " " + (z + 5) + ".5 180 0");
        pause(60);
        shot("d-1-wall");
        cmd("tp @s " + (x + 7) + ".5 " + (y + 4) + " " + (z + 6) + ".5 180 55");
        pause(40);
        shot("d-2-floor");
        cmd("tp @s " + (x + 13) + ".5 " + (y + 1) + " " + (z + 4) + ".5 180 -60");
        pause(40);
        shot("d-3-ceiling");

        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 15) + " " + (y + 6) + " " + (z + 7) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        finish(player);
    }

    /**
     * Phase E: note screens. A 3x2 to-do board with a coloured title, a centred 2x1 sign, a flat 2x2 to-do panel and an
     * empty one. Then a real click on the first to-do of the board, built exactly like a player's: a hit point on that
     * row (on a NON-origin block of the screen), passed through the actual client click handler, the packet, the server
     * and the renderer. Then a sneak-click, which must open the editor.
     */
    private void planPhaseE(BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos board = new BlockPos(x, y + 1, z);
        BlockPos sign = new BlockPos(x + 4, y + 1, z);
        BlockPos panel = new BlockPos(x + 7, y + 1, z);
        String note = "stockframe:note_screen[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("setblock " + (x + 5) + " " + (y - 1) + " " + (z + 7) + " minecraft:glass");
        cmd("fill " + x + " " + y + " " + z + " " + (x + 2) + " " + (y + 1) + " " + z + " " + note);
        cmd("fill " + (x + 4) + " " + (y + 1) + " " + z + " " + (x + 5) + " " + (y + 1) + " " + z + " " + note);
        cmd("fill " + (x + 7) + " " + y + " " + z + " " + (x + 8) + " " + (y + 1) + " " + z + " stockframe:flat_note_screen[orientation=south_up]");
        cmd("setblock " + (x + 10) + " " + (y + 1) + " " + z + " " + note);
        pause(10);
        notes(board, NoteText.parse("# &6Oritech Room\n&a[ ] Restock fluxite\n[x] Fix the reactor\n[ ] &cCheck the pipes\nPlain note line", false, false));
        notes(sign, NoteText.parse("# &bWelcome\nKryptx's base\n&7Please wipe your feet", true, false));
        // Checklist mode: items typed WITHOUT markers must still render as to-dos.
        notes(panel, NoteText.parse("# Shopping\nGlass\nIron\n[x] Coal", false, true));

        cmd("tp @s " + (x + 5) + ".5 " + y + " " + (z + 7) + ".5 180 0");
        pause(50);
        shot("e-1-notes");

        // A real click on to-do line 0 ("Restock fluxite"): middle of that row, which lies on the board's MIDDLE block.
        steps.add(new Action(() -> clickNoteLine(board, 0, false)));
        pause(30);
        shot("e-2-ticked");

        steps.add(new Action(() -> clickNoteLine(board, 0, true)));
        pause(20);
        shot("e-3-editor");
        steps.add(new Action(() -> logEditor("editor opened")));

        // The to-do helpers, driven by REAL mouse clicks on the widgets and real typed characters.
        steps.add(new Action(() -> clickWidget("screen.stockframe.notes.checklist")));
        pause(3);
        steps.add(new Action(() -> logEditor("after Checklist on")));
        shot("e-4-checklist");
        steps.add(new Action(() -> clickWidget("screen.stockframe.notes.add_todo")));
        steps.add(new Action(() -> typeText("Sand")));
        pause(3);
        steps.add(new Action(() -> logEditor("after + Add to-do, typed Sand")));
        steps.add(new Action(() -> clickWidget("screen.stockframe.notes.clear_done")));
        pause(3);
        steps.add(new Action(() -> logEditor("after Clear done")));
        shot("e-5-edited");
        steps.add(new Action(() -> clickWidget("gui.done")));
        pause(30);
        shot("e-6-saved");
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        cmd("fill " + (x - 1) + " " + (y - 1) + " " + (z - 1) + " " + (x + 11) + " " + (y + 2) + " " + (z + 8) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        finish(player);
    }

    /** Writes note content directly on the server (the editor's network path is exercised by the Done button). */
    private void notes(BlockPos origin, NoteContent content) {
        onServer(level -> {
            if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(content);
            }
        });
    }

    /** Clicks content line {@code line} of the note screen whose top-left block is {@code origin}, like a player. */
    static void clickNoteLine(BlockPos origin, int line, boolean sneaking) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen)) {
            LOG.warn("[devshot] note screen not found at {}", origin);
            return;
        }
        var front = screen.frame().front();
        Vec3 point = ClientNoteInteractions.pointOfLine(screen, screen.getNotes(), line);
        // The block actually under the cursor: step a hair back into the screen from the face.
        BlockPos hitBlock = BlockPos.containing(point.subtract(Vec3.atLowerCornerOf(front.getNormal()).scale(0.01)));
        LOG.info("[devshot] clicking line {} at {} (block {}, origin {}), sneaking={}; client resolves line {}", line, point,
                hitBlock, origin, sneaking, ClientNoteInteractions.lineAt(screen, point, screen.getNotes()));
        NoteInteractions.client().use(hitBlock, new BlockHitResult(point, front, hitBlock, false), sneaking);
    }

    /** Left-clicks the centre of the open screen's widget labelled {@code key}, through the screen's own click handling. */
    private static void clickWidget(String key) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) {
            LOG.warn("[devshot] no screen open to click '{}'", key);
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget
                    && widget.getMessage().getContents() instanceof TranslatableContents label
                    && label.getKey().equals(key)) {
                double x = widget.getX() + widget.getWidth() / 2.0;
                double y = widget.getY() + widget.getHeight() / 2.0;
                boolean handled = screen.mouseClicked(x, y, 0);
                screen.mouseReleased(x, y, 0);
                LOG.info("[devshot] clicked '{}' at ({}, {}): handled={}", key, x, y, handled);
                return;
            }
        }
        LOG.warn("[devshot] no widget '{}' on {}", key, screen.getClass().getSimpleName());
    }

    /** Types into whatever the open screen has focused, one character event per code point, like a keyboard. */
    private static void typeText(String text) {
        Screen screen = Minecraft.getInstance().screen;
        text.chars().forEach(c -> screen.charTyped((char) c, 0));
    }

    private static void logEditor(String label) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) {
            LOG.info("[devshot] {}: no screen open", label);
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof MultiLineEditBox box) {
                LOG.info("[devshot] {}: editor focused={}, text=[{}]", label, screen.getFocused() == box,
                        box.getValue().replace("\n", " | "));
            }
        }
    }

    private static void openTestWorld(Minecraft mc) {
        mc.options.onboardAccessibility = false; // dev run folder only: skip the first-launch accessibility screen
        if (mc.getLevelSource().levelExists(TEST_WORLD)) {
            LOG.info("[devshot] opening '{}'", TEST_WORLD);
            mc.createWorldOpenFlows().loadLevel(mc.screen, TEST_WORLD);
            return;
        }
        LOG.info("[devshot] creating '{}' (superflat, creative, cheats)", TEST_WORLD);
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(
                TEST_WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(
                TEST_WORLD, settings, new WorldOptions(20261126L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    static String link(BlockPos pos) {
        return "{Linked:[I;" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "]}";
    }

    /** Runs code on the server thread against the overworld, in step order. */
    void onServer(java.util.function.Consumer<net.minecraft.server.level.ServerLevel> work) {
        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> work.accept(server.overworld()));
        }));
        steps.add(new Wait(2));
    }

    /**
     * Phase A: fluids and energy. The dev storage block exposes items, fluids and energy at once. A: auto mode (energy
     * first, lava summed across two tanks, iron across two slots). B: picks mixing all three kinds, with labels and a
     * fluid that is absent (0 mB). C: a vanilla lava cauldron (NeoForge's cauldron wrapper). Then the menu.
     */
    private void planPhaseA(BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        String storage = (x - 2) + " " + y + " " + (z - 2);
        String cauldron = (x + 11) + " " + y + " " + (z - 2);
        String storageLink = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        String cauldronLink = "{Linked:[I;" + (x + 11) + "," + y + "," + (z - 2) + "]}";
        String monitor = "stockframe:display_monitor[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        cmd("setblock " + storage + " stockframe:dev_storage");
        cmd("setblock " + cauldron + " minecraft:lava_cauldron");
        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + storageLink);              // A
        cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + storageLink);  // B
        cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z + " " + monitor + cauldronLink); // C
        steps.add(new Wait(10));
        BlockPos pickedOrigin = new BlockPos(x + 5, y + 2, z);
        configure(pickedOrigin, List.of(
                new SelectedItem(ResourceKind.ENERGY, new ResourceLocation(StockFrame.MODID, "energy"), "Battery"),
                new SelectedItem(ResourceKind.FLUID, id("lava"), ""),
                new SelectedItem(ResourceKind.FLUID, id("water"), "Coolant"),
                new SelectedItem(ResourceKind.ITEM, id("copper_ingot"), ""),
                new SelectedItem(ResourceKind.FLUID, new ResourceLocation("minecraft", "flowing_lava"), "Should be 0")),
                CountStyle.GROUPED);

        cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        steps.add(new Wait(60));
        steps.add(new Shot("a-1-screens"));

        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(pickedOrigin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("a-2-menu"));
        steps.add(new Action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                for (var child : screen.children()) {
                    if (child instanceof EditBox box) {
                        box.setValue("lava");
                        break;
                    }
                }
            }
        }));
        steps.add(new Wait(10));
        steps.add(new Shot("a-3-menu-search"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 12) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    /**
     * Milestone 4: polish. Auto mode with tied amounts (must sort by name), GROUPED and SHORT number styles, a tall
     * screen with two picks (must be vertically centred), day and night (the screen face must glow), the menu's
     * Numbers button, and a log check that both recipes loaded.
     */
    private void planM4(BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 2) + " " + y + " " + (z - 2);
        String link = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        String monitor = "stockframe:display_monitor[facing=south]" + link;

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 6) + " " + y + " " + (z + 10) + " " + (x + 8) + " " + y + " " + (z + 12) + " minecraft:glass");
        cmd("setblock " + chest + " minecraft:chest");
        int slot = 0;
        for (int i = 0; i < 19; i++) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:cobblestone 64"); // 1216
        }
        for (int i = 0; i < 3; i++) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:iron_ingot 64"); // 192
        }
        // Three items tied at 64: auto mode must list them alphabetically (Coal, Gold Ingot, Redstone Dust).
        for (String item : new String[] {"redstone", "gold_ingot", "coal"}) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:" + item + " 64");
        }
        cmd("item replace block " + chest + " container." + slot++ + " with minecraft:diamond 12");
        cmd("item replace block " + chest + " container." + slot++ + " with minecraft:glass 7");
        int usedSlots = slot;

        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor);             // A auto
        cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 7) + " " + (y + 2) + " " + z + " " + monitor);  // B grouped
        cmd("fill " + (x + 9) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 2) + " " + z + " " + monitor); // C short
        cmd("fill " + (x + 13) + " " + y + " " + z + " " + (x + 14) + " " + (y + 3) + " " + z + " " + monitor);      // D tall
        steps.add(new Wait(10));
        configure(new BlockPos(x + 5, y + 2, z), List.of(), CountStyle.GROUPED);
        configure(new BlockPos(x + 9, y + 2, z), List.of(), CountStyle.SHORT);
        configure(new BlockPos(x + 13, y + 3, z),
                List.of(new SelectedItem(id("diamond"), ""), new SelectedItem(id("glass"), "")), CountStyle.EXACT);

        cmd("tp @s " + (x + 7) + ".5 " + (y + 1) + " " + (z + 11) + ".5 180 0");
        steps.add(new Wait(60));
        steps.add(new Shot("m4-1-day"));
        cmd("time set midnight");
        steps.add(new Wait(40));
        steps.add(new Shot("m4-2-night"));

        BlockPos menuOrigin = new BlockPos(x, y + 2, z);
        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(menuOrigin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("m4-3-menu"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            for (String recipe : new String[] {"display_monitor", "link_tool"}) {
                boolean loaded = server.getRecipeManager().byKey(
                        new ResourceLocation(StockFrame.MODID, recipe)).isPresent();
                LOG.info("[devshot] recipe {} {}", recipe, loaded ? "LOADED" : "MISSING");
            }
        }));

        cmd("time set noon");
        for (int i = 0; i < usedSlots; i++) {
            cmd("item replace block " + chest + " container." + i + " with minecraft:air");
        }
        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 15) + " " + (y + 4) + " " + (z + 13) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    /** Sets a screen's picks and number style directly on the server (the network path was verified in m3). */
    void configure(BlockPos origin, List<SelectedItem> picks, CountStyle style) {
        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> {
                if (server.overworld().getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.configureScreen(picks, style);
                }
            });
        }));
        steps.add(new Wait(2));
    }

    /**
     * Milestone 3: picking items. Auto mode, then picks applied through the REAL network path (the same Save packet
     * the menu's Done button sends), the menu opened through the server's real open path, a search, then clearing.
     */
    private void planM3(BlockPos player) {
        int x = player.getX() - 4;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 2) + " " + y + " " + (z - 2);
        String link = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        BlockPos origin = new BlockPos(x, y + 2, z); // top-left as seen from the front (facing south: left = west)

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 1) + " " + (y - 1) + " " + (z + 4) + " " + (x + 3) + " " + (y - 1) + " " + (z + 6) + " minecraft:glass");
        cmd("setblock " + chest + " minecraft:chest");
        String[][] items = {
            {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"gold_ingot", "64"},
            {"copper_ingot", "40"}, {"redstone", "64"}, {"redstone", "64"}, {"diamond", "12"},
            {"coal", "64"}, {"oak_log", "30"}, {"cobblestone", "64"}, {"glass", "7"},
        };
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:" + items[slot][0] + " " + items[slot][1]);
        }
        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z
                + " stockframe:display_monitor[facing=south]" + link);
        cmd("tp @s " + (x + 2) + ".0 " + y + " " + (z + 5) + ".5 180 -6");
        steps.add(new Wait(60));
        steps.add(new Shot("m3-1-auto"));

        // Diamond first, iron relabelled, netherite (none in the chest -> must show 0), then redstone and coal.
        steps.add(new Action(() -> ModNetwork.sendToServer(new SaveMonitorConfigPayload(origin, List.of(
                new SelectedItem(id("diamond"), ""),
                new SelectedItem(id("iron_ingot"), "Iron (for plates)"),
                new SelectedItem(id("netherite_ingot"), ""),
                new SelectedItem(id("redstone"), ""),
                new SelectedItem(id("coal"), "")), CountStyle.EXACT, ScreenLook.DEFAULT_LOOK))));
        steps.add(new Wait(40));
        steps.add(new Shot("m3-2-picked"));

        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(origin) instanceof DisplayMonitorBlockEntity monitor) {
                    monitor.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("m3-3-menu"));
        steps.add(new Action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                for (var child : screen.children()) {
                    if (child instanceof EditBox box) {
                        box.setValue("ingot"); // the first EditBox is the search box
                        break;
                    }
                }
            }
        }));
        steps.add(new Wait(10));
        steps.add(new Shot("m3-4-menu-search"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        // Clear all picks: the screen must fall back to "everything, largest first".
        steps.add(new Action(() -> ModNetwork.sendToServer(new SaveMonitorConfigPayload(origin, List.of(), CountStyle.EXACT, ScreenLook.DEFAULT_LOOK))));
        steps.add(new Wait(40));
        steps.add(new Shot("m3-5-cleared"));

        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:air");
        }
        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 4) + " " + (y + 3) + " " + (z + 7) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    static ResourceLocation id(String path) {
        return new ResourceLocation(path);
    }

    /** Milestone 2: merging, splitting and rejoining walls of monitors. */
    private void planM2(BlockPos player) {
        // Everything is built 40 blocks above the player, monitors facing south, camera looking north at them.
        int x = player.getX() - 10;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 3) + " " + y + " " + (z - 3);
        String link = "{Linked:[I;" + (x - 3) + "," + y + "," + (z - 3) + "]}";
        String monitor = "stockframe:display_monitor[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 7) + " " + (y + 1) + " " + (z + 11) + " " + (x + 9) + " " + (y + 1) + " " + (z + 13) + " minecraft:glass");
        cmd("fill " + (x + 2) + " " + (y + 1) + " " + (z + 5) + " " + (x + 4) + " " + (y + 1) + " " + (z + 7) + " minecraft:glass");

        // Storage: the same item in several slots must be summed; long names must be shortened, not overflow.
        cmd("setblock " + chest + " minecraft:chest");
        String[][] items = {
            {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"gold_ingot", "64"},
            {"copper_ingot", "40"}, {"redstone", "64"}, {"redstone", "64"}, {"diamond", "12"},
            {"coal", "64"}, {"oak_log", "30"}, {"cobblestone", "64"}, {"cobblestone", "64"},
            {"cobblestone", "64"}, {"cobblestone", "64"}, {"glass", "7"}, {"quartz", "64"},
            {"lapis_lazuli", "33"}, {"emerald", "5"}, {"netherite_ingot", "1"}, {"enchanted_golden_apple", "2"},
            {"polished_blackstone_brick_stairs", "16"},
        };
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:" + items[slot][0] + " " + items[slot][1]);
        }

        // A: 7x5 wall. B: 1x1. C: 2x1. D: an L shape (3x1 on top of a 1x2). E: unlinked 2x2.
        cmd("fill " + x + " " + y + " " + z + " " + (x + 6) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("setblock " + (x + 8) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 8) + " " + (y + 2) + " " + z + " " + (x + 9) + " " + (y + 2) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 11) + " " + (y + 4) + " " + z + " " + (x + 13) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 11) + " " + (y + 2) + " " + z + " " + (x + 11) + " " + (y + 3) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 15) + " " + y + " " + z + " " + (x + 16) + " " + (y + 1) + " " + z + " " + monitor);

        String overview = "tp @s " + (x + 8) + ".5 " + (y + 2) + " " + (z + 12) + ".5 180 8";
        cmd(overview);
        steps.add(new Wait(100));
        steps.add(new Shot("m2-1-overview"));

        cmd("tp @s " + (x + 3) + ".5 " + (y + 2) + " " + (z + 6) + ".5 180 0");
        steps.add(new Wait(40));
        steps.add(new Shot("m2-2-wall-closeup"));

        // Break the middle of the 7x5 (it must split into rectangles), then put it back (it must rejoin, still linked).
        cmd("setblock " + (x + 3) + " " + (y + 2) + " " + z + " minecraft:air");
        cmd(overview);
        steps.add(new Wait(60));
        steps.add(new Shot("m2-3-split"));
        cmd("setblock " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor);
        steps.add(new Wait(60));
        steps.add(new Shot("m2-4-rejoined"));

        // Clean up: empty the chest first so nothing drops, then clear the whole scene.
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:air");
        }
        cmd("fill " + (x - 4) + " " + (y - 1) + " " + (z - 4) + " " + (x + 17) + " " + (y + 5) + " " + (z + 14) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    /** Opens the item-picking menu of the screen whose top-left block is {@code origin}, via the real server path. */
    void openMenu(BlockPos origin) {
        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.openConfig(serverPlayer);
                }
            });
        }));
    }

    /** Puts {@code text} in the open menu's search box (its first text box). */
    void searchMenu(String text) {
        steps.add(new Action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                for (var child : screen.children()) {
                    if (child instanceof EditBox box) {
                        box.setValue(text);
                        break;
                    }
                }
            }
        }));
    }

    /** A real click on the open screen's widget labelled {@code key}, in step order. */
    void click(String key) {
        steps.add(new Action(() -> clickWidget(key)));
    }

    void closeScreen() {
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));
    }

    /** Arbitrary client-thread code, in step order. */
    void action(Runnable run) {
        steps.add(new Action(run));
    }

    /** Sends a packet to the server exactly as the mod's own client code does, in step order. */
    void sendToServer(Object payload) {
        steps.add(new Action(() -> SEND.accept(payload)));
    }

    /** A real left click at ({@code x}, {@code y}) on {@code screen}, through its own click handling. */
    static boolean clickAt(Screen screen, double x, double y) {
        boolean handled = screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
        return handled;
    }

    /** True if the server loaded StockFrame recipe {@code name}. */
    static boolean recipeLoaded(String name) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        return server.getRecipeManager().byKey(new ResourceLocation(StockFrame.MODID, name)).isPresent();
    }

    void pause(int ticks) {
        steps.add(new Wait(ticks));
    }

    void shot(String name) {
        steps.add(new Shot(name));
    }

    /** Ends a scene: settle, close the game, log the plan size. */
    void finish(BlockPos player) {
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    void cmd(String text) {
        steps.add(new Command(text));
        steps.add(new Wait(2));
    }
}
