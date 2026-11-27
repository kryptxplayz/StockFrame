package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: the player pressed Done in the item-picking menu. The server validates everything. */
public record SaveMonitorConfigPayload(BlockPos pos, List<SelectedItem> selection, CountStyle style, ScreenLook look)
        implements CustomPacketPayload {

    public static final Type<SaveMonitorConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "save_monitor_config"));

    public static final StreamCodec<ByteBuf, SaveMonitorConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SaveMonitorConfigPayload::pos,
            SelectedItem.LIST_STREAM_CODEC, SaveMonitorConfigPayload::selection,
            Codecs.COUNT_STYLE_STREAM, SaveMonitorConfigPayload::style,
            Codecs.SCREEN_LOOK_STREAM, SaveMonitorConfigPayload::look,
            SaveMonitorConfigPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
