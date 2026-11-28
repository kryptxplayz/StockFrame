package dev.kryptx.stockframe.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Save codecs for the pure-Java enums, and their network form. 1.20.1 has no StreamCodec (added in 1.20.5): packets are
 * written field by field on a {@link FriendlyByteBuf}, in the same order and widths as the 1.21 versions.
 */
public final class Codecs {

    /** Saved by name, so reordering the enum never scrambles saved screens; unknown names read as EXACT. */
    public static final Codec<CountStyle> COUNT_STYLE = Codec.STRING.xmap(CountStyle::parse, CountStyle::name);

    /** Saved by name; unknown names read as ITEM. */
    public static final Codec<ResourceKind> RESOURCE_KIND = Codec.STRING.xmap(ResourceKind::parse, ResourceKind::name);

    /** A dye colour saved by its name ("light_blue"); "default" and unknown names read as default. */
    public static final Codec<Integer> DYE = Codec.STRING.xmap(ScreenLook::parse, ScreenLook::name);

    /** A screen's colours, e.g. {background: "black", text: "yellow"}; a missing colour reads as default. */
    public static final Codec<ScreenLook> SCREEN_LOOK = RecordCodecBuilder.create(instance -> instance.group(
                    DYE.optionalFieldOf("background", ScreenLook.DEFAULT).forGetter(ScreenLook::background),
                    DYE.optionalFieldOf("text", ScreenLook.DEFAULT).forGetter(ScreenLook::text),
                    DYE.optionalFieldOf("casing", ScreenLook.DEFAULT).forGetter(ScreenLook::casing),
                    DYE.optionalFieldOf("bezel", ScreenLook.DEFAULT).forGetter(ScreenLook::bezel))
            .apply(instance, ScreenLook::new));

    private Codecs() {}

    public static void writeCountStyle(FriendlyByteBuf buf, CountStyle style) {
        buf.writeVarInt(style.ordinal());
    }

    public static CountStyle readCountStyle(FriendlyByteBuf buf) {
        return CountStyle.values()[Math.floorMod(buf.readVarInt(), CountStyle.values().length)];
    }

    public static void writeKind(FriendlyByteBuf buf, ResourceKind kind) {
        buf.writeVarInt(kind.ordinal());
    }

    public static ResourceKind readKind(FriendlyByteBuf buf) {
        return ResourceKind.values()[Math.floorMod(buf.readVarInt(), ResourceKind.values().length)];
    }

    /** Out-of-range ids from a client become default in the record's constructor. */
    public static void writeLook(FriendlyByteBuf buf, ScreenLook look) {
        buf.writeVarInt(look.background());
        buf.writeVarInt(look.text());
        buf.writeVarInt(look.casing());
        buf.writeVarInt(look.bezel());
    }

    public static ScreenLook readLook(FriendlyByteBuf buf) {
        return new ScreenLook(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    /** A list written as a size and its elements; reading refuses more than {@code max} (like 1.21's list codec). */
    public static <T> void writeList(FriendlyByteBuf buf, List<T> list, BiConsumer<FriendlyByteBuf, T> writer) {
        buf.writeVarInt(list.size());
        for (T element : list) {
            writer.accept(buf, element);
        }
    }

    public static <T> List<T> readList(FriendlyByteBuf buf, int max, Function<FriendlyByteBuf, T> reader) {
        int size = buf.readVarInt();
        if (size < 0 || size > max) {
            throw new DecoderException(size + " elements exceeds the limit of " + max);
        }
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(reader.apply(buf));
        }
        return list;
    }
}
