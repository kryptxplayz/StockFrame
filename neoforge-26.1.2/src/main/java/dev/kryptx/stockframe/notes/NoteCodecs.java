package dev.kryptx.stockframe.notes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Save and network codecs for {@link NoteContent} (kept apart so the content model stays pure Java). */
public final class NoteCodecs {

    private NoteCodecs() {}

    /** Note text size (Phase G3), saved by name; unknown names read as FIT. Declared first: CONTENT uses it. */
    public static final Codec<NoteSize> SIZE = Codec.STRING.xmap(NoteSize::parse, NoteSize::serializedName);

    private static final StreamCodec<ByteBuf, NoteSize> SIZE_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> NoteSize.values()[Math.floorMod(i, NoteSize.values().length)], NoteSize::ordinal);

    public static final Codec<NoteContent.Line> LINE = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.BOOL.optionalFieldOf("todo", false).forGetter(NoteContent.Line::todo),
                    Codec.BOOL.optionalFieldOf("checked", false).forGetter(NoteContent.Line::checked),
                    Codec.INT.optionalFieldOf("color", NoteContent.DEFAULT_COLOR).forGetter(NoteContent.Line::color),
                    Codec.STRING.optionalFieldOf("text", "").forGetter(NoteContent.Line::text))
            .apply(instance, NoteContent.Line::new));

    public static final Codec<NoteContent> CONTENT = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.STRING.optionalFieldOf("title", "").forGetter(NoteContent::title),
                    Codec.INT.optionalFieldOf("title_color", NoteContent.DEFAULT_COLOR).forGetter(NoteContent::titleColor),
                    Codec.BOOL.optionalFieldOf("centered", false).forGetter(NoteContent::centered),
                    Codec.BOOL.optionalFieldOf("checklist", false).forGetter(NoteContent::checklist),
                    LINE.listOf().optionalFieldOf("lines", java.util.List.of()).forGetter(NoteContent::lines),
                    SIZE.optionalFieldOf("size", NoteSize.FIT).forGetter(NoteContent::size))
            .apply(instance, NoteContent::new));

    private static final StreamCodec<ByteBuf, NoteContent.Line> LINE_STREAM = StreamCodec.composite(
            ByteBufCodecs.BOOL, NoteContent.Line::todo,
            ByteBufCodecs.BOOL, NoteContent.Line::checked,
            ByteBufCodecs.VAR_INT, NoteContent.Line::color,
            ByteBufCodecs.stringUtf8(NoteContent.MAX_LINE_LENGTH * 4), NoteContent.Line::text,
            NoteContent.Line::new);

    public static final StreamCodec<ByteBuf, NoteContent> CONTENT_STREAM = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(NoteContent.MAX_TITLE_LENGTH * 4), NoteContent::title,
            ByteBufCodecs.VAR_INT, NoteContent::titleColor,
            ByteBufCodecs.BOOL, NoteContent::centered,
            ByteBufCodecs.BOOL, NoteContent::checklist,
            LINE_STREAM.apply(ByteBufCodecs.list(NoteContent.MAX_LINES)), NoteContent::lines,
            SIZE_STREAM, NoteContent::size,
            NoteContent::new);
}
