package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

import java.util.ArrayList;
import java.util.List;

/**
 * Weighted-rules selector for a planet's {@link TerrainSignature} (R17 terrain-diversity stage).
 *
 * <p>Implements the "planet signature" requirement without hardcoding planet identities: every
 * morphology is scored against the physical profile with its affinity weights, then the planet
 * seed draws a weighted primary + secondary pair among the scored candidates.
 *
 * <p>Rules the system expresses (never hardcoded per planet):
 * <pre>
 * HIGH_TECTONIC        -&gt; mountains / ridges
 * HIGH_VOLCANIC        -&gt; volcanic terrain
 * HIGH_EROSION + DRY   -&gt; canyons / badlands
 * HIGH_WATER           -&gt; basins / lowlands
 * HIGH_IMPACT          -&gt; cratered
 * LOW_TEMPERATURE      -&gt; glacial
 * DRY + LOW_WATER      -&gt; dunes
 * </pre>
 *
 * <h2>PROG RUN 5 - the SURFACE CLASS is the first filter</h2>
 * The rules above are all properties of the physical profile, and so is every score - which meant
 * the planet's declared {@link PlanetSurface} had no say in its own SHAPE. Measured on the six panel
 * worlds at seed 19234 (probe {@code Probe7Relief}), the consequences were exactly the frames the
 * visual review reported:
 *
 * <pre>
 *   ICE_system_0000_planet_03   SOLID_ICE     -&gt; VOLCANIC   (0.453 volcanic strength)
 *         an ice world composed by a volcanic morphology: caldera deformation, volcanic channels
 *   DESERT_system_0005_planet_01 SOLID_DESERT -&gt; BADLANDS   (duneStrength = 0, no DUNES drawn)
 *         an erg with no dune morphology at all, so no dune sea could ever be produced
 *   FOREST_system_0013_planet_01 SOLID_FOREST -&gt; CRATERED   (crater = 0.931)
 *         a forest composed as a crater field
 * </pre>
 *
 * <p>So the surface class now names the SHAPE language, exactly as it names the colour language in
 * {@code PlanetColorTheme}: the profile scores still decide which of the surface's morphologies
 * wins and in what proportion, so a high-tectonic rocky world is still a mountain world and a wet one
 * is still a basin - but an ice shell can no longer be volcanic, an erg can no longer be dune-less,
 * and a forest can no longer be a crater field.
 *
 * <p>Pure function of {@code (planetSeed, PlanetPhysicalProfile, PlanetSurface)}.
 */
public final class TerrainSignatureSelector {

    private static final String NS = "us.terrain.signature";
    private static final long DRAW_SLOT = 95001L;
    private static final long SECONDARY_SLOT = 95002L;
    private static final long BLEND_SLOT = 95003L;

    /** Minimum score for a morphology to be reachable (keeps unsuitable shapes out). */
    private static final double SCORE_FLOOR = 0.12;

    /**
     * PROG RUN 5 - the head start of a surface class's canonical morphology.
     *
     * <p>Bounded and documented, exactly like {@code MaterialVariantField.PLANET_IDENTITY_BOOST}.
     * It has to clear the widest affinity gap inside a surface's own language, which is
     * {@code BADLANDS.erosionAffinity 2.20} against {@code DUNES.aridityAffinity 0.60} on an arid
     * profile - a factor of ~3.7 on the raw scores. 4.0 clears it with margin while leaving the
     * other members of the language (a rocky world's CANYON / CRATERED / RIDGED, a desert's
     * BADLANDS / CANYON) fully able to win on their own score where the profile really is eroded or
     * tectonic.
     */
    public static final double SURFACE_CANONICAL_BOOST = 4.0;

    private static boolean contains(List<Candidate> scored, TerrainMorphology m) {
        for (Candidate c : scored) {
            if (c.morphology() == m) return true;
        }
        return false;
    }

    private TerrainSignatureSelector() {}

    /** One scored morphology candidate. */
    public record Candidate(TerrainMorphology morphology, double score) {}

    /** Score every morphology against the profile, in stable enum order. */
    public static List<Candidate> candidates(PlanetPhysicalProfile p) {
        return candidates(p, null);
    }

    /**
     * PROG RUN 5 - score every morphology the planet's SURFACE CLASS allows.
     *
     * <p>The surface's ranked list is a hard pre-filter; the profile's own scores still decide the
     * weights inside it, so the draw stays a function of the planet's physics. A profile that
     * genuinely cannot reach any of its surface's morphologies falls back to the full scored list
     * rather than to nothing - the same never-empty rule the colour theme uses.
     */
    public static List<Candidate> candidates(PlanetPhysicalProfile p, PlanetSurface surface) {
        List<TerrainMorphology> allowed = rankedForSurface(surface);
        List<Candidate> out = new ArrayList<>(TerrainMorphology.VALUES.length);
        for (TerrainMorphology m : TerrainMorphology.VALUES) {
            if (!allowed.contains(m)) continue;
            double s = m.score(p);
            // PROG RUN 5 - the surface's CANONICAL morphology leads the draw.
            //
            // The filter alone was not enough: it stopped an ice shell being volcanic, but a
            // SOLID_DESERT still drew BADLANDS because `erosionAffinity 2.20` outscored
            // `aridityAffinity 0.60` on every arid profile, and `duneStrength` returns exactly 0
            // unless DUNES is the primary or secondary morphology. Measured on
            // DESERT_system_0005_planet_01: duneRelief reached 19.76 blocks (the spec's corridor is
            // +-15..45) while the world was still classified BADLANDS, so the frame was an eroded
            // terrace rather than the erg the spec's D1 requires ("Эрг — доминирующий ландшафт").
            //
            // This is the same mechanism the material layer already uses (`PLANET_IDENTITY_BOOST`):
            // the identity's own reading gets a bounded head start, and everything else in the
            // surface's language still competes on its own score, so a heavily eroded desert can
            // still draw BADLANDS and a tectonic rocky world can still draw HIGH_MOUNTAINS.
            // Null surface => no canonical, and no boost: `rankedForSurface(null)` is the whole
            // enum whose first entry is FLAT, and boosting it would change the morphology draw for
            // every caller without a surface class (measured: it moved the synthetic earthlike
            // fixture's boundary dither and broke V4BoundaryTransitionTest's pocket gain).
            if (surface != null && !allowed.isEmpty() && m == allowed.get(0)) {
                s *= SURFACE_CANONICAL_BOOST;
            }
            if (s > SCORE_FLOOR) out.add(new Candidate(m, s));
        }
        if (!out.isEmpty()) return List.copyOf(out);
        // Never empty, never a forbidden morphology: the surface's own first entry is always legal.
        for (TerrainMorphology m : allowed) {
            double s = m.score(p);
            if (s > SCORE_FLOOR) out.add(new Candidate(m, s));
        }
        return out.isEmpty() ? List.of(new Candidate(allowed.get(0), SCORE_FLOOR))
                : List.copyOf(out);
    }

    /**
     * PROG RUN 5 - the SHAPE language of a surface class, in the order the identity prefers.
     *
     * <p>Deliberately a LIST and not a single constant: the surface names the family of shapes that
     * is real geology for it, and the profile picks among them. A cryosphere is glacial and alpine;
     * an erg is dunes over eroded badlands; a rocky shell is canyon, badland and crater; a volcanic
     * crust is cone and caldera; a biosphere is rolling ground with hills; a water world is basin.
     */
    public static List<TerrainMorphology> rankedForSurface(PlanetSurface surface) {
        if (surface == null) return List.of(TerrainMorphology.VALUES);
        return switch (surface) {
            // An ice shell is a GLACIER: alpine peaks, long ridges, glacial troughs. A volcanic
            // morphology on a cryosphere is the measured defect this list removes.
            case SOLID_ICE -> List.of(TerrainMorphology.GLACIAL, TerrainMorphology.HIGH_MOUNTAINS,
                    TerrainMorphology.MOUNTAINOUS, TerrainMorphology.RIDGED);
            // An erg is DUNES first, with eroded badlands and canyonland as the rocky provinces.
            case SOLID_DESERT -> List.of(TerrainMorphology.DUNES, TerrainMorphology.BADLANDS,
                    TerrainMorphology.CANYON, TerrainMorphology.PLATEAU);
            // A rocky shell is canyon, badland, crater and ridge - the forms the reference shows.
            case SOLID_ROCKY -> List.of(TerrainMorphology.CANYON, TerrainMorphology.BADLANDS,
                    TerrainMorphology.CRATERED, TerrainMorphology.RIDGED,
                    TerrainMorphology.HIGH_MOUNTAINS);
            // A volcanic crust is cone, caldera and crater. This list is the ALREADY APPROVED one.
            case SOLID_VOLCANIC -> List.of(TerrainMorphology.VOLCANIC, TerrainMorphology.CRATERED,
                    TerrainMorphology.RIDGED, TerrainMorphology.MOUNTAINOUS);
            // A biosphere is rolling ground with hills; its identity is the vegetation, not a crater.
            case SOLID_FOREST -> List.of(TerrainMorphology.ROLLING, TerrainMorphology.PLAINS,
                    TerrainMorphology.MOUNTAINOUS);
            case SOLID_BARREN -> List.of(TerrainMorphology.CRATERED, TerrainMorphology.BADLANDS,
                    TerrainMorphology.RIDGED, TerrainMorphology.PLAINS);
            case OCEANIC -> List.of(TerrainMorphology.BASIN, TerrainMorphology.FLAT,
                    TerrainMorphology.PLAINS);
            case GASEOUS -> List.of(TerrainMorphology.VALUES);
        };
    }

    /** Canonical factory: planet seed + physical profile &rarr; terrain signature. */
    public static TerrainSignature create(long planetSeed, PlanetPhysicalProfile profile) {
        return create(planetSeed, profile, null);
    }

    /**
     * PROG RUN 5 - the canonical factory WITH the surface class.
     *
     * <p>Everything about the draw is unchanged: the same scored list, the same seed slots, the same
     * weighted primary + secondary pair and the same blend. Only the candidate pool is narrowed to
     * the surface's shape language first.
     */
    public static TerrainSignature create(long planetSeed, PlanetPhysicalProfile profile,
                                          PlanetSurface surface) {
        List<Candidate> scored = candidates(profile, surface);
        if (scored.isEmpty()) {
            // Degenerate profile: fall back to gentle terrain, still deterministic.
            return new TerrainSignature(TerrainMorphology.PLAINS, TerrainMorphology.FLAT,
                    0.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.5);
        }

        long seed = Seeds.derive(planetSeed, NS);
        // PROG RUN 5 - the surface's CANONICAL morphology is the PRIMARY whenever it is admissible.
        //
        // Why deterministic here and not the 0.85 draw the colour theme uses: the primary
        // morphology is not decoration, it is a GATE. `duneStrength` returns exactly 0 unless DUNES
        // is the primary or secondary, `canyonStrength` multiplies by 1.0 only for CANYON/BADLANDS,
        // and the PLATEAU bench runs only for a PLATEAU primary. So a family whose canonical
        // morphology loses the draw silently loses its own signature landform - measured on
        // DESERT_system_0005_planet_01, which drew the 15% variety branch (canonicalDraw = 0.9186)
        // and got BADLANDS, leaving an erg with no erg classification and the spec's D1 clause
        // ("Эрг — доминирующий ландшафт") unmet.
        //
        // Variety is NOT lost: it moves to where the architecture already puts it - the SECONDARY
        // morphology and the blend weight below, which is the same mechanism that gives a family
        // several shapes. Only the primary is pinned to the identity.
        // A null surface has NO canonical morphology: `rankedForSurface(null)` returns the whole
        // enum, whose first entry is FLAT, and pinning that would flatten every caller that has no
        // surface class - which is exactly what the synthetic earthlike fixture is. Measured: with
        // the null case unguarded, V3BoundaryIrregularityTest's seed 0xc101 read longestRun = 80 of
        // 80 columns (one biome owns the whole window) and V4BoundaryTransitionTest's largest region
        // fell to 0.170. The guard restores both.
        TerrainMorphology canonical = surface == null || rankedForSurface(surface).isEmpty()
                ? null : rankedForSurface(surface).get(0);
        TerrainMorphology primary = canonical != null && contains(scored, canonical)
                ? canonical
                : weightedDraw(scored, Seeds.fraction(seed, DRAW_SLOT));

        // Secondary: same weighting but the primary is excluded, so the blend adds variety.
        List<Candidate> rest = new ArrayList<>(scored.size());
        for (Candidate c : scored) {
            if (c.morphology() != primary) rest.add(c);
        }
        TerrainMorphology secondary = rest.isEmpty() ? primary
                : weightedDraw(rest, Seeds.fraction(seed, SECONDARY_SLOT));
        double blend = 0.25 + 0.5 * Seeds.fraction(seed, BLEND_SLOT);

        return new TerrainSignature(
                primary,
                secondary,
                blend,
                ridgeStrength(profile, primary, secondary),
                canyonStrength(profile, primary, secondary),
                profile.impactFrequency(),
                profile.volcanicActivity(),
                duneStrength(profile, primary, secondary),
                profile.tectonicActivity() * 0.5 + profile.erosion() * 0.25);
    }

    /** Deterministic weighted draw over a scored list (pure). */
    static TerrainMorphology weightedDraw(List<Candidate> scored, double pick) {
        double total = 0.0;
        for (Candidate c : scored) total += c.score();
        double target = clamp01(pick) * total;
        double acc = 0.0;
        for (Candidate c : scored) {
            acc += c.score();
            if (target < acc) return c.morphology();
        }
        return scored.get(scored.size() - 1).morphology();
    }

    // ---------------------------------------------------------------- feature strengths

    private static double ridgeStrength(PlanetPhysicalProfile p,
                                        TerrainMorphology primary, TerrainMorphology secondary) {
        double tectonic = p.tectonicActivity();
        double young = 1.0 - p.erosion();              // young geology keeps sharp relief
        double relief = primary.isReliefDominated() ? 1.0
                : secondary.isReliefDominated() ? 0.7 : 0.4;
        return clamp01(0.25 + 0.75 * (tectonic * young) * relief);
    }

    private static double canyonStrength(PlanetPhysicalProfile p,
                                         TerrainMorphology primary, TerrainMorphology secondary) {
        double dryness = 1.0 - p.humidity();
        boolean canyonMorphology = primary == TerrainMorphology.CANYON
                || primary == TerrainMorphology.BADLANDS
                || secondary == TerrainMorphology.CANYON
                || secondary == TerrainMorphology.BADLANDS;
        double base = p.erosion() * dryness * (1.0 - p.waterAbundance());
        return clamp01(base * (canyonMorphology ? 1.0 : 0.4));
    }

    private static double duneStrength(PlanetPhysicalProfile p,
                                       TerrainMorphology primary, TerrainMorphology secondary) {
        boolean duneMorphology = primary == TerrainMorphology.DUNES
                || secondary == TerrainMorphology.DUNES;
        if (!duneMorphology) return 0.0;
        double dryness = 1.0 - p.humidity();
        return clamp01(dryness * (1.0 - p.waterAbundance()));
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }
}
