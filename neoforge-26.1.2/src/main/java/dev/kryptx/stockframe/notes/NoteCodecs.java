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

    /** Note text style (Phase G4), every part optional, so a plain note saves nothing extra. Declared before CONTENT. */
    public static final Codec<NoteStyle> STYLE = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.BOOL.optionalFieldOf("bold", false).forGetter(NoteStyle::bold),
                    Codec.BOOL.optionalFieldOf("underline", false).forGetter(NoteStyle::underline),
                    Codec.BOOL.optionalFieldOf("shadow", false).forGetter(NoteStyle::shadow),
                    Codec.STRING.xmap(NoteStyle.Typeface::parse, NoteStyle.Typeface::serializedName)
                            .optionalFieldOf("font", NoteStyle.Typeface.DEFAULT).forGetter(NoteStyle::typeface))
            .apply(instance, NoteStyle::new));

    private static final StreamCodec<ByteBuf, NoteStyle> STYLE_STREAM = StreamCodec.composite(
            ByteBufCodecs.BOOL, NoteStyle::bold,
            ByteBufCodecs.BOOL, NoteStyle::underline,
            ByteBufCodecs.BOOL, NoteStyle::shadow,
            ByteBufCodecs.VAR_INT.map(i -> NoteStyle.Typeface.values()[Math.floorMod(i, NoteStyle.Typeface.values().length)],
                    NoteStyle.Typeface::ordinal), NoteStyle::typeface,
            NoteStyle::new);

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
                    SIZE.optionalFieldOf("size", NoteSize.FIT).forGetter(NoteContent::size),
                    STYLE.optionalFieldOf("style", NoteStyle.PLAIN).forGetter(NoteContent::style))
            .apply(instance, NoteContent::new));

    private static final StreamCodec<ByteBuf, NoteContent.Line> LINE_STREAM = StreamCodec.composite(
            ByteBufCodecs.BOOL, NoteContent.Line::todo,
            ByteBufCodecs.BOOL, NoteContent.Line::checked,
            ByteBufCodecs.VAR_INT, NoteContent.Line::color,
            ByteBufCodecs.stringUtf8(NoteContent.MAX_LINE_LENGTH * 4), NoteContent.Line::text,
            NoteContent.Line::new);

    private static final StreamCodec<ByteBuf, String> TITLE_STREAM = ByteBufCodecs.stringUtf8(NoteContent.MAX_TITLE_LENGTH * 4);

    private static final StreamCodec<ByteBuf, java.util.List<NoteContent.Line>> LINES_STREAM =
            LINE_STREAM.apply(ByteBufCodecs.list(NoteContent.MAX_LINES));

    // Written out by hand: seven fields, and 1.21.1's StreamCodec.composite stops at six.
    public static final StreamCodec<ByteBuf, NoteContent> CONTENT_STREAM = StreamCodec.of(
            (buf, note) -> {
                TITLE_STREAM.encode(buf, note.title());
                ByteBufCodecs.VAR_INT.encode(buf, note.titleColor());
                ByteBufCodecs.BOOL.encode(buf, note.centered());
                ByteBufCodecs.BOOL.encode(buf, note.checklist());
                LINES_STREAM.encode(buf, note.lines());
                SIZE_STREAM.encode(buf, note.size());
                STYLE_STREAM.encode(buf, note.style());
            },
            buf -> new NoteContent( // arguments are read left to right, in the order written above
                    TITLE_STREAM.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    LINES_STREAM.decode(buf),
                    SIZE_STREAM.decode(buf),
                    STYLE_STREAM.decode(buf)));
}
