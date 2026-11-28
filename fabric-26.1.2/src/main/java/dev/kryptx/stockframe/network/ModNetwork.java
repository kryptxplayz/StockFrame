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
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The mod's packets on Fabric 26.1.2's networking API: the same payload records and stream codecs as NeoForge 26.1.2,
 * registered with Fabric's payload registry. Client-side code (receiving the menu, sending) lives in
 * {@code client.ClientNetwork}, which plugs in through two hooks here, so a dedicated server never loads it. Fabric has
 * no channel versions: the client also listens on {@link Hello}, a configuration-phase channel named after the protocol,
 * and the server turns away a joining client that does not (before it enters the world) with a clear message instead of
 * a failed packet.
 */
public final class ModNetwork {

    // 3: CHEMICAL appended to ResourceKind, 4: SOURCE (packets carry the ordinal), 5: screen colours in the menu packets.
    // 6: note colours in the note editor's packet, 7: note text size, 8: note text style. A mismatched client is refused.
    // 9: casing + bezel colours in the menu packets (v0.0.28). 10: the StockFrame creative tab, a new registry entry
    // (v0.0.30). Bump on ANY block-state, registry or recipe change
    // too (see CLAUDE.md): v0.0.25 added block states without a bump and a mismatched client got an opaque decode error.
    private static final String PROTOCOL_VERSION = "10";

    /** Never sent: a client that listens on it speaks this protocol version (see {@link #register}). */
    public record Hello() implements CustomPacketPayload {
        public static final Type<Hello> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(dev.kryptx.stockframe.StockFrame.MODID, "protocol_" + PROTOCOL_VERSION));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Hello> STREAM_CODEC = StreamCodec.unit(new Hello());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Opens the item-picking menu; set by the client entry point. Never called on a server. */
    private static volatile Consumer<OpenMonitorConfigPayload> openConfigHandler = payload -> {};
    /** Sends a packet to the server; set by the client entry point. */
    private static volatile Consumer<CustomPacketPayload> clientSender = message -> {};

    private ModNetwork() {}

    public static void setOpenConfigHandler(Consumer<OpenMonitorConfigPayload> handler) {
        openConfigHandler = handler;
    }

    public static Consumer<OpenMonitorConfigPayload> openConfigHandler() {
        return openConfigHandler;
    }

    public static void setClientSender(Consumer<CustomPacketPayload> sender) {
        clientSender = sender;
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(OpenMonitorConfigPayload.TYPE, OpenMonitorConfigPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SaveMonitorConfigPayload.TYPE, SaveMonitorConfigPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SaveNotesPayload.TYPE, SaveNotesPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleTodoPayload.TYPE, ToggleTodoPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundConfiguration().register(Hello.TYPE, Hello.STREAM_CODEC);
        // execute: on the server thread (it runs at once when the handler is already there).
        ServerPlayNetworking.registerGlobalReceiver(SaveMonitorConfigPayload.TYPE,
                (payload, context) -> context.server().execute(() -> onSave(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(SaveNotesPayload.TYPE,
                (payload, context) -> context.server().execute(() -> onSaveNotes(payload, context.player())));
        ServerPlayNetworking.registerGlobalReceiver(ToggleTodoPayload.TYPE,
                (payload, context) -> context.server().execute(() -> onToggleTodo(payload, context.player())));
        ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (!ServerConfigurationNetworking.canSend(handler, Hello.TYPE)) {
                handler.disconnect(Component.translatable("message.stockframe.version_mismatch", PROTOCOL_VERSION));
            }
        });
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload message) {
        ServerPlayNetworking.send(player, message);
    }

    public static void sendToServer(CustomPacketPayload message) {
        clientSender.accept(message);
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

    /** Loaded and within reach (the player's block reach plus 4 blocks of slack, as on NeoForge). */
    private static boolean inReach(ServerPlayer player, net.minecraft.core.BlockPos pos) {
        return player.level().isLoaded(pos) && player.isWithinBlockInteractionRange(pos, 4.0);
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
            Identifier id = pick.item();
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
    private static boolean exists(ResourceKind kind, Identifier id) {
        return switch (kind) {
            case ITEM -> BuiltInRegistries.ITEM.containsKey(id) && BuiltInRegistries.ITEM.getValue(id) != Items.AIR;
            case FLUID -> BuiltInRegistries.FLUID.containsKey(id) && BuiltInRegistries.FLUID.getValue(id) != Fluids.EMPTY;
            case ENERGY -> StorageReader.ENERGY_ID.equals(id);
            case CHEMICAL -> StorageReader.isChemical(id);
            case SOURCE -> StorageReader.SOURCE_ID.equals(id);
            case EU -> false; // GregTech energy exists only on Forge 1.20.1
        };
    }
}
