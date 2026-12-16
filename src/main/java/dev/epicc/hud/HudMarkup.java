package dev.epicc.hud;

import dev.epicc.resourcepack.FontImageService;

import java.util.function.Function;

/**
 * MiniMessage markup of the HUD tile runs drawn by {@code tools/hud_sprites.py}: pills, rules and panel
 * backgrounds. Every tile's last column is opaque, so a tile advances its width + 1; each is followed by a
 * -1 space, which makes a run advance exactly the sum of its tile widths. Tiles are greyscale: the colour
 * around them tints them, and they never cast a shadow.
 */
public final class HudMarkup {

    /** Pill tones and the shadow of their labels (PILL and PILL_SHADOW in tools/palette.py). */
    public enum Tone {
        CONTEXT("#d22b47", "#731727"),
        TIME("#d9481e", "#772710"),
        RANK("#c7287e", "#6d1645"),
        WEALTH("#8448d6", "#482775"),
        GAIN("#139108", "#0a4f04"),
        LOSS("#aa0e13", "#5d070a");

        private final String hex;
        private final String shadow;

        Tone(String hex, String shadow) {
            this.hex = hex;
            this.shadow = shadow;
        }

        public String hex() {
            return hex;
        }

        public String shadow() {
            return shadow;
        }
    }

    /** A pill advances its label's advance plus this: 2 px cap and 1 px inner gap on each side. */
    public static final int PILL_PADDING = 5;
    /** The shortest rule: its two diamond ends. */
    public static final int RULE_MIN = 10;
    /** A panel advances its content's advance plus this: 3 px cap and 3 px inner gap on each side. */
    public static final int PANEL_PADDING = 11;
    /** Panel content starts this far right of the panel's left edge. */
    public static final int PANEL_INSET = 6;

    private static final String BACK = FontImageService.spaceRaw(-1);

    private HudMarkup() {
    }

    /** Glyphs covering {@code px} with the tiles {@code prefix + 1, 2, 4 .. largest}, largest first. */
    public static String tiles(String prefix, int px, int largest, Function<String, String> glyph) {
        StringBuilder run = new StringBuilder();
        for (int width = largest; width >= 1; width >>= 1) {
            while (px >= width) {
                run.append(glyph.apply(prefix + width)).append(BACK);
                px -= width;
            }
        }
        return run.toString();
    }

    /**
     * {@code label} (plain, small font, white) on a pill of {@code tone}; advances labelWidth + 5. The label's
     * explicit shadow colour is drawn even in the sidebar, where text otherwise has none.
     */
    public static String pill(String label, int labelWidth, Tone tone, Function<String, String> glyph) {
        int advance = labelWidth + PILL_PADDING;
        String background = glyph.apply("pill_l") + BACK
                + tiles("pill_m", advance - 4, 32, glyph)
                + glyph.apply("pill_r") + BACK
                + FontImageService.spaceRaw(-(advance - 3));
        return images(background, tone.hex())
                + "<font:mcparty:small><white><shadow:" + tone.shadow() + "ff>" + label + "</shadow></white></font>"
                + images(FontImageService.spaceRaw(2), "white");
    }

    /** Ornament line with a diamond at each end, tinted {@code colour}; advances max(px, 10). */
    public static String rule(int px, String colour, Function<String, String> glyph) {
        int middle = Math.max(RULE_MIN, px) - RULE_MIN;
        return images(glyph.apply("rule_l") + BACK + tiles("rule_m", middle, 64, glyph)
                + glyph.apply("rule_r") + BACK, colour);
    }

    /**
     * Dark rounded panel for content advancing {@code contentWidth}, followed by the shift back to where the
     * content starts. After the content, a +5 space completes the panel's advance of contentWidth + 11.
     */
    public static String panelBackground(int contentWidth, Function<String, String> glyph) {
        int advance = contentWidth + PANEL_PADDING;
        return glyph.apply("bossbar_cap_l") + BACK
                + tiles("bossbar_mid_", advance - 6, 64, glyph)
                + glyph.apply("bossbar_cap_r") + BACK
                + FontImageService.spaceRaw(-(advance - PANEL_INSET));
    }

    private static String images(String glyphs, String colour) {
        return "<font:mcparty:images><color:" + colour + "><shadow:#00000000>" + glyphs
                + "</shadow></color></font>";
    }
}
