package dev.kryptx.stockframe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Opens the StockFrame Guide: the built-in reader (GuideME does not exist for 1.20.1). */
public final class GuideBookClient {

    private GuideBookClient() {}

    public static void open(Player player) {
        Minecraft.getInstance().setScreen(new GuideBookScreen());
    }
}
