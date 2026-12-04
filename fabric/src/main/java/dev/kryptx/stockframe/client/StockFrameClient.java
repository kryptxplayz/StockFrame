package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;

/** Client entry point (Fabric 1.20.1): never loaded on a dedicated server. */
public final class StockFrameClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorRenderer::new);
        // Casing + bezel colours (v0.0.28).
        ColorProviderRegistry.BLOCK.register(ScreenTints::block, ScreenTints.blocks());
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> ScreenTints.item(tintIndex, false), ScreenTints.items(false));
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> ScreenTints.item(tintIndex, true), ScreenTints.items(true));
        ClientNetwork.init();   // the menu packet, sending, and the protocol hello
        // Clicks on note screens are decided here on the client (the layout needs the font).
        NoteInteractions.setClientHandler(new ClientNoteInteractions());
        // The StockFrame Guide book: the built-in reader (GuideME has no Fabric 1.20.1 release).
        dev.kryptx.stockframe.item.GuideBookItem.setClientOpener(GuideBookClient::open);
        // The Monitor Linker shows whether it holds a storage (v0.0.33): its model's override picks link_tool_linked
        // when this property is 1 (the stack holds the LinkedStorage tag).
        FabricModelPredicateProviderRegistry.register(ModRegistry.LINK_TOOL.get(),
                new ResourceLocation(StockFrame.MODID, "linked"),
                (stack, level, entity, seed) -> LinkToolItem.linked(stack) != null ? 1F : 0F);
    }
}
