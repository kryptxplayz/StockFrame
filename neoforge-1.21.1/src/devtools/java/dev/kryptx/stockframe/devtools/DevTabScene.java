package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.ModRegistry;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

/**
 * DEV ONLY. Scene {@code t1}: StockFrame's own creative tab (v0.0.30), identical in every version folder. Opens the
 * creative inventory on that tab (NeoForge turns to the page of tabs that holds it) and checks that the tab is listed,
 * is titled "StockFrame" and holds exactly the mod's six items in order, and that the vanilla tabs no longer carry them.
 * Logs "[devshot] t1 PASS ..." or "[devshot] t1 FAIL ..." (a FAIL fails check_all).
 *
 * <p>Also (1.0.1) checks the Monitor Linker's item tags as the running game sees them: it must be in all three wrench
 * tags every version ships, so wrench-aware mods (and TheVoos's multitool) treat it as a wrench. The log line lists
 * every tag the Linker has, so the Forge 1.20.1 run also shows the forge: wrench tags.
 */
final class DevTabScene {

    static final List<String> EXPECTED = List.of(
            "stockframe:display_monitor", "stockframe:flat_monitor", "stockframe:note_screen",
            "stockframe:flat_note_screen", "stockframe:link_tool", "stockframe:guide_book");

    static final List<String> LINKER_TAGS = List.of("c:tools/wrench", "c:wrenches", "c:tools/wrenches");

    private DevTabScene() {}

    static void plan(DevShots shots, BlockPos player) {
        shots.action(DevTabScene::open);
        shots.pause(20);
        shots.action(DevTabScene::check);
        shots.shot("t1-creative-tab");
        shots.closeScreen();
        shots.finish(player);
    }

    private static void open() {
        Minecraft mc = Minecraft.getInstance();
        try {
            // The screen opens on its static selectedTab, as it does for a player who last used that tab.
            Field selected = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
            selected.setAccessible(true);
            selected.set(null, ModRegistry.TAB.get());
        } catch (ReflectiveOperationException e) {
            DevShots.LOG.info("[devshot] t1 FAIL cannot pre-select the tab: {}", e.toString());
        }
        mc.setScreen(new CreativeModeInventoryScreen(
                mc.player, mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get()));
    }

    private static void check() {
        CreativeModeTab tab = ModRegistry.TAB.get();
        boolean listed = CreativeModeTabs.allTabs().contains(tab);
        boolean open = Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen;
        String title = tab.getDisplayName().getString();
        List<String> items = ids(tab);
        List<String> elsewhere = CreativeModeTabs.allTabs().stream()
                .filter(other -> other != tab && other.getType() == CreativeModeTab.Type.CATEGORY)
                .flatMap(other -> ids(other).stream().filter(EXPECTED::contains).map(id -> other.getDisplayName().getString() + ": " + id))
                .toList();
        boolean pass = listed && open && "StockFrame".equals(title) && items.equals(EXPECTED) && elsewhere.isEmpty();
        DevShots.LOG.info("[devshot] t1 {} listed={} open={} title='{}' items={} in other tabs={}",
                pass ? "PASS" : "FAIL", listed, open, title, items, elsewhere);

        ItemStack linker = tab.getDisplayItems().stream()
                .filter(stack -> "stockframe:link_tool".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))
                .findFirst().orElse(ItemStack.EMPTY);
        // Via the item's registry holder: 26.1 has no ItemStack.getTags(); holder tags exist on every version.
        List<String> tags = linker.getItem().builtInRegistryHolder().tags().map(tag -> tag.location().toString()).sorted().toList();
        boolean wrench = !linker.isEmpty() && tags.containsAll(LINKER_TAGS);
        DevShots.LOG.info("[devshot] t1 {} Monitor Linker wrench tags: has={}", wrench ? "PASS" : "FAIL", tags);
    }

    private static List<String> ids(CreativeModeTab tab) {
        return tab.getDisplayItems().stream().map(ItemStack::getItem).map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList();
    }
}
