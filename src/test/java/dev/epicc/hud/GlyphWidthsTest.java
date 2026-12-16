package dev.epicc.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.epicc.hud.GlyphWidths.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GlyphWidthsTest {

    private static final Path PACK = Path.of("resourcepack/assets/mcparty");
    private static GlyphWidths widths;

    @BeforeAll
    static void load() throws Exception {
        try (InputStream in = Files.newInputStream(Path.of("src/main/resources/glyph-widths.txt"))) {
            widths = GlyphWidths.load(in);
        }
    }

    @Test
    void defaultFontMatchesTheClient() {
        assertEquals(182, widths.width(Font.DEFAULT, "Chuẩn bị: 9s | 138 xu | Sẵn sàng 1/2"));
        assertEquals(61, widths.width(Font.DEFAULT, "Color Chaos"));
        assertEquals(73, widths.width(Font.DEFAULT, "King of the Hill"));
        assertEquals(94, widths.width(Font.DEFAULT, "Steve_1234567890"));
        assertEquals(24, widths.width(Font.DEFAULT, "3/54"));
        assertEquals(18, widths.width(Font.DEFAULT, "#12"));
        assertEquals(8, widths.width(Font.DEFAULT, "ư"));
        assertEquals(7, widths.width(Font.DEFAULT, "đ"));
        assertEquals(4, widths.width(Font.DEFAULT, " "));
        // Drawn by unifont, not by the bitmap font
        assertEquals(8, widths.width(Font.DEFAULT, "✦"));
    }

    @Test
    void smallFontLabels() {
        assertEquals(5, widths.width(Font.SMALL, "Ô"));
        assertEquals(20, widths.width(Font.SMALL, "HẠNG"));
        assertEquals(31, widths.width(Font.SMALL, "TÀI SẢN"));
        assertEquals(37, widths.width(Font.SMALL, "TRÒ CHƠI"));
        assertEquals(41, widths.width(Font.SMALL, "THỜI GIAN"));
        assertEquals(52, widths.width(Font.SMALL, "◆ MCPARTY ◆"));
        assertEquals(widths.width(Font.SMALL, "HẠNG"), widths.width(Font.SMALL, "hạng"));
    }

    @Test
    void missingGlyphsFallBackToDefaultThenUnknown() {
        assertEquals(widths.advance(Font.DEFAULT, '@'), widths.advance(Font.SMALL, '@'));
        assertEquals(GlyphWidths.UNKNOWN, widths.advance(Font.DEFAULT, 0xE000));
        assertEquals(-128, widths.advance(Font.SMALL, 0xF008));
    }

    @Test
    void tableMatchesTheBundledFontTextures() throws Exception {
        for (String name : new String[]{"small", "title"}) {
            Font font = name.equals("small") ? Font.SMALL : Font.TITLE;
            JsonObject json = JsonParser.parseString(
                    Files.readString(PACK.resolve("font/" + name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : json.getAsJsonArray("providers")) {
                JsonObject provider = element.getAsJsonObject();
                if (!provider.get("type").getAsString().equals("bitmap")) {
                    continue;
                }
                String file = provider.get("file").getAsString().substring("mcparty:".length());
                BufferedImage texture = ImageIO.read(PACK.resolve("textures/" + file).toFile());
                JsonArray rows = provider.getAsJsonArray("chars");
                int cellW = texture.getWidth() / rows.get(0).getAsString().codePointCount(0,
                        rows.get(0).getAsString().length());
                int cellH = texture.getHeight() / rows.size();
                float scale = (float) provider.get("height").getAsInt() / cellH;
                for (int r = 0; r < rows.size(); r++) {
                    int[] chars = rows.get(r).getAsString().codePoints().toArray();
                    for (int c = 0; c < chars.length; c++) {
                        if (chars[c] == 0 || chars[c] == ' ') {
                            continue;
                        }
                        int opaque = opaqueWidth(texture, c * cellW, r * cellH, cellW, cellH);
                        int expected = (int) (0.5F + opaque * scale) + 1;
                        assertEquals(expected, widths.advance(font, chars[c]),
                                name + " U+" + Integer.toHexString(chars[c]) + ": run tools/glyph_widths.py");
                    }
                }
            }
        }
    }

    private static int opaqueWidth(BufferedImage image, int left, int top, int w, int h) {
        for (int x = w - 1; x >= 0; x--) {
            for (int y = 0; y < h; y++) {
                if ((image.getRGB(left + x, top + y) >>> 24) != 0) {
                    return x + 1;
                }
            }
        }
        return 0;
    }
}
