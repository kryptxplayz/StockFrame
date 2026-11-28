package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.network.OpenMonitorConfigPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * The client half of {@link ModNetwork} (Fabric 26.1.2): receives "open the item-picking menu", sends the client's
 * packets, and listens on the protocol channel {@link ModNetwork.Hello} so the server knows this client speaks the same
 * protocol.
 */
final class ClientNetwork {

    private ClientNetwork() {}

    static void init() {
        ModNetwork.setOpenConfigHandler(payload -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
        ModNetwork.setClientSender(ClientPlayNetworking::send);
        ClientPlayNetworking.registerGlobalReceiver(OpenMonitorConfigPayload.TYPE,
                (payload, context) -> context.client().execute(() -> ModNetwork.openConfigHandler().accept(payload)));
        // Never sent: registering it is what makes the client advertise the channel (see ModNetwork.register).
        ClientConfigurationNetworking.registerGlobalReceiver(ModNetwork.Hello.TYPE, (payload, context) -> {});
    }
}
