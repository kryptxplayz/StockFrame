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
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers the mod's packets. 1.21.1 takes the client-side handler of {@link OpenMonitorConfigPayload} here, at
 * registration, so it goes through a hook the client entry point fills in: a dedicated server never loads screen code.
 */
public final class ModNetwork {

    // 3: CHEMICAL appended to ResourceKind, 4: SOURCE (packets carry the ordinal), 5: screen colours in the menu packets.
    // 6: note colours in the note editor's packet, 7: note text size, 8: note text style. A mismatched client is refused.
    // 9: casing + bezel colours in the menu packets (v0.0.28). 10: the StockFrame creative tab, a new registry entry
    // (v0.0.30). Bump on ANY block-state, registry or recipe change
    // too (see CLAUDE.md): v0.0.25 added block states without a bump and a mismatched client got an opaque decode error.
    private static final String PROTOCOL_VERSION = "10";

    /** Opens the item-picking menu; set by the client entry point (StockFrameClient). Never called on a server. */
    private static volatile Consumer<OpenMonitorConfigPayload> openConfigHandler = payload -> {};

    private ModNetwork() {}

    public static void setOpenConfigHandler(Consumer<OpenMonitorConfigPayload> handler) {
        openConfigHandler = handler;
    }

    private static void onOpenConfig(OpenMonitorConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> openConfigHandler.accept(payload));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(OpenMonitorConfigPayload.TYPE, OpenMonitorConfigPayload.STREAM_CODEC, ModNetwork::onOpenConfig);
        registrar.playToServer(SaveMonitorConfigPayload.TYPE, SaveMonitorConfigPayload.STREAM_CODEC, ModNetwork::onSave);
        registrar.playToServer(SaveNotesPayload.TYPE, SaveNotesPayload.STREAM_CODEC, ModNetwork::onSaveNotes);
        registrar.playToServer(ToggleTodoPayload.TYPE, ToggleTodoPayload.STREAM_CODEC, ModNetwork::onToggleTodo);
    }

    /** Never trust the client: it must be close to a real monitor, and every pick is checked and trimmed. */
    private static void onSave(SaveMonitorConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.level().isLoaded(payload.pos()) || !player.canInteractWithBlock(payload.pos(), 4.0)) {
                return;
            }
            if (player.level().getBlockEntity(payload.pos()) instanceof DisplayMonitorBlockEntity monitor) {
                monitor.configureScreen(sanitize(payload.selection()), payload.style(), payload.look());
            }
        });
    }

    /** Note editor Done: anyone may edit a note screen (co-op), but they must be close to a real one. */
    private static void onSaveNotes(SaveNotesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DisplayMonitorBlockEntity screen = noteScreenInReach(context, payload.pos());
            if (screen != null) {
                screen.configureNotes(payload.content().sanitized(), payload.look());
            }
        });
    }

    /** A click on a to-do line: the client picked the line (it knows the layout); the server only flips it. */
    private static void onToggleTodo(ToggleTodoPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            DisplayMonitorBlockEntity screen = noteScreenInReach(context, payload.pos());
            if (screen != null) {
                screen.toggleTodo(payload.line());
            }
        });
    }

    private static DisplayMonitorBlockEntity noteScreenInReach(IPayloadContext context, net.minecraft.core.BlockPos pos) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return null;
        }
        if (!player.level().isLoaded(pos) || !player.canInteractWithBlock(pos, 4.0)) {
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
            case EU -> false; // GregTech energy exists only on Forge 1.20.1
        };
    }
}
