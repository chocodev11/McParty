package dev.epicc.minigame.greybox;

/** Block state strings for the shapes a greybox map needs, so no blueprint spells a property by hand. */
public final class Blocks {

    private Blocks() {
    }

    /** {@code ascent} is the direction you walk up the steps, which is the stair's {@code facing}. */
    public static String stairs(String id, Facing ascent, boolean upsideDown) {
        return id + "[facing=" + ascent.id() + ",half=" + (upsideDown ? "top" : "bottom") + "]";
    }

    public static String slab(String id, boolean top) {
        return id + "[type=" + (top ? "top" : "bottom") + "]";
    }

    public static String axis(String id, char axis) {
        return id + "[axis=" + axis + "]";
    }

    /** {@code facing} points away from the wall the ladder is mounted on. */
    public static String ladder(Facing facing) {
        return "ladder[facing=" + facing.id() + "]";
    }

    public static String chest(Facing facing) {
        return "chest[facing=" + facing.id() + "]";
    }

    public static String hanging(String lantern) {
        return lantern + "[hanging=true]";
    }

    public static String carpet(String color) {
        return color + "_carpet";
    }
}
