package dev.epicc.minigame;

import net.kyori.adventure.util.TriState;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;

/**
 * Snapshots and restores a player's inventory, gamemode, flying state, and attributes.
 */
public final class PlayerStateSnapshot {

    /** What vanilla gives a player who has just spawned. */
    private static final float START_SATURATION = 5.0f;

    private final ItemStack[] contents;
    private final ItemStack[] armor;
    private final ItemStack offHand;
    private final GameMode gameMode;
    /** Base max health; Antwar raises it, so it is restored before health. */
    private final double maxHealth;
    private final double health;
    private final boolean glowing;
    private final int foodLevel;
    private final float exp;
    private final int level;
    private final float walkSpeed;
    private final float flySpeed;
    private final boolean allowFlight;
    private final boolean isFlying;
    private final Collection<PotionEffect> activePotionEffects;

    private PlayerStateSnapshot(Player player) {
        this.contents = cloneItemStacks(player.getInventory().getContents());
        this.armor = cloneItemStacks(player.getInventory().getArmorContents());
        this.offHand = player.getInventory().getItemInOffHand().clone();
        this.gameMode = player.getGameMode();
        AttributeInstance maxHealthAttribute = player.getAttribute(Attribute.MAX_HEALTH);
        this.maxHealth = maxHealthAttribute == null ? Double.NaN : maxHealthAttribute.getBaseValue();
        this.health = player.getHealth();
        this.glowing = player.isGlowing();
        this.foodLevel = player.getFoodLevel();
        this.exp = player.getExp();
        this.level = player.getLevel();
        this.walkSpeed = player.getWalkSpeed();
        this.flySpeed = player.getFlySpeed();
        this.allowFlight = player.getAllowFlight();
        this.isFlying = player.isFlying();
        this.activePotionEffects = new ArrayList<>(player.getActivePotionEffects());
    }

    public static PlayerStateSnapshot capture(Player player) {
        return new PlayerStateSnapshot(player);
    }

    /**
     * Clears inventory, removes active potion effects, and sets player to SURVIVAL mode for a new phase.
     */
    public static void preparePhase(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        // An open chest would hand its cursor item back after the inventory was restored
        player.closeInventory();
        player.getInventory().clear();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setFireTicks(0);
        player.setVisualFire(TriState.NOT_SET);
        player.setGlowing(false);
        try {
            player.setHealth(player.getMaxHealth());
        } catch (Exception ignored) {
        }
        player.setFoodLevel(20);
        // Left over from the phase before, it would decide how fast each player heals in a fight
        player.setSaturation(START_SATURATION);
        player.setExhaustion(0.0f);
    }

    public void restore(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }

        player.getInventory().clear();
        player.getInventory().setContents(cloneItemStacks(contents));
        player.getInventory().setArmorContents(cloneItemStacks(armor));
        player.getInventory().setItemInOffHand(offHand != null ? offHand.clone() : null);

        player.setGameMode(gameMode);
        AttributeInstance maxHealthAttribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealthAttribute != null && Double.isFinite(maxHealth)) {
            maxHealthAttribute.setBaseValue(maxHealth);
        }
        player.setGlowing(glowing);
        try {
            player.setHealth(Math.min(health, player.getMaxHealth()));
        } catch (Exception ignored) {
        }
        player.setFoodLevel(foodLevel);
        player.setExp(exp);
        player.setLevel(level);
        player.setWalkSpeed(walkSpeed);
        player.setFlySpeed(flySpeed);
        player.setAllowFlight(allowFlight);
        player.setFlying(isFlying);

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        for (PotionEffect effect : activePotionEffects) {
            player.addPotionEffect(effect);
        }
    }

    private static ItemStack[] cloneItemStacks(ItemStack[] original) {
        if (original == null) {
            return new ItemStack[0];
        }
        ItemStack[] copy = new ItemStack[original.length];
        for (int i = 0; i < original.length; i++) {
            if (original[i] != null) {
                copy[i] = original[i].clone();
            }
        }
        return copy;
    }
}
