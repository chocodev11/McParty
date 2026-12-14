package dev.epicc.resourcepack;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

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
