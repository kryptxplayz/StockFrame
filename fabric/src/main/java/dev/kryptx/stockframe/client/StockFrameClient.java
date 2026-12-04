package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Client entry point (Fabric 26.1.2): never loaded on a dedicated server. */
public final class StockFrameClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
        BlockColorRegistry.register(ScreenTints.sources(), ScreenTints.blocks()); // casing + bezel colours (v0.0.28)
        ClientNetwork.init();   // the menu packet, sending, and the protocol hello
        // Clicks on note screens are decided here on the client (the layout needs the font).
        NoteInteractions.setClientHandler(new ClientNoteInteractions());
        // The StockFrame Guide book: the built-in reader (GuideME has no Fabric release).
        dev.kryptx.stockframe.item.GuideBookItem.setClientOpener(GuideBookClient::open);
        // The Monitor Linker's linked look (v0.0.33) is data: a has_component condition in items/link_tool.json.
    }
}
