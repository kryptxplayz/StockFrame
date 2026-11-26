package dev.kryptx.drawerscreen.network;

import dev.kryptx.drawerscreen.DrawerScreen;
import dev.kryptx.drawerscreen.storage.CountStyle;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import dev.kryptx.drawerscreen.storage.StockEntry;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server to client: open the item-picking menu for the screen at {@code pos}. Carries what the linked storage holds
 * right now ({@code available}), the screen's current picks and its number style.
 */
public record OpenMonitorConfigPayload(
        BlockPos pos,
        boolean linked,
        BlockPos linkedPos,
        List<StockEntry> available,
        List<SelectedItem> selection,
        CountStyle style)
        implements CustomPacketPayload {

    /** Most storage rows sent to the menu. A big drawer wall rarely holds more distinct items than this. */
    public static final int MAX_AVAILABLE = 1024;

    public static final Type<OpenMonitorConfigPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DrawerScreen.MODID, "open_monitor_config"));

    public static final StreamCodec<ByteBuf, OpenMonitorConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenMonitorConfigPayload::pos,
            ByteBufCodecs.BOOL, OpenMonitorConfigPayload::linked,
            BlockPos.STREAM_CODEC, OpenMonitorConfigPayload::linkedPos,
            StockEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AVAILABLE)), OpenMonitorConfigPayload::available,
            SelectedItem.LIST_STREAM_CODEC, OpenMonitorConfigPayload::selection,
            Codecs.COUNT_STYLE_STREAM, OpenMonitorConfigPayload::style,
            OpenMonitorConfigPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
