package dev.epicc.board;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Marks the special board spaces. In the party's own board clone their pads are recoloured; over each floats a
 * pin icon ({@code mcparty:space_<type>}). The Star gets a star, a price tag and a white ring on its pad, all moved
 * with it. Pins and the star stand upright and turn about the vertical axis together. Every marked pad's chunk keeps
 * a plugin ticket, because the displays are not persistent and would vanish with an unloaded chunk.
 */
public final class BoardSpaceDecorator {

    // Heights above the pad: the dice hats of a player standing on it reach 2.9, and the 16 px icons leave a
    // pixel row free at top and bottom, so a pin of scale s shows 7/16 * s either side of its centre
    private static final float PIN_SCALE = 1.5f;
    private static final double PIN_Y = 3.80;
    private static final float STAR_SCALE = 1.875f;
    private static final double STAR_Y = 4.30;
    /** The price tag sits between the hats and the Star, 0.4 tall at its scale. */
    private static final double PRICE_Y = 3.00;
    private static final float PRICE_SCALE = 1.6f;
    private static final long TURN_TICKS = 10L;
    private static final float QUARTER_TURN = (float) (Math.PI / 2);
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    private static final Color PRICE_BACKGROUND = Color.fromARGB(0xC0, 0x12, 0x14, 0x1C);

    private final JavaPlugin plugin;
    private final List<Entity> spawned = new ArrayList<>();
    private final List<Entity> starMarker = new ArrayList<>();
    private final List<ItemDisplay> turning = new ArrayList<>();
    /** Original blocks of the Star's white ring, put back when it moves. */
    private final Map<Block, BlockData> starRing = new LinkedHashMap<>();
    private final Set<Long> tickets = new HashSet<>();
    private World world;
    private boolean paint;
    private BukkitTask turnTask;
    private float angle;
    /** Bumped by {@link #clear()} and {@link #removeStar()}: a chunk that loads after it belongs to an old marker. */
    private long padGeneration;
    private long starGeneration;

    public BoardSpaceDecorator(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void decorate(BoardSlot slot, BoardSpaceLayout layout, boolean paintPads) {
        clear();
        if (slot == null || slot.path().isEmpty() || layout == null || slot.world() == null) {
            return;
        }
        world = slot.world();
        // Only a party's own clone: it is thrown away with the party, so its pads never need restoring
        paint = paintPads && !world.getName().equals(slot.setupWorldName());

        long generation = padGeneration;
        List<Location> points = slot.path().points();
        for (int i = 0; i < points.size(); i++) {
            BoardSpaceType type = layout.typeAt(i);
            String model = model(type);
            if (model == null) {
                continue;
            }
            Location pad = points.get(i);
            // A fresh clone has no chunk loaded: touching one here would load it synchronously, all in one tick
            world.getChunkAtAsync(pad.getBlockX() >> 4, pad.getBlockZ() >> 4, chunk -> {
                if (generation != padGeneration) {
                    return;
                }
                if (paint) {
                    paintPad(padBlock(pad), type);
                }
                ItemDisplay pin = spawnItem(pad, model, PIN_Y, PIN_SCALE);
                spawned.add(pin);
                turning.add(pin);
                keepLoaded(pad);
            });
        }
        turn();
    }

    /** Moves the Star marker onto {@code pad}; {@code null} only removes it. */
    public void showStar(Location pad, Component price) {
        removeStar();
        if (pad == null || world == null) {
            return;
        }
        long generation = starGeneration;
        world.getChunkAtAsync(pad.getBlockX() >> 4, pad.getBlockZ() >> 4, chunk -> {
            if (generation != starGeneration) {
                return;
            }
            ItemDisplay star = spawnItem(pad, "space_star", STAR_Y, STAR_SCALE);
            starMarker.add(star);
            turning.add(star);
            starMarker.add(spawnPrice(pad, price));
            if (paint) {
                paintStarRing(padBlock(pad));
            }
            keepLoaded(pad);
        });
        turn();
    }

    private void paintStarRing(Block centre) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block block = centre.getRelative(dx, 0, dz);
                if ((dx != 0 || dz != 0) && block.getType().isOccluding()) {
                    starRing.put(block, block.getBlockData());
                    block.setType(Material.WHITE_CONCRETE, false);
                }
            }
        }
    }

    /** A quarter turn per step for every icon, interpolated by the client: two packets a second each. */
    private void turn() {
        if (turnTask != null) {
            return;
        }
        turnTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            angle = (angle + QUARTER_TURN) % (4 * QUARTER_TURN);
            for (ItemDisplay icon : turning) {
                if (icon.isValid()) {
                    icon.setInterpolationDelay(0);
                    icon.setInterpolationDuration((int) TURN_TICKS);
                    icon.setTransformation(transformation(icon.getTransformation().getScale().x(), angle));
                }
            }
        }, TURN_TICKS, TURN_TICKS);
    }

    public void clear() {
        padGeneration++;
        removeStar();
        if (turnTask != null) {
            turnTask.cancel();
            turnTask = null;
        }
        turning.clear();
        removeAll(spawned);
        if (world != null) {
            for (long key : tickets) {
                world.removePluginChunkTicket((int) key, (int) (key >> 32), plugin);
            }
        }
        tickets.clear();
        world = null;
        paint = false;
    }

    private void removeStar() {
        starGeneration++;
        turning.removeAll(starMarker);
        removeAll(starMarker);
        starRing.forEach((block, data) -> block.setBlockData(data, false));
        starRing.clear();
    }

    private static void removeAll(List<Entity> entities) {
        for (Entity entity : entities) {
            if (entity.isValid()) {
                entity.remove();
            }
        }
        entities.clear();
    }

    private void keepLoaded(Location pad) {
        int chunkX = pad.getBlockX() >> 4;
        int chunkZ = pad.getBlockZ() >> 4;
        if (tickets.add(((long) chunkZ << 32) | (chunkX & 0xFFFFFFFFL))) {
            world.addPluginChunkTicket(chunkX, chunkZ, plugin);
        }
    }

    /** A path point stands one block above the centre of its 3x3 pad. */
    private static Block padBlock(Location pad) {
        return pad.getBlock().getRelative(BlockFace.DOWN);
    }

    private static void paintPad(Block centre, BoardSpaceType type) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block block = centre.getRelative(dx, 0, dz);
                if (block.getType().isOccluding()) {
                    block.setType(padMaterial(type, dx, dz), false);
                }
            }
        }
    }

    private static Material padMaterial(BoardSpaceType type, int dx, int dz) {
        boolean centre = dx == 0 && dz == 0;
        return switch (type) {
            case COIN -> centre ? Material.GOLD_BLOCK : Material.LIME_CONCRETE;
            case LUCKY -> centre ? Material.WHITE_CONCRETE : Material.LIGHT_BLUE_CONCRETE;
            case EVENT -> centre ? Material.WHITE_CONCRETE : Material.MAGENTA_CONCRETE;
            case TRAP -> centre ? Material.BLACK_CONCRETE : Material.RED_CONCRETE;
            default -> ((dx + dz) & 1) == 0 ? Material.BLACK_CONCRETE : Material.WHITE_CONCRETE;
        };
    }

    /** An upright icon at the current turn: a path point keeps the setup player's look, which would tilt it. */
    private ItemDisplay spawnItem(Location pad, String model, double height, float scale) {
        ItemStack icon = new ItemStack(Material.PAPER);
        icon.editMeta(meta -> meta.setItemModel(new NamespacedKey("mcparty", model)));
        Location at = new Location(world, pad.getX(), pad.getY() + height, pad.getZ());
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(icon);
            d.setBillboard(Display.Billboard.FIXED);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(transformation(scale, angle));
            d.setBrightness(FULL_BRIGHT);
            d.setPersistent(false);
            d.setShadowRadius(0f);
            d.setViewRange(2.0f);
        });
    }

    private TextDisplay spawnPrice(Location pad, Component price) {
        return world.spawn(pad.clone().add(0.0, PRICE_Y, 0.0), TextDisplay.class, d -> {
            d.text(price);
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(false);
            d.setDefaultBackground(false);
            d.setBackgroundColor(PRICE_BACKGROUND);
            d.setTransformation(transformation(PRICE_SCALE, 0f));
            d.setBrightness(FULL_BRIGHT);
            d.setPersistent(false);
            d.setViewRange(1.0f);
        });
    }

    private static Transformation transformation(float scale, float yaw) {
        return new Transformation(
                new Vector3f(),
                new AxisAngle4f(yaw, 0f, 1f, 0f),
                new Vector3f(scale, scale, scale),
                new AxisAngle4f()
        );
    }

    private static String model(BoardSpaceType type) {
        return switch (type) {
            case COIN -> "space_coin";
            case LUCKY -> "space_lucky";
            case EVENT -> "space_event";
            case TRAP -> "space_trap";
            case FINISH -> "space_finish";
            default -> null;
        };
    }
}
