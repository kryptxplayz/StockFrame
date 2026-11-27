package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.notes.NoteStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

/**
 * A note's {@link NoteStyle} as Minecraft's text style: bold, underline and font (the shadow is drawn by the
 * renderer). The one place the font id type differs by version (26.1: {@code FontDescription}; 1.21.1: a
 * {@code ResourceLocation}).
 */
public final class NoteFonts {

    private NoteFonts() {}

    public static Style style(NoteStyle style) {
        Style text = Style.EMPTY.withBold(style.bold()).withUnderlined(style.underline());
        return switch (style.typeface()) {
            case DEFAULT -> text;
            case UNIFORM -> text.withFont(new FontDescription.Resource(Minecraft.UNIFORM_FONT));
        };
    }
}
