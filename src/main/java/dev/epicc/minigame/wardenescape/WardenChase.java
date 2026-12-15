package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.MatchScope;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Warden;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The giant Warden: climbs out of its den, roars, then walks the racing line at whatever pace it is given and rips
 * the course out of the ground under its feet. It has no AI; the line is all it knows.
 */
final class WardenChase {

    private static final double SCALE = 3.0;
    /** The course is gone this far to both sides of the line, this deep and this high. */
    private static final double HALF_WIDTH = 8.0;
    private static final int MAX_DEPTH = 3;
    private static final int HEADROOM = 9;
    private static final double SLICE = 0.5;
    private static final int DEBRIS_PER_SLICE = 2;
    private static final int DEBRIS_RISE_TICKS = 9;
    private static final int DEBRIS_FALL_TICKS = 18;
    private static final int STEP_SOUND_TICKS = 9;

    private final MatchScope scope;
    private final World world;
    private final ChaseLine line;
    private final Warden warden;
    /** Columns that were ripped out already, as packed x and z. */
    private final Set<Long> torn = new HashSet<>();
    private double distance;
    private double tornTo;
    private int walked;

    WardenChase(MatchScope scope, World world, ChaseLine line) {
        this.scope = scope;
        this.world = world;
        this.line = line;
        this.warden = scope.track(world.spawn(location(0.0), Warden.class, spawned -> {
            spawned.setAI(false);
            spawned.setGravity(false);
            spawned.setInvulnerable(true);
            spawned.setCollidable(false);
            spawned.setSilent(true);
            spawned.setPersistent(false);
            spawned.setRemoveWhenFarAway(false);
            spawned.getAttribute(Attribute.SCALE).setBaseValue(SCALE);
            spawned.setPose(Pose.EMERGING, true);
        }));
        world.playSound(warden.getLocation(), Sound.ENTITY_WARDEN_EMERGE, 4.0f, 0.7f);
    }

    /** How far along the line the Warden stands. */
    double distance() {
        return distance;
    }

    void roar() {
        warden.setPose(Pose.ROARING, true);
        world.playSound(warden.getLocation(), Sound.ENTITY_WARDEN_ROAR, 6.0f, 0.8f);
    }

    void setOff() {
        warden.setPose(Pose.STANDING, true);
    }

    void advance(double step) {
        distance = Math.min(distance + step, line.length());
        warden.teleport(location(distance));
        while (tornTo < distance) {
            tear(line.at(tornTo));
            tornTo += SLICE;
        }
        if (++walked % STEP_SOUND_TICKS == 0) {
            world.playSound(warden.getLocation(), Sound.ENTITY_WARDEN_STEP, 3.0f, 0.6f);
            world.playSound(warden.getLocation(), Sound.BLOCK_DEEPSLATE_BREAK, 3.0f, 0.6f);
        }
    }

    /** Whether a burst at this spot is close enough to the Warden's body to startle it. */
    boolean near(Location at, double radius) {
        return warden.getBoundingBox().getCenter().distanceSquared(at.toVector()) <= radius * radius;
    }

    void flinch() {
        warden.playHurtAnimation(0.0f);
        world.playSound(warden.getLocation(), Sound.ENTITY_WARDEN_HURT, 3.0f, 0.8f);
    }

    void strike(Location victim) {
        warden.playEffect(EntityEffect.ENTITY_ATTACK);
        world.spawnParticle(Particle.SONIC_BOOM, victim.clone().add(0.0, 1.0, 0.0), 1);
        world.playSound(victim, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 2.0f, 0.8f);
    }

    private Location location(double at) {
        ChaseLine.Spot spot = line.at(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-spot.dirX(), spot.dirZ()));
        return new Location(world, spot.x(), spot.y(), spot.z(), yaw, 0.0f);
    }

    /** Rips out one slice across the course; a few of its blocks fly off. */
    private void tear(ChaseLine.Spot spot) {
        int floor = (int) Math.floor(spot.y()) - 1;
        List<Block> blocks = new ArrayList<>();
        for (double side = -HALF_WIDTH; side <= HALF_WIDTH; side += SLICE) {
            int x = (int) Math.floor(spot.x() - spot.dirZ() * side);
            int z = (int) Math.floor(spot.z() + spot.dirX() * side);
            if (!torn.add((long) x << 32 | z & 0xFFFFFFFFL)) {
                continue;
            }
            int depth = ThreadLocalRandom.current().nextInt(MAX_DEPTH);
            for (int y = floor - depth; y <= floor + HEADROOM; y++) {
                Block block = world.getBlockAt(x, y, z);
                if (!block.isEmpty()) {
                    blocks.add(block);
                }
            }
        }
        if (blocks.isEmpty()) {
            return;
        }
        for (int i = 0; i < DEBRIS_PER_SLICE; i++) {
            Block block = blocks.get(ThreadLocalRandom.current().nextInt(blocks.size()));
            if (!block.isEmpty()) {
                fling(block, spot);
            }
        }
        for (Block block : blocks) {
            block.setType(Material.AIR, false);
        }
    }

    /** Up and away from the line, tumbling, then down into the void. */
    private void fling(Block block, ChaseLine.Spot spot) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        BlockData data = block.getBlockData();
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        world.spawnParticle(Particle.BLOCK, center, 12, 0.6, 0.6, 0.6, data);
        float outX = (float) (center.getX() - spot.x()) * 0.5f + random.nextFloat(-2.0f, 2.0f);
        float outZ = (float) (center.getZ() - spot.z()) * 0.5f + random.nextFloat(-2.0f, 2.0f);
        float spin = random.nextFloat(-2.5f, 2.5f);
        BlockDisplay debris = scope.track(world.spawn(center, BlockDisplay.class, spawned -> {
            spawned.setBlock(data);
            spawned.setTransformation(tumble(new Vector3f(), 0.0f));
            spawned.setPersistent(false);
        }));
        // the client has to know where a piece starts before it can move it
        scope.later(1L, () -> glide(debris, new Vector3f(outX, random.nextFloat(3.0f, 6.0f), outZ), spin,
                DEBRIS_RISE_TICKS));
        scope.later(1L + DEBRIS_RISE_TICKS, () -> glide(debris, new Vector3f(outX * 2.2f, -18.0f, outZ * 2.2f),
                spin * 2.5f, DEBRIS_FALL_TICKS));
        scope.later(1L + DEBRIS_RISE_TICKS + DEBRIS_FALL_TICKS, debris::remove);
    }

    private static void glide(BlockDisplay debris, Vector3f offset, float angle, int ticks) {
        debris.setInterpolationDelay(0);
        debris.setInterpolationDuration(ticks);
        debris.setTransformation(tumble(offset, angle));
    }

    /** Turned about the middle of the block instead of its corner. */
    private static Transformation tumble(Vector3f offset, float angle) {
        Quaternionf turn = new Quaternionf().rotateXYZ(angle, angle * 0.7f, 0.0f);
        Vector3f corner = turn.transform(new Vector3f(-0.5f)).add(offset);
        return new Transformation(corner, turn, new Vector3f(1.0f), new Quaternionf());
    }
}
