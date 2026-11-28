package dev.kryptx.stockframe.notes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kryptx.stockframe.network.Codecs;
import net.minecraft.network.FriendlyByteBuf;

/** Save and network codecs for {@link NoteContent} (kept apart so the content model stays pure Java). */
public final class NoteCodecs {

    private NoteCodecs() {}

    /** Note text size (Phase G3), saved by name; unknown names read as FIT. Declared first: CONTENT uses it. */
    public static final Codec<NoteSize> SIZE = Codec.STRING.xmap(NoteSize::parse, NoteSize::serializedName);

    /** Note text style (Phase G4), every part optional, so a plain note saves nothing extra. Declared before CONTENT. */
    public static final Codec<NoteStyle> STYLE = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.BOOL.optionalFieldOf("bold", false).forGetter(NoteStyle::bold),
                    Codec.BOOL.optionalFieldOf("underline", false).forGetter(NoteStyle::underline),
                    Codec.BOOL.optionalFieldOf("shadow", false).forGetter(NoteStyle::shadow),
                    Codec.STRING.xmap(NoteStyle.Typeface::parse, NoteStyle.Typeface::serializedName)
                            .optionalFieldOf("font", NoteStyle.Typeface.DEFAULT).forGetter(NoteStyle::typeface))
            .apply(instance, NoteStyle::new));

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

    /** Network form of a note (1.20.1 has no StreamCodec), in the same order and limits as the 1.21 codec. */
    public static void write(FriendlyByteBuf buf, NoteContent note) {
        buf.writeUtf(note.title(), NoteContent.MAX_TITLE_LENGTH * 4);
        buf.writeVarInt(note.titleColor());
        buf.writeBoolean(note.centered());
        buf.writeBoolean(note.checklist());
        Codecs.writeList(buf, note.lines(), (b, line) -> {
            b.writeBoolean(line.todo());
            b.writeBoolean(line.checked());
            b.writeVarInt(line.color());
            b.writeUtf(line.text(), NoteContent.MAX_LINE_LENGTH * 4);
        });
        buf.writeVarInt(note.size().ordinal());
        buf.writeBoolean(note.style().bold());
        buf.writeBoolean(note.style().underline());
        buf.writeBoolean(note.style().shadow());
        buf.writeVarInt(note.style().typeface().ordinal());
    }

    public static NoteContent read(FriendlyByteBuf buf) {
        String title = buf.readUtf(NoteContent.MAX_TITLE_LENGTH * 4);
        int titleColor = buf.readVarInt();
        boolean centered = buf.readBoolean();
        boolean checklist = buf.readBoolean();
        java.util.List<NoteContent.Line> lines = Codecs.readList(buf, NoteContent.MAX_LINES, b -> new NoteContent.Line(
                b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readUtf(NoteContent.MAX_LINE_LENGTH * 4)));
        NoteSize size = NoteSize.values()[Math.floorMod(buf.readVarInt(), NoteSize.values().length)];
        boolean bold = buf.readBoolean();
        boolean underline = buf.readBoolean();
        boolean shadow = buf.readBoolean();
        NoteStyle.Typeface typeface = NoteStyle.Typeface.values()[Math.floorMod(buf.readVarInt(), NoteStyle.Typeface.values().length)];
        return new NoteContent(title, titleColor, centered, checklist, lines, size, new NoteStyle(bold, underline, shadow, typeface));
    }
}
