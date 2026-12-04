package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.compat.guideme.GuideMeCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/**
 * Opens the StockFrame Guide: GuideME's guide when GuideME is installed and loaded it (on 1.20.1 GuideME 20.1.x, which
 * AE2 15 needs, so most AE2 packs have it), else the built-in reader.
 */
public final class GuideBookClient {

    private GuideBookClient() {}

    public static void open(Player player) {
        if (ModList.get().isLoaded("guideme") && GuideMeCompat.open(player)) {
            return; // GuideMeCompat is only reached (and so only loaded) when GuideME is installed
        }
        Minecraft.getInstance().setScreen(new GuideBookScreen());
    }
}
