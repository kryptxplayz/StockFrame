package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.compat.guideme.GuideMeCompat;
import guideme.Guides;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.internal.screen.GuideNavBar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/**
 * DEV ONLY. The GuideME half of scene {@code h1}: the only devtools class that names GuideME's types (it is reached only
 * when GuideME is loaded). Logs that GuideME loaded the guide, then opens three pages by id, a screenshot each, with
 * GuideME's page list (the sidebar) pinned open: Kryptx wants it text-only, so the shots must show it.
 */
final class DevGuideMeScene {

    private DevGuideMeScene() {}

    static void pages(DevShots shots) {
        shots.action(() -> DevShots.LOG.info("[devshot] GuideME has the StockFrame guide: {}", Guides.getById(GuideMeCompat.GUIDE) != null));
        for (String page : DevGuideScene.PAGES) {
            shots.action(() -> GuidesCommon.openGuide(Minecraft.getInstance().player, GuideMeCompat.GUIDE,
                    PageAnchor.page(ResourceLocation.fromNamespaceAndPath("stockframe", page))));
            shots.action(DevGuideMeScene::pinSidebar);
            shots.pause(20);
            shots.shot("h1-guideme-" + page.replace(".md", ""));
        }
    }

    /** Pins GuideME's sidebar open (it starts collapsed to a small arrow), and logs whether it was found. */
    private static void pinSidebar() {
        int pinned = 0;
        if (Minecraft.getInstance().screen instanceof Screen screen) {
            for (var child : screen.children()) {
                if (child instanceof GuideNavBar bar) {
                    bar.setPinned(true);
                    pinned++;
                }
            }
        }
        DevShots.LOG.info("[devshot] GuideME sidebars pinned open: {}", pinned);
    }
}
