package dev.epicc.sound;

import net.kyori.adventure.sound.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundCueTest {

    private static YamlConfiguration bundled() throws Exception {
        return YamlConfiguration.loadConfiguration(
                Files.newBufferedReader(Path.of("src/main/resources/sounds.yml"), StandardCharsets.UTF_8));
    }

    @Test
    void everyCueParsesFromTheBundledFile() throws Exception {
        YamlConfiguration yaml = bundled();
        for (Sfx sfx : Sfx.values()) {
            Object raw = yaml.get(sfx.key());
            if (raw instanceof ConfigurationSection section) {
                raw = section.getValues(false);
            }
            SoundCue cue = SoundCue.parse(raw);
            assertFalse(cue.layers().isEmpty(), sfx.key());
            // House rule: at most two layers start at once
            Map<Integer, Long> starts = cue.layers().stream()
                    .collect(Collectors.groupingBy(SoundCue.Layer::delay, Collectors.counting()));
            assertTrue(starts.values().stream().allMatch(count -> count <= 2), sfx.key());
        }
    }

    @Test
    void theFileHasNoCueWithoutAConstant() throws Exception {
        YamlConfiguration yaml = bundled();
        Set<String> keys = Arrays.stream(Sfx.values()).map(Sfx::key).collect(Collectors.toSet());
        for (String path : yaml.getKeys(true)) {
            Object value = yaml.get(path);
            boolean cue = value instanceof List<?>
                    || (value instanceof ConfigurationSection section && section.contains("sound", true));
            if (cue) {
                assertTrue(keys.contains(path), "no Sfx constant for " + path);
            }
        }
        assertEquals(Sfx.values().length, keys.size(), "two constants share a key");
    }

    @Test
    void parseReadsDefaultsAndRejectsBrokenLayers() {
        SoundCue cue = SoundCue.parse(Map.of("sound", "block.note_block.pling"));
        SoundCue.Layer layer = cue.layers().getFirst();
        assertEquals(Sound.Source.PLAYER, layer.source());
        assertEquals(1.0f, layer.volume());
        assertEquals(1.0f, layer.pitch());
        assertEquals(0, layer.delay());

        assertThrows(IllegalArgumentException.class, () -> SoundCue.parse(Map.of("volume", 1.0)));
        assertThrows(IllegalArgumentException.class, () -> SoundCue.parse(Map.of("sound", "Bad Key")));
        assertThrows(IllegalArgumentException.class,
                () -> SoundCue.parse(Map.of("sound", "ui.button.click", "source", "loud")));
        assertThrows(IllegalArgumentException.class,
                () -> SoundCue.parse(Map.of("sound", "ui.button.click", "pitch", 3.0)));
        assertThrows(IllegalArgumentException.class, () -> SoundCue.parse(List.of()));
        assertThrows(IllegalArgumentException.class, () -> SoundCue.parse("ui.button.click"));
    }

    @Test
    void pitchScaleAndSpreadStayWithinTheClientRange() {
        SoundCue.Layer layer = SoundCue.parse(Map.of("sound", "ui.button.click", "pitch", 1.5, "spread", 0.2))
                .layers().getFirst();
        assertEquals(1.3f, layer.sound(1.0f, 0.0f).pitch(), 1.0e-6);
        assertEquals(1.7f, layer.sound(1.0f, 1.0f).pitch(), 1.0e-6);
        assertEquals(2.0f, layer.sound(2.0f, 0.5f).pitch());
        assertEquals(0.75f, layer.sound(0.5f, 0.5f).pitch());
    }
}
