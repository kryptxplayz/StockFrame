package dev.kryptx.stockframe.platform.services;

import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** What the shared code needs from the mod loader. One implementation per loader (see {@code Services}). */
public interface PlatformHelper {

    /** True when the mod with this id is installed. */
    boolean isModLoaded(String modId);

    /** Client to server. */
    void sendToServer(CustomPacketPayload payload);

    /** Server to one player. */
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** A fluid's display name. */
    Component fluidName(Fluid fluid);

    /** Server config: how far a screen may be from its storage, in blocks. */
    int linkRange();

    /** Server config: how often a screen re-reads its storage, in ticks. */
    int refreshTicks();

    /** Server config: the largest screen, in blocks, in either direction. */
    int maxScreenSize();

    /** True if the block exposes the loader's standard item, fluid or energy storage. */
    boolean hasStandardStorage(Level level, BlockPos pos);

    /** The block's standard storage (items, fluids, energy) right now, or null if it has none. */
    StorageSnapshot readStandardStorage(Level level, BlockPos pos);

    /**
     * A new Monitor Linker item. It must act BEFORE the clicked block reacts, and each loader hooks that differently:
     * NeoForge's is a subclass overriding onItemUseFirst, Fabric calls the same code from UseBlockCallback.
     */
    LinkToolItem newLinkTool(Item.Properties properties);
}
