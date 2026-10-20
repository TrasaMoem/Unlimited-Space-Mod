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
            case SOLID_VOLCANIC -> 1;   // spec V6: 0.2..2 cones per km^2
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
            case SOLID_VOLCANIC -> 150.0;
            case SOLID_ROCKY    -> 60.0;
            case SOLID_ICE      -> 100.0;
            case SOLID_DESERT   -> 300.0;   // along-ridge length
            default             -> 0.0;
        };
    }

    static double edificeMaxWidth(PlanetSurface surface) {
        return switch (surface) {
            case SOLID_VOLCANIC -> 300.0;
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

        // ---------------- LEVEL 0: CONTINENTAL & MACRO BASINS ----------------
        double cont01 = GlobalTerrainFields.continentalness(s + 0x11L, x, z);
        double level0 = (cont01 - 0.5) * 1.8 * A;
        double basinNoise = GlobalTerrainFields.basinField(s + 0x22L, x, z);
        double basinEnv = Math.max(0.0, (basinNoise - 0.55) / 0.45);
        level0 -= basinEnv * 1.2 * A;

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

        // ---------------- ACT-P: EDIFICES (volcanoes / spires / seracs / mega-dunes) ---------
        // ONE edifice per stratified cell, so the count per 1000x1000 blocks is seed-independent
        // (P1). Height and base width come from the family profile in BLOCKS (P2). The member is
        // added only to the real surface: the drainage solver must not route around a volcano it
        // will never see in the pre-hydrology surface.
        double levelEdifice = 0.0;
        PlanetSurface surface = character.profile().surface();
        if (!majorOnly && EDIFICES_ENABLED) {
            levelEdifice = edificeField(s + EDIFICE_SEED_OFFSET, x, z, surface)
                    * edificeScale(surface, character.weights().organicWeight());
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
        double levelBackground = majorOnly ? 0.0
                : surfaceBackgroundField(s + 0x8CL, x, z, surface,
                        character.weights().organicWeight(), A)
                        * backgroundErosionDamper();

        // ---------------- LEVEL 2: DUNES / CALDERAS / GLACIAL TROUGHS ----------------
        double level2 = 0.0;
        if (!majorOnly) {
            double duneRelief = duneMorphology.sample(x, z, character.weights().duneWeight(),
                    character.weights().sedimentWeight(), character.weights().aridWeight(),
                    mOut.coreEnvelope(), A * DUNE_SHARE);
            double volcRelief = character.weights().volcanicWeight() > 0.1
                    ? TerrainFields.volcanicDeform(s + 0x44L, x, z, 512,
                            character.weights().volcanicWeight(), A * 1.6) : 0.0;
            var glacOut = glacierFlow.sample(x, z, character.weights().glacialWeight(),
                    mOut.coreEnvelope(), valleyNoise, A * GLACIER_SHARE);
            level2 = duneRelief + volcRelief + glacOut.troughCarve();
            out.duneRelief = duneRelief;
            out.glacialRelief = glacOut.troughCarve();
            out.volcanicRelief = volcRelief;
            // ACT-P: the family edifice is published on the channel the material layer already
            // reads, so a volcano is GEOTHERMAL rock and a mega-dune is sand - no new consumer.
            if (surface == PlanetSurface.SOLID_VOLCANIC) {
                out.volcanicRelief = volcRelief + levelEdifice;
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

        double radius = width * 0.5;
        double d = Math.hypot(dx, dz) / radius;
        if (d >= 1.0) return 0.0;
        if (surface == PlanetSurface.SOLID_VOLCANIC) {
            // The EXISTING caldera member (TerrainFields.calderaEdifice, extracted verbatim from
            // volcanicCalderaDeform): raised edifice + broad summit depression + rim ring.
            return TerrainFields.calderaEdifice(d, height, 0.35);
        }
        // ROCKY: sharp spire. pow(1-d, 2.2) keeps the flanks concave without a single-column wall
        // (the falloff always spans at least half the base width).
        return height * Math.pow(1.0 - d, 2.2);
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
                // Serac ridges and the wind-sculpted snow surface of an ice shell. I7 asks for
                // dense crevasse fields; these are the broad ridges between them.
                return ridgeSheet(seed, x, z, amplitude, 700.0, 1.25, 300.0, 0.65, 160.0, 1.05);
            case SOLID_DESERT:
                // The ERG itself: mega-dune swells plus barchan chains. Spec DESERT wants
                // coverage 40-60 percent, which is why this is a sheet and not K=1 forms. The
                // 1.65A swell is the 25-45 block mega-dune corridor on a world of amplitude A.
                return ridgeSheet(seed, x, z, amplitude, 520.0, 1.65, 190.0, 0.75, 0.0, 0.0);
            case SOLID_ROCKY:
                // Ridges and scree, damped to zero where the planet actually grows something:
                // an earthlike world's relief is soil and rivers, and a spired field of rock
                // there contradicts the family (ACT-P measured the damper's need).
                double scale = 1.0 - smoothstep01(Math.max(0.0, (organicWeight - 0.02) / 0.18));
                return ridgeSheet(seed, x, z, amplitude, 800.0, 1.40, 300.0, 0.58, 150.0, 0.83)
                        * scale;
            // ACT-2: a FOREST is rolling country - broad 900-block hills with a 300-block swell
            // and a low rib field (valley shoulders). No spires: a living world's relief is soil,
            // hills and river cuts, and its peaks are the mountain belts, not isolated spikes.
            case SOLID_FOREST:
                return ridgeSheet(seed, x, z, amplitude, 900.0, 0.95, 300.0, 0.55, 180.0, 0.35);
            // ACT-2: a BARREN world is read through its CRATERS, not through ridges. The impact
            // field (basins + ring walls + ejecta) is the landform; a small ridge term only keeps
            // the inter-crater plains from being perfectly flat.
            case SOLID_BARREN:
                return craterField(seed, x, z, amplitude)
                        + ridgeSheet(seed, x, z, amplitude, 1400.0, 0.30, 0.0, 0.0, 0.0, 0.0);
            default:
                return 0.0;
        }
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
        return ridgeSheet(seed, x, z, amplitude, 900.0, 1.40, 300.0, 0.83, 140.0, 1.90);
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
