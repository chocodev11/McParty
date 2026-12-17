package dev.epicc.config;

import dev.epicc.hud.GlyphWidths;
import dev.epicc.hud.HudMarkup;
import dev.epicc.resourcepack.FontImageService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads {@code messages.yml} and builds Adventure components via MiniMessage.
 * Placeholders: {@code <name>} in YAML, passed as {@code ph("name", value)}.
 * Insert the configured prefix with {@code {prefix}} in the template string, and a small-font label on a
 * tinted pill with {@code %pill_<context|time|rank|wealth|gain|loss>:LABEL%}.
 */
public final class MessageService {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern PILL = Pattern.compile("%pill_(context|time|rank|wealth|gain|loss):([^%<>]+)%");
    private static final Key IMAGES = Key.key("mcparty", "images");
    private static final Key SMALL = Key.key("mcparty", "small");
    private static final int HEAD_ADVANCE = 8;

    private final JavaPlugin plugin;
    private final FontImageService fontImages;
    private final GlyphWidths glyphWidths;
    private final Map<Integer, Component> rules = new HashMap<>();
    private FileConfiguration yaml;
    private String prefixRaw = "";

    public MessageService(JavaPlugin plugin, FontImageService fontImages) {
        this.plugin = plugin;
        this.fontImages = fontImages;
        try (InputStream in = plugin.getResource("glyph-widths.txt")) {
            if (in == null) {
                throw new IllegalStateException("glyph-widths.txt is missing from the plugin jar");
            }
            this.glyphWidths = GlyphWidths.load(in);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read glyph-widths.txt", exception);
        }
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
        rules.clear();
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
        if (raw.contains("%pill_")) {
            raw = expandPills(raw);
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

    /**
     * {@code content} on the dark rounded panel, padded alike on both sides. The panel advances exactly its
     * width, so a centred line (boss bar, action bar) centres the panel.
     */
    public Component panel(Component content) {
        return panel(content, IMAGES);
    }

    /**
     * {@link #panel} for a boss bar name: panel and text drawn {@link FontImageService#BOSSBAR_DROP} px lower, so
     * the panel keeps clear of the screen top. Text in a font of its own keeps its height.
     */
    public Component bossPanel(Component content) {
        Key font = FontImageService.BOSSBAR_KEY;
        return panel(Component.textOfChildren(content).font(font), font);
    }

    private Component panel(Component content, Key font) {
        if (!hasImage("bossbar_cap_l") || !hasImage("bossbar_cap_r") || !hasImage("bossbar_mid_1")) {
            return content;
        }
        return Component.textOfChildren(
                Component.text(HudMarkup.panelBackground(width(content), fontImages::glyph)).font(font)
                        .color(NamedTextColor.WHITE).shadowColor(ShadowColor.none()),
                content,
                space(HudMarkup.PANEL_PADDING - HudMarkup.PANEL_INSET)
        );
    }

    /** Gold ornament line advancing {@code width} pixels (at least 10); cached per width until reload. */
    public Component rule(int width) {
        return rules.computeIfAbsent(Math.max(HudMarkup.RULE_MIN, width),
                w -> MM.deserialize(HudMarkup.rule(w, "white", fontImages::glyph)));
    }

    /** Advance in GUI pixels of {@code component} as the client lays it out (fonts, sprites, bold, heads). */
    public int width(Component component) {
        return width(component, Key.key("minecraft", "default"), false);
    }

    private int width(Component component, Key inheritedFont, boolean inheritedBold) {
        Key font = component.font() != null ? component.font() : inheritedFont;
        TextDecoration.State bold = component.decoration(TextDecoration.BOLD);
        boolean isBold = bold == TextDecoration.State.NOT_SET ? inheritedBold : bold == TextDecoration.State.TRUE;
        int width = 0;
        if (component instanceof TextComponent text) {
            width += width(text.content(), font, isBold);
        } else if (component instanceof ObjectComponent) {
            width += HEAD_ADVANCE;
        }
        for (Component child : component.children()) {
            width += width(child, font, isBold);
        }
        return width;
    }

    private int width(String text, Key font, boolean bold) {
        int width = 0;
        int glyphs = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            glyphs++;
            int image = IMAGES.equals(font) || FontImageService.BOSSBAR_KEY.equals(font)
                    ? fontImages.advance(codePoint) : 0;
            if (IMAGES.equals(font) || image != 0) {
                width += image;
            } else {
                GlyphWidths.Font glyphFont = SMALL.equals(font) ? GlyphWidths.Font.SMALL
                        : isTitle(font) ? GlyphWidths.Font.TITLE : GlyphWidths.Font.DEFAULT;
                width += glyphWidths.advance(glyphFont, codePoint);
            }
        }
        // A bold glyph is drawn twice, one pixel apart, and advances one more
        return bold ? width + glyphs : width;
    }

    /** mcparty:title and its other hues, mcparty:title_&lt;tone&gt;, which share one shape. */
    private static boolean isTitle(Key font) {
        return font != null && font.namespace().equals("mcparty") && font.value().startsWith("title");
    }

    /** Advance of plain {@code text} in one of the text fonts. */
    public int width(GlyphWidths.Font font, String text) {
        return glyphWidths.width(font, text);
    }

    /** {@code label} (plain text) on a pill of {@code tone}, for labels built at run time. */
    public Component pill(HudMarkup.Tone tone, String label) {
        return MM.deserialize(pillMarkup(tone, label));
    }

    private String pillMarkup(HudMarkup.Tone tone, String label) {
        return HudMarkup.pill(label, glyphWidths.width(GlyphWidths.Font.SMALL, label), tone, fontImages::glyph);
    }

    private String expandPills(String raw) {
        Matcher matcher = PILL.matcher(raw);
        return matcher.replaceAll(match -> Matcher.quoteReplacement(pillMarkup(
                HudMarkup.Tone.valueOf(match.group(1).toUpperCase(Locale.ROOT)), match.group(2))));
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
