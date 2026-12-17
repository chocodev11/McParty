package dev.epicc.resourcepack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FontImageServiceTest {

    @Test
    void spaceRawDecomposesPositiveNegativeAndZeroExactly() {
        assertEquals("", FontImageService.spaceRaw(0));
        assertEquals(-170, sumAdvance(FontImageService.spaceRaw(-170)));
        assertEquals(200, sumAdvance(FontImageService.spaceRaw(200)));
        assertEquals(-1, sumAdvance(FontImageService.spaceRaw(-1)));
        assertEquals(127, sumAdvance(FontImageService.spaceRaw(127)));
    }

    @Test
    void buildFontJsonEmitsReservedSpaceAdvancesAndEntries() {
        FontImageDefinition def = new FontImageDefinition("test", "gui/shop_bg.png", 0xE04A, 90, 13, -8, 0xE100);
        List<String> warnings = new ArrayList<>();
        String json = FontImageService.buildFontJson(
                List.of(def),
                Set.of("assets/mcparty/textures/gui/shop_bg.png"),
                warnings::add
        );
        assertTrue(warnings.isEmpty());
        assertTrue(json.contains("\\uF001"));
        assertTrue(json.contains("\\uF008"));
        assertTrue(json.contains("\\uF011"));
        assertTrue(json.contains("\\uF018"));
        assertTrue(json.contains("\"mcparty:gui/shop_bg.png\""));
        assertTrue(json.contains("\"\\uE100\": -8"));
    }

    @Test
    void bossbarFontLowersEveryImageAndReferencesTheLoweredText() {
        FontImageDefinition def = new FontImageDefinition("cap", "hud/bossbar_cap_l.png", 0xE040, 14, 10, 0, 0);
        String json = FontImageService.buildFontJson(List.of(def),
                Set.of("assets/mcparty/textures/hud/bossbar_cap_l.png"), null, FontImageService.BOSSBAR_DROP,
                "mcparty:bossbar_text");
        assertTrue(json.contains("\"ascent\": " + (10 - FontImageService.BOSSBAR_DROP) + ","));
        assertTrue(json.contains("\"id\": \"mcparty:bossbar_text\""));
    }

    @Test
    void bossbarTextFontLowersTheVanillaBitmapsAsFarAsTheImages() throws Exception {
        String json = Files.readString(Path.of("resourcepack/assets/mcparty/font/bossbar_text.json"));
        // Vanilla ascents: ascii and nonlatin_european 7, accented 10
        assertTrue(json.contains("\"ascent\": " + (7 - FontImageService.BOSSBAR_DROP) + ","));
        assertTrue(json.contains("\"ascent\": " + (10 - FontImageService.BOSSBAR_DROP) + ","));
    }

    @Test
    void fontImagesYmlHasUniqueNonReservedCodepointsAndExistingTextures() throws Exception {
        Path yamlPath = Path.of("src/main/resources/font-images.yml");
        assertTrue(Files.isRegularFile(yamlPath));
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                Files.newBufferedReader(yamlPath, StandardCharsets.UTF_8)
        );
        ConfigurationSection images = yaml.getConfigurationSection("images");
        assertNotNull(images);

        Set<Integer> seenCodepoints = new HashSet<>();
        for (String id : images.getKeys(false)) {
            ConfigurationSection entry = images.getConfigurationSection(id);
            assertNotNull(entry, id);
            String texture = entry.getString("texture", "");
            assertFalse(texture.isBlank(), id);
            Path texFile = Path.of("resourcepack/assets/mcparty/textures", texture);
            assertTrue(Files.isRegularFile(texFile), "Missing texture for " + id + ": " + texFile);

            int cp = Integer.parseInt(entry.getString("codepoint", "0"), 16);
            assertFalse(FontImageService.isReservedSpaceCodepoint(cp), "Reserved codepoint reused by " + id);
            assertTrue(seenCodepoints.add(cp), "Duplicate codepoint in font-images.yml for " + id);
        }
    }

    @Test
    void bundledImagesScaleByWholePixels() throws Exception {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                Files.newBufferedReader(Path.of("src/main/resources/font-images.yml"), StandardCharsets.UTF_8)
        );
        ConfigurationSection images = yaml.getConfigurationSection("images");
        assertNotNull(images);
        for (String id : images.getKeys(false)) {
            // The transition logo is a painted picture, not pixel art
            if (id.equals("logo")) {
                continue;
            }
            ConfigurationSection entry = images.getConfigurationSection(id);
            int height = ImageIO.read(Path.of("resourcepack/assets/mcparty/textures", entry.getString("texture"))
                    .toFile()).getHeight();
            int scale = entry.getInt("scale");
            assertTrue(scale % height == 0 || height % scale == 0,
                    id + ": scale " + scale + " smears a " + height + " px texture");
        }
    }

    @Test
    void advanceFollowsTheClientBitmapRule() {
        assertEquals(9, FontImageService.advance(8, 8, 8));
        assertEquals(15, FontImageService.advance(14, 14, 14));
        assertEquals(3, FontImageService.advance(2, 11, 11));
        assertEquals(7, FontImageService.advance(14, 14, 6));
    }

    @Test
    void shadowTagParsesToNoShadow() {
        Component parsed = MiniMessage.miniMessage().deserialize("<shadow:#00000000>x</shadow>");
        Component glyph = parsed.children().isEmpty() ? parsed : parsed.children().getFirst();
        assertNotNull(glyph.shadowColor());
        assertEquals(0, glyph.shadowColor().alpha());
    }

    private static int sumAdvance(String raw) {
        int sum = 0;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= 0xF001 && c <= 0xF008) {
                sum -= 1 << (c - 0xF001);
            } else if (c >= 0xF011 && c <= 0xF018) {
                sum += 1 << (c - 0xF011);
            }
        }
        return sum;
    }
}
