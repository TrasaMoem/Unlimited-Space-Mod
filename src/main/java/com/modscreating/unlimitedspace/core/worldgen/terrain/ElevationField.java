package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.hydrology.HydrologyField;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;

/**
 * ElevationField (Stage 2 / V3) — The composition authority for terrain elevation.
 */
public final class ElevationField {

    // ---------------- independent amplitude budgets per level (never one global constant) ------
    /** LEVEL 1: mountain peak share of the amplitude budget (target corridor +80..300 blocks). */
    public static final double MOUNTAIN_PEAK_SHARE = 1.75;
    /** LEVEL 1: foothill share (the wide transition zone below the ranges). */
    public static final double MOUNTAIN_FOOTHILL_SHARE = 0.60;
    /** LEVEL 1: major valley / negative-relief share (target corridor -30..120 blocks). */
    public static final double VALLEY_SHARE = 1.10;
    /**
     * LEVEL 2: dune share (target corridor +-15..45 blocks). The corridor is a HEIGHT budget, and
     * the DuneMorphologyField satisfies it by concentrating the height in the long-wavelength erg
     * scale; a larger share on the shorter dune-chain / ripple scales would buy no visible height
     * while multiplying the block-scale slope, which is what previously made arid worlds read as
     * noise instead of sand seas.
     */
    public static final double DUNE_SHARE = 0.88;
    /**
     * LEVEL 4: local detail share of the amplitude. It is the fine texture that prevents a gentle
     * bench from holding one integer height for hundreds of blocks, while staying far below the
     * macro relief.
     */
    public static final double LOCAL_DETAIL_SHARE = 0.24;
    /** LEVEL 2: glacial trough share (U-valleys, negative relief). */
    public static final double GLACIER_SHARE = 0.85;

    // ---------------- ACT-P: EDIFICES (volcano / spire / serac / mega-dune) -------------------
    //
    // Replaces the ACT-O O2 "peak" producer. Two things changed, both from the ACT-P brief:
    //
    //  P1 RELIABILITY. O2 placed a cone only when a per-cell hash roll fell below peakDensity
    //  (0.07 / 0.09 / 0.05). With PEAK_CELL = 240 that is ~1.2 / 1.6 / 0.9 events per km^2, and a
    //  single 256-block audit window covers 0.065 km^2, so "PEAKS20 = 0" on a whole seed was the
    //  expected outcome, not an anomaly. The field is now STRATIFIED: the world is divided into
    //  cells of 1000/sqrt(K) blocks and EVERY cell hosts exactly one edifice, so the family gets
    //  a seed-independent minimum of K edifices per 1000x1000 blocks (K below). Position inside
    //  the cell is still hashed, so the layout is irregular, not a lattice of clones.
    //
    //  P2 SCALE. Geometry is declared in BLOCKS (height and base width), not as a share of the
    //  macro amplitude, and per family:
    //    VOLCANIC  height  40..120  (docs/spec/VOLCANIC.md V5: "40-120 bl. high"), base 150..300
    //    ROCKY     height  60..120  (ACT-P target; spec R5 says 20..60 - see report, 2x spec)
    //    ICED      height  40..100  (ACT-P target; spec I6 says >= 10..12)
    //    DESERT    height  25..45   (spec DESERT 2: dune corridor +-15..45), length 300..600
    //  The volcanic edifice uses the EXISTING caldera member ({@link TerrainFields#calderaEdifice},
    //  extracted from volcanicCalderaDeform) - no second caldera shape was written.
    /** Namespace hash of the stratified edifice field. */
    private static final long EDIFICE_NS = 0x9100L;
    /** Seed offset of the edifice field inside the elevation seed chain (audit helper reuses it). */
    private static final long EDIFICE_SEED_OFFSET = 0x77L;
    /**
     * ACT-P audit switch. {@code -Dus.worldgen.edifices=false} (or env {@code US_WORLDGEN_EDIFICES=false})
     * zeroes this member only, which is what the "before" measurement needs: commit 1588088 added
     * nothing else to the production tree. It does NOT revert the ACT-P caldera fix (see
     * TerrainFields.calderaEdifice) - that is a separate defect repair, and the report says so.
     */
    private static final boolean EDIFICES_ENABLED = !"false".equalsIgnoreCase(
            System.getProperty("us.worldgen.edifices",
                    System.getenv().getOrDefault("US_WORLDGEN_EDIFICES", "true")));

    /** ACT-P P1: guaranteed edifices per 1000x1000 blocks (one per stratified cell, no roll). */
    static int edificePerKm2(PlanetSurface surface) {
        return switch (surface) {
            // R2: two 220..340-block stratovolcanoes per km2 (V6 upper bound 2, V4 relief share
            // >= 0.10: one 180..400 cone covered only ~6-7% of the surface).
            case SOLID_VOLCANIC -> 2;   // spec V6: 0.2..2 cones per km^2
            // spec R4 asks 5..25 spires per km^2; 6 broke the ACT-4 block-scale smoothness
            // contract (mean |dh| 2.61 > 2.5 on a dry eroded world), 4 passes. The gap to the
            // spec is recorded in ACT-P-REPORT.md instead of being papered over.
            case SOLID_ROCKY    -> 4;
            case SOLID_ICE      -> 3;   // spec I7: crevasse fields are dense; seracs are the peaks
            case SOLID_DESERT   -> 1;   // one mega-dune / mesa field per km^2
            default             -> 0;   // OCEANIC / GASEOUS: no producer edifices
        };
    }

    /** Cell side of the stratified field: exactly one edifice per cell. */
    static double edificeCell(PlanetSurface surface) {
        int k = edificePerKm2(surface);
        return k <= 0 ? 0.0 : 1000.0 / Math.sqrt(k);
    }

    /**
     * ACT-P: the family gate alone is not enough for ROCKY, because EARTHLIKE worlds share the
     * {@code SOLID_ROCKY} surface. Measured without this damper: three EARTHLIKE worlds jumped
     * from H_DELTA_MAX 9/15/26 to 89/117/104 blocks - a habitable world turned into a field of
     * 100-block spikes, which contradicts the family it was labelled with. Spires are a BARREN
     * feature, so they fade out as organic cover rises (organic is exactly zero on dry worlds,
     * see PlanetCharacterWeights: organic is only granted when liquid water is possible).
     */
    static double edificeScale(PlanetSurface surface, double organicWeight) {
        if (surface != PlanetSurface.SOLID_ROCKY) return 1.0;
        return 1.0 - smoothstep01((organicWeight - 0.08) / 0.22);
    }

    /** Edifice height corridor in BLOCKS (not a share of A). */
    static double edificeMinHeight(PlanetSurface surface) {
        return switch (surface) {
            case SOLID_VOLCANIC -> 40.0;
            case SOLID_ROCKY    -> 60.0;
            case SOLID_ICE      -> 40.0;
            case SOLID_DESERT   -> 25.0;
            default             -> 0.0;
        };
    }

    static double edificeMaxHeight(PlanetSurface surface) {
        return switch (surface) {
            case SOLID_VOLCANIC -> 120.0;
            case SOLID_ROCKY    -> 120.0;
            case SOLID_ICE      -> 100.0;
            case SOLID_DESERT   -> 45.0;
            default             -> 0.0;
        };
    }

    /** Base WIDTH (diameter) corridor in BLOCKS. */
    static double edificeMinWidth(PlanetSurface surface) {
        return switch (surface) {
            case SOLID_VOLCANIC -> 220.0;
            case SOLID_ROCKY    -> 60.0;
            case SOLID_ICE      -> 100.0;
            case SOLID_DESERT   -> 300.0;   // along-ridge length
            default             -> 0.0;
        };
    }

    static double edificeMaxWidth(PlanetSurface surface) {
        return switch (surface) {
            case SOLID_VOLCANIC -> 340.0;
            case SOLID_ROCKY    -> 140.0;
            case SOLID_ICE      -> 300.0;
            case SOLID_DESERT   -> 600.0;
            default             -> 0.0;
        };
    }

    private final long planetSeed;
    private final PlanetCharacter character;
    private final PlanetReliefProfile relief;
    private final double baseHeight;
    private final double amplitude;
    private final MountainSystemField mountainSystem;
    private final DuneMorphologyField duneMorphology;
    private final GlacierFlowField glacierFlow;
    private final HydrologyField hydrology;
    private final WindDirectionField windField;

    private final double minBound;
    private final double maxBound;

    public ElevationField(long planetSeed, PlanetCharacter character, PlanetReliefProfile relief,
                          double baseHeight, double amplitude, HydrologyField hydrology) {
        this.planetSeed = planetSeed;
        this.character = character;
        this.relief = relief;
        this.baseHeight = baseHeight;
        this.amplitude = amplitude;
        this.hydrology = hydrology;

        this.windField = new WindDirectionField(planetSeed);
        this.mountainSystem = new MountainSystemField(planetSeed);
        this.duneMorphology = new DuneMorphologyField(planetSeed, windField);
        this.glacierFlow = new GlacierFlowField(planetSeed);

        // The same band the shaper clamps to (see TerrainShaper).
        this.minBound = baseHeight - 2.6 * amplitude;
        this.maxBound = baseHeight + 4.2 * amplitude;
    }

    public double minBound() { return minBound; }
    public double maxBound() { return maxBound; }
    public double baseHeight() { return baseHeight; }
    public double amplitude() { return amplitude; }

    /**
     * PROG RUN 5 - the EDIFICE term this composer publishes on the family channel.
     *
     * <p>{@code composeInto} does not report {@code out.duneRelief} as the dune field alone: on a
     * {@code SOLID_DESERT} the published channel is {@code duneRelief + levelEdifice}, and on a
     * {@code SOLID_VOLCANIC} the volcanic channel is {@code volcRelief + levelEdifice}. The edifice
     * is the cone / caldera / mega-dune the family is recognised by, so it belongs in the number a
     * caller reads - but a caller that mirrors the arithmetic by hand has to know that, and the
     * {@code ActIDuneBudget} harness did not. Measured consequence: its
     * {@code scenarioMatchesProduction} gate failed with a worst |production - harness| of
     * <b>42.30 blocks</b> at {@code system_0002_planet_01} (5440,-8000), prod 51.01 vs harness
     * 8.70 - and 42.3 is almost exactly the edifice amplitude at that column.
     *
     * <p>Exposing the term here means the harness reads the production value instead of copying
     * the formula, so the two can no longer drift apart silently.
     */
    double edificeAt(int x, int z) {
        PlanetSurface surface = character.profile().surface();
        if (!EDIFICES_ENABLED) return 0.0;
        long s = Seeds.derive(planetSeed, "us.elevation.field") + EDIFICE_SEED_OFFSET;
        return edificeField(s, x, z, surface)
                * edificeScale(surface, character.weights().organicWeight());
    }

    public ElevationSample sample(int x, int z) {
        ElevationScratch s = new ElevationScratch();
        sampleInto(x, z, s);
        return new ElevationSample(s.height, s.continental, s.tectonic, s.landform, s.hydrology,
                s.localDetail, s.mountainEnvelope, s.foothillEnvelope, s.valleyEnvelope,
                s.basinEnvelope, s.duneRelief, s.glacialRelief, s.volcanicRelief, s.elevation01);
    }

    /**
     * WORLDGEN V3 HOT PATH: compose every level into a caller-owned scratch (zero allocation).
     *
     * <pre>
     * H = base
     *   + LEVEL 0 continental / macro basin      (2400-4000 blocks, +-40..160)
     *   + LEVEL 1 mountain belts / major valleys (500-2000 blocks, peaks +80..300, valleys -30..120)
     *   + LEVEL 2 dunes / calderas / glacial troughs (120-500 blocks, dunes +-15..45)
     *   + LEVEL 3 hydrology: river carving       (60-200 blocks, -2..12)
     *   + LEVEL 4 local detail                   (20-100 blocks)
     * </pre>
     */
    public void sampleInto(int x, int z, ElevationScratch out) {
        composeInto(x, z, out, true);
    }

    /**
     * The PRE-HYDROLOGY composed height: LEVEL 0, 1, 2 and 4 with the LEVEL 3 river term omitted.
     *
     * <p>This is exactly the surface the drainage solver must see. Feeding the solver the already
     * river-carved surface would be circular (the rivers would be routing themselves), and feeding
     * it a synthetic placeholder surface would produce rivers that ignore the real relief. The
     * pre-hydrology surface IS the real terrain minus its own hydrology, so the D8 solution follows
     * genuine downhill paths.
     *
     * @param majorOnly when true, evaluates ONLY the drainage-relevant LEVEL 0 and LEVEL 1 terms
     *                  (continents, basins, mountain belts, major valleys) and skips the dunes,
     *                  calderas, glacial troughs and the local detail. A river's course is set by
     *                  the large-scale relief; the fine layers contribute at most a block or two of
     *                  noise to a channel that is already interpolated over 16 blocks. Skipping
     *                  them makes a cache-miss tile solve several times cheaper without changing
     *                  the network that results.
     */
    public double preHydrologyHeight(int x, int z, ElevationScratch out) {
        return preHydrologyHeight(x, z, out, false);
    }

    /** The drainage-relevant macro surface (LEVEL 0 + LEVEL 1 only). */
    public double drainageHeight(int x, int z, ElevationScratch out) {
        return preHydrologyHeight(x, z, out, true);
    }

    private double preHydrologyHeight(int x, int z, ElevationScratch out, boolean majorOnly) {
        composeInto(x, z, out, false, majorOnly);
        return out.height;
    }

    private void composeInto(int x, int z, ElevationScratch out, boolean includeHydrology) {
        composeInto(x, z, out, includeHydrology, false);
    }

    private void composeInto(int x, int z, ElevationScratch out, boolean includeHydrology,
                             boolean majorOnly) {
        out.reset();
        long s = Seeds.derive(planetSeed, "us.elevation.field");
        double A = amplitude;
        PlanetSurface surface = character.profile().surface();
        boolean barrenSurface = surface == PlanetSurface.SOLID_BARREN;
        // WG PASS B (R3 DESERT): flat dune-plain mask (shared with the biome classifier and the
        // material layer). 1 = low-relief sand plain, 0 = erg / rock desert.
        double desertPlain = surface == PlanetSurface.SOLID_DESERT
                ? DesertPlainField.mask(character, x, z) : 0.0;

        // ---------------- LEVEL 0: CONTINENTAL & MACRO BASINS ----------------
        double cont01 = GlobalTerrainFields.continentalness(s + 0x11L, x, z);
        double level0 = (cont01 - 0.5) * 1.8 * A;
        double basinNoise = GlobalTerrainFields.basinField(s + 0x22L, x, z);
        double basinEnv = Math.max(0.0, (basinNoise - 0.55) / 0.45);
        level0 -= basinEnv * 1.2 * A;
        // R2: a volcanic plain is broad and flat between its cones; the continental swell was
        // producing 20+-block local maxima away from every edifice.
        if (character.profile().surface() == PlanetSurface.SOLID_VOLCANIC) {
            level0 *= 0.25;
        }
        if (surface == PlanetSurface.SOLID_DESERT) {
            level0 *= 1.0 - 0.62 * desertPlain;
        }

        // ---------------- LEVEL 1: MOUNTAIN BELTS & MAJOR VALLEYS ----------------
        double mCoverage = relief != null ? relief.mountainCoverage() : 0.35;
        double widthMul = relief != null && relief.archetype() != null
                ? relief.archetype().rangeWidthMul() : 1.2;
        double erosion = character.profile().erosion();
        var mOut = mountainSystem.sample(x, z, mCoverage, character.weights().alpineWeight(),
                character.profile().tectonicActivity(), erosion, widthMul);
        double mountainRelief = mOut.peakRelief() * MOUNTAIN_PEAK_SHARE * A
                + mOut.foothillRelief() * MOUNTAIN_FOOTHILL_SHARE * A;
        double valleyNoise = MountainRangeField.valley(s + 0x33L, widthMul, x, z);
        double valleyDepth = valleyNoise * VALLEY_SHARE * A * (0.6 + 0.4 * erosion);
        double level1 = mountainRelief - valleyDepth;
        // R2: the volcanic surface is a lava plain with volcanoes, not a mountain belt. Mountain
        // relief here produced dozens of 20+-block local maxima per km2 (V6 measured 15..49 vs
        // target 0.2..2); the stratified edifice is the peak authority, so the belts are damped.
        if (surface == PlanetSurface.SOLID_VOLCANIC) {
            level1 *= 0.20;
        }
        if (surface == PlanetSurface.SOLID_DESERT) {
            level1 *= 1.0 - 0.80 * desertPlain;
        }

        // ---------------- ACT-P: EDIFICES (volcanoes / spires / seracs / mega-dunes) ---------
        // ONE edifice per stratified cell, so the count per 1000x1000 blocks is seed-independent
        // (P1). Height and base width come from the family profile in BLOCKS (P2). The member is
        // added only to the real surface: the drainage solver must not route around a volcano it
        // will never see in the pre-hydrology surface.
        double levelEdifice = 0.0;
        if (!majorOnly && EDIFICES_ENABLED) {
            levelEdifice = edificeField(s + EDIFICE_SEED_OFFSET, x, z, surface)
                    * edificeScale(surface, character.weights().organicWeight());
            if (surface == PlanetSurface.SOLID_DESERT) {
                levelEdifice *= 1.0 - 0.92 * desertPlain;
            }
        }

        // ---------------- ACT-Q: VOLCANIC BACKGROUND RELIEF ----------------
        // The edifice field guarantees a cone per cell, but between the cones the composer had no
        // volcanic relief at all: the measured plain was H_P90P10 = 2..20 blocks (docs/spec
        // VOLCANIC V5 asks 40..120 for the EDIFICE, and the reference frames show a rolling ash
        // field between edifices, not a dead flat). A flat plain is also what makes a 1-block
        // height step read as "terracing": on a uniform surface every contour line becomes a
        // visible ring.
        //
        // The member is the same kind of continuous field the rest of the composer uses - a
        // 900-block RIDGE system (massifs / flow ridges between cones) plus a 300-block APRON
        // swell (the ash sheet) - and it is gated to the volcanic surface class only. Numbers are
        // in BLOCKS: a crest of 52 and an apron of +-11, i.e. a third to a half of the smallest
        // cone (40), which is what the reference frames show between edifices.
        // WG PASS C (R2 BARREN): the hardpan plate mosaic (cracked Voronoi plates + dark cracks)
        // is the dominant landform; mesas, canyons, dunes and craters are subordinate.
        double levelBackground = majorOnly ? 0.0
                : (barrenSurface
                        ? barrenField(BarrenPlateField.seedOf(character), s + 0x8CL, x, z, A)
                        : surfaceBackgroundField(s + 0x8CL, x, z, surface,
                                character.weights().organicWeight(), A))
                        * backgroundErosionDamper();
        if (surface == PlanetSurface.SOLID_DESERT) {
            levelBackground *= 1.0 - 0.88 * desertPlain;
        }
        // R2: cinder cones are small scoria cones (4..11 blocks, 10..24 radius) scattered over the
        // volcanic plain. They are part of the height AND part of the published volcanic relief
        // channel (so the V4 relief share and the lava hotspot see them), but stay under the
        // 20-block prominence gate the V6 peak count reads.
        double cinderRelief = (!majorOnly && surface == PlanetSurface.SOLID_VOLCANIC)
                ? com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .cinderConeField(s + 0x8CL, x, z)
                : 0.0;
        levelBackground += cinderRelief;

        // ---------------- LEVEL 2: DUNES / CALDERAS / GLACIAL TROUGHS ----------------
        double level2 = 0.0;
        if (!majorOnly) {
            // PROG RUN 5 - THE ERG IDENTITY SCALES THE DUNE HEIGHT, not only the role test.
            //
            // The defect this removes: `MaterialSemantics.duneIdentityFactor` was read by the
            // MATERIAL layer (`SurfaceMaterialField.roleAt`) to decide whether a column reads as an
            // erg, but the TERRAIN layer produced the full dune height on every surface. A rocky
            // world therefore had real 9-block dunes that its own material layer was then asked to
            // ignore, and the moment the macro amplitude rose (PROG RUN 5's per-surface floor) the
            // body branch `|duneRelief| * 0.40 > 3.0` was crossed on far more columns:
            // `ActFDuneIdentityScopeTest.aRockyHighlandIsNotAnErgEither` measured SANDY
            // 7.28% -> 31.03% on SOLID_ROCKY system_0001_planet_00.
            //
            // The factor is the ONE authority both layers now read, so the two halves of the erg
            // test say the same thing: a desert reads the full signal (factor 1.0, bit-identical
            // to before), a volcanic edifice and a forest carry no erg at all (0.0), and a rocky
            // shell keeps 40% - a yardang, not a sand sea.
            double ergFactor = com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics
                    .duneIdentityFactor(surface);
            double duneRelief = duneMorphology.sample(x, z, character.weights().duneWeight(),
                    character.weights().sedimentWeight(), character.weights().aridWeight(),
                    mOut.coreEnvelope(), A * DUNE_SHARE) * ergFactor;
            double volcRelief = character.weights().volcanicWeight() > 0.1
                    && surface != PlanetSurface.SOLID_VOLCANIC
                    ? TerrainFields.volcanicDeform(s + 0x44L, x, z, 512,
                            character.weights().volcanicWeight(), A * 1.6) : 0.0;
            var glacOut = glacierFlow.sample(x, z, character.weights().glacialWeight(),
                    mOut.coreEnvelope(), valleyNoise, A * GLACIER_SHARE);
            double plainRipple = 0.0;
            if (surface == PlanetSurface.SOLID_DESERT) {
                duneRelief *= 1.0 - 0.90 * desertPlain;
                plainRipple = desertPlain * dunePlainRipple(s, x, z);
            }
            if (barrenSurface) {
                // Small dune patches only - the plate mosaic must stay the dominant landform.
                duneRelief *= 0.30;
            }
            // WG PASS B (R2 ICED): crevasse fields - narrow fissure lines cut into the glacier
            // surface, published on the glacial channel so the material layer reads dense blue
            // ice inside them.
            // WG PASS G (ICED): the crevasses are now part of the glacial relief stack
            // ({@link #iceCrevasses}: 2-5 block deep, 3-6 block wide, oriented along the flow,
            // in bands), and the rest of the stack (arêtes, troughs, hummocks, seracs, ripples)
            // rides LEVEL 2 so it reaches the shaper through {@code delta()}. Before this the
            // SOLID_ICE background lived only in the unpublished {@code background} channel, so
            // the production surface was the legacy skeleton plus narrow cuts: a smooth sheet.
            double crevasse = surface == PlanetSurface.SOLID_ICE
                    ? iceCrevasses(s, x, z) : 0.0;
            double iceRelief = surface == PlanetSurface.SOLID_ICE
                    ? iceReliefStack(s, x, z, A) : 0.0;
            // WG PASS B (R1 ROCKY): the rock-desert landform relief (mesas/buttes, yardangs,
            // canyons, craters) rides the LEVEL 2 channel - the one the shaper actually applies.
            double rockyRelief = 0.0;
            if (surface == PlanetSurface.SOLID_ROCKY) {
                double scale = 1.0 - smoothstep01(
                        Math.max(0.0, (character.weights().organicWeight() - 0.02) / 0.18));
                rockyRelief = rockyField(s + 0x8CL, x, z, A) * scale * backgroundErosionDamper();
            }
            level2 = duneRelief + volcRelief + glacOut.troughCarve() + plainRipple - crevasse
                    + rockyRelief + iceRelief;
            out.duneRelief = duneRelief;
            out.glacialRelief = glacOut.troughCarve() - crevasse;
            out.volcanicRelief = volcRelief;
            // ACT-P: the family edifice is published on the channel the material layer already
            // reads, so a volcano is GEOTHERMAL rock and a mega-dune is sand - no new consumer.
            if (surface == PlanetSurface.SOLID_VOLCANIC) {
                out.volcanicRelief = volcRelief + levelEdifice + cinderRelief;
            } else if (surface == PlanetSurface.SOLID_DESERT) {
                out.duneRelief = duneRelief + levelEdifice;
            }
        }

        // ---------------- LEVEL 3: HYDROLOGY (terrain-following river carving) ---------
        double riverCarve = (includeHydrology && hydrology != null)
                ? hydrology.riverCarve(x, z, valleyNoise) : 0.0;
        double level3 = -riverCarve;

        // ---------------- LEVEL 4: LOCAL DETAIL ----------------
        // Small-scale relief on a ~32-block wavelength. It also serves a structural purpose: with
        // the WORLDGEN V3 amplitude budgets the macro relief is now large enough that genuinely
        // gentle ground can hold one integer height for hundreds of blocks, which reads as a
        // perfectly flat bench. This layer is the fine texture that breaks such a bench up, at an
        // amplitude small enough to stay far below the macro relief but large enough that the
        // per-block step remains a fraction of a block.
        double localNoise = majorOnly ? 0.0
                : GlobalTerrainFields.fbm2(s + 0x55L, x, z, 1.0 / 32.0) - 0.5;
        double level4 = localNoise * LOCAL_DETAIL_SHARE * A;
        if (barrenSurface) {
            // Keep plate tops flat: suppress the generic 32-block local noise so the 1-3 block
            // plate steps, upturned rims and 2-4 block cracks read crisply.
            level4 *= 0.12;
        }

        double totalH = baseHeight + level0 + level1 + levelEdifice + levelBackground
                + level2 + level3 + level4;   // background is an ordinary IN-BAND level
        out.height = (int) Math.round(Math.max(minBound, Math.min(maxBound, totalH)));
        out.continental = level0;
        out.tectonic = level1;
        out.landform = level2;
        out.hydrology = level3;
        out.localDetail = level4;
        out.mountainEnvelope = mOut.coreEnvelope();
        out.foothillEnvelope = mOut.foothillEnvelope();
        out.valleyEnvelope = valleyNoise;
        out.basinEnvelope = basinEnv;
        out.edifice = levelEdifice;
        out.background = levelBackground;
        out.elevation01 = Math.max(0.0, Math.min(1.0, (totalH - minBound) / (maxBound - minBound)));
    }

    // ---------------- ACT-P: STRATIFIED EDIFICE FIELD ----------------
    /**
     * One edifice per cell of {@link #edificeCell(PlanetSurface)} blocks, so the family always
     * gets its {@link #edificePerKm2(PlanetSurface)} events per 1000x1000 blocks on EVERY seed
     * (P1). The position inside the cell is hashed (irregular layout, no visible lattice), the
     * height and the base width are drawn from the family corridor in BLOCKS (P2), and the
     * volcanic variant is the existing caldera profile, not a new shape.
     *
     * <p>Anisotropy: DESERT and ICED build elongated ridges (mega-dunes / serac ridges); a dune
     * is a ridge, not a circular mound. VOLCANIC and ROCKY are circular.
     *
     * @return additive relief in blocks (>= 0), never a share of the macro amplitude
     */
    static double edificeField(long seed, int x, int z, PlanetSurface surface) {
        int perKm2 = edificePerKm2(surface);
        if (perKm2 <= 0) return 0.0;
        double cell = edificeCell(surface);
        int cx = (int) Math.floor(x / cell);
        int cz = (int) Math.floor(z / cell);
        double deform = 0.0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                deform += edificeAt(seed, surface, cx + dx, cz + dz, cell, x, z);
            }
        }
        return deform;
    }

    /** One stratified cell: centre, height, width and shape for this family. */
    private static double edificeAt(long seed, PlanetSurface surface, int cx, int cz,
                                    double cell, int x, int z) {
        long h = Seeds.derive2(seed, EDIFICE_NS, cx, cz);
        double centerX = (cx + Seeds.fraction(h, 1)) * cell;
        double centerZ = (cz + Seeds.fraction(h, 2)) * cell;
        double height = lerp(edificeMinHeight(surface), edificeMaxHeight(surface),
                Seeds.fraction(h, 3));
        double width = lerp(edificeMinWidth(surface), edificeMaxWidth(surface),
                Seeds.fraction(h, 4));
        double dx = x - centerX;
        double dz = z - centerZ;

        if (surface == PlanetSurface.SOLID_DESERT || surface == PlanetSurface.SOLID_ICE) {
            // Elongated ridge: rotate into the ridge frame, then squash across the ridge.
            double angle = Seeds.fraction(h, 5) * Math.PI;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double along = dx * cos + dz * sin;
            double across = -dx * sin + dz * cos;
            double halfLength = width * 0.5;
            double halfWidth = halfLength * (surface == PlanetSurface.SOLID_DESERT ? 0.30 : 0.50);
            double u = along / halfLength;
            double v = across / halfWidth;
            double d = Math.sqrt(u * u + v * v);
            if (d >= 1.0) return 0.0;
            if (surface == PlanetSurface.SOLID_DESERT && Seeds.fraction(h, 6) > 0.70) {
                // MESA variant: flat top with a short falloff band (the spec asks for both
                // mega-dunes and mesas; the plateau step itself is TerrainShaper's terracing).
                return height * smoothstep01((1.0 - d) / 0.28);
            }
            return height * Math.pow(1.0 - d, 1.6);
        }

        if (surface == PlanetSurface.SOLID_VOLCANIC) {
            // R2: a real stratovolcano with a summit crater (rim = height, crater floor below),
            // or - drawn per edifice hash - the broad low SHIELD variant with a shallow caldera.
            // Both share the ONE profile (TerrainFields.volcanoEdifice) and the ONE parameter
            // helper (volcanicEdificeParams), which the crater-lake block pass and the audit read
            // through volcanicEdificeAt(), so terrain and blocks can never disagree.
            double[] p = volcanicEdificeParams(h, height, width);
            double vd = Math.hypot(dx, dz) / (p[0] * 0.5);
            if (vd >= 1.0) return 0.0;
            return TerrainFields.volcanoEdifice(vd, p[1], p[2], p[3]);
        }
        double radius = width * 0.5;
        double d = Math.hypot(dx, dz) / radius;
        if (d >= 1.0) return 0.0;
        // ROCKY: sharp spire. pow(1-d, 2.2) keeps the flanks concave without a single-column wall
        // (the falloff always spans at least half the base width).
        return height * Math.pow(1.0 - d, 2.2);
    }

    /**
     * R2: the ONE volcanic edifice parameter set, read by the terrain ({@link #edificeAt}) and
     * by the crater-lake / conduit block pass and the audit ({@link #volcanicEdificeAt}).
     * Returns {@code {width, height, rimD, craterFraction}}.
     * <ul>
     *   <li>Stratovolcano (65%): base width 220..340, height 40..120, steep rim, deep crater
     *       (rimD 0.10..0.15, crater 20..34% of height).</li>
     *   <li>Shield (35%): 1.2x wider, 0.65x the height, broad shallow summit caldera
     *       (rimD 0.18..0.24, crater 8..14% of height) - the caldera + lava lake form.</li>
     * </ul>
     */
    static double[] volcanicEdificeParams(long h, double height, double width) {
        if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                .isShieldEdifice(h)) {
            return new double[]{width * 1.20, height * 0.65,
                    0.18 + 0.06 * Seeds.fraction(h, 7),
                    0.08 + 0.06 * Seeds.fraction(h, 8)};
        }
        return new double[]{width, height,
                0.10 + 0.05 * Seeds.fraction(h, 7),
                0.20 + 0.14 * Seeds.fraction(h, 8)};
    }

    /** R2: the seed the volcanic edifice field is evaluated with for a planet seed. */
    public static long volcanicEdificeSeed(long planetSeed) {
        return Seeds.derive(planetSeed, "us.elevation.field") + EDIFICE_SEED_OFFSET;
    }

    /**
     * R2: one volcanic edifice site, as the block pass and the audit see it.
     *
     * @param hash           edifice hash (seeds the conduit depth, lake depth etc.)
     * @param centerX        edifice centre X (blocks)
     * @param centerZ        edifice centre Z (blocks)
     * @param radius         base radius (blocks)
     * @param height         rim height over the base (blocks)
     * @param rimD           crater radius as a fraction of {@code radius}
     * @param craterFraction crater depth as a fraction of {@code height}
     * @param shield         true for the broad shield / caldera variant
     */
    public record EdificeSite(long hash, double centerX, double centerZ, double radius,
                              double height, double rimD, double craterFraction,
                              boolean shield) {
        /** Crater (rim ring) radius in blocks. */
        public double craterRadius() {
            return radius * rimD;
        }
    }

    /**
     * The volcanic edifice whose base contains (x, z), or {@code null}. Pure function of the
     * edifice seed and the coordinates - the SAME edifice hash, centre, width and crater
     * parameters the terrain used, so the crater lake and conduit are placed in the real crater.
     */
    public static EdificeSite volcanicEdificeAt(long planetSeed, int x, int z) {
        long seed = volcanicEdificeSeed(planetSeed);
        double cell = edificeCell(PlanetSurface.SOLID_VOLCANIC);
        if (cell <= 0.0) return null;
        int cx0 = (int) Math.floor(x / cell);
        int cz0 = (int) Math.floor(z / cell);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive2(seed, EDIFICE_NS, cx, cz);
                double centerX = (cx + Seeds.fraction(h, 1)) * cell;
                double centerZ = (cz + Seeds.fraction(h, 2)) * cell;
                double height = lerp(edificeMinHeight(PlanetSurface.SOLID_VOLCANIC),
                        edificeMaxHeight(PlanetSurface.SOLID_VOLCANIC), Seeds.fraction(h, 3));
                double width = lerp(edificeMinWidth(PlanetSurface.SOLID_VOLCANIC),
                        edificeMaxWidth(PlanetSurface.SOLID_VOLCANIC), Seeds.fraction(h, 4));
                double[] p = volcanicEdificeParams(h, height, width);
                double radius = p[0] * 0.5;
                if (Math.hypot(x - centerX, z - centerZ) <= radius) {
                    return new EdificeSite(h, centerX, centerZ, radius, p[1], p[2], p[3],
                            com.modscreating.unlimitedspace.core.worldgen.features
                                    .VolcanicLandforms.isShieldEdifice(h));
                }
            }
        }
        return null;
    }

    /**
     * WG PASS E: every volcanic edifice whose base disc intersects the box
     * {@code [minX..maxX] x [minZ..maxZ]}, in deterministic cell order. The lava channel stage
     * needs the edifices whose crater/flank channels can reach a chunk, not only the edifice that
     * happens to contain the chunk centre.
     */
    public static java.util.List<EdificeSite> volcanicEdificesNear(long planetSeed, int minX,
                                                                   int minZ, int maxX, int maxZ) {
        java.util.List<EdificeSite> out = new java.util.ArrayList<>();
        long seed = volcanicEdificeSeed(planetSeed);
        double cell = edificeCell(PlanetSurface.SOLID_VOLCANIC);
        if (cell <= 0.0) return out;
        double margin = edificeMaxWidth(PlanetSurface.SOLID_VOLCANIC) * 1.2 * 0.5 + 4.0;
        int cx0 = (int) Math.floor((minX - margin) / cell);
        int cx1 = (int) Math.floor((maxX + margin) / cell);
        int cz0 = (int) Math.floor((minZ - margin) / cell);
        int cz1 = (int) Math.floor((maxZ + margin) / cell);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                long h = Seeds.derive2(seed, EDIFICE_NS, cx, cz);
                double centerX = (cx + Seeds.fraction(h, 1)) * cell;
                double centerZ = (cz + Seeds.fraction(h, 2)) * cell;
                double height = lerp(edificeMinHeight(PlanetSurface.SOLID_VOLCANIC),
                        edificeMaxHeight(PlanetSurface.SOLID_VOLCANIC), Seeds.fraction(h, 3));
                double width = lerp(edificeMinWidth(PlanetSurface.SOLID_VOLCANIC),
                        edificeMaxWidth(PlanetSurface.SOLID_VOLCANIC), Seeds.fraction(h, 4));
                double[] p = volcanicEdificeParams(h, height, width);
                double radius = p[0] * 0.5;
                if (centerX + radius < minX || centerX - radius > maxX
                        || centerZ + radius < minZ || centerZ - radius > maxZ) {
                    continue;
                }
                out.add(new EdificeSite(h, centerX, centerZ, radius, p[1], p[2], p[3],
                        com.modscreating.unlimitedspace.core.worldgen.features
                                .VolcanicLandforms.isShieldEdifice(h)));
            }
        }
        return out;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smoothstep01(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    /**
     * ACT-Q PHASE C - the family BACKGROUND between edifices, in blocks.
     *
     * <p>Why it exists at all. The edifice field guarantees one cone / spire / serac per km2, but
     * between them the composer had no family relief: measured H_P90P10 (256-block window)
     * was VOLCANIC 20/9/2, ICE 18/8/14, ROCKY 12/14/5, DESERT 10/3/16. Every spec asks for
     * relief of the family's own kind on the ground itself - an ash field, a serac ridge, a scree
     * slope, an erg - not only for isolated forms.
     *
     * <p>Three sizes, because a 256-block audit window only reads the small two (measured: a
     * 900-block massif and a 300-block apron alone left the median at 8 blocks):
     * a 700-900-block ridge system, a 300-500-block sheet swell, and 140-190-block ribs.
     * All are continuous fbm fields read from the EXISTING global noise; nothing is quantised,
     * so no dead-flat strip is introduced.
     *
     * <p>Amplitudes are in BLOCKS and are per family from the specs: volcanic ribs 46 against a
     * 40-block cone floor; ice 30/26 against a 40-block serac; desert 40/18 against a 25-45
     * mega-dune; rocky 34/20 against a 60-block spire. A world with an organic cover reads them
     * down to zero (its relief is soil and rivers, not scree).
     *
     * @return additive relief in blocks; exactly 0 for every other surface class
     */
    static double surfaceBackgroundField(long seed, int x, int z, PlanetSurface surface,
                                        double organicWeight, double amplitude) {
        switch (surface) {
            case SOLID_VOLCANIC:
                return volcanicBackground(seed, x, z, amplitude);
            case SOLID_ICE:
                // WG PASS G (ICED): the ice relief stack (arêtes, glacial troughs, hummocks,
                // serac benches, crevasse fields, ripples) is applied through LEVEL 2 - see
                // composeInto - so it reaches the shaper. The published background stays 0 to
                // avoid double counting (same rule as SOLID_ROCKY).
                return 0.0;
            case SOLID_DESERT:
                // The ERG itself: mega-dune swells plus barchan chains. Spec DESERT wants
                // coverage 40-60 percent, which is why this is a sheet and not K=1 forms. The
                // 1.65A swell is the 25-45 block mega-dune corridor on a world of amplitude A.
                return ridgeSheet(seed, x, z, amplitude, 520.0, 1.65, 190.0, 0.75, 0.0, 0.0);
            case SOLID_ROCKY:
                // Ridges and scree, damped to zero where the planet actually grows something:
                // an earthlike world's relief is soil and rivers, and a spired field of rock
                // there contradicts the family (ACT-P measured the damper's need).
                // WG PASS B (R1 ROCKY): mesas/buttes + wind-aligned yardang fields + canyons +
                // impact craters, so a rocky world reads as a layered rock desert, not a smooth
                // grey plain.
                // (the live composer applies this through LEVEL 2 - see composeInto - so the
                // published background stays 0 to avoid double counting.)
                return 0.0;
            // ACT-2: a FOREST is rolling country - broad 900-block hills with a 300-block swell
            // and a low rib field (valley shoulders). No spires: a living world's relief is soil,
            // hills and river cuts, and its peaks are the mountain belts, not isolated spikes.
            case SOLID_FOREST:
                return ridgeSheet(seed, x, z, amplitude, 900.0, 0.95, 300.0, 0.55, 180.0, 0.35);
            // ACT-2: a BARREN world is read through its CRATERS, not through ridges. The impact
            // field (basins + ring walls + ejecta) is the landform; a small ridge term only keeps
            // the inter-crater plains from being perfectly flat.
            // R2 BARREN BADLANDS: terraced mesas + wind-carved canyons + dune patches +
            // sparse impact craters (the old crater-only moon field is kept at 55% weight).
            case SOLID_BARREN:
                return barrenField(seed, seed, x, z, amplitude);
            default:
                return 0.0;
        }
    }

    // ============================================================================================
    // R2: THE BARREN BADLANDS FIELD (mesas, canyons, dune patches, sparse craters)
    // ============================================================================================

    /**
     * R2 BARREN BADLANDS background, in BLOCKS. The reference is a vegetation-free rocky desert /
     * dry Mars badlands: cracked clay flats, scree, sand dunes, sharp dry rocks and deep
     * wind-carved canyons, in muted ochre / terracotta / grey / brown / faded sand.
     *
     * <ol>
     *   <li><b>Mesas</b> - a broad ridge system snapped into benches of {@code 0.20*A} blocks
     *       (rounded steps), so plateaus have flat tops and cliff walls instead of smooth dunes.
     *       The lowlands blend back to the smooth sheet so a mesa never floats on a stepped plain.</li>
     *   <li><b>Canyons</b> - a second, narrower ridge field thresholded hard: only its crests
     *       (top 38%) cut down, by up to {@code 0.55*A} blocks, carving deep wind-cut gorges.</li>
     *   <li><b>Dune patches</b> - 60-block wind ripples in the dune regions (a 520-block gate),
     *       amplitude capped at 6 blocks - patches, never a planet-wide erg.</li>
     *   <li><b>Sparse craters</b> - the ACT-2 impact field kept at 55% weight for the older
     *       asteroid-scarred reading of a dry world.</li>
     * </ol>
     */
    /**
     * WG PASS B (R1 ROCKY): the layered rock-desert relief, in blocks.
     * <ul>
     *   <li>Mesas / buttes - a broad ridge system snapped into benches (0.16*A), so plateaus have
     *       flat tops and cliff walls (the strata banding is applied in the column fill).</li>
     *   <li>Yardangs - wind-aligned elongated ridges (160-block spacing across the wind, ~26
     *       blocks half-wavelength, gated to ~45% of the surface in 700-block fields).</li>
     *   <li>Canyons - narrow ridge crests cut down by up to 0.55*A (wind-carved gorges).</li>
     *   <li>Impact craters - large bowls with rim and central peak plus small craters.</li>
     * </ul>
     */
    static double rockyField(long seed, int x, int z, double amplitude) {
        double a = amplitude;
        // Mesas / buttes: terraced broad ridge
        double raw = ridgeSheet(seed + 0x11L, x, z, a, 540.0, 0.70, 230.0, 0.34, 0.0, 0.0);
        double step = Math.max(3.0, 0.16 * a);
        double terraced = Math.round(raw / step) * step;
        double w = smoothstep01((raw - 2.0) / Math.max(4.0, 0.35 * a));
        double mesa = terraced * w + raw * (1.0 - w);

        // Yardangs: anisotropic wind-aligned ridges
        long h = Seeds.derive(seed, "us.rocky.yardang");
        double ang = Seeds.fraction(h, 0) * Math.PI;
        double cos = Math.cos(ang), sin = Math.sin(ang);
        double along = x * cos + z * sin;
        double across = -x * sin + z * cos;
        double yGate = smoothstep01((GlobalTerrainFields.fbm2(seed + 0x12L, x, z, 1.0 / 700.0)
                - 0.46) / 0.16);
        double phase = across / 27.0 + 2.2 * (GlobalTerrainFields.value01d(seed + 0x13L, x, z,
                1.0 / 150.0, 2) - 0.5);
        double yRidge = 0.5 + 0.5 * Math.cos(phase);
        double yLen = 0.55 + 0.45 * GlobalTerrainFields.value01d(seed + 0x14L, along, across * 0.15,
                1.0 / 520.0, 3);
        double yardang = yGate * yRidge * yLen * 0.30 * a;

        // Canyons
        double canyon = GlobalTerrainFields.ridgeField(seed + 0x33L, x, z, 1.0 / 380.0, 340.0);
        double cut = Math.max(0.0, canyon - 0.66) / 0.34;
        double canyonCarve = cut * cut * 0.55 * a;

        // Impact craters (large + small)
        double craters = craterField(seed + 0x77L, x, z, a * 0.30);
        return mesa + yardang - canyonCarve + craters;
    }

    /**
     * WG PASS B (R2 ICED): crevasse fissures, in blocks to carve (>= 0). WG PASS G replaces the
     * old 90-block ridged threshold with the oriented glacial fissure field {@link #iceCrevasses}.
     */
    static double crevasseField(long seed, int x, int z, double amplitude) {
        return iceCrevasses(seed, x, z);
    }

    // ============================================================================================
    // WG PASS G (ICED): THE GLACIAL RELIEF STACK
    // ============================================================================================

    /**
     * WG PASS G: the SOLID_ICE glacial relief stack, in BLOCKS (additive, negative allowed).
     * It rides LEVEL 2 of {@link #composeInto} (published on the glacial channel's sibling
     * {@code delta()}), so the shaper actually applies it - the old ice background only existed
     * in the unpublished {@code background} channel and never reached the surface.
     *
     * <ul>
     *   <li><b>macro</b>: sharp arêtes / peaks from a 3-octave ridged multifractal
     *       (280 / 125 / 58 block wavelengths, up to ~46 blocks on the crests) and broad glacial
     *       troughs (a 470-block field cut down by up to 24 blocks);</li>
     *   <li><b>meso</b>: hummocky drifts / snow dunes (2-6 block bumps at 98 / 38 block
     *       wavelengths), and serac fields / irregular ice terraces (3-8 block benches whose
     *       height and spacing vary with noise, tilted so the risers never read as contour
     *       lines) gated to ~40% of the surface;</li>
     *   <li><b>micro</b>: small snow ripples (~0.8 block) and the crevasse fields
     *       ({@link #iceCrevasses}).</li>
     * </ul>
     * Pure, deterministic, allocation-free; sampled once per column on SOLID_ICE only.
     */
    static double iceReliefStack(long seed, int x, int z, double amplitude) {
        // A mild scale with the world's own macro budget: a world lifted by the 40-block floor
        // gets 1.0, an already tall ice world grows its glacial roughness with its relief (capped
        // so the stack stays subordinate to the macro skeleton).
        double k = Math.max(1.0, Math.min(1.6, amplitude / 40.0));
        // ---- MACRO: sharp arêtes / peaks (ridged multifractal) + glacial troughs ----
        double r1 = GlobalTerrainFields.ridgeField(seed + 0x1C1L, x, z, 1.0 / 280.0, 95.0);
        double r2 = GlobalTerrainFields.ridgeField(seed + 0x1C2L, x, z, 1.0 / 125.0, 42.0);
        double r3 = GlobalTerrainFields.ridgeField(seed + 0x1C3L, x, z, 1.0 / 58.0, 18.0);
        double arete = 44.0 * r1 * r1 + 17.0 * Math.pow(r2, 2.3) + 5.5 * r3 * r3;
        double tb = GlobalTerrainFields.fbm2(seed + 0x1C4L, x, z, 1.0 / 470.0);
        double trough = smoothstep01((0.44 - tb) / 0.20);
        double swell = (GlobalTerrainFields.fbm2(seed + 0x1C5L, x, z, 1.0 / 720.0) - 0.5) * 20.0;

        // ---- MESO: hummocky drifts / snow dunes (2-6 block bumps, 30-120 block wavelengths) ----
        double h1 = (GlobalTerrainFields.fbm2(seed + 0x1C6L, x, z, 1.0 / 84.0) - 0.5) * 2.0;
        double h2 = (GlobalTerrainFields.fbm2(seed + 0x1C7L, x, z, 1.0 / 31.0) - 0.5) * 2.0;
        double h3 = (GlobalTerrainFields.fbm2(seed + 0x1CDL, x, z, 1.0 / 19.0) - 0.5) * 2.0;
        double hummock = 6.5 * h1 + 3.2 * h2 + 2.0 * h3;

        // ---- MESO: serac fields / irregular ice terraces (3-8 block benches) ----
        double seracGate = smoothstep01((GlobalTerrainFields.fbm2(seed + 0x1C8L, x, z,
                1.0 / 160.0) - 0.48) / 0.14);
        double serac = 0.0;
        if (seracGate > 0.0) {
            double benchH = 3.0 + 5.0 * GlobalTerrainFields.value01d(seed + 0x1C9L, x, z,
                    1.0 / 72.0, 3);
            double base = (GlobalTerrainFields.fbm2(seed + 0x1CAL, x, z, 1.0 / 105.0) - 0.5)
                    * 30.0;
            double q = base / benchH;
            double fr = q - Math.floor(q);
            double terrace = (Math.floor(q) + smoothstep01(fr)) * benchH;
            double tilt = (GlobalTerrainFields.value01d(seed + 0x1CBL, x, z, 1.0 / 43.0, 4)
                    - 0.5) * benchH * 1.2;
            serac = seracGate * (terrace + tilt);
        }

        // ---- MICRO: small snow ripples ----
        double ripple = 1.1 * k * Math.sin((x * 0.82 + z * 0.57) / 4.8
                + 2.8 * (GlobalTerrainFields.value01d(seed + 0x1CCL, x, z, 1.0 / 44.0, 5) - 0.5));

        return (arete - 21.0 * trough + swell + hummock + serac) * k + ripple;
    }

    /**
     * WG PASS G: oriented crevasse fields, in blocks to carve (0..5). Narrow fissures 3.4-6
     * blocks wide and 2.2-5 blocks deep, aligned with a per-planet flow direction, wandering
     * across it, broken into finite segments and gated into bands (so they appear in fields,
     * not as a planet-wide grid). Pure, deterministic, allocation-free.
     */
    static double iceCrevasses(long seed, int x, int z) {
        long h = Seeds.derive(seed, "us.ice.flow");
        double ang = Seeds.fraction(h, 0) * Math.PI;
        double cos = Math.cos(ang), sin = Math.sin(ang);
        double along = x * cos + z * sin;
        double across = -x * sin + z * cos;
        // bands elongated along the flow (~35-40% of the surface)
        double band = smoothstep01((GlobalTerrainFields.value01d(seed + 0x1D1L, along * 0.30,
                across, 1.0 / 150.0, 6) - 0.52) / 0.14);
        if (band <= 0.0) return 0.0;
        // fissure lines wander across the flow; their spacing varies along it
        double warp = 16.0 * (GlobalTerrainFields.value01d(seed + 0x1D2L, along, across,
                1.0 / 210.0, 7) - 0.5)
                + 5.0 * (GlobalTerrainFields.value01d(seed + 0x1D3L, along, across,
                1.0 / 60.0, 8) - 0.5);
        double period = 30.0 + 16.0 * GlobalTerrainFields.value01d(seed + 0x1D4L, along, across,
                1.0 / 240.0, 9);
        double phase = (across + warp) / period;
        double d = Math.abs(phase - Math.round(phase)) * period;
        double halfWidth = 1.7 + 1.3 * GlobalTerrainFields.value01d(seed + 0x1D5L, along, across,
                1.0 / 150.0, 10);
        if (d >= halfWidth) return 0.0;
        double t = 1.0 - d / halfWidth;
        // finite fissure segments along the flow
        double seg = smoothstep01((GlobalTerrainFields.value01d(seed + 0x1D6L, along, across,
                1.0 / 52.0, 11) - 0.30) / 0.22);
        if (seg <= 0.0) return 0.0;
        double depth = 2.2 + 2.8 * GlobalTerrainFields.value01d(seed + 0x1D7L, along, across,
                1.0 / 85.0, 12);
        return band * seg * depth * t * t;
    }

    /**
     * WG PASS B (R3 DESERT): the low-relief ground of the flat dune plain, in blocks. Gentle
     * 1-4 block undulations (a wind-aligned ripple train, a broad swell) plus occasional small
     * 2-3 block barchan mounds - never the 25-45 block mega-dunes of the erg.
     */
    static double dunePlainRipple(long seed, int x, int z) {
        long h = Seeds.derive(seed, "us.desert.plain");
        double ang = Seeds.fraction(h, 0) * Math.PI;
        double along = x * Math.cos(ang) + z * Math.sin(ang);
        double ripple = 0.5 + 0.5 * Math.sin(along / 7.5
                + 2.4 * (GlobalTerrainFields.value01d(seed + 0x61L, x, z, 1.0 / 110.0, 2) - 0.5));
        double swell = GlobalTerrainFields.fbm2(seed + 0x62L, x, z, 1.0 / 96.0) - 0.5;
        double barchanGate = smoothstep01(
                (GlobalTerrainFields.value01d(seed + 0x63L, x, z, 1.0 / 260.0, 3) - 0.60) / 0.14);
        double barchan = barchanGate * (0.5 + 0.5 * Math.cos(along / 34.0)) * 2.4;
        return 1.2 * ripple + 3.2 * swell + barchan;
    }

    /**
     * WG PASS C (R2 BARREN) — cracked hardpan plates + subordinate landforms, in BLOCKS.
     *
     * <ol>
     *   <li><b>Plates</b> — {@link BarrenPlateField}: a tessellation of cracked polygonal hardpan
     *       plates 12-40 blocks across, flat tops offset by -1..+2 blocks, upturned rims and narrow
     *       cracks carved 2-4 blocks deep. This is the dominant landform across the whole world,
     *       and it is applied everywhere, so crater interiors and canyon floors are plated too.</li>
     *   <li><b>A few mesas / buttes</b> — a gated terraced ridge (only ~15-20% of the surface).</li>
     *   <li><b>Wind-carved canyons</b> — narrow ridge crests cut down by up to 0.55*A.</li>
     *   <li><b>Small dune patches</b> — 60-block wind ripples gated to small patches, capped at 4
     *       blocks.</li>
     *   <li><b>Impact craters</b> — at 32% weight, subordinate to the plates.</li>
     * </ol>
     */
    static double barrenField(long plateSeed, long seed, int x, int z, double amplitude) {
        double a = amplitude;
        double plates = BarrenPlateField.relief(plateSeed, x, z);

        double mesaGate = smoothstep01((GlobalTerrainFields.fbm2(seed + 0x15L, x, z,
                1.0 / 900.0) - 0.60) / 0.14);
        double mesa = 0.0;
        if (mesaGate > 0.0) {
            double raw = ridgeSheet(seed + 0x11L, x, z, a, 720.0, 0.45, 310.0, 0.18, 0.0, 0.0);
            double step = Math.max(3.0, 0.18 * a);
            double terraced = Math.round(raw / step) * step;
            double w = smoothstep01((raw - 2.0) / Math.max(4.0, 0.35 * a));
            mesa = (terraced * w + raw * (1.0 - w)) * mesaGate * 0.75;
        }

        double canyon = GlobalTerrainFields.ridgeField(seed + 0x33L, x, z, 1.0 / 430.0, 380.0);
        double cut = Math.max(0.0, canyon - 0.66) / 0.34;
        double canyonCarve = cut * cut * 0.55 * a;

        double duneGate = smoothstep01((GlobalTerrainFields.fbm2(seed + 0x55L, x, z,
                1.0 / 520.0) - 0.58) / 0.14);
        double dune = 0.0;
        if (duneGate > 0.0) {
            long h = Seeds.derive(seed, "us.barren.dune");
            double ang = Seeds.fraction(h, 0) * Math.PI;
            double along = x * Math.cos(ang) + z * Math.sin(ang);
            double wave = 0.5 + 0.5 * Math.sin(along / 11.0);
            dune = duneGate * wave * Math.min(0.22 * a, 4.0);
        }

        double craters = craterField(seed + 0x77L, x, z, a * 0.32);
        return plates + mesa - canyonCarve + dune + craters;
    }

    // ============================================================================================
    // ACT-2: THE IMPACT FIELD (BARREN)
    // ============================================================================================

    /** Large-basin lattice: one candidate basin per 420 blocks (≈5.7 per km²). */
    private static final int CRATER_CELL_LARGE = 420;
    /** Small-crater lattice: one candidate per 96 blocks (≈108 per km²) - the pocked surface. */
    private static final int CRATER_CELL_SMALL = 96;
    /** Centre jitter as a fraction of the cell, so the lattice never reads as a grid. */
    private static final double CRATER_JITTER = 0.34;

    /**
     * ACT-2 — the BARREN impact field.
     *
     * <h2>Why a dedicated field and not a ridge</h2>
     * The reference for an atmosphere-free world is not "rocky hills": it is BASINS. A crater is
     * a bowl, a raised ring wall and an ejecta blanket outside it, and no combination of ridge and
     * sheet terms produces that shape - a ridge is monotone across its crest, a crater is not.
     *
     * <h2>Shape (in blocks, scaled by the world's own macro amplitude A)</h2>
     * <pre>
     *   d = distance / radius
     *   d &lt;= 0.78          floor      -depth * (1 - 0.12 d/0.78)     (+ a central peak for big ones)
     *   0.78 &lt; d &lt;= 1.00    wall       smoothstep(-depth .. +0.45 depth)   the RING
     *   1.00 &lt; d &lt;= 1.60    ejecta     +0.45 depth * (1-t)^2                the bright blanket
     * </pre>
     * Two lattices are summed: basins (radius 80-280, i.e. 160-560 blocks across, depth up to
     * ~0.55 A) and the small pocked craters (radius 8-30, depth up to ~0.09 A) that cover a real
     * regolith. Overlapping basins add, which is correct - a young crater inside an old one is
     * deeper, not cancelled.
     *
     * <p>Deterministic and allocation-free: 9 lattice cells per octave, a hash per cell, no
     * object creation. Gated to {@link PlanetSurface#SOLID_BARREN} by its only caller.
     */
    static double craterField(long seed, int x, int z, double amplitude) {
        double a = amplitude;
        return craterLayer(seed, x, z, CRATER_CELL_LARGE, 80.0, 280.0, 0.16, 0.55, a, true)
                + craterLayer(seed + 0x3BL, x, z, CRATER_CELL_SMALL, 8.0, 30.0, 0.02, 0.09, a, false);
    }

    private static double craterLayer(long seed, int x, int z, int cell, double rMin, double rMax,
                                      double depthMin, double depthMax, double amplitude,
                                      boolean centralPeak) {
        int cx0 = Math.floorDiv(x, cell);
        int cz0 = Math.floorDiv(z, cell);
        double total = 0.0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = com.modscreating.unlimitedspace.core.seed.Seeds.derive(
                        seed, "us.terrain.crater", cx, cz);
                double pick = com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 1);
                // A third of the large cells are empty, so the basins cluster instead of tiling.
                if (centralPeak && pick < 0.30) {
                    continue;
                }
                double size = com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 2);
                double radius = rMin + (rMax - rMin) * size * size;
                double ox = (cx + 0.5 + (com.modscreating.unlimitedspace.core.seed.Seeds
                        .fraction(h, 3) - 0.5) * 2.0 * CRATER_JITTER) * cell;
                double oz = (cz + 0.5 + (com.modscreating.unlimitedspace.core.seed.Seeds
                        .fraction(h, 4) - 0.5) * 2.0 * CRATER_JITTER) * cell;
                double dist = Math.hypot(x - ox, z - oz);
                double d = dist / radius;
                if (d > 1.60) {
                    continue;
                }
                double depth = (depthMin + (depthMax - depthMin)
                        * com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 5)) * amplitude;
                double rim = 0.45 * depth;
                if (d <= 0.78) {
                    double bowl = -depth * (1.0 - 0.12 * (d / 0.78));
                    if (centralPeak && size > 0.55) {
                        // A central peak is the signature of a large, complex crater.
                        double t = d / 0.20;
                        bowl += 0.38 * depth * Math.exp(-t * t);
                    }
                    total += bowl;
                } else if (d <= 1.0) {
                    double t = (d - 0.78) / 0.22;
                    total += -depth + (rim + depth) * smoothstep01(t);
                } else {
                    double t = (d - 1.0) / 0.60;
                    double k = 1.0 - t;
                    total += rim * k * k;
                }
            }
        }
        return total;
    }

    /**
     * ACT-Q/R: how much of the family background survives on a WEATHERED world.
     *
     * <p>Reuses the tree's own rule and constant instead of inventing one: PlanetReliefProfile damps
     * the rolling-hills amplitude by {@code 1 - HILL_SHARE_EROSION_DAMP * erosion} ("a weathered
     * planet is smooth at block scale"). The ACT-4 contract measures exactly that on a dry eroded
     * world (mean |dh| at step 8 must stay under 2.5, and the family background pushed it to 2.68),
     * so the background is damped by the same factor: young worlds keep their massifs, ancient
     * eroded ones keep their smooth plain. No new constant, no per-family tuning.
     */
    private double backgroundErosionDamper() {
        double erosion = character == null || character.profile() == null
                ? 0.5 : character.profile().erosion();
        // ACT-2: an atmosphere-free world has no erosion agent - no rain, no wind-blown sand, no
        // freeze-thaw. Its craters are the landform and must not be damped by a climate number
        // that describes a world it is not.
        if (character != null && character.profile() != null
                && character.profile().surface() == PlanetSurface.SOLID_BARREN) {
            return 1.0;
        }
        double c = erosion < 0.0 ? 0.0 : (erosion > 1.0 ? 1.0 : erosion);
        return 1.0 - com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile
                .HILL_SHARE_EROSION_DAMP * c;
    }

    private static double volcanicBackground(long seed, int x, int z, double amplitude) {
        // R2: the 140-block ribs at 1.90*A were taller than a third of the smallest cone and
        // produced dozens of 20+-block local maxima per km2 (measured PEAKS_KM2 17..45 against
        // spec V6 0.2..2). The ash sheet and broad flow ridges stay; the ribs are reduced to a
        // texture, and the small forms are CINDER CONES (below the 20-block prominence gate).
        // R2: a 40-block ash/lava ripple adds slope (V7) without adding 20-block peaks (V6): its
        // peak-to-trough stays below the prominence gate on every amplitude.
        // R2.2: wind-aligned ASH RIPPLES (sub-block, 0..0.85) on the plain between cones.
        return ridgeSheet(seed, x, z, amplitude, 900.0, 0.55, 300.0, 0.32, 40.0, 0.36)
                + com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .ashRippleField(seed, x, z);
    }

    /**
     * The shared shape of a background: one ridge system, one sheet swell, one rib field.
     * Any of the three may be switched off with a wavelength of 0.
     */
    private static double ridgeSheet(long seed, int x, int z, double amplitude,
                                     double ridgeScale, double ridgeShare,
                                     double sheetScale, double sheetShare, double ribScale,
                                     double ribShare) {
        double total = 0.0;
        if (ridgeScale > 0.0 && ridgeShare > 0.0) {
            double ridge = GlobalTerrainFields.ridgeField(seed, x, z, 1.0 / ridgeScale, 420.0);
            total += ridge * ridge * ridgeShare * amplitude;   // broad massif: crest + flanks
        }
        if (sheetScale > 0.0 && sheetShare > 0.0) {
            total += (GlobalTerrainFields.fbm2(seed + 0x1L, x, z, 1.0 / sheetScale) - 0.5)
                    * 2.0 * sheetShare * amplitude;
        }
        if (ribScale > 0.0 && ribShare > 0.0) {
            total += (GlobalTerrainFields.fbm2(seed + 0x2L, x, z, 1.0 / ribScale) - 0.5)
                    * 2.0 * ribShare * amplitude;
        }
        return total;
    }

    /**
     * ACT-P audit helper: distance in blocks to the nearest edifice centre of this planet's
     * family, using the SAME seed chain the composer uses. Diagnostics only (never on the hot
     * path); it exists so the lava-vs-cone measurement can be made without duplicating placement.
     */
    public static double nearestEdificeDistance(long planetSeed, PlanetSurface surface, int x, int z) {
        int perKm2 = edificePerKm2(surface);
        if (perKm2 <= 0) return Double.POSITIVE_INFINITY;
        long s = Seeds.derive(planetSeed, "us.elevation.field") + EDIFICE_SEED_OFFSET;
        double cell = edificeCell(surface);
        int cx = (int) Math.floor(x / cell);
        int cz = (int) Math.floor(z / cell);
        double best = Double.POSITIVE_INFINITY;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                long h = Seeds.derive2(s, EDIFICE_NS, cx + dx, cz + dz);
                double centerX = (cx + dx + Seeds.fraction(h, 1)) * cell;
                double centerZ = (cz + dz + Seeds.fraction(h, 2)) * cell;
                best = Math.min(best, Math.hypot(x - centerX, z - centerZ));
            }
        }
        return best;
    }
}
