package dev.kryptx.stockframe.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kryptx.stockframe.block.ScreenLook;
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

    /** A dye colour saved by its name ("light_blue"); "default" and unknown names read as default. */
    public static final Codec<Integer> DYE = Codec.STRING.xmap(ScreenLook::parse, ScreenLook::name);

    /** A screen's colours, e.g. {background: "black", text: "yellow"}; a missing colour reads as default. */
    public static final Codec<ScreenLook> SCREEN_LOOK = RecordCodecBuilder.create(instance -> instance.group(
                    DYE.optionalFieldOf("background", ScreenLook.DEFAULT).forGetter(ScreenLook::background),
                    DYE.optionalFieldOf("text", ScreenLook.DEFAULT).forGetter(ScreenLook::text),
                    // v0.0.28: absent in older saves = DEFAULT (the original slate / brass), so they load unchanged
                    DYE.optionalFieldOf("casing", ScreenLook.DEFAULT).forGetter(ScreenLook::casing),
                    DYE.optionalFieldOf("bezel", ScreenLook.DEFAULT).forGetter(ScreenLook::bezel))
            .apply(instance, ScreenLook::new));

    /** Out-of-range ids from a client become default in the record's constructor. */
    public static final StreamCodec<ByteBuf, ScreenLook> SCREEN_LOOK_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ScreenLook::background,
            ByteBufCodecs.VAR_INT, ScreenLook::text,
            ByteBufCodecs.VAR_INT, ScreenLook::casing,
            ByteBufCodecs.VAR_INT, ScreenLook::bezel,
            ScreenLook::new);

    private Codecs() {}
}
