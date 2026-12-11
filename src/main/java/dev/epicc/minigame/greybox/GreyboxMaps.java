package dev.epicc.minigame.greybox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Demo maps of the minigames that have no code yet, by minigame id, for
 * {@code /partyadmin greybox generate}. A map is built only when asked for.
 */
public final class GreyboxMaps {

    private static final Map<String, Supplier<GreyboxMap>> MAPS = new LinkedHashMap<>();

    static {
        MAPS.put(SpeedRaceCanyon.ID, SpeedRaceCanyon::build);
        MAPS.put(ShootingRangeFarm.ID, ShootingRangeFarm::build);
        MAPS.put(LaserTagYard.ID, LaserTagYard::build);
        MAPS.put(SummitRuins.ID, SummitRuins::build);
        MAPS.put(BlockJumpWorkshop.ID, BlockJumpWorkshop::build);
        MAPS.put(SkywarsCrystalIsles.ID, SkywarsCrystalIsles::build);
        MAPS.put(WardenAncientCity.ID, WardenAncientCity::build);
        MAPS.put(AntwarNest.ID, AntwarNest::build);
    }

    private GreyboxMaps() {
    }

    public static List<String> ids() {
        return List.copyOf(MAPS.keySet());
    }

    public static Optional<GreyboxMap> build(String id) {
        return Optional.ofNullable(MAPS.get(id)).map(Supplier::get);
    }
}
