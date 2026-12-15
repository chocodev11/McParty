package dev.epicc.board;

import dev.epicc.config.MessageService;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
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
import java.util.List;

/**
 * Spawns temporary non-persistent floating markers above special board spaces (coins, lucky ? cubes,
 * events, traps, finish flag) and the movable Star space, and gently spins the icon displays.
 */
public final class BoardSpaceDecorator {

    private static final double LABEL_Y = 3.15;
    private static final double ICON_Y = 2.35;

    private final JavaPlugin plugin;
    private final MessageService messages;
    private final List<Entity> spawned = new ArrayList<>();
    private final List<ItemDisplay> spinningIcons = new ArrayList<>();
    private final List<Entity> starMarker = new ArrayList<>();
    private BukkitTask spinTask;
    private float angle;

    public BoardSpaceDecorator(JavaPlugin plugin, MessageService messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    public void decorate(BoardSlot slot, BoardSpaceLayout layout) {
        clear();
        if (slot == null || slot.path().isEmpty() || layout == null) {
            return;
        }
        World world = slot.world();
        if (world == null) {
            return;
        }

        List<Location> points = slot.path().points();
        for (int i = 0; i < points.size(); i++) {
            BoardSpaceType type = layout.typeAt(i);
            if (type == BoardSpaceType.NORMAL || type == BoardSpaceType.START) {
                continue;
            }
            Location pad = points.get(i);
            String labelKey = labelKey(type);
            if (labelKey != null) {
                spawned.add(spawnLabel(world, pad, messages.get(labelKey)));
            }
            ItemStack icon = iconFor(type);
            if (icon != null) {
                spawned.add(spawnIcon(world, pad, icon));
            }
        }
        startSpinning();
    }

    /** Moves the Star marker onto {@code pad}; {@code null} only removes it. */
    public void showStar(Location pad, Component label) {
        removeAll(starMarker);
        if (pad == null || pad.getWorld() == null) {
            return;
        }
        starMarker.add(spawnLabel(pad.getWorld(), pad, label));
        starMarker.add(spawnIcon(pad.getWorld(), pad, new ItemStack(Material.NETHER_STAR)));
        startSpinning();
    }

    private static TextDisplay spawnLabel(World world, Location pad, Component label) {
        return world.spawn(pad.clone().add(0.0, LABEL_Y, 0.0), TextDisplay.class, d -> {
            d.text(label);
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setDefaultBackground(false);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0x66, 0, 0, 0));
            d.setPersistent(false);
            d.setViewRange(1.0f);
        });
    }

    private ItemDisplay spawnIcon(World world, Location pad, ItemStack icon) {
        ItemDisplay itemDisplay = world.spawn(pad.clone().add(0.0, ICON_Y, 0.0), ItemDisplay.class, d -> {
            d.setItemStack(icon);
            d.setBillboard(Display.Billboard.FIXED);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(
                    new Vector3f(),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(0.75f, 0.75f, 0.75f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            d.setPersistent(false);
            d.setShadowRadius(0f);
            d.setViewRange(1.0f);
        });
        spinningIcons.add(itemDisplay);
        return itemDisplay;
    }

    private void startSpinning() {
        if (spinTask == null && !spinningIcons.isEmpty()) {
            spinTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                angle += 0.14f;
                float bob = (float) Math.sin(angle * 1.3f) * 0.12f;
                for (ItemDisplay display : spinningIcons) {
                    if (!display.isValid()) {
                        continue;
                    }
                    display.setInterpolationDelay(0);
                    display.setInterpolationDuration(2);
                    display.setTransformation(new Transformation(
                            new Vector3f(0f, bob, 0f),
                            new AxisAngle4f(angle, 0f, 1f, 0f),
                            new Vector3f(0.75f, 0.75f, 0.75f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                }
            }, 2L, 2L);
        }
    }

    public void clear() {
        if (spinTask != null) {
            spinTask.cancel();
            spinTask = null;
        }
        removeAll(spawned);
        removeAll(starMarker);
        spinningIcons.clear();
    }

    private void removeAll(List<Entity> entities) {
        for (Entity entity : entities) {
            spinningIcons.remove(entity);
            if (entity.isValid()) {
                entity.remove();
            }
        }
        entities.clear();
    }

    private static String labelKey(BoardSpaceType type) {
        return switch (type) {
            case COIN -> "board.space-label-coin";
            case LUCKY -> "board.space-label-lucky";
            case EVENT -> "board.space-label-event";
            case TRAP -> "board.space-label-trap";
            case FINISH -> "board.space-label-finish";
            default -> null;
        };
    }

    private static ItemStack iconFor(BoardSpaceType type) {
        return switch (type) {
            case COIN -> new ItemStack(Material.GOLD_BLOCK);
            case LUCKY -> customPaper("power_up_box");
            case EVENT -> new ItemStack(Material.ENDER_EYE);
            case TRAP -> new ItemStack(Material.TNT);
            case FINISH -> customPaper("finish_flag");
            default -> null;
        };
    }

    private static ItemStack customPaper(String model) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> meta.setItemModel(new NamespacedKey("mcparty", model)));
        return stack;
    }
}
