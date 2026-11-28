package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.minecraft.client.Minecraft;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** Client-only setup: called from StockFrame through DistExecutor, so a dedicated server never loads this class. */
public final class StockFrameClient {

    private StockFrameClient() {}

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(StockFrameClient::registerRenderers);
        modEventBus.addListener(ScreenTints::registerBlocks); // casing + bezel colours (v0.0.28)
        modEventBus.addListener(ScreenTints::registerItems);
        modEventBus.addListener(StockFrameClient::setup);
        // The server's "open the item-picking menu" packet (registered in ModNetwork).
        ModNetwork.setOpenConfigHandler(payload -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
        // Clicks on note screens are decided here on the client (the layout needs the font).
        NoteInteractions.setClientHandler(new ClientNoteInteractions());
        // The StockFrame Guide book: the built-in reader (GuideME does not exist for 1.20.1).
        dev.kryptx.stockframe.item.GuideBookItem.setClientOpener(GuideBookClient::open);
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

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
    }
}
