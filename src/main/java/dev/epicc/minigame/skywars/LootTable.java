package dev.epicc.minigame.skywars;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chest loot: {@code always}, plus a number of weighted entries, each at most once per chest.
 */
public record LootTable(int minRolls, int maxRolls, List<Entry> entries, List<Loot> always) {

    private static final Pattern LOOT = Pattern.compile("([a-z0-9_]+)(?::(\\d+))?(?:@([a-z_]+):(\\d+))?");

    /** One stack, written {@code item[:amount][@enchantment:level]}. */
    public record Loot(String item, int amount, String enchantment, int level) {

        public static Loot parse(String text) {
            Matcher matcher = LOOT.matcher(text.trim());
            if (!matcher.matches()) {
                throw new IllegalArgumentException("expected item[:amount][@enchantment:level], got '" + text + "'");
            }
            int amount = matcher.group(2) == null ? 1 : Integer.parseInt(matcher.group(2));
            int level = matcher.group(4) == null ? 0 : Integer.parseInt(matcher.group(4));
            return new Loot(matcher.group(1), amount, matcher.group(3), level);
        }

        /** @throws IllegalArgumentException for an item or enchantment that does not exist */
        public ItemStack stack() {
            Material material = Material.matchMaterial(item);
            if (material == null || !material.isItem()) {
                throw new IllegalArgumentException("unknown item '" + item + "'");
            }
            ItemStack stack = new ItemStack(material, amount);
            if (enchantment == null) {
                return stack;
            }
            Enchantment enchant = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
                    .get(Key.key(enchantment));
            if (enchant == null) {
                throw new IllegalArgumentException("unknown enchantment '" + enchantment + "'");
            }
            stack.editMeta(meta -> {
                if (meta instanceof EnchantmentStorageMeta book) {
                    book.addStoredEnchant(enchant, level, true);
                } else {
                    meta.addEnchant(enchant, level, true);
                }
            });
            return stack;
        }
    }

    /** Stacks that come together, written {@code "<weight> <stack>[, <stack>...]"}. */
    public record Entry(int weight, List<Loot> items) {

        public static Entry parse(String text) {
            String[] parts = text.trim().split("\\s+", 2);
            if (parts.length < 2 || !parts[0].matches("[1-9]\\d{0,5}")) {
                throw new IllegalArgumentException("expected '<weight> <item>', got '" + text + "'");
            }
            return new Entry(Integer.parseInt(parts[0]),
                    Arrays.stream(parts[1].split(",")).map(Loot::parse).toList());
        }
    }

    public List<Loot> roll(Random random) {
        List<Loot> loot = new ArrayList<>(always);
        List<Entry> pool = new ArrayList<>(entries);
        int rolls = random.nextInt(minRolls, maxRolls + 1);
        for (int i = 0; i < rolls && !pool.isEmpty(); i++) {
            int pick = random.nextInt(pool.stream().mapToInt(Entry::weight).sum());
            int index = 0;
            while (pick >= pool.get(index).weight()) {
                pick -= pool.get(index).weight();
                index++;
            }
            loot.addAll(pool.remove(index).items());
        }
        return loot;
    }
}
