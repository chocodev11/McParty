package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Marker;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Spinning pickups along a track. Every player can take each one once: it only disappears for whoever took it, so
 * the leader does not strip the course. Displays and tasks die with the scope.
 */
public final class CoinPickups {

    private static final long CHECK_TICKS = 2L;
    /** One transform per second keeps dozens of coins cheap; the client turns them smoothly in between. */
    private static final int SPIN_TICKS = 20;
    private static final float SPIN_STEP = (float) Math.toRadians(120.0);
    private static final double HOVER = 0.6;
    private static final float SCALE = 0.8f;

    private record Coin(ItemDisplay display, BoundingBox hitbox, Set<UUID> takenBy) {
    }

    private final MatchScope scope;
    private final Plugin plugin;
    private final Consumer<Player> onPickup;
    private final List<Coin> coins = new ArrayList<>();
    private float angle;

    private CoinPickups(MatchScope scope, Plugin plugin, Consumer<Player> onPickup) {
        this.scope = scope;
        this.plugin = plugin;
        this.onPickup = onPickup;
    }

    /** One pickup floating over each spot, live from now on. */
    public static void spawn(MatchScope scope, Plugin plugin, World world, List<Marker> spots, Material look,
                             Consumer<Player> onPickup) {
        CoinPickups pickups = new CoinPickups(scope, plugin, onPickup);
        for (Marker spot : spots) {
            Location at = new Location(world, spot.x(), spot.y() + HOVER, spot.z());
            scope.keepLoaded(at, () -> {
                ItemDisplay display = scope.track(world.spawn(at, ItemDisplay.class, spawned -> {
                    spawned.setItemStack(new ItemStack(look));
                    spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    spawned.setTransformation(pose(0.0f));
                    spawned.setBrightness(new Display.Brightness(15, 15));
                    spawned.setPersistent(false);
                }));
                pickups.coins.add(new Coin(display, BoundingBox.of(at, 0.5, 0.6, 0.5), new HashSet<>()));
            });
        }
        scope.repeating(1L, CHECK_TICKS, pickups::check);
        scope.repeating(1L, SPIN_TICKS, pickups::spin);
    }

    private void check() {
        for (Player player : scope.onlinePlayers()) {
            if (scope.spectating(player.getUniqueId())) {
                continue;
            }
            BoundingBox body = player.getBoundingBox();
            for (Coin coin : coins) {
                if (body.overlaps(coin.hitbox()) && coin.takenBy().add(player.getUniqueId())) {
                    player.hideEntity(plugin, coin.display());
                    player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.7f);
                    onPickup.accept(player);
                }
            }
        }
    }

    private void spin() {
        angle = (angle + SPIN_STEP) % (float) (Math.PI * 2.0);
        for (Coin coin : coins) {
            coin.display().setInterpolationDelay(0);
            coin.display().setInterpolationDuration(SPIN_TICKS);
            coin.display().setTransformation(pose(angle));
        }
    }

    private static Transformation pose(float angle) {
        return new Transformation(new Vector3f(), new Quaternionf().rotationY(angle), new Vector3f(SCALE),
                new Quaternionf());
    }
}
