package dev.kryptx.drawerscreen.client;

import dev.kryptx.drawerscreen.DrawerScreen;
import dev.kryptx.drawerscreen.ModRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only entry point: never loaded on a dedicated server. */
@Mod(value = DrawerScreen.MODID, dist = Dist.CLIENT)
public class DrawerScreenClient {

    public DrawerScreenClient(IEventBus modEventBus) {
        modEventBus.addListener(DrawerScreenClient::registerRenderers);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
    }
}
