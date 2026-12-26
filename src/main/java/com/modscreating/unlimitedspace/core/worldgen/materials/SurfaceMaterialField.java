package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;

/**
 * Continuous environmental surface material role selector (Stage 6 / V3.1).
 *
 * <p>Determines the material role from the ACTUAL environmental state of a column — the local
 * slope and relief, the real wetness, the real water phase, the elected biome's environment and
 * the CONTINUOUS geological intensities — never from a province identity.
 *
 * <h2>What was removed (Task E)</h2>
 * The V3.0 form contained a hard {@code province == VOLCANIC -> GEOTHERMAL} gate and a hard
 * {@code province == CRYSTAL -> CRYSTAL} gate. A discrete province ID is a step function, and a
 * step function in the material selector puts a visible one-column seam on a province border.
 * Both gates are replaced by the CONTINUOUS {@code volcanicIntensity} / {@code crystalIntensity}
 * shares of the column, which fade across a border instead of jumping.
 */
public final class SurfaceMaterialField {

    /** Slope above which bedrock is genuinely exposed, in [0, 1]. */
    public static final double EXPOSED_SLOPE = 0.62;
    /** Wetness above which organic soil is physically possible, in [0, 1]. */
    public static final double ORGANIC_WETNESS = 0.35;
    /** Volcanic intensity above which a geothermal material is plausible, in [0, 1]. */
    public static final double GEOTHERMAL_INTENSITY = 0.35;
    /** Crystal intensity above which a crystal material is plausible, in [0, 1]. */
    public static final double CRYSTAL_INTENSITY = 0.45;
    /**
     * ACT V4: the STRUCTURAL SPIRE threshold, in [0, 1] of the column's spire signal.
     *
     * <p>The spire signal is the crystal-spire deformation the terrain shaper already adds to the
     * height, normalised by the amplitude. {@code TerrainFields.spireField} builds each spire from
     * {@code amplitude * (0.3 + 0.5 * roll)} of relief, so a column standing ON a spire reads
     * ~0.3-0.8 while an ordinary column reads exactly 0. A threshold of 0.10 therefore means
     * "this column is on a real spire body", not "this column is near crystal rock", and it is a
     * comparison against a continuous, already-computed channel - no province switch, no seed roll.
     */
    public static final double SPIRE_STRUCTURE = 0.10;
    /**
     * V3.3: snow-accumulation threshold in [0, 1]. Above it the column reads as snow/ice
     * (PRIMARY_SURFACE, which on an ice shell IS snow) instead of falling through to
     * mountain stone. Below it rock exposure proceeds normally. Calibrated so ordinary
     * cold/frozen plains (~0.75+) are snow, steep faces (~slope-gated above) and warm or
     * geothermal ground are not.
     */
    public static final double SNOW_ACCUMULATION = 0.55;
    /**
     * WG PASS D (R2 ICED): on a SOLID_ICE shell rock is exposed ONLY where the wide-baseline slope
     * is a real cliff face. Measured over the iced worlds of seed 19234 (72x72 grid, 96-block
     * step): slopeWide p50 0.04-0.06, p90 0.13-0.15, p99 0.25-0.33. Starting rock at 0.24 and
     * reaching full exposure at 0.34 therefore leaves only the steepest 1-2% as bare rock, while
     * snow covers every peak, ridge and trough where snow can actually hold.
     * WG PASS G (ICED): the glacial relief stack made the slopes steeper (slopeWide p50 0.10-0.13,
     * p90 0.19-0.25, p99 0.35-0.42); the threshold moved to 0.30 (full exposure at 0.40, ~67 deg)
     * so rock stays on the very steepest faces only (~0.5-2% of the surface).
     */
    public static final double ICE_CLIFF_SLOPE = 0.30;
    public static final double ICE_CLIFF_SPAN = 0.10;

    /**
     * ACT V3.6: the relief-driven ROCK EXPOSURE thresholds.
     *
     * <p>These exist because the DOMINANT selector used to key exposed rock on {@link #EXPOSED_SLOPE}
     * alone, and the composed height is an {@code int}: over the sampled ICE worlds the one-block
     * finite-difference slope never exceeded 0.167, so a 0.62 threshold was unreachable and the
     * planet stayed 99.5% one frozen material no matter how much relief it actually had.
     *
     * <p>The relief decomposition that carries the real gradient — the glacial trough / crevasse
     * carve and the volcanic edifice — is continuous and was already paid for, so exposure is now a
     * bounded blend of the live channels rather than a single unreachable threshold. It is still a
     * per-column comparison against continuous signals: no planet-type switch, no hard role gate.
     */
    public static final double GLACIAL_EXPOSURE = 5.0;
    public static final double GLACIAL_EXPOSURE_SPAN = 12.0;
    public static final double VOLCANIC_EXPOSURE = 4.0;
    public static final double VOLCANIC_EXPOSURE_SPAN = 10.0;
    /** Normalised elevation at which high ground starts shedding its cover, in [0, 1]. */
    public static final double ELEVATION_EXPOSURE = 0.45;
    /**
     * PROG RUN 4 — the BIOSPHERE TREELINE. On a forest world bare rock begins far above the generic
     * {@link #ELEVATION_EXPOSURE}: the measured plateau that read 44.2% bare stone sat at about
     * elevation01 0.75, which is ordinary forested high ground, not a crag.
     */
    public static final double FOREST_TREELINE_ELEVATION = 0.84;
    /** How quickly the treeline completes once it starts. */
    public static final double FOREST_TREELINE_SPAN = 0.16;
    public static final double ELEVATION_EXPOSURE_SPAN = 0.30;

    private final PlanetCharacter character;

    public SurfaceMaterialField(PlanetCharacter character) {
        this.character = character;
    }

    /**
     * The material role of a REAL, fully sampled V3 column.
     *
     * <p>Order matters and is physical, not geographic: bare bedrock cannot be covered by soil,
     * an active thermal surface cannot be organic soil, and a waterlogged lowland cannot be dry
     * desert pavement. Each test reads a continuous channel of the column.
     */
    public MaterialRole roleAt(WorldgenColumnSample c) {
        if (c == null) return MaterialRole.PRIMARY_SURFACE;
        // V3.3 DOMINANT-vs-LEGAL split: this field answers DOMINANT (which role's material
        // the player actually stands on). LEGAL stays with MaterialRules: any role returned
        // here resolves through the planet palette, whose entries were all admitted for this
        // planet. Rock therefore never appears because it is "admissible": it appears only
        // where a continuous signal below earns it.
        //
        // 1. Snow accumulation: cold + precipitating + gentle + glacially fed ground is
        // snow/ice, BEFORE the elevation gate. Without this, high ground always fell through
        // to MOUNTAIN stone and frozen plains read as exposed dark rock. Steep faces still
        // expose rock (checked first): snow cannot hold on a cliff.
        // ACT V4 — MEASURED AND REJECTED, see the note at the bottom of this method.
//
// A spire is a rock structure, so electing CRYSTAL here - before the snow blanket - is physically
// right and it DID make the signal reach blocks (spireSignalShare went from 0.0000 on every audited
// planet to a non-zero share). It also regressed MaterialSemanticDistributionTest
// (`familyLevelCorrelationsHold`): diverting snow-accumulating spire columns away from
// PRIMARY_SURFACE to CRYSTAL breaks the `snowAccumulation -> frozen family` correlation, which is
// an architectural guard this ACT forbids weakening. Reverted until the two contracts are reconciled
// - the spire signal stays fully published and readable, it simply no longer out-ranks the cold
// shell. The trade-off is recorded rather than hidden.
        if (snowAccumulation(c) > SNOW_ACCUMULATION) return MaterialRole.PRIMARY_SURFACE;
        // 2. An active volcanic relief or a strong continuous thermal field is geothermal.
        //
        // ACT-G: this test is moved ABOVE the rock-exposure test below, and the reason is measured,
        // not argued. `rockExposure` includes the term
        // `(|volcanicRelief| - 4.0) / 10.0`, so on a volcanic planet a rising thermal signal
        // SATURATES rockExposure and, because the rock test ran first, the column was read as bare
        // bedrock instead of as thermal ground. Measured overlap on the five volcanic worlds of
        // seed 0 (100x100 @160), where A = rockExposure >= 1.0 and B = the geothermal predicate:
        //
        //     system_0004_planet_00  A=2045  B=3584  A AND B=752   -> all 752 resolved MOUNTAIN
        //     system_0014_planet_02  A= 877  B=4554  A AND B=481   -> all 481 resolved MOUNTAIN
        //     system_0011_planet_02  A= 747  B=3912  A AND B=350   -> all 350 resolved MOUNTAIN
        //     system_0006_planet_01  A= 103  B=4576  A AND B= 84   -> all  84 resolved MOUNTAIN
        //     system_0002_planet_00  A=1106  B=   1  A AND B=  0
        //
        // Not one overlap column reached GEOTHERMAL, so the thermal ground was being reported as
        // rock on 1667 columns. A thermal surface is not bedrock: ash and tuff mantled by the very
        // relief that the rock test was reacting to. Ordering it first is also a NARROWING — the
        // geothermal predicate is stricter than the rock one (it needs relief > 8 or intensity >
        // GEOTHERMAL_INTENSITY), so every column it claims is one that would have read MOUNTAIN.
        double volcanicRelief = Math.abs(c.volcanicRelief);
        if (volcanicRelief > 8.0 || c.volcanicIntensity > GEOTHERMAL_INTENSITY) {
            return MaterialRole.GEOTHERMAL;
        }
        // 1. Exposed bedrock. Snow cannot hold on a cliff, and high ground sheds its cover, so this
        // stays above the cold-shell test — but BELOW the thermal test above.
        //
        // PROG RUN 4 — A PLATEAU IS NOT A CRAG. `rockExposure` is the MAX of four terms (steep face,
        // glacial trough, volcanic edifice, high ground), and the fourth one saturates at
        // elevation01 >= 0.75 (`ELEVATION_EXPOSURE 0.45 + SPAN 0.30`). On a world whose identity is a
        // BIOSPHERE that term is simply wrong: forest grows on high ground, and the treeline is a
        // thousand metres above the sea, not a hard elevation cut. Measured in game on
        // FOREST_system_0013_planet_01 at (3744,-3552): the column census read
        //   minecraft:stone 44.2%  grass_block 32.7%  oak_leaves 12.7%  short_grass 5.5%
        // and the frame was a grey stepped plateau with trees standing on bare stone - exactly the
        // "rocky plain with trees" the run forbids. The elevation term alone was doing it (the
        // one-block slope term cannot reach 1.0 at all: it saturates at 0.167/0.62 = 0.27).
        // So on a SOLID_FOREST shell the test reads the three GEOMETRIC terms only: a steep face, a
        // glacial trough and a volcanic edifice still expose bedrock, high ground does not.
        // Every other surface class is bit-identical to before.
        com.modscreating.unlimitedspace.core.planets.PlanetSurface surfaceClass =
                character == null || character.profile() == null ? null : character.profile().surface();
        double exposure = rockExposure(c);
        if (surfaceClass == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_FOREST) {
            // The treeline, not the sea-level cut: a forest's bare rock starts at
            // FOREST_TREELINE_ELEVATION and is complete a span later. Removing the term entirely
            // was measured to leave the world with TWO materials (grass + podzol) and no rock at
            // all, which is the opposite failure - a crag has to exist somewhere.
            exposure = Math.max(clamp01(c.slope / EXPOSED_SLOPE),
                    Math.max(clamp01((Math.abs(c.glacialRelief) - GLACIAL_EXPOSURE)
                                    / GLACIAL_EXPOSURE_SPAN),
                            Math.max(clamp01((Math.abs(c.volcanicRelief) - VOLCANIC_EXPOSURE)
                                            / VOLCANIC_EXPOSURE_SPAN),
                                    clamp01((c.elevation01 - FOREST_TREELINE_ELEVATION)
                                            / FOREST_TREELINE_SPAN))));
        }
        if (surfaceClass == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ICE) {
            // WG PASS D (R2 ICED): an ice shell exposes rock only on cliff faces. The generic
            // exposure terms (elevation, glacial trough) saturated on peaks and ridges and put
            // dark stone caps on top of snowfields; snow holds on every slope that is not a cliff.
            double sw = c.slopeWide >= 0.0 ? c.slopeWide : c.slope;
            exposure = clamp01((sw - ICE_CLIFF_SLOPE) / ICE_CLIFF_SPAN);
        }
        if (exposure >= 1.0) return MaterialRole.MOUNTAIN;
        // 3. A real dune body, or a genuinely sandy erg, is loose sediment.
        //
        // ACT-F: the second half of that test reads the planet's own ERG WEIGHT, not its raw dune
        // tendency. Measured (seed 0, 100x100 @160): SOLID_VOLCANIC system_0002_planet_00 has
        // duneWeight 0.6520 but a real dune BODY on only 0.03% of columns, and this branch was
        // electing SEDIMENT on 85.88% of the surface through it — an edifice is not an erg. The
        // identity factor lives in MaterialSemantics.duneIdentityFactor, keyed on the planet's own
        // PlanetSurface, which is the same authority mayLeadSediment and classifySurface already
        // read; a DESERT reads 1.0 and is untouched.
        com.modscreating.unlimitedspace.core.planets.PlanetSurface ergSurface = surfaceClass;
        double erg = character == null ? 0.0 : MaterialSemantics.ergWeight(character.duneWeight(),
                ergSurface);
        // ACT-3: the BODY half of this test now reads the SAME identity factor as the weight half.
        //
        // Why, and why it is not a new threshold: the factor's own contract (see
        // MaterialSemantics.duneIdentityFactor) is "every consumer of 'is this an erg?' MUST read
        // this, never the raw weight". The body test was the one consumer that did not, and the
        // cost is measured. ROCKY_system_0002_planet_01 (seed 19234, 250 K, duneWeight 0.428,
        // identity factor 0.40) carries a GLOBAL dune sea: |duneRelief| p50 3.02 / p90 6.29 / max
        // 8.32 blocks, above 3.0 on 290 of 576 sampled columns (50.3%) - 177 of them inside a
        // crystal-field biome. With the raw relief the body branch elected SEDIMENT on 270 of 576
        // columns and the world's leading surface family became SEDIMENT (270) over ROCK (254),
        // i.e. half of a "rocky" world was painted gravel, and RockyIdentityContractTest failed.
        // Reading the factor makes the body test say the same thing the weight test already said
        // (erg 0.171 here, closed): 40% of this planet's dune tendency is real geology, so a
        // 3-block yardang still counts and an 8-block blanket does not.
        //
        // A DESERT reads 1.0, so every desert world is BIT-IDENTICAL to before - that is the
        // measured guarantee, not an assumption (docs/diag/ACT2-FAMILY.md §1 is regenerated on it).
        double duneIdentity = MaterialSemantics.duneIdentityFactor(ergSurface);
        double duneBody = Math.abs(c.duneRelief) * duneIdentity;
        if (MaterialSemantics.canHostErg(ergSurface)
                && (duneBody > 3.0 || (erg > 0.5 && c.humidity01 < 0.35))) {
            return MaterialRole.SEDIMENT;
        }
        // 4. A real lake or river bed is sediment, not soil.
        if (c.lakeMask > 0.30 || c.riverMask > 0.45) return MaterialRole.SEDIMENT;
        // 5. A waterlogged lowland with a liquid phase is organic soil.
        //
        // PROG RUN 4 — EXCEPT ON A WORLD THAT IS ENTIRELY UNDER WATER. This predicate reads
        // `organicPotential > 0.25 && wetness01 > ORGANIC_WETNESS`, and on an OCEANIC planet both
        // are true on essentially every column by construction: the "waterlogged lowland" IS the
        // ocean. Measured on OCEANIC_system_0001_planet_01, the SOIL role was therefore elected on
        // ~all 2304 sampled columns and its variant table is the ooze table, so the sea floor
        // measured 60.2% van.clay + 36.5% van.mud - 96.7% of one deposit, which is the "uniform
        // clay/mud fill" the run forbids. A sea floor is not a lawn and not a mudflat: the same
        // water sorts sand and gravel, precipitates carbonate and leaves ooze only where it pools.
        // That is the SEDIMENT role, whose table on this world is [salt crust, sand, gravel, clay].
        // Every other surface class is bit-identical to before.
        if (allowsLiquid() && c.organicPotential > 0.25 && c.wetness01 > ORGANIC_WETNESS) {
            return ergSurface == com.modscreating.unlimitedspace.core.planets.PlanetSurface.OCEANIC
                    ? MaterialRole.SEDIMENT : MaterialRole.SOIL;
        }

        // 6. A continuous crystal field, or a REAL structural spire.
        // The spire is a landform the terrain already carves and the column already publishes, so the
        // material layer can read it. It is elected AFTER the cold-shell tests on purpose: electing
        // it before them was measured to break the snow-accumulation correlation on a cold crystal
        // world (see the note above).
        // R2 BARREN BADLANDS: a barren badlands world has no crystal fields - its "crystal" role
        // columns are a leftover of the crystal-world field (measured 6-12% quartz / amethyst on
        // Barren before this gate). They fall through to the ordinary rock / bed roles instead.
        // WG PASS C: a desert has no crystal role either - a desert column is sand/sandstone.
        // WG PASS D: an ordinary SOLID_ROCKY world is rock, not quartz (the user reported polished
        // quartz on Rocky); an SOLID_ICE shell is snow and ice, never crystal. Only a real CRYSTAL
        // world (crystalAbundance >= 0.65, see MaterialSemantics.crystalWorld) keeps the crystal
        // role on SOLID_ROCKY.
        boolean crystalAllowed =
                surfaceClass != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_BARREN
                        && surfaceClass != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_DESERT
                        && surfaceClass != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ICE
                        && (surfaceClass != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ROCKY
                                || MaterialSemantics.crystalWorld(
                                        character == null ? null : character.profile()));
        if (crystalAllowed) {
            if (c.spireIntensity >= SPIRE_STRUCTURE) return MaterialRole.CRYSTAL;
            if (c.crystalIntensity > CRYSTAL_INTENSITY) return MaterialRole.CRYSTAL;
        }
        // 7. High ground exposes mountain stone - ABOVE THE TREELINE on a biosphere world.
        //
        // PROG RUN 4: this branch, not the exposure test, is what actually painted the forest
        // plateau grey. `rockExposure` needs wetness-independent saturation, but step 7 is a plain
        // elevation cut at 0.70, and on a biosphere world 0.70 is ordinary forested high ground.
        // Measured in game at FOREST_system_0013_planet_01 (3744,-3552): 44.2% minecraft:stone on
        // the surface with trees standing in it. The cut now follows the same treeline the exposure
        // term uses, so a forest keeps its rock on the peaks and its soil everywhere below them.
        double mountainElevation =
                surfaceClass == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_FOREST
                        ? FOREST_TREELINE_ELEVATION : 0.70;
        // WG PASS D (R2 ICED): on an ice shell high ground is a snowy peak, not bare stone; rock
        // there was already decided by the cliff-face exposure above.
        if (surfaceClass != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ICE
                && c.elevation01 > mountainElevation) {
            return MaterialRole.MOUNTAIN;
        }
        // 8. Default: the planet's own primary surface.
        return MaterialRole.PRIMARY_SURFACE;
    }

    /**
     * ACT V3.6: the CONTINUOUS rock-exposure signal of a column, in [0, 1].
     *
     * <p>Each term is a genuine, already-computed per-column channel, normalised by a span so the
     * result saturates rather than growing without bound. The maximum of the terms is the exposure:
     * a steep face, the wall of a glacial trough or crevasse, a volcanic edifice, or high ground all
     * expose the substrate, and none of them is a planet-type switch.
     *
     * <p>This replaces a threshold that could never be met. The composed height is an {@code int},
     * so the one-block finite-difference slope saturates at 1/6 = 0.167 on real terrain, and the old
     * {@code slope > 0.62} test was therefore unreachable everywhere: measured over 50 000 ICE
     * columns it fired on 0.0% of them, which is why an ice shell read as a single solid material.
     */
    public static double rockExposure(WorldgenColumnSample c) {
        if (c == null) return 0.0;
        double steep = clamp01(c.slope / EXPOSED_SLOPE);
        double glacial = clamp01((Math.abs(c.glacialRelief) - GLACIAL_EXPOSURE)
                / GLACIAL_EXPOSURE_SPAN);
        double volcanic = clamp01((Math.abs(c.volcanicRelief) - VOLCANIC_EXPOSURE)
                / VOLCANIC_EXPOSURE_SPAN);
        double high = clamp01((c.elevation01 - ELEVATION_EXPOSURE) / ELEVATION_EXPOSURE_SPAN);
        double e = Math.max(steep, Math.max(glacial, Math.max(volcanic, high)));
        return clamp01(e);
    }

    /**
     * ACT-3: {@link #rockExposure} with the STEEP term read from the 8-block baseline slope.
     *
     * <p>Why the material layer needs its own reading: the 1-block slope of an integer height field
     * alternates 0.000 / 0.167 on a gentle ramp, so `steep` alternates 0.000 / 0.269 and every
     * rock-affine candidate's weight swings ~70% column by column. Measured on the worst real
     * transect of seed 19234, that alternation - not the material role - is what produced the
     * visible mottle (40.6% of neighbouring 1-block pairs differed inside one 64-block window while
     * the role was CONSTANT). The wide baseline is normalised by its own length, so a real cliff
     * still reads a real slope and a ramp reads one steady value.
     *
     * <p>Falls back to {@link #rockExposure} when the column carries no wide slope (hand-built
     * fixtures, diagnostics), so no caller can silently lose the rock reading.
     */
    public static double rockExposureWide(WorldgenColumnSample c) {
        if (c == null) return 0.0;
        // A negative value means "no wide baseline was computed" (a hand-built fixture), in
        // which case the sharp reading is the only honest one.
        double slope = c.slopeWide >= 0.0 ? c.slopeWide : c.slope;
        double steep = clamp01(slope / EXPOSED_SLOPE);
        double glacial = clamp01((Math.abs(c.glacialRelief) - GLACIAL_EXPOSURE)
                / GLACIAL_EXPOSURE_SPAN);
        double volcanic = clamp01((Math.abs(c.volcanicRelief) - VOLCANIC_EXPOSURE)
                / VOLCANIC_EXPOSURE_SPAN);
        double high = clamp01((c.elevation01 - ELEVATION_EXPOSURE) / ELEVATION_EXPOSURE_SPAN);
        return clamp01(Math.max(steep, Math.max(glacial, Math.max(volcanic, high))));
    }

    /**
     * WORLDGEN V3.4: the characteristic surface material role of a NEIGHBOURING biome.
     *
     * <p>This is the second palette of a transition zone. It is derived from the candidate's own
     * affinity envelope — the same immutable
     * {@link com.modscreating.unlimitedspace.core.worldgen.biome.BiomeScoreWeights} the biome score
     * already reads — so it costs no search, allocates nothing, and cannot name a material the
     * planet palette does not carry.
     *
     * <p>It is deliberately the BIOME's characteristic ground rather than a re-evaluation of this
     * column: the point of a contact zone is that two materials MEET, so the neighbour's identity
     * has to be readable in the surface even where the local channels are still the winner's. The
     * test order mirrors the physical priority of {@link #roleAt} — thermal and exotic ground
     * first, then the cold shell, then life, then loose sediment, then rock.
     */
    public MaterialRole neighbourRole(
            com.modscreating.unlimitedspace.core.worldgen.biome.BiomeCandidate candidate) {
        if (candidate == null) return null;
        com.modscreating.unlimitedspace.core.worldgen.biome.BiomeScoreWeights cw = candidate.weights();
        if (cw == null) return MaterialRole.PRIMARY_SURFACE;
        if (cw.volcanicAffinity() >= 0.8) return MaterialRole.GEOTHERMAL;
        if (cw.crystalAffinity() >= 0.8) return MaterialRole.CRYSTAL;
        // An ice shell's snow IS its primary surface — the same convention roleAt already applies
        // at SNOW_ACCUMULATION, so the two palettes never contradict each other.
        if (cw.idealTemp01() <= 0.15) return MaterialRole.PRIMARY_SURFACE;
        if (cw.organicAffinity() >= 0.55 && cw.idealTemp01() > 0.30 && cw.idealTemp01() <= 0.70) {
            return MaterialRole.SOIL;
        }
        if (cw.sedimentAffinity() >= 0.5 || cw.duneAffinity() >= 0.8) return MaterialRole.SEDIMENT;
        if (cw.mountainAffinity() >= 0.8 || cw.rockAffinity() >= 0.45) return MaterialRole.MOUNTAIN;
        return MaterialRole.PRIMARY_SURFACE;
    }

    /**
     * The V3.0 coarse entry point, kept so the pre-V3.1 call sites and tests keep compiling.
     *
     * <p>It routes its arguments into a sample and delegates, so there is still only ONE
     * implementation. The {@code province} argument is accepted for source compatibility and is
     * used ONLY as a soft affinity: it can nudge the geothermal / crystal answers, never decide.
     */
    public MaterialRole roleAt(double slope, double elevation01, double wetness01,
                               GeologicalProvince province, double duneRelief, double volcanicRelief) {
        WorldgenColumnSample c = new WorldgenColumnSample();
        c.reset(0, 0);
        c.slope = slope;
        c.elevation01 = elevation01;
        c.wetness01 = wetness01;
        c.humidity01 = wetness01;
        c.duneRelief = duneRelief;
        c.volcanicRelief = volcanicRelief;
        c.organicPotential = character == null ? 0.0 : character.organicWeight();
        // Soft only: a province label contributes a bounded nudge, never a selection.
        if (province == GeologicalProvince.VOLCANIC || province == GeologicalProvince.GEOTHERMAL) {
            c.volcanicIntensity = 0.45;
        }
        if (province == GeologicalProvince.CRYSTAL) {
            c.crystalIntensity = 0.55;
        }
        return roleAt(c);
    }

    private boolean allowsLiquid() {
        WaterPhaseModel.Phase phase = character == null ? null : character.waterPhase();
        return phase == null || phase.allowsLiquid();
    }

    /**
     * V3.3 continuous snow-accumulation signal in [0, 1]:
     * {@code cold x precipitation x elevationFactor x glacialFactor}, reduced on steep
     * exposed faces and in geothermal zones, ~0 on hot/desert worlds.
     *
     * <p>All inputs are continuous column channels: no province id, no site id, no hard
     * spatial gate. High on cold plateaus and glacial basins, lower on steep exposed
     * slopes and geothermal ground, near-absent where it is warm or dry.
     */
    public static double snowAccumulation(WorldgenColumnSample c) {
        return snowAccumulation(c, c == null ? 0.0 : c.slope);
    }

    /**
     * ACT-3: {@link #snowAccumulation} with the shed term read from the 8-block baseline slope.
     *
     * <p>MEASURED, and it is the same defect {@link #rockExposureWide} already documents, one
     * channel further on. The shed factor is {@code 1 - 0.65 * clamp01(slope / EXPOSED_SLOPE)}, and
     * the 1-block slope of an integer height field alternates 0.000 / 0.167 on a gentle ramp. With
     * {@code EXPOSED_SLOPE = 0.62} that makes the factor alternate {@code 1.000 / 0.825} - a 17.5%
     * swing in the snow weight on ALTERNATING columns. Measured on
     * {@code ROCKY_system_0002_planet_01}, seed 19234, z=-300, x=20..26 through
     * {@link MaterialVariantField#explain}: {@code snow} reads 0.376, 0.376, 0.376 and then STEPS to
     * 0.310, 0.310, 0.311 - the ratio 0.824 is the shed factor to three digits. That one step moves
     * the cumulative weight boundary of the variant table from 0.260 to 0.247 while the facies field
     * moves 0.0014 per block, so the boundary sweeps past the field and the winning variant flips
     * from {@code us.astral_basalt} to {@code van.stone}. Because the colour theme rejects
     * {@code us.astral_basalt} on that world, the rejected candidate falls back to the province
     * material, so the flip is visible as {@code impactite <-> stone} with run lengths of 2-8
     * blocks and a worst 64-block window of 10.9% - over the 10% acceptance.
     *
     * <p>The fix is the one already applied to the rock channel: the material layer reads the wide
     * baseline, the role layer keeps the sharp reading. {@link #roleAt} still calls the sharp
     * {@link #snowAccumulation}, so no relief, biome, role or vegetation decision changes, and every
     * snow-correlation test still reads the same number it always did.
     */
    public static double snowAccumulationWide(WorldgenColumnSample c) {
        if (c == null) return 0.0;
        // A negative value means "no wide baseline was computed" (a hand-built fixture), in which
        // case the sharp reading is the only honest one.
        double slope = c.slopeWide >= 0.0 ? c.slopeWide : c.slope;
        return snowAccumulation(c, slope);
    }

    private static double snowAccumulation(WorldgenColumnSample c, double slopeForShed) {
        if (c == null) return 0.0;
        // Cold: full below ~0.22 local temperature, fading to 0 by ~0.45.
        double cold = clamp01((0.45 - c.temperature01) / 0.23);
        // Moisture supply: precipitation feeds snowfall; glacial intensity feeds it too.
        double supply = clamp01(Math.max(c.precipitation01, c.glacialIntensity * 0.9));
        // Elevation helps (plateaus hold snow), lowlands keep their share via cold+supply.
        double elevationFactor = clamp01(0.45 + c.elevation01 * 0.75);
        // Glacial terrain strongly favours accumulation.
        double glacialFactor = clamp01(0.55 + c.glacialIntensity * 0.9);
        double snow = cold * supply * elevationFactor * glacialFactor;
        // Steep faces shed snow toward exposed rock (the slope gate above handles cliffs;
        // this fades the approach to it).
        snow *= 1.0 - 0.65 * clamp01(slopeForShed / EXPOSED_SLOPE);
        // Geothermal ground melts it out locally.
        snow *= 1.0 - 0.8 * clamp01(c.volcanicIntensity / GEOTHERMAL_INTENSITY);
        return clamp01(snow);
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }
}
