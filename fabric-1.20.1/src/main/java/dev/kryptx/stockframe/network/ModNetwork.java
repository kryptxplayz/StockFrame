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
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

/**
 * The mod's packets on Fabric 1.20.1's networking API: one channel per packet, each written field by field on a
 * {@link FriendlyByteBuf} (the same read/write methods as the Forge version). Client-side code (receiving the menu,
 * sending) lives in {@code client.ClientNetwork}, which plugs in through two hooks here, so a dedicated server never loads
 * it. Fabric has no channel versions: the client also opens the channel {@link #HELLO}, named after the protocol, and the
 * server turns away a joining player whose client did not, with a clear message instead of a failed packet.
 */
public final class ModNetwork {

    // 3: CHEMICAL appended to ResourceKind, 4: SOURCE (packets carry the ordinal), 5: screen colours in the menu packets.
    // 6: note colours in the note editor's packet, 7: note text size, 8: note text style. A mismatched client is refused.
    // 9: casing + bezel colours in the menu packets (v0.0.28). 10: the StockFrame creative tab, a new registry entry
    // (v0.0.30). Bump on ANY block-state, registry or recipe change
    // too (see CLAUDE.md): v0.0.25 added block states without a bump and a mismatched client got an opaque decode error.
    private static final String PROTOCOL_VERSION = "10";

    public static final ResourceLocation HELLO = id("protocol_" + PROTOCOL_VERSION);
    public static final ResourceLocation OPEN_CONFIG = id("open_monitor_config");
    public static final ResourceLocation SAVE_CONFIG = id("save_monitor_config");
    public static final ResourceLocation SAVE_NOTES = id("save_notes");
    public static final ResourceLocation TOGGLE_TODO = id("toggle_todo");

    /** Which channel each packet class travels on. */
    private static final Map<Class<?>, ResourceLocation> CHANNELS = Map.of(
            OpenMonitorConfigPayload.class, OPEN_CONFIG,
            SaveMonitorConfigPayload.class, SAVE_CONFIG,
            SaveNotesPayload.class, SAVE_NOTES,
            ToggleTodoPayload.class, TOGGLE_TODO);

    /** Opens the item-picking menu; set by the client entry point. Never called on a server. */
    private static volatile Consumer<OpenMonitorConfigPayload> openConfigHandler = payload -> {};
    /** Sends a packet to the server; set by the client entry point. */
    private static volatile Consumer<Object> clientSender = message -> {};

    private ModNetwork() {}

    private static ResourceLocation id(String path) {
        return new ResourceLocation(dev.kryptx.stockframe.StockFrame.MODID, path);
    }

    public static void setOpenConfigHandler(Consumer<OpenMonitorConfigPayload> handler) {
        openConfigHandler = handler;
    }

    public static Consumer<OpenMonitorConfigPayload> openConfigHandler() {
        return openConfigHandler;
    }

    public static void setClientSender(Consumer<Object> sender) {
        clientSender = sender;
    }

    /** The channel of a packet class (for the client's sender). */
    public static ResourceLocation channel(Object message) {
        return CHANNELS.get(message.getClass());
    }

    /** Writes any of the mod's packets. */
    public static FriendlyByteBuf write(Object message) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        if (message instanceof OpenMonitorConfigPayload payload) {
            payload.write(buf);
        } else if (message instanceof SaveMonitorConfigPayload payload) {
            payload.write(buf);
        } else if (message instanceof SaveNotesPayload payload) {
            payload.write(buf);
        } else if (message instanceof ToggleTodoPayload payload) {
            payload.write(buf);
        }
        return buf;
    }

    public static void register() {
        receive(SAVE_CONFIG, SaveMonitorConfigPayload::read, ModNetwork::onSave);
        receive(SAVE_NOTES, SaveNotesPayload::read, ModNetwork::onSaveNotes);
        receive(TOGGLE_TODO, ToggleTodoPayload::read, ModNetwork::onToggleTodo);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!ServerPlayNetworking.canSend(handler.player, HELLO)) {
                handler.disconnect(Component.translatable("message.stockframe.version_mismatch", PROTOCOL_VERSION));
            }
        });
    }

    /** Reads on the network thread, handles on the server thread (Forge's consumerMainThread). */
    private static <T> void receive(ResourceLocation channel, Function<FriendlyByteBuf, T> reader,
                                    java.util.function.BiConsumer<T, ServerPlayer> handler) {
        ServerPlayNetworking.registerGlobalReceiver(channel, (server, player, listener, buf, responseSender) -> {
            T payload = reader.apply(buf);
            server.execute(() -> handler.accept(payload, player));
        });
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        ServerPlayNetworking.send(player, channel(message), write(message));
    }

    public static void sendToServer(Object message) {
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
