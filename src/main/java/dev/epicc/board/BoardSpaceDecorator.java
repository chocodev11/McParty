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
 * static pin icon ({@code mcparty:space_<type>}). The Star gets a turning star, a price tag and a white ring on
 * its pad, all moved with it. Every marked pad's chunk keeps a plugin ticket, because the displays are not
 * persistent and would vanish with an unloaded chunk.
 */
public final class BoardSpaceDecorator {

    /** Lowest height that clears a standing player and their first-person camera. */
    private static final double PIN_Y = 2.40;
    private static final double STAR_Y = 3.00;
    private static final double PRICE_Y = 1.95;
    private static final float STAR_SCALE = 1.25f;
    private static final float PRICE_SCALE = 1.6f;
    private static final long STAR_TURN_TICKS = 10L;
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    private static final Color PRICE_BACKGROUND = Color.fromARGB(0xC0, 0x12, 0x14, 0x1C);

    private final JavaPlugin plugin;
    private final List<Entity> spawned = new ArrayList<>();
    private final List<Entity> starMarker = new ArrayList<>();
    /** Original blocks of the Star's white ring, put back when it moves. */
    private final Map<Block, BlockData> starRing = new LinkedHashMap<>();
    private final Set<Long> tickets = new HashSet<>();
    private World world;
    private boolean paint;
    private ItemDisplay star;
    private BukkitTask turnTask;
    private float starAngle;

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

        List<Location> points = slot.path().points();
        for (int i = 0; i < points.size(); i++) {
            BoardSpaceType type = layout.typeAt(i);
            String model = model(type);
            if (model == null) {
                continue;
            }
            Location pad = points.get(i);
            if (paint) {
                paintPad(padBlock(pad), type);
            }
            spawned.add(spawnItem(pad, model, PIN_Y, 1.0f, Display.Billboard.VERTICAL));
            keepLoaded(pad);
        }
    }

    /** Moves the Star marker onto {@code pad}; {@code null} only removes it. */
    public void showStar(Location pad, Component price) {
        removeStar();
        if (pad == null || world == null) {
            return;
        }
        star = spawnItem(pad, "space_star", STAR_Y, STAR_SCALE, Display.Billboard.FIXED);
        starMarker.add(star);
        starMarker.add(spawnPrice(pad, price));
        if (paint) {
            Block centre = padBlock(pad);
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
        keepLoaded(pad);
        // A quarter turn per step, interpolated by the client: two packets a second
        turnTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (star == null || !star.isValid()) {
                return;
            }
            starAngle += (float) (Math.PI / 2);
            star.setInterpolationDelay(0);
            star.setInterpolationDuration((int) STAR_TURN_TICKS);
            star.setTransformation(transformation(STAR_SCALE, starAngle));
        }, STAR_TURN_TICKS, STAR_TURN_TICKS);
    }

    public void clear() {
        removeStar();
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
        if (turnTask != null) {
            turnTask.cancel();
            turnTask = null;
        }
        star = null;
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

    private ItemDisplay spawnItem(Location pad, String model, double height, float scale,
                                  Display.Billboard billboard) {
        ItemStack icon = new ItemStack(Material.PAPER);
        icon.editMeta(meta -> meta.setItemModel(new NamespacedKey("mcparty", model)));
        return world.spawn(pad.clone().add(0.0, height, 0.0), ItemDisplay.class, d -> {
            d.setItemStack(icon);
            d.setBillboard(billboard);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(transformation(scale, 0f));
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
