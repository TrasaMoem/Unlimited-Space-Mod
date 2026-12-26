package com.modscreating.unlimitedspace.core.nav;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.stars.StarSystem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Pure-domain locator that picks a RANDOM planet of a requested {@link PlanetType} across
 * the procedural galaxy, remembering which planets were already visited in this session so
 * repeated calls cycle through distinct worlds (the visited set resets once exhausted).
 *
 * <p>Planets are discovered lazily in bounded batches of systems; the discovered candidate
 * list is cached per (world seed, type). No Minecraft types are referenced here.
 */
public final class PlanetTypeLocator {

    /** Max systems scanned per call (keeps a single command invocation bounded). */
    private static final int MAX_SYSTEMS_SCANNED_PER_CALL = 384;
    private static final int SCAN_BATCH = 32;
    /** Stop scanning early once this many unvisited candidates are known. */
    private static final int ENOUGH_UNVISITED = 12;
    /** Hard upper bound on systems ever scanned for a (seed, type) pair. */
    private static final int MAX_SYSTEM_SCAN = 8192;

    private static final Random RANDOM = new Random();

    /** Canonical coordinates of one planet: the system index and its object index in the
     *  system's canonical celestial-object list (suitable for {@code DestinationResolver}). */
    public record PlanetRef(int systemIndex, int objectIndex, String planetId) {}

    private record Key(long worldSeed, PlanetType type) {}

    private static final class State {
        int nextSystem;
        final List<PlanetRef> candidates = new ArrayList<>();
        final Set<PlanetRef> visited = new HashSet<>();

        int unvisitedCount() {
            int n = 0;
            for (PlanetRef ref : candidates) {
                if (!visited.contains(ref)) n++;
            }
            return n;
        }
    }

    private static final Map<Key, State> STATES = new HashMap<>();

    private PlanetTypeLocator() {}

    /**
     * Pick the next random not-yet-visited planet of {@code type} in {@code galaxy}'s world.
     * Returns empty only if no planet of that type could be found within the scan bound.
     */
    public static synchronized Optional<PlanetRef> next(Galaxy galaxy, PlanetType type) {
        Objects.requireNonNull(galaxy, "galaxy");
        Objects.requireNonNull(type, "type");
        State state = STATES.computeIfAbsent(new Key(galaxy.worldSeed(), type), k -> new State());
        scan(state, galaxy, type);

        List<PlanetRef> unvisited = new ArrayList<>();
        for (PlanetRef ref : state.candidates) {
            if (!state.visited.contains(ref)) unvisited.add(ref);
        }
        if (unvisited.isEmpty()) {
            // Exhausted: reset visited and start a new cycle over the discovered candidates.
            state.visited.clear();
            unvisited.addAll(state.candidates);
        }
        if (unvisited.isEmpty()) {
            return Optional.empty();
        }
        PlanetRef pick = unvisited.get(RANDOM.nextInt(unvisited.size()));
        state.visited.add(pick);
        return Optional.of(pick);
    }

    private static void scan(State state, Galaxy galaxy, PlanetType type) {
        int scannedThisCall = 0;
        while (state.nextSystem < MAX_SYSTEM_SCAN
                && scannedThisCall < MAX_SYSTEMS_SCANNED_PER_CALL
                && state.unvisitedCount() < ENOUGH_UNVISITED) {
            int end = Math.min(state.nextSystem + SCAN_BATCH, MAX_SYSTEM_SCAN);
            for (int systemIndex = state.nextSystem; systemIndex < end; systemIndex++) {
                scannedThisCall++;
                StarSystem system = galaxy.getStarSystem(galaxy.systemId(systemIndex));
                int planetObjectBase = system.stars().size();
                int planets = system.planetCount();
                for (int orbit = 0; orbit < planets; orbit++) {
                    Planet planet = system.getPlanet(orbit);
                    if (planet.properties().type() == type) {
                        state.candidates.add(new PlanetRef(systemIndex, planetObjectBase + orbit,
                                planet.id().code()));
                    }
                }
            }
            state.nextSystem = end;
        }
    }
}
