package dev.epicc.sound;

import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Plays the cues of {@code sounds.yml}. Every sound of the plugin goes through here, so the whole game shares one
 * palette and a server can retune any cue with {@code /partyadmin reload}.
 * <p>
 * Hearing rule: {@link #play(Player, Sfx)} is feedback for that player alone and follows them;
 * {@link #playAt(Location, Sfx)} is something that happens in the world, heard by everyone near it from where it
 * happened.
 */
public final class SoundService {

    private static final String FILE = "sounds.yml";

    private final JavaPlugin plugin;
    /** By {@link Sfx#ordinal()}: no lookup per play. */
    private SoundCue[] cues = new SoundCue[Sfx.values().length];
    /**
     * Where players looking through a camera rig listen from. A client hears from its camera, so a sound on their
     * body would fade with the distance to it.
     */
    private final Map<UUID, Vector> ears = new HashMap<>();

    public SoundService(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /** Reads {@code sounds.yml}; a key the server's file lacks falls back to the bundled cue. */
    public void reload() {
        File file = new File(plugin.getDataFolder(), FILE);
        if (!file.exists()) {
            plugin.saveResource(FILE, false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource(FILE)) {
            if (in != null) {
                yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Could not load " + FILE + " defaults: " + e.getMessage());
        }
        SoundCue[] loaded = new SoundCue[Sfx.values().length];
        for (Sfx sfx : Sfx.values()) {
            loaded[sfx.ordinal()] = load(yaml, sfx);
        }
        cues = loaded;
    }

    private SoundCue load(YamlConfiguration yaml, Sfx sfx) {
        Object raw = yaml.get(sfx.key());
        if (raw instanceof ConfigurationSection section) {
            raw = section.getValues(false);
        }
        try {
            return SoundCue.parse(raw);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning(FILE + " " + sfx.key() + ": " + e.getMessage() + "; the cue stays silent");
            return SoundCue.SILENT;
        }
    }

    /** The player's private sounds play at {@code x, y, z}, their camera, until {@link #hearFromSelf}. */
    public void hearFrom(UUID player, double x, double y, double z) {
        ears.put(player, new Vector(x, y, z));
    }

    public void hearFromSelf(UUID player) {
        ears.remove(player);
    }

    /** Only this player hears it. */
    public void play(Player player, Sfx sfx) {
        play(player, sfx, 1.0f);
    }

    /** @param pitchScale multiplies every layer's pitch, for ramps such as countdowns and streaks */
    public void play(Player player, Sfx sfx, float pitchScale) {
        emit(sfx, pitchScale, sound -> hear(player, sound));
    }

    /** Each of them hears it as their own. */
    public void play(Collection<? extends Player> players, Sfx sfx) {
        play(players, sfx, 1.0f);
    }

    public void play(Collection<? extends Player> players, Sfx sfx, float pitchScale) {
        List<? extends Player> audience = List.copyOf(players);
        emit(sfx, pitchScale, sound -> audience.forEach(player -> hear(player, sound)));
    }

    private void hear(Player player, Sound sound) {
        Vector ear = ears.get(player.getUniqueId());
        if (ear == null) {
            player.playSound(sound, Sound.Emitter.self());
        } else {
            player.playSound(sound, ear.getX(), ear.getY(), ear.getZ());
        }
    }

    /** Heard by everyone in range, from {@code at}; a volume above 1 widens the range. */
    public void playAt(Location at, Sfx sfx) {
        playAt(at, sfx, 1.0f);
    }

    public void playAt(Location at, Sfx sfx, float pitchScale) {
        World world = at.getWorld();
        double x = at.getX();
        double y = at.getY();
        double z = at.getZ();
        emit(sfx, pitchScale, sound -> world.playSound(sound, x, y, z));
    }

    /** One scheduled task per delayed layer, whatever the audience. */
    private void emit(Sfx sfx, float pitchScale, Consumer<Sound> out) {
        for (SoundCue.Layer layer : cues[sfx.ordinal()].layers()) {
            Sound sound = layer.sound(pitchScale, ThreadLocalRandom.current().nextFloat());
            if (layer.delay() == 0) {
                out.accept(sound);
            } else {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> out.accept(sound), layer.delay());
            }
        }
    }
}
