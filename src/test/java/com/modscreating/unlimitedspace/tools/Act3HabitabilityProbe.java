package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityAnswer;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityProfile;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityValidator;
import com.modscreating.unlimitedspace.core.habitability.SystemHabitability;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * ACT-3 C1 probe: WHICH selected candidate fails the REC validator, and why.
 *
 * <p>The two ACT-2 invariants that guard the concept-C contract
 * ({@code candidate ⇒ physically habitable}, and {@code valid but unselected ⇒ never habitable})
 * are what caught the FOREST slot rule, and the assertion messages do not carry the planet. This
 * probe prints the planet, its type, its physics and the exact rejection reasons, so the fix is
 * driven by the measurement instead of by guessing.
 *
 * <p>Tagged {@code audit}; it asserts nothing.
 */
@Tag("audit")
class Act3HabitabilityProbe {

    @Test
    void printSelectedCandidatesThatFailRec() {
        scan(4242L, 2000);
        scan(19234L, 60);
        scan(1357L, 300);
    }

    private static void scan(long seed, int systems) {
        Galaxy galaxy = Galaxy.from(seed);
        int selected = 0;
        int forest = 0;
        int bad = 0;
        System.out.println("[PROBE] === seed " + seed + ", " + systems + " systems ===");
        for (int s = 0; s < systems; s++) {
            var system = galaxy.getStarSystem(galaxy.systemId(s));
            SystemHabitability.Result r = SystemHabitability.of(system);
            for (int idx : r.candidateOrbitIndexes()) {
                Planet planet = system.getPlanet(idx);
                selected++;
                HabitabilityProfile hp = HabitabilityProfile.ofPlanet(planet.properties());
                HabitabilityAnswer a = HabitabilityValidator.validate(hp);
                if (planet.properties().type() == PlanetType.FOREST) forest++;
                if (a.physicallyHabitable()) continue;
                bad++;
                System.out.println("[PROBE] BAD " + planet.id().code()
                        + " type=" + planet.properties().type()
                        + " surface=" + planet.properties().surface()
                        + " T=" + String.format(Locale.ROOT, "%.1f", hp.temperatureK())
                        + " water=" + String.format(Locale.ROOT, "%.3f", hp.waterAvailability())
                        + " g=" + String.format(Locale.ROOT, "%.2f", hp.gravityEarthG())
                        + " rad=" + (hp.radiation01() == null ? "-"
                                : String.format(Locale.ROOT, "%.2f", hp.radiation01()))
                        + " atmo=" + hp.atmosphere()
                        + " density=" + String.format(Locale.ROOT, "%.2f", hp.atmosphericDensity())
                        + " reasons=" + a.rejections());
            }
        }
        System.out.println("[PROBE] seed " + seed + ": selected=" + selected + " forest=" + forest
                + " invalid=" + bad);
    }
}
