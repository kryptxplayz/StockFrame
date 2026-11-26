package dev.kryptx.drawerscreen.network;

import com.mojang.serialization.Codec;
import dev.kryptx.drawerscreen.storage.CountStyle;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Codecs for the pure-Java {@link CountStyle} (kept here so CountStyle itself stays free of Minecraft classes). */
public final class Codecs {

    /** Saved by name, so reordering the enum never scrambles saved screens; unknown names read as EXACT. */
    public static final Codec<CountStyle> COUNT_STYLE = Codec.STRING.xmap(CountStyle::parse, CountStyle::name);

    public static final StreamCodec<ByteBuf, CountStyle> COUNT_STYLE_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> CountStyle.values()[Math.floorMod(i, CountStyle.values().length)], CountStyle::ordinal);

    private Codecs() {}
}
