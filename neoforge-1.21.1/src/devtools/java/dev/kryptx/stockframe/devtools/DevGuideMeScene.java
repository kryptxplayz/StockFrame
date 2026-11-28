package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.compat.guideme.GuideMeCompat;
import guideme.Guides;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.internal.screen.GuideNavBar;
import guideme.internal.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import net.minecraft.resources.ResourceLocation;

/**
 * DEV ONLY. The GuideME half of scene {@code h1}: the only devtools class that names GuideME's types (it is reached only
 * when GuideME is loaded). Logs that GuideME loaded the guide, then opens three pages by id, a screenshot each, with
 * GuideME's page list (the sidebar) hovered open: Kryptx wants it text-only, so the shots must show it.
 */
final class DevGuideMeScene {

    private DevGuideMeScene() {}

    static void pages(DevShots shots) {
        shots.action(() -> DevShots.LOG.info("[devshot] GuideME has the StockFrame guide: {}", Guides.getById(GuideMeCompat.GUIDE) != null));
        for (String page : DevGuideScene.PAGES) {
            shots.action(() -> GuidesCommon.openGuide(Minecraft.getInstance().player, GuideMeCompat.GUIDE,
                    PageAnchor.page(ResourceLocation.fromNamespaceAndPath("stockframe", page))));
            shots.action(DevGuideMeScene::hoverSidebar);
            shots.pause(20); // the list slides open
            shots.shot("h1-guideme-" + page.replace(".md", ""));
        }
    }

    /**
     * Moves the mouse onto GuideME's page list at the screen's left edge, as a player does: GuideME slides the list open
     * over the page with its own dark background (the shots must show the list: Kryptx wants it text-only). Pinning it
     * from code (setPinned) skipped GuideME's re-layout and drew the background-less pinned list ON the page, and
     * running that private re-layout by hand collapsed it again (Kryptx saw the overlap in a check run, 2026-11-27).
     */
    private static void hoverSidebar() {
        var window = Minecraft.getInstance().getWindow();
        GLFW.glfwSetCursorPos(window.getWindow(), 4, window.getScreenHeight() / 2.0);
        boolean found = Minecraft.getInstance().screen instanceof GuideScreen guide
                && guide.children().stream().anyMatch(child -> child instanceof GuideNavBar);
        DevShots.LOG.info("[devshot] GuideME page list hovered open: {}", found);
    }
}
