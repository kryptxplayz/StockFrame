package dev.kryptx.stockframe.network;

import com.mojang.serialization.Codec;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Codecs for the pure-Java enums (kept here so the enums themselves stay free of Minecraft classes). */
public final class Codecs {

    /** Saved by name, so reordering the enum never scrambles saved screens; unknown names read as EXACT. */
    public static final Codec<CountStyle> COUNT_STYLE = Codec.STRING.xmap(CountStyle::parse, CountStyle::name);

    public static final StreamCodec<ByteBuf, CountStyle> COUNT_STYLE_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> CountStyle.values()[Math.floorMod(i, CountStyle.values().length)], CountStyle::ordinal);

    /** Saved by name; unknown names read as ITEM. */
    public static final Codec<ResourceKind> RESOURCE_KIND = Codec.STRING.xmap(ResourceKind::parse, ResourceKind::name);

    public static final StreamCodec<ByteBuf, ResourceKind> RESOURCE_KIND_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> ResourceKind.values()[Math.floorMod(i, ResourceKind.values().length)], ResourceKind::ordinal);

    private Codecs() {}
}
