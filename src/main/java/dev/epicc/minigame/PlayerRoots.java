package dev.epicc.minigame;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players who may look around but not walk. They lose their speed and their jump, so the client keeps them
 * in place by itself; sending them back on every step would make the screen shake. The spot is remembered for a
 * client that walks anyway.
 */
final class PlayerRoots {

    /** Far enough to slide to a stop after a sprint without being pulled back. */
    private static final double LEASH = 1.5;
    private static final AttributeModifier NO_JUMP = new AttributeModifier(
            new NamespacedKey("mcparty", "rooted"), -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);

    private record Root(Location spot, float walkSpeed, float flySpeed) {
    }

    private final Map<UUID, Root> roots = new HashMap<>();

    void add(Player player) {
        if (roots.containsKey(player.getUniqueId())) {
            return;
        }
        roots.put(player.getUniqueId(), new Root(player.getLocation(), player.getWalkSpeed(),
                player.getFlySpeed()));
        player.setWalkSpeed(0.0f);
        player.setFlySpeed(0.0f);
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        jump.removeModifier(NO_JUMP.getKey());
        jump.addTransientModifier(NO_JUMP);
    }

    void release(Player player) {
        Root root = roots.remove(player.getUniqueId());
        if (root == null) {
            return;
        }
        player.setWalkSpeed(root.walkSpeed());
        player.setFlySpeed(root.flySpeed());
        player.getAttribute(Attribute.JUMP_STRENGTH).removeModifier(NO_JUMP.getKey());
    }

    /** A rooted player was teleported: that is their spot now. */
    void move(UUID playerId, Location to) {
        roots.computeIfPresent(playerId, (id, root) -> new Root(to.clone(), root.walkSpeed(), root.flySpeed()));
    }

    /** The spot to send a player back to who should be at rest there, or null when they are close enough. */
    Location strayedFrom(UUID playerId, Location to) {
        Root root = roots.get(playerId);
        if (root == null || root.spot().getWorld() != to.getWorld()) {
            return null;
        }
        double dx = to.getX() - root.spot().getX();
        double dz = to.getZ() - root.spot().getZ();
        return dx * dx + dz * dz <= LEASH * LEASH ? null : root.spot();
    }
}
