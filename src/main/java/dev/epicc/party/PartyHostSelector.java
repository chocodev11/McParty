package dev.epicc.party;

import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Predicate;

/** Preserves insertion order when selecting a replacement waiting-room host. */
public final class PartyHostSelector {
    private PartyHostSelector() {}

    public static UUID firstRemaining(LinkedHashMap<UUID, ?> members, Predicate<UUID> eligible) {
        return members.keySet().stream().filter(eligible).findFirst().orElse(null);
    }
}
