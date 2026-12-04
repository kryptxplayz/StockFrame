package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.minecraft.client.Minecraft;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

/** Client-only setup: called from StockFrameForge through DistExecutor, so a dedicated server never loads this class. */
public final class StockFrameClient {

    private StockFrameClient() {}

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(StockFrameClient::registerRenderers);
        modEventBus.addListener(StockFrameClient::registerBlockTints); // casing + bezel colours (v0.0.28)
        modEventBus.addListener(StockFrameClient::registerItemTints);
        modEventBus.addListener(StockFrameClient::setup);
        // The server's "open the item-picking menu" packet (registered in ModNetwork).
        ModNetwork.setOpenConfigHandler(payload -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
        // Clicks on note screens are decided here on the client (the layout needs the font).
        NoteInteractions.setClientHandler(new ClientNoteInteractions());
        // The StockFrame Guide book: GuideME's guide when GuideME is installed, else the built-in reader.
        dev.kryptx.stockframe.item.GuideBookItem.setClientOpener(GuideBookClient::open);
        if (net.minecraftforge.fml.ModList.get().isLoaded("guideme")) {
            StockFrame.LOGGER.info("GuideME found: the StockFrame Guide opens as a GuideME guide");
        }
    }

    /**
     * The Monitor Linker shows whether it holds a storage (v0.0.33): its model's override picks link_tool_linked when
     * this property is 1 (the stack holds the LinkedStorage tag).
     */
    private static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                ModRegistry.LINK_TOOL.get(),
                new net.minecraft.resources.ResourceLocation(StockFrame.MODID, "linked"),
                (stack, level, entity, seed) -> dev.kryptx.stockframe.item.LinkToolItem.linked(stack) != null ? 1F : 0F));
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
