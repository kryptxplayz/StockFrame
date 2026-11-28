package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.client.GuideBookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.fml.ModList;

/**
 * DEV ONLY. Scene {@code h1}: the StockFrame Guide, identical in every version folder. The test player holds the book
 * and right-clicks it for real (the item's own use path). With GuideME loaded (it comes with AE2 in dev) that must open
 * GuideME's guide, then three pages are opened by id ({@link DevGuideMeScene}, the only GuideME reference). Without it
 * ({@code -PnoAe2}) the built-in reader must open: three pages, a scroll and a link. Logs whether the recipe loaded.
 */
final class DevGuideScene {

    static final String[] PAGES = {"display-monitor.md", "writing-notes.md", "what-screens-read.md", "monitor-linker.md"};

    private DevGuideScene() {}

    static void plan(DevShots shots, BlockPos player) {
        shots.cmd("item replace entity @s weapon.mainhand with stockframe:guide_book");
        shots.pause(10);
        shots.action(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
        shots.pause(30);
        shots.action(() -> DevShots.LOG.info("[devshot] guide book opened: {}", screenName()));
        shots.shot("h1-1-opened");
        if (ModList.get().isLoaded("guideme")) {
            DevGuideMeScene.pages(shots); // the only reference; DevGuideMeScene holds every GuideME type
        } else {
            shots.action(() -> {
                if (Minecraft.getInstance().screen instanceof GuideBookScreen reader) {
                    DevShots.LOG.info("[devshot] built-in reader pages: {}", reader.pageIds());
                }
            });
            for (String page : PAGES) {
                shots.action(() -> {
                    boolean shown = Minecraft.getInstance().screen instanceof GuideBookScreen reader && reader.showPage(page);
                    DevShots.LOG.info("[devshot] reader page {}: shown={}", page, shown);
                });
                shots.pause(10);
                shots.shot("h1-reader-" + page.replace(".md", ""));
            }
            shots.action(() -> {
                if (Minecraft.getInstance().screen instanceof GuideBookScreen reader) {
                    reader.showPage("writing-notes.md");
                    reader.scrollBy(160);
                }
            });
            shots.pause(10);
            shots.shot("h1-reader-scrolled");
            shots.action(() -> {
                if (Minecraft.getInstance().screen instanceof GuideBookScreen reader) {
                    reader.showPage("index.md");
                }
            });
            shots.pause(10);
            shots.shot("h1-reader-index");
        }
        shots.action(() -> DevShots.LOG.info("[devshot] guide_book recipe {}", DevShots.recipeLoaded("guide_book") ? "LOADED" : "MISSING"));
        shots.closeScreen();
        shots.cmd("item replace entity @s weapon.mainhand with minecraft:air");
        shots.finish(player);
    }

    private static String screenName() {
        Screen screen = Minecraft.getInstance().screen;
        return screen == null ? "none" : screen.getClass().getName();
    }
}
