package dev.epicc.config;

import dev.epicc.resourcepack.FontImageService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads {@code messages.yml} and builds Adventure components via MiniMessage.
 * Placeholders: {@code <name>} in YAML, passed as {@code ph("name", value)}.
 * Insert the configured prefix with {@code {prefix}} in the template string.
 */
public final class MessageService {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final FontImageService fontImages;
    private FileConfiguration yaml;
    private String prefixRaw = "";

    public MessageService(JavaPlugin plugin, FontImageService fontImages) {
        this.plugin = plugin;
        this.fontImages = fontImages;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        yaml = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8)
                );
                yaml.setDefaults(defaults);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Could not load messages.yml defaults: " + e.getMessage());
        }
        prefixRaw = yaml.getString("prefix", "<gray>[</gray><gold>McParty</gold><gray>]</gray> ");
        if (prefixRaw == null) {
            prefixRaw = "";
        }
    }

    public Component get(String path) {
        return get(path, TagResolver.empty());
    }

    public Component get(String path, TagResolver... resolvers) {
        String raw = yaml.getString(path);
        if (raw == null || raw.isEmpty()) {
            return Component.text(path);
        }
        return render(raw, resolvers);
    }

    public Component render(String raw, TagResolver... resolvers) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (raw.contains("{prefix}")) {
            raw = raw.replace("{prefix}", prefixRaw);
        }
        raw = fontImages.expandAliases(raw);
        if (resolvers.length == 0) {
            return MM.deserialize(raw);
        }
        return MM.deserialize(raw, TagResolver.resolver(resolvers));
    }

    public Component get(String path, String k1, String v1) {
        return get(path, ph(k1, v1));
    }

    public Component image(String id) {
        return fontImages.image(id);
    }

    public boolean hasImage(String id) {
        return fontImages.has(id);
    }

    public Component space(int pixels) {
        return fontImages.space(pixels);
    }

    /** Renders a white-tinted 176px Chest GUI overlay behind the inventory title at vanilla origin. */
    public Component guiTitle(String bgImageId, Component label) {
        Component safeLabel = (label == null ? Component.empty() : label).colorIfAbsent(TextColor.color(0x404040));
        if (!hasImage(bgImageId)) {
            return safeLabel;
        }
        return Component.textOfChildren(
                image(bgImageId).color(NamedTextColor.WHITE),
                space(-170),
                safeLabel
        );
    }

    /** Wraps BossBar text inside a seamless dark rounded bitmap pill centered with exact spacing. */
    public Component bossBarPill(Component text) {
        Component safeText = text == null ? Component.empty() : text;
        if (!hasImage("bossbar_cap_l") || !hasImage("bossbar_cap_r") || !hasImage("bossbar_mid_8")) {
            return safeText;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(safeText);
        int textWidth = estimatePixelWidth(plain);
        int midWidth = Math.min(255, Math.max(8, textWidth + 12));
        if ((midWidth & 1) != 0) {
            midWidth++;
        }

        List<Component> parts = new ArrayList<>();
        parts.add(image("bossbar_cap_l").color(NamedTextColor.WHITE));
        parts.add(space(-1));
        int rem = midWidth;
        for (int bit = 6; bit >= 0; bit--) {
            int seg = 1 << bit;
            while (rem >= seg && hasImage("bossbar_mid_" + seg)) {
                parts.add(image("bossbar_mid_" + seg).color(NamedTextColor.WHITE));
                parts.add(space(-1));
                rem -= seg;
            }
        }
        parts.add(image("bossbar_cap_r").color(NamedTextColor.WHITE));

        int visualWidth = 6 + midWidth;
        int totalAdvance = visualWidth + 1;
        int leftStart = Math.max(3, (visualWidth - textWidth) / 2);
        int stepBack = totalAdvance - leftStart;
        int rightPad = Math.max(0, totalAdvance - (leftStart + textWidth));

        parts.add(space(-stepBack));
        parts.add(safeText);
        parts.add(space(rightPad));
        return Component.textOfChildren(parts.toArray(Component[]::new));
    }

    private static int estimatePixelWidth(String plain) {
        if (plain == null || plain.isEmpty()) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < plain.length(); i++) {
            width += charWidth(plain.charAt(i));
            if (i + 1 < plain.length()) {
                width += 1;
            }
        }
        return width;
    }

    private static int charWidth(char c) {
        return switch (c) {
            case ' ' -> 3;
            case '!', '.', ',', ':', ';', 'i', '|', '\'', '`' -> 1;
            case 'l', 'í', 'ì', 'ỉ', 'ĩ', 'ị' -> 2;
            case 'I', 't', '[', ']', '"' -> 3;
            case 'f', 'k', '(', ')', '*', '<', '>', '{', '}' -> 4;
            default -> 5;
        };
    }

    public Component get(String path, String k1, String v1, String k2, String v2) {
        return get(path, ph(k1, v1), ph(k2, v2));
    }

    public Component get(String path, String k1, String v1, String k2, String v2, String k3, String v3) {
        return get(path, ph(k1, v1), ph(k2, v2), ph(k3, v3));
    }

    public Component get(
            String path,
            String k1, String v1,
            String k2, String v2,
            String k3, String v3,
            String k4, String v4
    ) {
        return get(path, ph(k1, v1), ph(k2, v2), ph(k3, v3), ph(k4, v4));
    }

    public Component get(
            String path,
            String k1, String v1,
            String k2, String v2,
            String k3, String v3,
            String k4, String v4,
            String k5, String v5
    ) {
        return get(path, ph(k1, v1), ph(k2, v2), ph(k3, v3), ph(k4, v4), ph(k5, v5));
    }

    public void send(CommandSender sender, String path) {
        sender.sendMessage(get(path));
    }

    public void send(CommandSender sender, String path, TagResolver... resolvers) {
        sender.sendMessage(get(path, resolvers));
    }

    public void send(CommandSender sender, String path, String k1, String v1) {
        sender.sendMessage(get(path, k1, v1));
    }

    public void send(CommandSender sender, String path, String k1, String v1, String k2, String v2) {
        sender.sendMessage(get(path, k1, v1, k2, v2));
    }

    public void send(
            CommandSender sender,
            String path,
            String k1, String v1,
            String k2, String v2,
            String k3, String v3
    ) {
        sender.sendMessage(get(path, k1, v1, k2, v2, k3, v3));
    }

    public void send(
            CommandSender sender,
            String path,
            String k1, String v1,
            String k2, String v2,
            String k3, String v3,
            String k4, String v4
    ) {
        sender.sendMessage(get(path, k1, v1, k2, v2, k3, v3, k4, v4));
    }

    /** Plain string from YAML (no MiniMessage), for rare non-chat uses. */
    public String raw(String path, String def) {
        String v = yaml.getString(path, def);
        return v == null ? def : v;
    }

    public List<Component> lore(String... paths) {
        List<Component> out = new ArrayList<>(paths.length);
        for (String path : paths) {
            out.add(get(path));
        }
        return out;
    }

    public static TagResolver ph(String key, String value) {
        return Placeholder.unparsed(key, value == null ? "" : value);
    }

    public static TagResolver ph(String key, int value) {
        return Placeholder.unparsed(key, Integer.toString(value));
    }

    public static TagResolver ph(String key, Component value) {
        return Placeholder.component(key, value);
    }
}
