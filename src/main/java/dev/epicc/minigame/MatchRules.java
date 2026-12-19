package dev.epicc.minigame;

/**
 * What a match lets its players do. Everything that changes the arena or steps outside the game's flow starts
 * denied and a game opts in. {@link MinigameEventBus} applies the rules before the session's hook runs, so a
 * session can still cancel what a rule allows, or act on input a rule denied (Hot Potato throws on a denied drop).
 * <p>
 * Breaking, placing, block use, damage and the inventory lock define a game and come from code only; the tuning
 * rules can be overridden per game id in {@code config.yml} ({@link Overrides}).
 *
 * @param damage              players can be hurt; off cancels all damage, and with it vanilla knockback
 * @param fallDamage          party worlds cancel fall damage unless a match turns it back on
 * @param inventoryLocked     items can neither be moved around the inventory nor swapped between hands
 * @param breaking            blocks inside the arena can be broken (the session may still filter)
 * @param placing             blocks can be placed, buckets emptied and filled
 * @param blockUse            right click on doors, chests, levers, tables and the like, and pressure plates
 * @param drops               items can be dropped
 * @param pickups             items can be picked up
 * @param collision           players push each other
 * @param knockbackHorizontal multiplier of every knockback a match player takes, vanilla or {@link Shove}
 * @param knockbackVertical   multiplier of its upward part
 * @param regen               natural health regeneration
 * @param nameTags            name tags show above players
 */
public record MatchRules(
        boolean damage,
        boolean fallDamage,
        boolean inventoryLocked,
        boolean breaking,
        boolean placing,
        boolean blockUse,
        boolean drops,
        boolean pickups,
        boolean collision,
        double knockbackHorizontal,
        double knockbackVertical,
        boolean regen,
        boolean nameTags
) {

    public static Builder builder() {
        return new Builder();
    }

    /** These rules with the tuning a server set for the game; the rules that define the game stay. */
    public MatchRules with(Overrides overrides) {
        return new MatchRules(
                damage,
                overrides.fallDamage() != null ? overrides.fallDamage() : fallDamage,
                inventoryLocked,
                breaking,
                placing,
                blockUse,
                drops,
                pickups,
                overrides.collision() != null ? overrides.collision() : collision,
                overrides.knockbackHorizontal() != null ? overrides.knockbackHorizontal() : knockbackHorizontal,
                overrides.knockbackVertical() != null ? overrides.knockbackVertical() : knockbackVertical,
                overrides.regen() != null ? overrides.regen() : regen,
                overrides.nameTags() != null ? overrides.nameTags() : nameTags
        );
    }

    /** {@code minigame.<id>.rules} of {@code config.yml}; null keeps the game's own value. */
    public record Overrides(
            Boolean collision,
            Double knockbackHorizontal,
            Double knockbackVertical,
            Boolean fallDamage,
            Boolean regen,
            Boolean nameTags
    ) {
        public static final Overrides NONE = new Overrides(null, null, null, null, null, null);
    }

    public static final class Builder {

        private boolean damage;
        private boolean fallDamage;
        private boolean inventoryLocked;
        private boolean breaking;
        private boolean placing;
        private boolean blockUse;
        private boolean drops;
        private boolean pickups;
        private boolean collision = true;
        private double knockbackHorizontal = 1.0;
        private double knockbackVertical = 1.0;
        private boolean regen = true;
        private boolean nameTags = true;

        private Builder() {
        }

        public Builder damage() {
            damage = true;
            return this;
        }

        public Builder fallDamage() {
            fallDamage = true;
            return this;
        }

        public Builder inventoryLocked() {
            inventoryLocked = true;
            return this;
        }

        public Builder breaking() {
            breaking = true;
            return this;
        }

        public Builder placing() {
            placing = true;
            return this;
        }

        public Builder blockUse() {
            blockUse = true;
            return this;
        }

        public Builder drops() {
            drops = true;
            return this;
        }

        public Builder pickups() {
            pickups = true;
            return this;
        }

        public Builder noCollision() {
            collision = false;
            return this;
        }

        public Builder noNameTags() {
            nameTags = false;
            return this;
        }

        public MatchRules build() {
            return new MatchRules(damage, fallDamage, inventoryLocked, breaking, placing, blockUse, drops, pickups,
                    collision, knockbackHorizontal, knockbackVertical, regen, nameTags);
        }
    }
}
