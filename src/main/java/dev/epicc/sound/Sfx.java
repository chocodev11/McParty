package dev.epicc.sound;

/**
 * Every sound cue of the plugin, by its key in {@code sounds.yml}. Keys are as stable as message keys: servers
 * keep their own file, so a renamed key silently falls back to the bundled cue.
 */
public enum Sfx {

    UI_CLICK("ui.click"),
    UI_OPEN("ui.open"),
    UI_SELECT("ui.select"),
    UI_BACK("ui.back"),
    UI_TOGGLE("ui.toggle"),
    UI_CONFIRM("ui.confirm"),
    UI_READY("ui.ready"),
    UI_DENY("ui.deny"),

    LOBBY_COUNTDOWN("lobby.countdown"),
    LOBBY_QUEUE_TICK("lobby.queue-tick"),
    LOBBY_PARTY_START("lobby.party-start"),
    LOBBY_WARP("lobby.warp"),

    PARKOUR_START("parkour.start"),
    PARKOUR_RESTART("parkour.restart"),
    PARKOUR_LAUNCH("parkour.launch"),
    PARKOUR_FINISH("parkour.finish"),

    RECORD_PERSONAL_BEST("record.personal-best"),
    RECORD_SERVER("record.server"),

    ECONOMY_COIN_TICK("economy.coin-tick"),
    ECONOMY_COIN_LAND("economy.coin-land"),
    ECONOMY_PURCHASE("economy.purchase"),
    ECONOMY_ITEM_USE("economy.item-use"),
    ECONOMY_STEAL("economy.steal"),
    ECONOMY_BOUNTY_PLACED("economy.bounty-placed"),

    BOARD_DICE_SPIN("board.dice-spin"),
    BOARD_DICE_SETTLE("board.dice-settle"),
    BOARD_HOP("board.hop"),
    BOARD_HOP_LAND("board.hop-land"),
    BOARD_SPACE_LUCKY("board.space-lucky"),
    BOARD_SPACE_BOOST("board.space-boost"),
    BOARD_SPACE_TRAP_COINS("board.space-trap-coins"),
    BOARD_SPACE_TRAP_BACK("board.space-trap-back"),
    BOARD_EVENT_RAIN("board.event-rain"),
    BOARD_EVENT_SWAP("board.event-swap"),
    BOARD_EVENT_HEIST("board.event-heist"),
    BOARD_EVENT_GUST("board.event-gust"),
    BOARD_STAR_BUY("board.star-buy"),
    BOARD_SPOTLIGHT("board.spotlight"),
    BOARD_RECAP_HOP("board.recap-hop"),
    BOARD_RECAP_GAIN("board.recap-gain"),
    BOARD_RECAP_LOSS("board.recap-loss"),
    BOARD_FINALE("board.finale"),
    BOARD_PODIUM("board.podium"),
    BOARD_PUNISHMENT("board.punishment"),

    MINIGAME_REVEAL_TICK("minigame.reveal-tick"),
    MINIGAME_REVEAL("minigame.reveal"),
    MINIGAME_COUNTDOWN("minigame.countdown"),
    MINIGAME_GO("minigame.go"),
    MINIGAME_CLOCK("minigame.clock"),
    MINIGAME_CLOCK_LAST("minigame.clock-last"),
    MINIGAME_HOLD_OVER("minigame.hold-over"),
    MINIGAME_RESPAWN("minigame.respawn"),
    MINIGAME_ELIMINATED("minigame.eliminated"),
    MINIGAME_PLACE_FIRST("minigame.place-first"),
    MINIGAME_PLACE_PODIUM("minigame.place-podium"),
    MINIGAME_PLACE_OTHER("minigame.place-other"),
    MINIGAME_CHECKPOINT("minigame.checkpoint"),
    MINIGAME_FINISH("minigame.finish"),
    MINIGAME_COIN("minigame.coin"),
    MINIGAME_POWERUP("minigame.powerup"),
    MINIGAME_POWERUP_SPAWN("minigame.powerup-spawn"),
    MINIGAME_TNT("minigame.tnt"),

    COMBAT_SHOVE("combat.shove"),
    COMBAT_HIT_CONFIRM("combat.hit-confirm"),
    COMBAT_KILL("combat.kill"),
    COMBAT_DEATH("combat.death"),

    GAME_ELYTRA_LAUNCH("game.elytra.launch"),
    GAME_ELYTRA_RING("game.elytra.ring"),
    GAME_ELYTRA_RING_CENTER("game.elytra.ring-center"),

    GAME_HOT_POTATO_FUSE("game.hot-potato.fuse"),
    GAME_HOT_POTATO_EXPLODE("game.hot-potato.explode"),
    GAME_HOT_POTATO_CAUGHT("game.hot-potato.caught"),
    GAME_HOT_POTATO_PASSED("game.hot-potato.passed"),
    GAME_HOT_POTATO_TEA("game.hot-potato.tea"),
    GAME_HOT_POTATO_THROW("game.hot-potato.throw"),

    GAME_LASER_TAG_FRENZY("game.laser-tag.frenzy"),
    GAME_LASER_TAG_SHOT("game.laser-tag.shot"),
    GAME_LASER_TAG_ZAP("game.laser-tag.zap"),
    GAME_LASER_TAG_TAGGED("game.laser-tag.tagged"),
    GAME_LASER_TAG_SMOKE("game.laser-tag.smoke"),
    GAME_LASER_TAG_SMOKE_HISS("game.laser-tag.smoke-hiss"),
    GAME_LASER_TAG_JUMP_PAD("game.laser-tag.jump-pad"),

    GAME_COLOR_CHAOS_REPAINT("game.color-chaos.repaint"),
    GAME_COLOR_CHAOS_CALL("game.color-chaos.call"),
    GAME_COLOR_CHAOS_DROP("game.color-chaos.drop"),
    GAME_COLOR_CHAOS_GLIDE("game.color-chaos.glide"),
    GAME_COLOR_CHAOS_SPLASH("game.color-chaos.splash"),

    GAME_SPLEEF_CREEPER("game.spleef.creeper"),
    GAME_SPLEEF_SUGAR("game.spleef.sugar"),

    GAME_ANTWAR_REVEAL("game.antwar.reveal"),
    GAME_ANTWAR_ORE("game.antwar.ore"),
    GAME_ANTWAR_QUEEN_HIT("game.antwar.queen-hit"),
    GAME_ANTWAR_QUEEN_ALARM("game.antwar.queen-alarm"),
    GAME_ANTWAR_SCOUT("game.antwar.scout"),

    GAME_HOPPER_STEP("game.hopper.step"),
    GAME_HOPPER_BLOCK("game.hopper.block"),
    GAME_HOPPER_HAT("game.hopper.hat"),
    GAME_HOPPER_FLAG("game.hopper.flag"),

    GAME_CHAIRS_MUSIC_STOP("game.chairs.music-stop"),
    GAME_CHAIRS_SEATS("game.chairs.seats"),
    GAME_CHAIRS_LEFT_SEAT("game.chairs.left-seat"),
    GAME_CHAIRS_SIT("game.chairs.sit"),
    GAME_CHAIRS_SEAT_TAKEN("game.chairs.seat-taken"),
    GAME_CHAIRS_SEAT_UP("game.chairs.seat-up"),
    GAME_CHAIRS_ROUND_END("game.chairs.round-end"),

    GAME_KOTH_CAPTURE("game.koth.capture"),

    GAME_SHOOTING_RANGE_GOLDEN("game.shooting-range.golden"),
    GAME_SHOOTING_RANGE_HIT("game.shooting-range.hit"),
    GAME_SHOOTING_RANGE_HIT_GOLDEN("game.shooting-range.hit-golden"),
    GAME_SHOOTING_RANGE_HIT_PENALTY("game.shooting-range.hit-penalty"),

    GAME_SKYWARS_CAGE("game.skywars.cage"),
    GAME_SKYWARS_PVP("game.skywars.pvp"),

    GAME_SPEED_RACE_PAD("game.speed-race.pad"),

    GAME_RED_LIGHT_GREEN("game.red-light.green"),
    GAME_RED_LIGHT_AMBER("game.red-light.amber"),
    GAME_RED_LIGHT_RED("game.red-light.red"),

    GAME_SUMO_SHRINK_START("game.sumo.shrink-start"),
    GAME_SUMO_SHRINK_WARN("game.sumo.shrink-warn"),
    GAME_SUMO_SHRINK("game.sumo.shrink"),

    GAME_WARDEN_HEARTBEAT("game.warden.heartbeat"),
    GAME_WARDEN_EMERGE("game.warden.emerge"),
    GAME_WARDEN_ROAR("game.warden.roar"),
    GAME_WARDEN_STEP("game.warden.step"),
    GAME_WARDEN_TEAR("game.warden.tear"),
    GAME_WARDEN_FLINCH("game.warden.flinch"),
    GAME_WARDEN_STRIKE("game.warden.strike"),
    GAME_WARDEN_SHRIEK("game.warden.shriek"),
    GAME_WARDEN_FIRECRACKER("game.warden.firecracker"),
    GAME_WARDEN_BOOST("game.warden.boost");

    private final String key;

    Sfx(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
