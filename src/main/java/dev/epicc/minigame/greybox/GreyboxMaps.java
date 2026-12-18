package dev.epicc.minigame.greybox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Demo maps by map key (minigame id, or {@code <minigame>@<variant>} for a further map), for
 * {@code /partyadmin greybox generate}. A map is built only when asked for.
 */
public final class GreyboxMaps {

    private static final Map<String, Supplier<GreyboxMap>> MAPS = new LinkedHashMap<>();

    static {
        MAPS.put(SpeedRaceCanyon.ID, SpeedRaceCanyon::build);
        MAPS.put(RedLightLane.ID, RedLightLane::build);
        MAPS.put(ShootingRangeFarm.ID, ShootingRangeFarm::build);
        MAPS.put(LaserTagYard.ID, LaserTagYard::build);
        MAPS.put(WorldTree.ID, WorldTree::build);
        MAPS.put(BlockJumpWorkshop.ID, BlockJumpWorkshop::build);
        MAPS.put(SkywarsCrystalIsles.ID, SkywarsCrystalIsles::build);
        MAPS.put(WardenRun.ID, WardenRun::build);
        MAPS.put(AntwarNest.ID, AntwarNest::build);
        MAPS.put(BrawlPit.ID, BrawlPit::build);
        MAPS.put(LaserTagShipyard.ID, LaserTagShipyard::build);
        MAPS.put(LaserTagRooftops.ID, LaserTagRooftops::build);
        MAPS.put(SpeedRacePass.ID, SpeedRacePass::build);
        MAPS.put(SpeedRaceSite.ID, SpeedRaceSite::build);
        MAPS.put(ShootingRangeMine.ID, ShootingRangeMine::build);
        MAPS.put(SkywarsMesa.ID, SkywarsMesa::build);
        MAPS.put(HotPotatoPier.ID, HotPotatoPier::build);
        MAPS.put(HotPotatoRink.ID, HotPotatoRink::build);
        MAPS.put(SpleefSky.ID, SpleefSky::build);
        MAPS.put(SumoRing.ID, SumoRing::build);
        MAPS.put(ChairHall.ID, ChairHall::build);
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
