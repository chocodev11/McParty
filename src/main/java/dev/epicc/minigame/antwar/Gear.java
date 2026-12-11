package dev.epicc.minigame.antwar;

/**
 * How far a player has climbed the two gear ladders. Iron: sword, chestplate, leggings, boots, helmet, shield.
 * Diamond: sword, chestplate, a faster pickaxe.
 */
public record Gear(int iron, int diamond) {

    public static final int IRON_STEPS = 6;
    public static final int DIAMOND_STEPS = 3;
    public static final Gear NONE = new Gear(0, 0);

    public Gear addIron() {
        return new Gear(Math.min(IRON_STEPS, iron + 1), diamond);
    }

    public Gear addDiamond() {
        return new Gear(iron, Math.min(DIAMOND_STEPS, diamond + 1));
    }

    /** A death costs the best piece: the last diamond step, or the last iron one. */
    public Gear loseTop() {
        return diamond > 0 ? new Gear(iron, diamond - 1) : new Gear(Math.max(0, iron - 1), 0);
    }

    /** 0 stone, 1 iron, 2 diamond. */
    public int swordTier() {
        return diamond >= 1 ? 2 : iron >= 1 ? 1 : 0;
    }

    /** 0 none, 1 iron, 2 diamond. */
    public int chestplateTier() {
        return diamond >= 2 ? 2 : iron >= 2 ? 1 : 0;
    }

    public boolean leggings() {
        return iron >= 3;
    }

    public boolean boots() {
        return iron >= 4;
    }

    public boolean helmet() {
        return iron >= 5;
    }

    public boolean shield() {
        return iron >= 6;
    }

    public int pickaxeEfficiency() {
        return diamond >= 3 ? 2 : 1;
    }
}
