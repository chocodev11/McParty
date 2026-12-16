package dev.epicc.hud;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Glyph advances of the client fonts, as {@code tools/glyph_widths.py} measures them into
 * {@code glyph-widths.txt}: the vanilla default font and McParty's own small and title fonts.
 * A character the small or title font lacks falls back to the default font, as their JSON does.
 */
public final class GlyphWidths {

    public enum Font { DEFAULT, SMALL, TITLE }

    /** Advance of the client's missing-glyph box. */
    public static final int UNKNOWN = 9;

    private final Map<Font, Map<Integer, Integer>> advances;

    private GlyphWidths(Map<Font, Map<Integer, Integer>> advances) {
        this.advances = advances;
    }

    public static GlyphWidths load(InputStream in) throws IOException {
        Map<Font, Map<Integer, Integer>> advances = new EnumMap<>(Font.class);
        for (Font font : Font.values()) {
            advances.put(font, new HashMap<>());
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            Map<Integer, Integer> section = null;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("[")) {
                    section = switch (line) {
                        case "[default]" -> advances.get(Font.DEFAULT);
                        case "[mcparty:small]" -> advances.get(Font.SMALL);
                        case "[mcparty:title]" -> advances.get(Font.TITLE);
                        default -> null;
                    };
                    continue;
                }
                int equals = line.indexOf('=');
                if (section == null || equals < 0) {
                    continue;
                }
                section.put(Integer.parseInt(line, 0, equals, 16), Integer.parseInt(line.substring(equals + 1)));
            }
        }
        return new GlyphWidths(advances);
    }

    public int advance(Font font, int codePoint) {
        if (font != Font.DEFAULT) {
            Integer own = advances.get(font).get(codePoint);
            if (own != null) {
                return own;
            }
        }
        return advances.get(Font.DEFAULT).getOrDefault(codePoint, UNKNOWN);
    }

    public int width(Font font, CharSequence text) {
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = Character.codePointAt(text, i);
            width += advance(font, codePoint);
            i += Character.charCount(codePoint);
        }
        return width;
    }
}
