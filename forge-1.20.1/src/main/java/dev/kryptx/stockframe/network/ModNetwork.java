package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * The mod's packets on a Forge {@link SimpleChannel} (1.20.1 has no payload registrar). The client-side handler of
 * {@link OpenMonitorConfigPayload} goes through a hook the client entry point fills in: a dedicated server never loads
 * screen code. A client whose protocol differs is refused when it joins.
 */
public final class ModNetwork {

    // 3: CHEMICAL appended to ResourceKind, 4: SOURCE (packets carry the ordinal), 5: screen colours in the menu packets.
    // 6: note colours in the note editor's packet, 7: note text size, 8: note text style. A mismatched client is refused.
    // 9: casing + bezel colours in the menu packets (v0.0.28). 10: the StockFrame creative tab, a new registry entry
    // (v0.0.30). Bump on ANY block-state, registry or recipe change
    // too (see CLAUDE.md): v0.0.25 added block states without a bump and a mismatched client got an opaque decode error.
    private static final String PROTOCOL_VERSION = "10";

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(dev.kryptx.stockframe.StockFrame.MODID, "main"),
            () -> PROTOCOL_VERSION, PROTOCOL_VERSION::equals, PROTOCOL_VERSION::equals);

    /** Opens the item-picking menu; set by the client entry point (StockFrameClient). Never called on a server. */
    private static volatile Consumer<OpenMonitorConfigPayload> openConfigHandler = payload -> {};

    private ModNetwork() {}

    public static void setOpenConfigHandler(Consumer<OpenMonitorConfigPayload> handler) {
        openConfigHandler = handler;
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(OpenMonitorConfigPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenMonitorConfigPayload::write).decoder(OpenMonitorConfigPayload::read)
                .consumerMainThread((payload, context) -> openConfigHandler.accept(payload)).add();
        CHANNEL.messageBuilder(SaveMonitorConfigPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SaveMonitorConfigPayload::write).decoder(SaveMonitorConfigPayload::read)
                .consumerMainThread((payload, context) -> onSave(payload, context.get().getSender())).add();
        CHANNEL.messageBuilder(SaveNotesPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SaveNotesPayload::write).decoder(SaveNotesPayload::read)
                .consumerMainThread((payload, context) -> onSaveNotes(payload, context.get().getSender())).add();
        CHANNEL.messageBuilder(ToggleTodoPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleTodoPayload::write).decoder(ToggleTodoPayload::read)
                .consumerMainThread((payload, context) -> onToggleTodo(payload, context.get().getSender())).add();
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    /** Never trust the client: it must be close to a real monitor, and every pick is checked and trimmed. */
    private static void onSave(SaveMonitorConfigPayload payload, ServerPlayer player) {
        if (player == null || !inReach(player, payload.pos())) {
            return;
        }
        if (player.level().getBlockEntity(payload.pos()) instanceof DisplayMonitorBlockEntity monitor) {
            monitor.configureScreen(sanitize(payload.selection()), payload.style(), payload.look());
        }
    }

    /**
     * Loaded and within reach. 1.20.1 has no canInteractWithBlock(pos, 4.0) (1.20.5): its block reach is 4.5 + the 4
     * blocks of slack the newer versions give, so a menu opened at arm's length can still be saved.
     */
    private static boolean inReach(ServerPlayer player, net.minecraft.core.BlockPos pos) {
        return player.level().isLoaded(pos)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 8.5 * 8.5;
    }

    /** Note editor Done: anyone may edit a note screen (co-op), but they must be close to a real one. */
    private static void onSaveNotes(SaveNotesPayload payload, ServerPlayer player) {
        DisplayMonitorBlockEntity screen = noteScreenInReach(player, payload.pos());
        if (screen != null) {
            screen.configureNotes(payload.content().sanitized(), payload.look());
        }
    }

    /** A click on a to-do line: the client picked the line (it knows the layout); the server only flips it. */
    private static void onToggleTodo(ToggleTodoPayload payload, ServerPlayer player) {
        DisplayMonitorBlockEntity screen = noteScreenInReach(player, payload.pos());
        if (screen != null) {
            screen.toggleTodo(payload.line());
        }
    }

    private static DisplayMonitorBlockEntity noteScreenInReach(ServerPlayer player, net.minecraft.core.BlockPos pos) {
        if (player == null || !inReach(player, pos)) {
            return null;
        }
        return player.level().getBlockEntity(pos) instanceof DisplayMonitorBlockEntity screen && screen.isNoteScreen() ? screen : null;
    }

    private static List<SelectedItem> sanitize(List<SelectedItem> picks) {
        List<SelectedItem> clean = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (SelectedItem pick : picks) {
            if (clean.size() >= SelectedItem.MAX_SELECTED) {
                break;
            }
            ResourceLocation id = pick.item();
            if (!exists(pick.kind(), id) || !seen.add(pick.kind() + "|" + id)) {
                continue;
            }
            String label = pick.label().replace("§", "").strip();
            if (label.length() > SelectedItem.MAX_LABEL_LENGTH) {
                label = label.substring(0, SelectedItem.MAX_LABEL_LENGTH);
            }
            clean.add(new SelectedItem(pick.kind(), id, label));
        }
        return clean;
    }

    /** A pick must name a real item, a real fluid, or energy. */
    private static boolean exists(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> BuiltInRegistries.ITEM.containsKey(id) && BuiltInRegistries.ITEM.get(id) != Items.AIR;
            case FLUID -> BuiltInRegistries.FLUID.containsKey(id) && BuiltInRegistries.FLUID.get(id) != Fluids.EMPTY;
            case ENERGY -> StorageReader.ENERGY_ID.equals(id);
            case CHEMICAL -> StorageReader.isChemical(id);
            case SOURCE -> StorageReader.SOURCE_ID.equals(id);
            case EU -> StorageReader.EU_ID.equals(id);
        };
    }
}
