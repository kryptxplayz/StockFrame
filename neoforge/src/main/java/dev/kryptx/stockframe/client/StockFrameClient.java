package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.network.ModNetwork;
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

/** Client-only entry point: never loaded on a dedicated server. */
@Mod(value = StockFrame.MODID, dist = Dist.CLIENT)
public class StockFrameClient {

    public StockFrameClient(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(StockFrameClient::registerRenderers);
        modEventBus.addListener(StockFrameClient::registerBlockTints); // casing + bezel colours (v0.0.28)
        modEventBus.addListener(StockFrameClient::registerItemTints);
        modEventBus.addListener(StockFrameClient::setup);
        // The server's "open the item-picking menu" packet (registered in ModNetwork; 1.21.1 has no client-only event).
        ModNetwork.setOpenConfigHandler(payload -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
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

    /**
     * The Monitor Linker shows whether it holds a storage (v0.0.33): its model's override picks link_tool_linked when
     * this property is 1. 26.1 does the same with a has_component condition in items/link_tool.json.
     */
    private static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                ModRegistry.LINK_TOOL.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "linked"),
                (stack, level, entity, seed) -> stack.has(ModRegistry.LINKED_STORAGE.get()) ? 1F : 0F));
    }

    private static void registerBlockTints(RegisterColorHandlersEvent.Block event) {
        event.register(ScreenTints::block, ScreenTints.blocks());
    }

    private static void registerItemTints(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> ScreenTints.item(tintIndex, false), ScreenTints.items(false));
        event.register((stack, tintIndex) -> ScreenTints.item(tintIndex, true), ScreenTints.items(true));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
    }
}
