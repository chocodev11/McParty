package dev.epicc.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class HudMarkupTest {

    private static final Key IMAGES = Key.key("mcparty", "images");

    /** Tile widths as drawn by tools/hud_sprites.py, each tile one private-use glyph. */
    private static final Map<String, Integer> TILES = Map.ofEntries(
            Map.entry("pill_l", 2), Map.entry("pill_r", 2), Map.entry("rule_l", 5), Map.entry("rule_r", 5),
            Map.entry("bossbar_cap_l", 3), Map.entry("bossbar_cap_r", 3),
            Map.entry("pill_m1", 1), Map.entry("pill_m2", 2), Map.entry("pill_m4", 4), Map.entry("pill_m8", 8),
            Map.entry("pill_m16", 16), Map.entry("pill_m32", 32),
            Map.entry("rule_m1", 1), Map.entry("rule_m2", 2), Map.entry("rule_m4", 4), Map.entry("rule_m8", 8),
            Map.entry("rule_m16", 16), Map.entry("rule_m32", 32), Map.entry("rule_m64", 64),
            Map.entry("bossbar_mid_1", 1), Map.entry("bossbar_mid_2", 2), Map.entry("bossbar_mid_4", 4),
            Map.entry("bossbar_mid_8", 8), Map.entry("bossbar_mid_16", 16), Map.entry("bossbar_mid_32", 32),
            Map.entry("bossbar_mid_64", 64));
    private static final List<String> IDS = new ArrayList<>(TILES.keySet());
    private static final Function<String, String> GLYPH = id -> Character.toString(0xE100 + IDS.indexOf(id));

    /** Advance of one images glyph: tiles advance width + 1, as their last column is opaque. */
    private static int advance(int codePoint) {
        if (codePoint >= 0xF001 && codePoint <= 0xF008) {
            return -(1 << (codePoint - 0xF001));
        }
        if (codePoint >= 0xF011 && codePoint <= 0xF018) {
            return 1 << (codePoint - 0xF011);
        }
        return TILES.get(IDS.get(codePoint - 0xE100)) + 1;
    }

    /** Images advance of a raw glyph run. */
    private static int run(String glyphs) {
        return glyphs.codePoints().map(HudMarkupTest::advance).sum();
    }

    /** Advances of the parsed markup: images glyphs measured, text counted as {@code textWidth}. */
    private static int[] measure(Component component, int textWidth) {
        int[] imagesAndText = new int[2];
        walk(component, null, textWidth, imagesAndText);
        return imagesAndText;
    }

    private static void walk(Component component, Key inherited, int textWidth, int[] out) {
        Key font = component.font() != null ? component.font() : inherited;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            if (IMAGES.equals(font)) {
                out[0] += run(text.content());
            } else {
                out[1] += textWidth;
            }
        }
        for (Component child : component.children()) {
            walk(child, font, textWidth, out);
        }
    }

    @Test
    void tilesCoverTheWidthExactly() {
        for (int px = 0; px <= 300; px++) {
            assertEquals(px, run(HudMarkup.tiles("rule_m", px, 64, GLYPH)), "rule " + px);
            assertEquals(px, run(HudMarkup.tiles("pill_m", px, 32, GLYPH)), "pill " + px);
        }
    }

    @Test
    void pillAdvancesLabelPlusFive() {
        for (int labelWidth : new int[]{5, 20, 41, 49}) {
            Component pill = MiniMessage.miniMessage().deserialize(
                    HudMarkup.pill("HẠNG", labelWidth, HudMarkup.Tone.RANK, GLYPH));
            int[] measured = measure(pill, labelWidth);
            assertEquals(labelWidth, measured[1]);
            assertEquals(labelWidth + HudMarkup.PILL_PADDING, measured[0] + measured[1]);
        }
    }

    @Test
    void ruleAdvancesItsWidth() {
        for (int px : new int[]{10, 20, 71, 125, 300}) {
            Component rule = MiniMessage.miniMessage().deserialize(HudMarkup.rule(px, "#fcca32", GLYPH));
            assertEquals(px, measure(rule, 0)[0]);
        }
        assertEquals(HudMarkup.RULE_MIN, measure(MiniMessage.miniMessage().deserialize(
                HudMarkup.rule(3, "#fcca32", GLYPH)), 0)[0]);
    }

    @Test
    void panelPadsBothSidesAlike() {
        for (int content : new int[]{0, 24, 149, 181}) {
            String background = HudMarkup.panelBackground(content, GLYPH);
            int toContent = run(background);
            int panel = content + HudMarkup.PANEL_PADDING;
            int trailing = HudMarkup.PANEL_PADDING - HudMarkup.PANEL_INSET;
            // The background run advances the panel, then steps back to the content's start
            assertEquals(HudMarkup.PANEL_INSET, toContent);
            assertEquals(panel, toContent + content + trailing);
            // Last ink column of content is content - 2 past its start (advance includes a 1 px gap)
            int leftGap = HudMarkup.PANEL_INSET - 1;
            int rightGap = (panel - 1) - (HudMarkup.PANEL_INSET + content - 2) - 1;
            assertEquals(leftGap, rightGap);
        }
    }

    @Test
    void tilesCastNoShadow() {
        Component pill = MiniMessage.miniMessage().deserialize(
                HudMarkup.pill("Ô", 5, HudMarkup.Tone.CONTEXT, GLYPH));
        List<ShadowColor> shadows = new ArrayList<>();
        collectImageShadows(pill, null, null, shadows);
        assertFalse(shadows.isEmpty());
        for (ShadowColor shadow : shadows) {
            assertEquals(0, shadow.alpha());
        }
    }

    @Test
    void labelShadowIsOpaque() {
        // MiniMessage gives <shadow:#rrggbb> an alpha of 0.25, so the tone's shadow must carry its own alpha
        for (HudMarkup.Tone tone : HudMarkup.Tone.values()) {
            Component pill = MiniMessage.miniMessage().deserialize(HudMarkup.pill("Ô", 5, tone, GLYPH));
            assertEquals(255, labelShadow(pill, "Ô", null).alpha(), tone.name());
        }
    }

    private static ShadowColor labelShadow(Component component, String label, ShadowColor inherited) {
        ShadowColor shadow = component.shadowColor() != null ? component.shadowColor() : inherited;
        if (component instanceof TextComponent text && text.content().equals(label)) {
            return shadow;
        }
        for (Component child : component.children()) {
            ShadowColor found = labelShadow(child, label, shadow);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void collectImageShadows(Component component, Key inherited, ShadowColor inheritedShadow,
                                            List<ShadowColor> out) {
        Key font = component.font() != null ? component.font() : inherited;
        ShadowColor shadow = component.shadowColor() != null ? component.shadowColor() : inheritedShadow;
        if (component instanceof TextComponent text && !text.content().isEmpty() && IMAGES.equals(font)
                && text.content().codePoints().anyMatch(cp -> cp >= 0xE100 && cp < 0xF000)) {
            out.add(shadow);
        }
        for (Component child : component.children()) {
            collectImageShadows(child, font, shadow, out);
        }
    }
}
