package dev.epicc.minigame.wardenescape;

import dev.epicc.minigame.MatchScope;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Warden;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The giant Warden: climbs out of its den, roars, then walks the racing line at whatever pace it is given and rips
 * the whole map down behind it, from the bottom of the arena up and far out to both sides. It has no AI; the line is
 * all it knows.
 */
final class WardenChase {

    private static final double SCALE = 3.0;
    /** The map is gone this far to both sides of the line: past the furthest scenery. */
    private static final double REACH = 64.0;
    /** Anything standing this close to the line is in the way of its body and crashes. */
    private static final double BODY = 8.0;
    private static final double SLICE = 0.5;
    /** Its body and head reach this far ahead of where it stands: whatever it walks into breaks on contact. */
    private static final double FRONT = 0.5 * 0.9 * SCALE + 0.6;
    private static final int DEBRIS_PER_SLICE = 2;
    private static final int DEBRIS_RISE_TICKS = 9;
    private static final int DEBRIS_FALL_TICKS = 18;
    /** Falling blocks thrown per slice, which only the clients know about and let fall themselves. */
    private static final int TOSS_PER_SLICE = 4;
    private static final int TOSS_TICKS = 50;
    private static final int STEP_SOUND_TICKS = 9;

    private final MatchScope scope;
    private final World world;
    private final ChaseLine line;
    private final Warden warden;
    /** Lowest block of the map: every column goes from here up. */
    private final int bottom;
    /** Ids of the thrown blocks still in the air on the clients. */
    private final Set<Integer> tossed = new HashSet<>();
    private double distance;
    private double tornTo;
    private int walked;

    WardenChase(MatchScope scope, World world, ChaseLine line, int bottom) {
        this.scope = scope;
        this.world = world;
        this.line = line;
        this.bottom = bottom;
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
        scope.onClose(() -> forget(tossed.stream().mapToInt(Integer::intValue).toArray()));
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
        double front = Math.min(distance + FRONT, line.length());
        while (tornTo < front) {
            tear(line.at(tornTo), front);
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

    /**
     * Rips out one slice across the whole map, every column from the bottom of the arena to its top block. A column
     * the line only reaches further on (the inside of a bend) waits for a later slice.
     */
    private void tear(ChaseLine.Spot spot, double front) {
        int floor = (int) Math.floor(spot.y()) - 1;
        List<Block> blocks = new ArrayList<>();
        boolean obstacle = false;
        int lastX = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        for (double side = -REACH; side <= REACH; side += SLICE) {
            int x = (int) Math.floor(spot.x() - spot.dirZ() * side);
            int z = (int) Math.floor(spot.z() + spot.dirX() * side);
            if (x == lastX && z == lastZ || !world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            lastX = x;
            lastZ = z;
            int top = world.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
            if (top < bottom || line.progress(x + 0.5, spot.y(), z + 0.5) > front) {
                continue;
            }
            boolean body = Math.abs(side) <= BODY;
            for (int y = bottom; y <= top; y++) {
                Block block = world.getBlockAt(x, y, z);
                if (!block.isEmpty()) {
                    blocks.add(block);
                    obstacle |= body && y > floor && block.getType().isSolid();
                }
            }
        }
        if (blocks.isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (obstacle) {
            Location hit = new Location(world, spot.x(), spot.y() + 1.5, spot.z());
            world.spawnParticle(Particle.EXPLOSION, hit, 3, 2.0, 1.0, 2.0);
            world.playSound(hit, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 3.0f, 0.5f);
            world.playSound(hit, Sound.BLOCK_DEEPSLATE_BRICKS_BREAK, 3.0f, 0.5f);
        }
        for (int i = 0; i < DEBRIS_PER_SLICE; i++) {
            fling(blocks.get(random.nextInt(blocks.size())), spot);
        }
        List<Block> pieces = new ArrayList<>(TOSS_PER_SLICE);
        for (int i = 0; i < TOSS_PER_SLICE; i++) {
            Block block = blocks.get(random.nextInt(blocks.size()));
            if (block.getType().isSolid()) {
                pieces.add(block);
            }
        }
        toss(pieces, spot);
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

    /** Falling blocks up and away from the line; the clients fly them, so the server sends only spawn and removal. */
    private void toss(List<Block> pieces, ChaseLine.Spot spot) {
        if (pieces.isEmpty()) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int[] ids = new int[pieces.size()];
        List<Packet<? super ClientGamePacketListener>> spawns = new ArrayList<>(ids.length);
        for (int i = 0; i < ids.length; i++) {
            Block block = pieces.get(i);
            double outX = block.getX() + 0.5 - spot.x();
            double outZ = block.getZ() + 0.5 - spot.z();
            double push = random.nextDouble(0.15, 0.45) / Math.max(1.0, Math.hypot(outX, outZ));
            // away from the line and back over the ruins, never ahead onto the runners
            Vec3 motion = new Vec3(outX * push - spot.dirX() * 0.2 + random.nextDouble(-0.08, 0.08),
                    random.nextDouble(0.35, 0.75), outZ * push - spot.dirZ() * 0.2 + random.nextDouble(-0.08, 0.08));
            int state = net.minecraft.world.level.block.Block.getId(((CraftBlockData) block.getBlockData()).getState());
            ids[i] = Bukkit.getUnsafe().nextEntityId();
            spawns.add(new ClientboundAddEntityPacket(ids[i], UUID.randomUUID(), block.getX() + 0.5, block.getY(),
                    block.getZ() + 0.5, 0.0f, 0.0f, EntityType.FALLING_BLOCK, state, motion, 0.0));
            tossed.add(ids[i]);
        }
        ClientboundBundlePacket bundle = new ClientboundBundlePacket(spawns);
        for (Player player : world.getPlayers()) {
            ((CraftPlayer) player).getHandle().connection.send(bundle);
        }
        scope.later(TOSS_TICKS, () -> {
            for (int id : ids) {
                tossed.remove(id);
            }
            forget(ids);
        });
    }

    private void forget(int[] ids) {
        if (ids.length == 0) {
            return;
        }
        ClientboundRemoveEntitiesPacket remove = new ClientboundRemoveEntitiesPacket(ids);
        for (Player player : world.getPlayers()) {
            ((CraftPlayer) player).getHandle().connection.send(remove);
        }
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
