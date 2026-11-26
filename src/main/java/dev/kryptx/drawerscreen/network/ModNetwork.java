package dev.kryptx.drawerscreen.network;

import dev.kryptx.drawerscreen.block.DisplayMonitorBlockEntity;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers the mod's two packets. The client-side handler for {@link OpenMonitorConfigPayload} is registered from the
 * client entry point, so a dedicated server never loads screen code.
 */
public final class ModNetwork {

    private static final String PROTOCOL_VERSION = "1";

    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(OpenMonitorConfigPayload.TYPE, OpenMonitorConfigPayload.STREAM_CODEC);
        registrar.playToServer(SaveMonitorConfigPayload.TYPE, SaveMonitorConfigPayload.STREAM_CODEC, ModNetwork::onSave);
    }

    /** Never trust the client: it must be close to a real monitor, and every pick is checked and trimmed. */
    private static void onSave(SaveMonitorConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.level().isLoaded(payload.pos()) || !player.isWithinBlockInteractionRange(payload.pos(), 4.0)) {
                return;
            }
            if (player.level().getBlockEntity(payload.pos()) instanceof DisplayMonitorBlockEntity monitor) {
                monitor.configureScreen(sanitize(payload.selection()), payload.style());
            }
        });
    }

    private static List<SelectedItem> sanitize(List<SelectedItem> picks) {
        List<SelectedItem> clean = new ArrayList<>();
        Set<Identifier> seen = new HashSet<>();
        for (SelectedItem pick : picks) {
            if (clean.size() >= SelectedItem.MAX_SELECTED) {
                break;
            }
            Identifier id = pick.item();
            if (!BuiltInRegistries.ITEM.containsKey(id) || BuiltInRegistries.ITEM.getValue(id) == Items.AIR || !seen.add(id)) {
                continue;
            }
            String label = pick.label().replace("§", "").strip();
            if (label.length() > SelectedItem.MAX_LABEL_LENGTH) {
                label = label.substring(0, SelectedItem.MAX_LABEL_LENGTH);
            }
            clean.add(new SelectedItem(id, label));
        }
        return clean;
    }
}
