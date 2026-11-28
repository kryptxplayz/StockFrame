package dev.kryptx.stockframe.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Opens the StockFrame Guide: the built-in reader (GuideME has no Fabric release). */
public final class GuideBookClient {

    private GuideBookClient() {}

    public static void open(Player player) {
        Minecraft.getInstance().setScreen(new GuideBookScreen());
    }
}
