package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StockEntry;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: open the item-picking menu for the screen at {@code pos}. Carries what the linked storage holds
 * right now ({@code available}), the screen's current picks, its number style and its colours.
 */
public record OpenMonitorConfigPayload(
        BlockPos pos,
        boolean linked,
        BlockPos linkedPos,
        List<StockEntry> available,
        List<SelectedItem> selection,
        CountStyle style,
        ScreenLook look)
        implements CustomPacketPayload {

    /** Most storage rows sent to the menu. A big drawer wall rarely holds more distinct items than this. */
    public static final int MAX_AVAILABLE = 1024;

    public static final Type<OpenMonitorConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "open_monitor_config"));

    private static final StreamCodec<ByteBuf, List<StockEntry>> AVAILABLE_STREAM =
            StockEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AVAILABLE));

    // Written out by hand: seven fields, and 1.21.1's StreamCodec.composite stops at six.
    public static final StreamCodec<ByteBuf, OpenMonitorConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.pos());
                ByteBufCodecs.BOOL.encode(buf, payload.linked());
                BlockPos.STREAM_CODEC.encode(buf, payload.linkedPos());
                AVAILABLE_STREAM.encode(buf, payload.available());
                SelectedItem.LIST_STREAM_CODEC.encode(buf, payload.selection());
                Codecs.COUNT_STYLE_STREAM.encode(buf, payload.style());
                Codecs.SCREEN_LOOK_STREAM.encode(buf, payload.look());
            },
            buf -> new OpenMonitorConfigPayload(
                    BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    BlockPos.STREAM_CODEC.decode(buf),
                    AVAILABLE_STREAM.decode(buf),
                    SelectedItem.LIST_STREAM_CODEC.decode(buf),
                    Codecs.COUNT_STYLE_STREAM.decode(buf),
                    Codecs.SCREEN_LOOK_STREAM.decode(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
