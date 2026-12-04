package dev.kryptx.stockframe.platform.services;

import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** What the shared code needs from the mod loader. One implementation per loader (see {@code Services}). */
public interface PlatformHelper {

    /** True when the mod with this id is installed. */
    boolean isModLoaded(String modId);

    /** Client to server: one of StockFrame's messages (the network package; 1.20.1 has no payload type). */
    void sendToServer(Object message);

    /** Server to one player. */
    void sendToPlayer(ServerPlayer player, Object message);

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
     * The names in one of Mekanism 10.4's chemical registries ({@code gas}, {@code infuse_type}, {@code pigment},
     * {@code slurry}), found by name so no Mekanism class is needed; empty without Mekanism (always on Fabric).
     */
    Set<ResourceLocation> mekanismChemicals(String type);

    /**
     * A new Monitor Linker item. It must act BEFORE the clicked block reacts, and each loader hooks that differently:
     * Forge's is a subclass overriding onItemUseFirst, Fabric calls the same code from UseBlockCallback.
     */
    LinkToolItem newLinkTool(Item.Properties properties);
}
