package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.network.OpenMonitorConfigPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * The client half of {@link ModNetwork} (Fabric 1.20.1): receives "open the item-picking menu", sends the client's
 * packets, and opens the protocol channel {@link ModNetwork#HELLO} so the server knows this client speaks the same
 * protocol.
 */
final class ClientNetwork {

    private ClientNetwork() {}

    static void init() {
        ModNetwork.setOpenConfigHandler(payload -> Minecraft.getInstance().setScreen(new MonitorConfigScreen(payload)));
        ModNetwork.setClientSender(message -> ClientPlayNetworking.send(ModNetwork.channel(message), ModNetwork.write(message)));
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.OPEN_CONFIG, (client, handler, buf, responseSender) -> {
            OpenMonitorConfigPayload payload = OpenMonitorConfigPayload.read(buf);
            client.execute(() -> ModNetwork.openConfigHandler().accept(payload));
        });
        // Never sent: registering it is what makes the client advertise the channel (see ModNetwork.register).
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.HELLO, (client, handler, buf, responseSender) -> {});
    }
}
