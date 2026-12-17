package dev.epicc.resourcepack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads font-image aliases and generates their bitmap font resource. Images keep their own colours and cast
 * no shadow; {@link #advance(int)} gives each glyph's advance as the client computes it.
 */
public final class FontImageService {

    private static final int PRIVATE_USE_START = 0xE000;
    private static final int PRIVATE_USE_END = 0xF8FF;
    private static final int NEG_SPACE_BASE = 0xF001; // U+F001..U+F008 -> -1..-128
    private static final int POS_SPACE_BASE = 0xF011; // U+F011..U+F018 -> +1..+128
    private static final int MAX_SCALE = 256;
    private static final Key FONT_KEY = Key.key("mcparty", "images");
    /**
     * The images font, and through mcparty:bossbar_text the vanilla text bitmaps, drawn BOSSBAR_DROP px lower:
     * vanilla draws a boss bar name 3 px under the screen top, so a panel round it would touch the top edge.
     * bossbar_text.json lowers the vanilla bitmaps by the same amount.
     */
    public static final Key BOSSBAR_KEY = Key.key("mcparty", "bossbar");
    public static final int BOSSBAR_DROP = 4;
    private static final Pattern PLACEHOLDER_ALIAS = Pattern.compile("%img_([a-z0-9_-]+)%");
    private static final Pattern VALID_ID = Pattern.compile("[a-z0-9_-]{1,64}");

    private final JavaPlugin plugin;
    private final Map<String, FontImageDefinition> images = new LinkedHashMap<>();
    private final Map<Integer, Integer> advances = new HashMap<>();
    private final Set<String> warnedAliases = new LinkedHashSet<>();

    public FontImageService(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration yaml = loadConfiguration();
        Map<String, FontImageDefinition> loaded = new LinkedHashMap<>();
        Set<Integer> usedCodepoints = new LinkedHashSet<>();
        reserveSpaceCodepoints(usedCodepoints);
        warnedAliases.clear();

        ConfigurationSection section = yaml.getConfigurationSection("images");
        if (section == null) {
            images.clear();
            return;
        }

        for (String rawId : section.getKeys(false)) {
            String id = rawId.toLowerCase(Locale.ROOT);
            if (!VALID_ID.matcher(id).matches()) {
                warn("Ignoring font image with invalid id '" + rawId + "'");
                continue;
            }
            if (loaded.containsKey(id)) {
                warn("Ignoring duplicate font image id '" + id + "'");
                continue;
            }

            ConfigurationSection image = section.getConfigurationSection(rawId);
            if (image == null) {
                warn("Ignoring font image '" + id + "': expected a configuration section");
                continue;
            }

            String texture = string(image, "texture", "");
            if (!isSafeTexturePath(texture)) {
                warn("Ignoring font image '" + id + "': texture path must be relative and cannot contain '..'");
                continue;
            }

            int scale = integer(image, "scale", 8);
            int yPosition = integer(image, "y-position", scale);
            int xOffset = integer(image, "x-offset", 0);
            if (scale < 1 || scale > MAX_SCALE) {
                warn("Ignoring font image '" + id + "': scale must be between 1 and " + MAX_SCALE);
                continue;
            }
            if (yPosition < -MAX_SCALE || yPosition > MAX_SCALE || yPosition > scale) {
                warn("Ignoring font image '" + id + "': y-position must be between -"
                        + MAX_SCALE + " and scale");
                continue;
            }
            if (xOffset < -MAX_SCALE || xOffset > MAX_SCALE) {
                warn("Ignoring font image '" + id + "': x-offset must be between -"
                        + MAX_SCALE + " and " + MAX_SCALE);
                continue;
            }

            String rawCodepoint = image.getString("codepoint");
            if (rawCodepoint == null || rawCodepoint.isBlank()) {
                continue;
            }
            Integer codepoint = parseCodepoint(rawCodepoint);
            if (codepoint == null || !isPrivateUse(codepoint) || isReservedSpaceCodepoint(codepoint)) {
                warn("Ignoring font image '" + id + "': codepoint must be a non-reserved BMP private-use value");
                continue;
            }
            if (!usedCodepoints.add(codepoint)) {
                warn("Ignoring font image '" + id + "': duplicate codepoint " + formatCodepoint(codepoint));
                continue;
            }
            loaded.put(id, new FontImageDefinition(id, texture, codepoint, scale, yPosition, xOffset, 0));
        }

        int nextCodepoint = PRIVATE_USE_START;
        for (String rawId : section.getKeys(false)) {
            String id = rawId.toLowerCase(Locale.ROOT);
            if (!VALID_ID.matcher(id).matches() || loaded.containsKey(id)) {
                continue;
            }
            ConfigurationSection image = section.getConfigurationSection(rawId);
            if (image == null) {
                continue;
            }
            String rawCodepoint = image.getString("codepoint");
            if (rawCodepoint != null && !rawCodepoint.isBlank()) {
                continue;
            }
            String texture = string(image, "texture", "");
            int scale = integer(image, "scale", 8);
            int yPosition = integer(image, "y-position", scale);
            int xOffset = integer(image, "x-offset", 0);
            if (!isSafeTexturePath(texture) || scale < 1 || scale > MAX_SCALE
                    || yPosition < -MAX_SCALE || yPosition > MAX_SCALE || yPosition > scale
                    || xOffset < -MAX_SCALE || xOffset > MAX_SCALE) {
                continue;
            }

            while (nextCodepoint <= PRIVATE_USE_END && usedCodepoints.contains(nextCodepoint)) {
                nextCodepoint++;
            }
            if (nextCodepoint > PRIVATE_USE_END) {
                warn("Ignoring font image '" + id + "': no private-use codepoints remain");
                continue;
            }
            int codepoint = nextCodepoint++;
            usedCodepoints.add(codepoint);
            loaded.put(id, new FontImageDefinition(id, texture, codepoint, scale, yPosition, xOffset, 0));
        }

        for (Map.Entry<String, FontImageDefinition> entry : loaded.entrySet()) {
            FontImageDefinition image = entry.getValue();
            if (!image.hasXOffset()) {
                continue;
            }
            while (nextCodepoint <= PRIVATE_USE_END && usedCodepoints.contains(nextCodepoint)) {
                nextCodepoint++;
            }
            if (nextCodepoint > PRIVATE_USE_END) {
                warn("Ignoring x-offset for font image '" + image.id() + "': no private-use codepoints remain");
                continue;
            }
            int offsetCodepoint = nextCodepoint++;
            usedCodepoints.add(offsetCodepoint);
            entry.setValue(image.withXOffsetCodepoint(offsetCodepoint));
        }

        images.clear();
        images.putAll(loaded);
        advances.clear();
        for (FontImageDefinition image : loaded.values()) {
            advances.put(image.codepoint(), measureAdvance(image));
            if (image.hasXOffset()) {
                advances.put(image.xOffsetCodepoint(), image.xOffset());
            }
        }
    }

    /** Advance in pixels of one {@code mcparty:images} glyph, space glyphs included; 0 when unknown. */
    public int advance(int codePoint) {
        if (codePoint >= NEG_SPACE_BASE && codePoint < NEG_SPACE_BASE + 8) {
            return -(1 << (codePoint - NEG_SPACE_BASE));
        }
        if (codePoint >= POS_SPACE_BASE && codePoint < POS_SPACE_BASE + 8) {
            return 1 << (codePoint - POS_SPACE_BASE);
        }
        return advances.getOrDefault(codePoint, 0);
    }

    // BitmapProvider: round(opaque width * height / cell height) + 1, from the texture bundled in the jar.
    private int measureAdvance(FontImageDefinition image) {
        String path = "resourcepack/assets/mcparty/textures/" + image.texture().replace('\\', '/');
        try (InputStream in = plugin.getResource(path)) {
            BufferedImage texture = in == null ? null : ImageIO.read(in);
            if (texture == null) {
                return image.scale() + 1;
            }
            return advance(opaqueWidth(texture), texture.getHeight(), image.scale());
        } catch (IOException exception) {
            warn("Could not measure font image '" + image.id() + "': " + exception.getMessage());
            return image.scale() + 1;
        }
    }

    static int advance(int opaqueWidth, int textureHeight, int height) {
        return (int) (0.5F + opaqueWidth * ((float) height / textureHeight)) + 1;
    }

    private static int opaqueWidth(BufferedImage texture) {
        for (int x = texture.getWidth() - 1; x >= 0; x--) {
            for (int y = 0; y < texture.getHeight(); y++) {
                if ((texture.getRGB(x, y) >>> 24) != 0) {
                    return x + 1;
                }
            }
        }
        return 0;
    }

    public String expandAliases(String raw) {
        if (raw == null || raw.isEmpty() || images.isEmpty()) {
            return raw;
        }
        return replaceKnownAliases(raw, PLACEHOLDER_ALIAS);
    }

    public boolean has(String id) {
        return id != null && images.containsKey(id.toLowerCase(Locale.ROOT));
    }

    /** Raw glyph of an image for markup in {@code mcparty:images}; empty when the id is unknown. */
    public String glyph(String id) {
        FontImageDefinition image = images.get(id);
        if (image == null) {
            warnUnknownAlias(id);
            return "";
        }
        return renderedGlyph(image);
    }

    /** Render a configured image directly for dynamic values such as a dice face. */
    public Component image(String id) {
        String normalized = id == null ? "" : id.toLowerCase(Locale.ROOT);
        FontImageDefinition image = images.get(normalized);
        if (image == null) {
            warnUnknownAlias(normalized);
            return Component.text("%img_" + id + "%");
        }
        return Component.text(renderedGlyph(image)).font(FONT_KEY)
                .color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
    }

    /** Shift cursor horizontally in {@code mcparty:images} pixel units using binary bitmap spaces. */
    public Component space(int pixels) {
        if (pixels == 0) {
            return Component.empty();
        }
        return Component.text(spaceRaw(pixels)).font(FONT_KEY);
    }

    public static String spaceRaw(int pixels) {
        if (pixels == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean negative = pixels < 0;
        int remaining = Math.abs(pixels);
        int base = negative ? NEG_SPACE_BASE : POS_SPACE_BASE;
        while (remaining >= 128) {
            sb.append((char) (base + 7));
            remaining -= 128;
        }
        for (int bit = 6; bit >= 0; bit--) {
            int step = 1 << bit;
            if (remaining >= step) {
                sb.append((char) (base + bit));
                remaining -= step;
            }
        }
        return sb.toString();
    }

    /** Generate the dedicated font file for the bundled local resource pack. */
    public String resourcePackFontJson(Set<String> packEntries) {
        return buildFontJson(images.values(), packEntries, this::warn);
    }

    /** The {@link #BOSSBAR_KEY} font: every image lowered, then the lowered vanilla text. */
    public String resourcePackBossbarFontJson(Set<String> packEntries) {
        return buildFontJson(images.values(), packEntries, null, BOSSBAR_DROP, "mcparty:bossbar_text");
    }

    static String buildFontJson(
            Iterable<FontImageDefinition> defs,
            Set<String> packEntries,
            java.util.function.Consumer<String> warnings
    ) {
        return buildFontJson(defs, packEntries, warnings, 0, null);
    }

    static String buildFontJson(
            Iterable<FontImageDefinition> defs,
            Set<String> packEntries,
            java.util.function.Consumer<String> warnings,
            int drop,
            String reference
    ) {
        StringBuilder json = new StringBuilder("{\n  \"providers\": [\n");
        json.append("    {\n      \"type\": \"space\",\n      \"advances\": {\n");
        boolean firstAdvance = true;
        for (int bit = 0; bit < 8; bit++) {
            int mag = 1 << bit;
            if (!firstAdvance) {
                json.append(",\n");
            }
            firstAdvance = false;
            json.append("        \"").append(unicodeEscape(NEG_SPACE_BASE + bit)).append("\": ").append(-mag)
                    .append(",\n        \"").append(unicodeEscape(POS_SPACE_BASE + bit)).append("\": ").append(mag);
        }
        for (FontImageDefinition image : defs) {
            if (!image.hasXOffset()) {
                continue;
            }
            json.append(",\n        \"").append(unicodeEscape(image.xOffsetCodepoint())).append("\": ")
                    .append(image.xOffset());
        }
        json.append("\n      }\n    }");

        for (FontImageDefinition image : defs) {
            String texturePath = "assets/mcparty/textures/" + image.texture().replace('\\', '/');
            if (!packEntries.contains(texturePath)) {
                if (warnings != null) {
                    warnings.accept("Font image '" + image.id() + "' texture is missing from the bundled pack: " + image.texture());
                }
                continue;
            }
            json.append(",\n    {\n")
                    .append("      \"type\": \"bitmap\",\n")
                    .append("      \"file\": \"mcparty:")
                    .append(jsonEscape(image.texture()))
                    .append("\",\n")
                    .append("      \"ascent\": ")
                    .append(image.yPosition() - drop)
                    .append(",\n")
                    .append("      \"height\": ")
                    .append(image.scale())
                    .append(",\n")
                    .append("      \"chars\": [\"")
                    .append(unicodeEscape(image.codepoint()))
                    .append("\"]\n")
                    .append("    }");
        }
        if (reference != null) {
            json.append(",\n    {\n      \"type\": \"reference\",\n      \"id\": \"").append(reference)
                    .append("\"\n    }");
        }
        json.append("\n  ]\n}\n");
        return json.toString();
    }

    public void warnExternalPackRequirement() {
        if (!images.isEmpty()) {
            warn("External resource pack must contain assets/mcparty/font/images.json and matching font-image codepoints");
        }
    }

    private FileConfiguration loadConfiguration() {
        FileConfiguration yaml;
        Path file = plugin.getDataFolder().toPath().resolve("font-images.yml");
        if (!Files.isRegularFile(file)) {
            plugin.saveResource("font-images.yml", false);
        }
        yaml = YamlConfiguration.loadConfiguration(file.toFile());
        try (InputStream in = plugin.getResource("font-images.yml")) {
            if (in != null) {
                FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8)
                );
                yaml.setDefaults(defaults);
            }
        } catch (IOException exception) {
            warn("Could not load font-images.yml defaults: " + exception.getMessage());
        }
        yaml.options().copyDefaults(true);
        return yaml;
    }

    // An id that exists only in the bundled defaults comes back as an empty section; reads with
    // an explicit default would skip the bundled values, so these read through the defaults.
    private static String string(ConfigurationSection section, String key, String fallback) {
        String value = section.getString(key);
        return value == null ? fallback : value;
    }

    private static int integer(ConfigurationSection section, String key, int fallback) {
        return section.contains(key) ? section.getInt(key) : fallback;
    }

    private String replaceKnownAliases(String raw, Pattern pattern) {
        Matcher matcher = pattern.matcher(raw);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String id = matcher.group(1).toLowerCase(Locale.ROOT);
            if (!images.containsKey(id)) {
                warnUnknownAlias(id);
                continue;
            }
            FontImageDefinition image = images.get(id);
            String replacement = "<font:mcparty:images><white><shadow:#00000000>" + renderedGlyph(image)
                    + "</shadow></white></font>";
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String renderedGlyph(FontImageDefinition image) {
        return (image.hasXOffset() ? image.xOffsetGlyph() : "") + image.glyph();
    }

    private static Integer parseCodepoint(String value) {
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            if (normalized.startsWith("U+")) {
                return Integer.parseInt(normalized.substring(2), 16);
            }
            if (normalized.startsWith("0X")) {
                return Integer.parseInt(normalized.substring(2), 16);
            }
            boolean decimal = normalized.chars().allMatch(Character::isDigit);
            return Integer.parseInt(normalized, decimal ? 10 : 16);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static boolean isPrivateUse(int codepoint) {
        return codepoint >= PRIVATE_USE_START && codepoint <= PRIVATE_USE_END;
    }

    private static void reserveSpaceCodepoints(Set<Integer> used) {
        for (int i = 0; i < 8; i++) {
            used.add(NEG_SPACE_BASE + i);
            used.add(POS_SPACE_BASE + i);
        }
    }

    static boolean isReservedSpaceCodepoint(int codepoint) {
        return (codepoint >= NEG_SPACE_BASE && codepoint < NEG_SPACE_BASE + 8)
                || (codepoint >= POS_SPACE_BASE && codepoint < POS_SPACE_BASE + 8);
    }

    private static String formatCodepoint(int codepoint) {
        return String.format(Locale.ROOT, "U+%04X", codepoint);
    }

    private static boolean isSafeTexturePath(String texture) {
        if (texture == null || texture.isBlank()) {
            return false;
        }
        String normalized = texture.replace('\\', '/');
        try {
            Path path = Path.of(normalized).normalize();
            return !path.isAbsolute()
                    && !normalized.startsWith("/")
                    && !normalized.contains(":")
                    && !path.startsWith("..")
                    && !normalized.contains("//");
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static String unicodeEscape(int codepoint) {
        return String.format(Locale.ROOT, "\\u%04X", codepoint);
    }

    private static String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private void warn(String message) {
        plugin.getLogger().warning(message);
    }

    private void warnUnknownAlias(String id) {
        if (warnedAliases.add(id)) {
            warn("Unknown font image alias '" + id + "'");
        }
    }
}
