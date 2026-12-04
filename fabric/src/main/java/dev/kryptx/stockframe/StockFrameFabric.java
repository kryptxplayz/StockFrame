package dev.kryptx.stockframe;

import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.storage.StorageReader;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Fabric entry point (both sides). The mod id and log are in {@link StockFrame}; client-only setup lives in
 * {@code client.StockFrameClient}.
 */
public class StockFrameFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ModRegistry.init(); // registers every block and item (Fabric registers at once, not deferred)
        ModNetwork.register();
        ServerLifecycleEvents.SERVER_STARTING.register(FabricConfig::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            StorageReader.clearShared();
            FabricConfig.reset();
        });
        ServerWorldEvents.UNLOAD.register((server, level) -> StorageReader.forgetLevel(level));
        // The Monitor Linker acts BEFORE the clicked block reacts (Forge's onItemUseFirst): a storage controller that
        // opens its own menu on right-click would otherwise swallow the click.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isSpectator() || !(stack.getItem() instanceof LinkToolItem tool)) {
                return InteractionResult.PASS;
            }
            return tool.useFirst(stack, new UseOnContext(player, hand, hit));
        });
        registerOptionalIntegrations();
    }

    /**
     * Network adapters for optional mods. Each compat class is only touched inside its isLoaded check, so the JVM never
     * loads a class that references a missing mod.
     */
    private static void registerOptionalIntegrations() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(dev.kryptx.stockframe.compat.ae2.Ae2Compat.MOD_ID)) {
            dev.kryptx.stockframe.compat.ae2.Ae2Compat.register();
        }
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(dev.kryptx.stockframe.compat.energy.TrEnergyCompat.MOD_ID)) {
            dev.kryptx.stockframe.compat.energy.TrEnergyCompat.register();
        }
    }
}
