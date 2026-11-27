package dev.kryptx.stockframe.compat.guideme;

import dev.kryptx.stockframe.StockFrame;
import guideme.Guides;
import guideme.GuidesCommon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The ONLY class that names GuideME's types (GuideME is optional): it opens StockFrame's GuideME guide. The guide itself
 * is data-driven ({@code assets/stockframe/guideme_guides/stockframe_guide.json}), so GuideME finds it with no code;
 * the pages are {@code assets/stockframe/guides/stockframe/stockframe_guide/*.md} (GuideME's folder for
 * a guide is {@code guides/<namespace>/<path>}). Reached only behind {@code ModList.isLoaded("guideme")}.
 */
public final class GuideMeCompat {

    public static final ResourceLocation GUIDE = ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "stockframe_guide");

    private GuideMeCompat() {}

    /** Opens the guide; false if GuideME did not load it (the book then opens the built-in reader instead). */
    public static boolean open(Player player) {
        if (Guides.getById(GUIDE) == null) {
            return false;
        }
        GuidesCommon.openGuide(player, GUIDE);
        return true;
    }
}
