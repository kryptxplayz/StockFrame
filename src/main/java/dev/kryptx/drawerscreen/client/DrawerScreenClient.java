package dev.kryptx.drawerscreen.client;

import dev.kryptx.drawerscreen.DrawerScreen;
import dev.kryptx.drawerscreen.ModRegistry;
import dev.kryptx.drawerscreen.network.OpenMonitorConfigPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client-only entry point: never loaded on a dedicated server. */
@Mod(value = DrawerScreen.MODID, dist = Dist.CLIENT)
public class DrawerScreenClient {

    public DrawerScreenClient(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(DrawerScreenClient::registerRenderers);
        modEventBus.addListener(DrawerScreenClient::registerPayloadHandlers);
        // A "Config" button in the Mods list, generated from the config spec.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenMonitorConfigPayload.TYPE,
                (payload, context) -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
    }
}
