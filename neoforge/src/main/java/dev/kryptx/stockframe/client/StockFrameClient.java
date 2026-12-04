package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.network.OpenMonitorConfigPayload;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client-only entry point: never loaded on a dedicated server. */
@Mod(value = StockFrame.MODID, dist = Dist.CLIENT)
public class StockFrameClient {

    public StockFrameClient(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(StockFrameClient::registerRenderers);
        modEventBus.addListener(StockFrameClient::registerPayloadHandlers);
        modEventBus.addListener(StockFrameClient::registerTints);
        // A "Config" button in the Mods list, generated from the config spec.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // Clicks on note screens are decided here on the client (the layout needs the font).
        NoteInteractions.setClientHandler(new ClientNoteInteractions());
        // The StockFrame Guide book: GuideME's guide when GuideME is installed, else the built-in reader.
        dev.kryptx.stockframe.item.GuideBookItem.setClientOpener(GuideBookClient::open);
        if (net.neoforged.fml.ModList.get().isLoaded("guideme")) {
            dev.kryptx.stockframe.StockFrame.LOGGER.info("GuideME found: the StockFrame Guide opens as a GuideME guide");
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
    }

    /** Casing + bezel colours (v0.0.28). */
    private static void registerTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(ScreenTints.sources(), ScreenTints.blocks());
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenMonitorConfigPayload.TYPE,
                (payload, context) -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
    }
}
