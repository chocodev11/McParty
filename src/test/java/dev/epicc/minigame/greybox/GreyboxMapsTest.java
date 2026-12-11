package dev.epicc.minigame.greybox;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GreyboxMapsTest {

    @Test
    void everyMapKeepsItsIdAndOwnTemplate() {
        Set<String> templates = new HashSet<>();
        for (String id : GreyboxMaps.ids()) {
            GreyboxMap map = GreyboxMaps.build(id).orElseThrow();
            assertEquals(id, map.id());
            assertTrue(templates.add(map.template()), "template used twice: " + map.template());
        }
    }

    /** An unknown id would only throw on a server, in the middle of painting the template. */
    @Test
    void everyBlockIdExists() {
        Set<String> unknown = new TreeSet<>();
        for (String id : GreyboxMaps.ids()) {
            GreyboxMaps.build(id).orElseThrow().voxels().forEach((x, y, z, state) -> {
                int end = state.indexOf('[');
                String block = state.substring("minecraft:".length(), end < 0 ? state.length() : end);
                if (Material.getMaterial(block.toUpperCase(Locale.ROOT)) == null) {
                    unknown.add(id + ": " + block);
                }
            });
        }
        assertEquals(Set.of(), unknown);
    }
}
