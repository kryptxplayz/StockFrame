package dev.kryptx.drawerscreen.network;

import dev.kryptx.drawerscreen.DrawerScreen;
import dev.kryptx.drawerscreen.storage.CountStyle;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client to server: the player pressed Done in the item-picking menu. The server validates everything. */
public record SaveMonitorConfigPayload(BlockPos pos, List<SelectedItem> selection, CountStyle style)
        implements CustomPacketPayload {

    public static final Type<SaveMonitorConfigPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DrawerScreen.MODID, "save_monitor_config"));

    public static final StreamCodec<ByteBuf, SaveMonitorConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SaveMonitorConfigPayload::pos,
            SelectedItem.LIST_STREAM_CODEC, SaveMonitorConfigPayload::selection,
            Codecs.COUNT_STYLE_STREAM, SaveMonitorConfigPayload::style,
            SaveMonitorConfigPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
