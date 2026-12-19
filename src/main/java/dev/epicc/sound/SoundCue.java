package dev.epicc.sound;

import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One cue of {@code sounds.yml}: layers that play together, the notes of a jingle spread out by their delay.
 * Bukkit-free, so the bundled file is checked by a unit test.
 */
public record SoundCue(List<Layer> layers) {

    public static final SoundCue SILENT = new SoundCue(List.of());

    /**
     * @param spread random pitch change either way on every play, so repeated sounds do not drone
     * @param delay  ticks after the cue starts
     */
    public record Layer(Key sound, Sound.Source source, float volume, float pitch, float spread, int delay) {

        /** This layer with its pitch scaled and shifted by {@code roll} in [0, 1) within its spread. */
        public Sound sound(float pitchScale, float roll) {
            float shifted = (pitch + (roll * 2.0f - 1.0f) * spread) * pitchScale;
            return Sound.sound(sound, source, volume, Math.clamp(shifted, 0.5f, 2.0f));
        }
    }

    /**
     * A map for one layer or a list of maps, as YAML gives them.
     *
     * @throws IllegalArgumentException with the reason, for anything else
     */
    public static SoundCue parse(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            return new SoundCue(List.of(layer(map)));
        }
        if (raw instanceof List<?> list && !list.isEmpty()) {
            List<Layer> layers = new ArrayList<>(list.size());
            for (Object entry : list) {
                if (!(entry instanceof Map<?, ?> map)) {
                    throw new IllegalArgumentException("every layer must be a map");
                }
                layers.add(layer(map));
            }
            return new SoundCue(List.copyOf(layers));
        }
        throw new IllegalArgumentException("expected a layer map or a list of them");
    }

    private static Layer layer(Map<?, ?> map) {
        Object sound = map.get("sound");
        if (!(sound instanceof String name)) {
            throw new IllegalArgumentException("missing sound");
        }
        Key key;
        try {
            key = Key.key(name);
        } catch (InvalidKeyException e) {
            throw new IllegalArgumentException("bad sound key '" + name + "'");
        }
        String sourceName = String.valueOf(map.containsKey("source") ? map.get("source") : "player");
        Sound.Source source = Sound.Source.NAMES.value(sourceName.toLowerCase(Locale.ROOT));
        if (source == null) {
            throw new IllegalArgumentException("unknown source '" + sourceName + "'");
        }
        float volume = number(map, "volume", 1.0f);
        float pitch = number(map, "pitch", 1.0f);
        if (volume <= 0.0f || pitch < 0.5f || pitch > 2.0f) {
            throw new IllegalArgumentException("volume must be above 0 and pitch within 0.5..2");
        }
        return new Layer(key, source, volume, pitch, Math.max(0.0f, number(map, "spread", 0.0f)),
                Math.max(0, (int) number(map, "delay", 0.0f)));
    }

    private static float number(Map<?, ?> map, String name, float fallback) {
        Object value = map.get(name);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(name + " must be a number");
        }
        return number.floatValue();
    }
}
