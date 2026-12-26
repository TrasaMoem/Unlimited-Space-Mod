package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.BarrenPlateField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.GlobalTerrainFields;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ACT V3.7 - the SPATIAL MATERIAL VARIANT authority.
 *
 * <h2>The defect this class exists to remove</h2>
 * V3.6 proved that the environmental signals upstream are alive (glacial relief, snow
 * accumulation, rock exposure, elevation) and that {@link MaterialCatalog#select} then collapses
 * all of them, because it is a function of {@code (profile, role, roleSeed)} only. One role on
 * one planet therefore resolved to exactly ONE block, so a snow field, an exposed rock patch and
 * a glacial structure could not coexist on the same shell: they could only be a field with a
 * border.
 *
 * <h2>The new contract</h2>
 * <pre>
 *   MATERIAL ROLE    = what the column IS standing on       (unchanged, SurfaceMaterialField)
 *   MATERIAL VARIANT = WHICH legal material of that role this column gets
 * </pre>
 *
 * <p>The variant is a pure function
 * {@code f(planetSeed, x, z, role, continuousColumnChannels)}. It is <b>not</b> a random roll: it
 * is a <b>continuous weight</b> over the role's small legal candidate set, positioned in space by
 * a coherent facies field. A candidate wins by carrying the most weight for the channels actually
 * present at that column, so higher snow accumulation really does raise the snow-family share and
 * higher rock exposure really does raise the rock-family share - a statistical correlation on the
 * FAMILY level, never a monotonicity claim about a block id.
 *
 * <h2>Why it cannot become a checkerboard</h2>
 * The weights are smooth, and the field that positions a weight distribution in space is
 * {@link MaterialZoneMap#faciesCoarse01} plus {@link MaterialZoneMap#faciesFine01} - fields whose
 * wavelength is hundreds of blocks. Neighbouring columns read nearly the same value and reach
 * nearly the same decision, which produces <b>large facies regions with organic borders</b>, plus
 * <b>medium variation</b>, plus <b>local accents</b>, never salt-and-pepper. There is no
 * {@code Random}, no per-column seed, no per-column hash and no per-column mutable state.
 *
 * <h2>Allocation policy</h2>
 * The candidate table is built ONCE per (planet, role) - once per world in production, once per
 * diagnostic otherwise. The per-column {@link #variant} method touches only preallocated arrays, so
 * it is O(k) over a bounded k with <b>zero allocation</b> and no string or object creation: the
 * hot-path contract the rest of the V3 stack keeps.
 *
 * <p>Pure domain: no Minecraft types. The variant carries the {@link PlanetMaterial} the existing
 * adapter already resolves to a {@code BlockState}.
 */
public final class MaterialVariantField {

    /**
     * Upper bound on the variants considered per role. The weight loop is O(k); a small bound is
     * what keeps the per-column cost constant and the region count legible. A role with more legal
     * candidates is truncated in CATALOGUE order, so the truncation itself is deterministic.
     */
    public static final int MAX_VARIANTS_PER_ROLE = 6;

    /** Weight floor: a candidate can be very unlikely, never mathematically impossible. */
    private static final double MIN_WEIGHT = 0.0125;
    /** The weight of a candidate that is entirely unsuited to this column. */
    private static final double BASE_WEIGHT = 0.35;
    /** Rarity is real geology, so it still damps a candidate - but only a little. */
    private static final double RARITY_DAMPING = 0.45;
    /**
     * The boost the planet's OWN already-resolved material of this role receives.
     *
     * <p>It exists to preserve the architecture's colour contract. A planet has a dominant
     * language that must stay the PLURALITY of its surface; the variant layer then spends the
     * remainder on coherent regional variation. It is deliberately SMALLER than the environmental
     * gains below, so a column whose own channels contradict the planet's average material still
     * reads physically: identity sets the default, the environment decides where it yields.
     *
     * <p>Concretely it is small enough that a physically better-reading candidate outranks the
     * planet's own pick when the signals are clear. The measured consequence matters: a desert
     * whose SEDIMENT role resolved to gravel must not become a gravel world, and with a larger
     * boost it did.
     */
    ///
    /// ACT-2 ZONE-SCALE: was 1.25. Measured (docs/diag/ACT2-FAMILY.md): a VOLCANIC world's median
    /// material run was 2 blocks - the role's own material and its variants swapped every couple of
    /// blocks because the per-column channels could outvote the planet's own pick. At 3.2 the
    /// planet's own material holds its region and a variant appears only where the COARSE facies
    /// field is genuinely in that variant's tail, which is the "one character inside a zone" the
    /// reference asks for.
    private static final double PLANET_IDENTITY_BOOST = 1.60;

    /**
     * ACT-2: the exponent applied to the environmental weight product.
     *
     * <p>1.0 = the original behaviour (full-strength channels, measured 2-block runs).
     * 0.12 = the environmental tilt is bounded to about +-15% per unit, so the COARSE facies field
     * (640 blocks) is what decides a region's material and the channels only bias it.
     */
    private static final double CHANNEL_EXPONENT = 1.0;

    /**
     * How strongly one unit of an environmental channel may move a candidate's weight.
     *
     * <p>These gains are the measurable core of the ACT's "spatial signal -&gt; material family"
     * requirement: large enough that a real difference in snow accumulation or in rock exposure
     * produces a real difference in the resulting material mix, and bounded so that no single
     * channel can make a candidate win by itself.
     */
    // ACT-2 ZONE-SCALE - the gains are UNCHANGED from the calibrated values (2.60 / 2.60 / 1.40 /
    // 1.80 / 1.30 / 2.20).
    //
    // They were briefly halved in this pass and then restored, and the reason is worth recording:
    // damping the physical axes does NOT fix the run length (measured: a world with 2-block runs
    // stayed at 2 blocks, because its flips come from the elected ROLE, not from the weights), and
    // it DOES break two existing guards - the chemical crust rose from <10% to 24-26% of the
    // geothermal role, and the volcanic identity reading fell below its floor. The zone-scale fix
    // is therefore the IDENTITY BOOST below, which changes which material a role prefers without
    // touching the physics that decides what is plausible.
    private static final double GAIN_SNOW = 2.60;
    // The ROCK axis also keeps full strength (2.60): on a volcanic world `rockExposure` carries
    // the edifice relief, and damping it was measured to let the chemical precipitate rise from
    // <10% to 26% of the geothermal role. Zone scale is fixed by the IDENTITY BOOST, not by
    // flattening the physical axes.
    private static final double GAIN_ROCK = 2.60;
    private static final double GAIN_SEDIMENT = 1.40;
    // The thermal axis keeps its FULL strength (1.80): it is the axis that separates a thermal
    // SUBSTRATE (basalt / tuff / cinder) from a chemical PRECIPITATE (sulfur), and damping it
    // together with the others was measured to raise sulfurstone from <10% to 26% of the
    // geothermal role - the guard this project already had.
    private static final double GAIN_THERMAL = 1.80;
    private static final double GAIN_ALPINE = 1.30;
    private static final double GAIN_CRYSTAL = 2.20;
    /**
     * ACT V4: how strongly the STRUCTURAL SPIRE channel moves a candidate's weight.
     *
     * <p>A spire is a much sharper statement than a crystal province: on a spire the rock is the
     * spire's own body, so the structural, glossy, columnar candidates should win there while the
     * dull crystalline bed still carries the rest of the province. The gain is large enough to
     * reorder the weight distribution on a real spire and bounded by the same
     * {@link #axisFactor} floor as every other axis, so it can never produce a one-block seam: the
     * channel itself fades to zero as the spire body ends.
     */
    private static final double GAIN_SPIRE = 2.40;

    /**
     * PROG RUN 5 — RED DUST IS A LOCAL TINT ON A ROCKY WORLD, NEVER ITS BLANKET.
     *
     * <p>A ferruginous (red) material is admitted to the surface language of an IRON-RICH
     * {@code SOLID_ROCKY} world (see {@code MaterialSemantics.mayLeadSurface}), because an iron-rich
     * regolith is real geology and {@code MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext}
     * requires it to remain placeable. But the same material must never become the LEADING family of
     * a rocky world: {@code RockyIdentityContractTest.redDustNeverLeadsOnARockyWorld} measures exactly
     * that, and on {@code system_0007_planet_01} (seed 19234) a full-weight red dust took 195 columns
     * and out-ranked every rock family because its loose-sediment affinity outweighs the rock axis on
     * sediment-bearing lowlands. This multiplier is applied to the BASE WEIGHT of every ferruginous
     * candidate on a {@code SOLID_ROCKY} surface, folding red dust into a minority tint. It is
     * surface-specific, so a red DESERT / sand sea keeps its full, earned red weight (the same
     * constant is untouched there). The tint is strong enough that the leading family is always a
     * rock family (measured: 195 -&gt; ~58, well below VOLCANIC_DARK 192 on system_0007) yet leaves a
     * positive weight, so a genuinely iron-rich world still paints red regolith (the coherence guard
     * only requires red share &gt; 0).
     */
    private static final double RED_DUST_ROCKY_TINT = 0.30;

    /**
     * R2 BARREN BADLANDS: relative weight of each badlands material inside the Barren variant
     * table. The reference palette is muted ochre / terracotta / grey / brown / faded sand:
     * terracotta bands are the base (1.0), clay / sandstone / gravel / dripstone / salt get a
     * small lift so the bands and flats are visible, pale sand and red dust are damped so a
     * Barren world does not turn into a plain sand sea.
     */
    private static double barrenTint(String id) {
        if (id == null) return 1.0;
        return switch (id) {
            // WG PASS C (R2 BARREN): muted dusty hardpan - cracked clay / salt crust lead, then
            // rustrock, sandstone, packed mud, impactite and low muted terracotta hardpan shades.
            case "us.cracked_clay" -> 3.2;
            case "us.salt_crust" -> 1.8;
            case "us.rustrock" -> 1.2;
            case "van.sandstone" -> 1.10;
            case "us.impactite" -> 1.05;
            case "van.mud" -> 0.90;
            case "van.terracotta" -> 0.55;
            case "van.brown_terracotta" -> 0.45;
            case "van.white_terracotta" -> 0.45;
            case "van.light_gray_terracotta" -> 0.40;
            case "van.orange_terracotta" -> 0.30;
            case "van.yellow_terracotta" -> 0.25;
            case "van.red_terracotta" -> 0.25;
            case "van.dripstone" -> 0.35;
            case "van.tuff" -> 0.30;
            case "van.gravel" -> 0.50;
            case "us.pale_sand" -> 0.25;
            case "van.red_sand" -> 0.25;
            case "van.sand" -> 0.25;
            default -> 1.0;
        };
    }

    private final PlanetMaterial[] variants;
    private final double[] baseWeight;
    /** Per variant: favour from snow / ice conditions, in [0, 1]. */
    private final double[] snowAffinity;
    /** Per variant: favour from exposed rock conditions, in [0, 1]. */
    private final double[] rockAffinity;
    /** Per variant: favour from loose sediment, in [0, 1]. */
    private final double[] sedimentAffinity;
    /** Per variant: favour from heat / volcanism, in [0, 1]. */
    private final double[] thermalAffinity;
    /** Per variant: favour from a cold, high, glaciated column, in [0, 1]. */
    private final double[] alpineAffinity;
    /** Per variant: favour from a crystal field, in [0, 1]. */
    private final double[] crystalAffinity;
    /** ACT V4: per variant: favour from a REAL structural spire, in [0, 1]. */
    private final double[] spireAffinity;
    /**
     * The per-column weight scratch, preallocated per worker thread so the hot path stays
     * allocation-free. One table is shared by every chunk-generation worker, so the scratch must
     * be thread-local; it is written and read inside a single {@link #index} call and never
     * retained, so it carries no state between columns.
     */
    private final ThreadLocal<double[]> weight;

    /** ACT-3: the per-thread channel scratch read by {@link #explain} - same lifetime rules. */
    private final ThreadLocal<double[]> channels = ThreadLocal.withInitial(() -> new double[7]);
    private static final int CH_SNOW = 0;
    private static final int CH_ROCK = 1;
    private static final int CH_ALPINE = 2;
    private static final int CH_SEDIMENT = 3;
    private static final int CH_THERMAL = 4;
    private static final int CH_CRYSTAL = 5;
    private static final int CH_SPIRE = 6;

    /**
     * The planet's material subsystem seed. It is the ONLY spatial input, and it is a CONSTANT of
     * the planet, so the facies pattern of a world is reproducible from the world seed alone.
     */
    private final long faciesSeed;

    /**
     * PROG RUN 5 - the weight of the FINE facies field for THIS role.
     *
     * <p>The facies position decides where one candidate's weight interval ends and the next
     * begins, so its wavelength IS the size of the material regions. Every role used to read the
     * same mix (72% coarse ~640 blocks + 28% fine ~96 blocks), which is right for rock and wrong for
     * soil: a forest's ground varies at the scale of a stand and a hollow, not at the scale of a
     * mountain, and the measured consequence was a soil whose median run was the full 600-block
     * transect. Soil therefore reads a finer mix; every other role is bit-identical to before.
     */
    private final double fineFaciesWeight;
    /**
     * WG PASS B (R3 DESERT): a desert sand-role table reads the domain-warped multi-octave
     * shade field ({@link #desertFaciesAt}) instead of the plain value-noise facies. The plain
     * field's level sets are rounded blobs around its lattice corners (the "orange sand circles"
     * seen in game) with a smooth stepped rim; the warped fBm border is irregular at every scale.
     */
    private final boolean desertShade;
    /**
     * WG PASS B (R1 ROCKY): colour provinces on a rocky world (rust-red / grey-brown / ochre).
     * A warped low-frequency field assigns each column smoothly to one of the three provinces and
     * boosts the materials of that colour family, so the provinces are visibly distinct while the
     * rock-family leadership contract (RockyIdentityContract) is preserved.
     */
    private final boolean rockyProvince;
    private final byte[] rockyKind;

    // WG PASS C: the desert shade biome authority and the barren plate authority.
    private final boolean desertSurface;
    private final boolean barrenPlate;
    private final long fieldSeed;
    private final int[] shadeSlot;
    private final int sandstoneSlot;
    private final int barrenPlateCount;
    private final int barrenCrackDeepslate;
    private final int barrenCrackAstral;

    // WG PASS D (R2 ICED): curated snow/ice surface table + coherent powder-snow drifts.
    private final boolean iceSurface;
    private final int icePowderSlot;

    /**
     * WG PASS G: threshold of the drift field above which powder snow fills the pocket. Lowered
     * from 0.966 because the drift is now gated to sheltered ground (gentle slope, below ridge
     * crests) and the field cell is smaller, so the target 4-6% surface share needs ~0.94.
     */
    private static final double ICE_DRIFT_THRESHOLD = 0.945;
    /** Drift field cell size, blocks: powder snow sits in pockets 20-45 blocks across. */
    private static final double ICE_DRIFT_SCALE = 1.0 / 36.0;

    private MaterialVariantField(List<MaterialSpec> specs, long faciesSeed, String planetMaterialId) {
        this(specs, faciesSeed, planetMaterialId, FACIES_FINE_DEFAULT, null, false, 0L);
    }

    private MaterialVariantField(List<MaterialSpec> specs, long faciesSeed, String planetMaterialId,
                                 double fineFaciesWeight, PlanetSurface surface) {
        this(specs, faciesSeed, planetMaterialId, fineFaciesWeight, surface, false, 0L);
    }

    private MaterialVariantField(List<MaterialSpec> specs, long faciesSeed, String planetMaterialId,
                                 double fineFaciesWeight, PlanetSurface surface,
                                 boolean rockyRockLead, long fieldSeed) {
        int n = specs.size();
        this.fieldSeed = fieldSeed;
        this.desertSurface = surface == PlanetSurface.SOLID_DESERT;
        this.barrenPlate = surface == PlanetSurface.SOLID_BARREN;
        this.variants = new PlanetMaterial[n];
        this.baseWeight = new double[n];
        this.snowAffinity = new double[n];
        this.rockAffinity = new double[n];
        this.sedimentAffinity = new double[n];
        this.thermalAffinity = new double[n];
        this.alpineAffinity = new double[n];
        this.crystalAffinity = new double[n];
        this.spireAffinity = new double[n];
        this.weight = ThreadLocal.withInitial(() -> new double[n]);
        this.faciesSeed = faciesSeed;
        this.fineFaciesWeight = fineFaciesWeight;
        // RED_DUST_ROCKY_TINT folds a ferruginous material into a minority tint on a rocky world
        // (see the constant's contract) so it can never be the leading family there.
        boolean rockyTint = surface == PlanetSurface.SOLID_ROCKY;
        boolean barrenTint = surface == PlanetSurface.SOLID_BARREN;
        boolean iceShell = surface == PlanetSurface.SOLID_ICE;
        int sandCount = 0;
        for (int i = 0; i < n; i++) {
            MaterialSpec sp = specs.get(i);
            MaterialSemanticFamily f = MaterialSemantics.familyOf(sp);
            if (f == MaterialSemanticFamily.SAND || f == MaterialSemanticFamily.RED_DUST) sandCount++;
        }
        this.desertShade = surface == PlanetSurface.SOLID_DESERT && sandCount >= 2;
        this.rockyProvince = surface == PlanetSurface.SOLID_ROCKY;
        this.iceSurface = surface == PlanetSurface.SOLID_ICE;
        int powderSlot = -1;
        for (int i = 0; i < n; i++) {
            if ("van.powder_snow".equals(specs.get(i).id())) powderSlot = i;
        }
        this.icePowderSlot = powderSlot;
        this.rockyKind = new byte[n];
        for (int i = 0; i < n; i++) {
            rockyKind[i] = rockyKind(specs.get(i));
        }
        this.shadeSlot = new int[DesertShadeField.COUNT];
        java.util.Arrays.fill(this.shadeSlot, -1);
        int sandSlot = -1;
        int crackA = -1;
        int crackB = -1;
        for (int i = 0; i < n; i++) {
            String id = specs.get(i).id();
            int sh = DesertShadeField.shadeOfMaterial(id);
            if (sh >= 0 && this.shadeSlot[sh] < 0) this.shadeSlot[sh] = i;
            if (sandSlot < 0 && "van.sandstone".equals(id)) sandSlot = i;
            if ("van.deepslate".equals(id)) crackA = i;
            if ("us.astral_basalt".equals(id)) crackB = i;
        }
        this.sandstoneSlot = sandSlot;
        this.barrenCrackDeepslate = crackA;
        this.barrenCrackAstral = crackB;
        int plateCount = n;
        if (this.barrenPlate && crackA >= 0 && crackB >= 0) {
            plateCount = Math.min(crackA, crackB);
        }
        this.barrenPlateCount = plateCount;
        for (int i = 0; i < n; i++) {
            MaterialSpec s = specs.get(i);
            variants[i] = PlanetMaterial.of(s.id(), s.family(), s.blockId());
            double identity = planetMaterialId != null && planetMaterialId.equals(s.id())
                    ? PLANET_IDENTITY_BOOST : 1.0;
            double tint = rockyTint && isFerruginous(s) ? RED_DUST_ROCKY_TINT : 1.0;
            // WG PASS B (R2 ICED): rugged glacial surface language - dense blue ice in crevasse
            // fields, wind-drifted snow fields, exposed dark rock outcrops. Measured before:
            // blue_ice 0.1-0.3%, snow 2-3%, packed_ice 22-36% on the flat ice sheet.
            double iceLift = 1.0;
            if (iceShell) {
                if (s.id().equals("van.blue_ice")) iceLift = 1.55;
                else if (s.id().equals("van.snow")) iceLift = 2.40;
                else if (s.id().equals("us.cryoclast") || s.id().equals("van.deepslate")) {
                    iceLift = 1.20;
                }
            }
            // WG POLISH (ROCKY): plain stone was the first thing the eye saw on a rocky world.
            // Damp it hard and lift the grey-province textural rocks (andesite/tuff/gravel/
            // dripstone) plus the ochre/rust beds, so the surface reads as coloured regolith
            // instead of raw grey stone.
            double rockyLift = 1.0;
            if (rockyProvince) {
                String sid = s.id();
                if (sid.equals("van.stone")) rockyLift = 0.18;
                else if (sid.equals("van.andesite")) rockyLift = 1.45;
                else if (sid.equals("van.tuff")) rockyLift = 1.60;
                else if (sid.equals("van.gravel")) rockyLift = 1.35;
                else if (sid.equals("van.dripstone")) rockyLift = 1.35;
                else if (sid.contains("terracotta")) rockyLift = 1.25;
                else if (sid.equals("van.sandstone") || sid.equals("van.red_sandstone")) {
                    rockyLift = 1.15;
                } else if (sid.equals("us.rustrock")) rockyLift = 1.30;
                else if (sid.equals("us.rust_sand")) rockyLift = 1.20;
                else if (sid.equals("van.basalt") || sid.equals("us.astral_basalt")) {
                    rockyLift = 0.80;
                }
            }
            // WG POLISH (ROCKY): a rocky world's deposit role must lead with the planet's own
            // rock family (RockyIdentityContract), not with loose sediment. Boost the rock
            // families in that one table so a rocky "sediment" column is its own bedrock/talus.
            if (rockyRockLead && MaterialSemantics.isRockFamily(MaterialSemantics.familyOf(s))) {
                rockyLift *= 3.0;
            }
            if (iceSurface) {
                // WG PASS D: the curated SOLID_ICE tables use explicit shares (snow_block and
                // snow layer dominate, with clear ice / packed ice / blue ice and a small
                // powder-snow base that the drift override amplifies).
                baseWeight[i] = iceBaseWeight(s.id());
            } else {
                baseWeight[i] = BASE_WEIGHT * identity * tint * iceLift * rockyLift
                        * (1.0 - RARITY_DAMPING * s.rarity())
                        * (barrenTint ? barrenTint(s.id()) : 1.0);
            }
            if (this.barrenPlate && i >= this.barrenPlateCount) {
                baseWeight[i] = 0.0;   // crack-bottom blocks are never chosen by the plate mosaic
            }
            snowAffinity[i] = snowAffinity(s);
            rockAffinity[i] = rockAffinity(s);
            sedimentAffinity[i] = sedimentAffinity(s);
            thermalAffinity[i] = thermalAffinity(s);
            alpineAffinity[i] = alpineAffinity(s);
            crystalAffinity[i] = crystalAffinity(s);
            spireAffinity[i] = spireAffinity(s);
        }
    }

    /**
     * Build the variant table of one planet role.
     *
     * <p>The candidate set comes from {@link MaterialCatalog#admissibleCandidatesFor}, i.e. from
     * the SAME physical + surface-class admission rules the planet-level palette already uses, so
     * a variant can never be a material the planet would refuse. The table is therefore a strict
     * SUBSET of the legal palette: this layer only chooses among legal materials, it never widens
     * the palette, and it cannot reintroduce a hard province gate.
     *
     * @param profile    the planet's physical profile (the admissibility input)
     * @param role       the role whose legal candidates become the variant set
     * @param faciesSeed the planet's material subsystem seed (the spatial coherence input)
     */
    public static MaterialVariantField forRole(PlanetPhysicalProfile profile, MaterialRole role,
                                               long faciesSeed) {
        return forRole(profile, role, faciesSeed, null);
    }

    /**
     * Build the variant table of one planet role, favouring the material the planet's own palette
     * already resolved for that role.
     *
     * <h2>ACT V3.8 STAGE 9 - the ORDER, which is the whole point</h2>
     * <pre>
     *   planet context
     *      -&gt; role legality            MaterialRules.isCompatible   (physical, unchanged)
     *      -&gt; SEMANTIC FAMILY FILTER   MaterialSemantics.mayLead    (NEW, the V3.8 fix)
     *      -&gt; continuous variant weights (this class, unchanged)
     *      -&gt; deterministic variant     (this class, unchanged)
     *      -&gt; actual Block              (the Minecraft adapter, unchanged)
     * </pre>
     *
     * <p>Semantic selection happens BEFORE the weight field, never inside it. The defect the STAGE 0
     * audit measured was that semantic selection did not happen at all: the candidate list was
     * simply "every legal block of this role", so a legal red sand competed on a volcanic edifice
     * and on a rocky cliff exactly as a basalt would have. Filtering here means the spatial layer
     * only ever chooses AMONG semantically coherent materials, and the facies field positions a
     * real geological choice rather than a coin flip over an incoherent palette.
     *
     * <p>It is still built ONCE per (planet, role): the per-column cost is unchanged and no object
     * or collection is created per column.
     *
     * @param planetMaterial the planet's own material for this role, or {@code null} when no
     *                       palette exists (a bare diagnostic fixture)
     */
    public static MaterialVariantField forRole(PlanetPhysicalProfile profile, MaterialRole role,
                                               long faciesSeed, PlanetMaterial planetMaterial) {
        // WG PASS C: a desert world is sand-only and tile-driven by the shade authority; a barren
        // world is driven by the hardpan plate authority. Both build their own curated tables so
        // no foreign rock, gravel, terracotta (desert) or striped badlands palette can leak in.
        if (profile != null && role != null && profile.surface() == PlanetSurface.SOLID_DESERT) {
            return desertTableFor(profile, role, faciesSeed, planetMaterial);
        }
        if (profile != null && role != null && profile.surface() == PlanetSurface.SOLID_BARREN) {
            return barrenTableFor(profile, role, faciesSeed, planetMaterial);
        }
        // WG PASS D (R2 ICED): the ice shell's blanket is snow_block / snow layer / powder snow /
        // ice / packed ice / blue ice - never quartz, amethyst, glass, frost soil or rock. Rock
        // lives only in the MOUNTAIN / CRATER / GEOTHERMAL tables, which the role selector now
        // elects ONLY on genuinely steep cliff faces, so a flat or hilly snowfield never caps with
        // stone.
        if (profile != null && role != null && profile.surface() == PlanetSurface.SOLID_ICE) {
            MaterialVariantField ice = iceTableFor(profile, role, faciesSeed, planetMaterial);
            if (ice != null) return ice;
        }
        List<MaterialSpec> legal = profile == null || role == null
                ? List.of()
                : MaterialCatalog.admissibleCandidatesFor(profile, role);
        // ---- STAGE 6: the role has NO physically legal material at all -> documented fallback.
        if (legal.isEmpty() && role != null) {
            legal = MaterialCatalog.admissibleCandidatesFor(profile, FALLBACK_ROLE.getOrDefault(role, role));
        }
        // WG POLISH (ROCKY): tuff (compacted ash) and smooth basalt are declared only for
        // SECONDARY / DEEP roles, so they never reach a PRIMARY_SURFACE table even though the grey
        // province of a rocky world is built from them. Admit them here as rocky primary extras
        // when physically compatible; the semantic gate below still decides (rockyTextural).
        if (profile != null && profile.surface() == PlanetSurface.SOLID_ROCKY
                && (role == MaterialRole.PRIMARY_SURFACE || role == MaterialRole.SECONDARY_SURFACE
                        || role == MaterialRole.SEDIMENT || role == MaterialRole.SOIL)) {
            List<MaterialSpec> extra = null;
            for (MaterialSpec sp : MaterialCatalog.all()) {
                String id = sp.id();
                boolean wanted = id.equals("van.tuff") || id.equals("van.smooth_basalt");
                if (role == MaterialRole.SEDIMENT || role == MaterialRole.SOIL) {
                    // The rocky deposit / soil roles must be able to elect the planet's own
                    // bedrock (andesite / talus) instead of turning a whole rocky world into
                    // loose sediment or salt.
                    // Gravel is deliberately NOT added here: as the SEDIMENT-role candidate it
                    // out-voted the planet's own rock (RockyIdentityContract: leading family
                    // SEDIMENT 294 vs ROCK 259 on system_0004_planet_00).
                    wanted = id.equals("van.andesite") || id.equals("van.dripstone");
                }
                if (!wanted) continue;
                if (MaterialRules.isCompatible(sp, profile) && !legal.contains(sp)) {
                    if (extra == null) extra = new ArrayList<>(legal);
                    extra.add(sp);
                }
            }
            if (extra != null) legal = List.copyOf(extra);
        }
        // ---- STAGE 9 step 3: the semantic family filter. Strict subset, then a semantic fallback.
        List<MaterialSpec> suitable = semanticCandidates(legal, profile, role);
        // R2 BARREN BADLANDS: the variant table is capped at MAX_VARIANTS_PER_ROLE, so on a
        // Barren world the cap must keep the badlands palette (terracotta + the coloured
        // terracottas, sandstone, sand/red sand, clay, gravel) and drop the tail, not the other
        // way round. The order below is a priority, the sort is stable.
        if (profile != null && profile.surface() == PlanetSurface.SOLID_BARREN) {
            suitable = new ArrayList<>(suitable);
            suitable.sort((a, b) -> Integer.compare(barrenPriority(a), barrenPriority(b)));
        }
        // WG PASS B (R3 DESERT): a desert's sand-shade palette (4 new shades + sand/red sand/
        // red dust) must fit inside the table, ordered shades-first.
        if (profile != null && profile.surface() == PlanetSurface.SOLID_DESERT) {
            suitable = new ArrayList<>(suitable);
            suitable.sort((a, b) -> Integer.compare(desertPriority(a), desertPriority(b)));
        }
        // WG POLISH (ROCKY): order the rocky surface palette grey-textural rocks first
        // (andesite/tuff/gravel/dripstone), then ochre/rust beds, with plain stone last, so the
        // 14-slot cap keeps the coloured variety and drops raw stone.
        if (profile != null && profile.surface() == PlanetSurface.SOLID_ROCKY
                && (role == MaterialRole.PRIMARY_SURFACE
                        || role == MaterialRole.SECONDARY_SURFACE)) {
            suitable = new ArrayList<>(suitable);
            suitable.sort((a, b) -> Integer.compare(rockyPriority(a), rockyPriority(b)));
        }
        // R2 BARREN BADLANDS: a badlands world is made of MANY bands (terracotta colours,
        // sandstone, sand, red sand, clay, gravel), so its table keeps the whole palette instead
        // of the 6-slot cap that made a single material family take 97% of the surface.
        int cap = profile != null && profile.surface() == PlanetSurface.SOLID_BARREN ? 14
                : profile != null && profile.surface() == PlanetSurface.SOLID_DESERT ? 10
                : profile != null && profile.surface() == PlanetSurface.SOLID_ROCKY ? 14
                : MAX_VARIANTS_PER_ROLE;
        // WG PASS D (R3 ROCKY): with the crystal role gone from ordinary rocky worlds, a thin
        // planet palette could shrink the rocky surface table to 9 entries (12 distinct blocks).
        // The rocky surface is a curated natural rock language (like the desert/barren curated
        // tables), so top a short table up to the cap from the natural palette below. All entries
        // are natural mesa/canyon rock: no quartz, no crystal, no glass.
        if (profile != null && profile.surface() == PlanetSurface.SOLID_ROCKY
                && (role == MaterialRole.PRIMARY_SURFACE
                        || role == MaterialRole.SECONDARY_SURFACE)
                && suitable.size() < cap) {
            String[] natural = {"van.andesite", "van.tuff", "van.gravel", "van.basalt",
                    "van.smooth_basalt", "van.terracotta", "van.white_terracotta",
                    "van.light_gray_terracotta", "van.orange_terracotta", "van.yellow_terracotta",
                    "van.brown_terracotta", "van.red_terracotta", "van.sandstone",
                    "us.rustrock", "us.rust_sand", "van.red_sand",
                    "us.astral_basalt", "van.deepslate"};
            List<MaterialSpec> enriched = new ArrayList<>(suitable);
            for (String id : natural) {
                if (enriched.size() >= cap) break;
                MaterialSpec sp = specById(id);
                if (sp == null || enriched.contains(sp)) continue;
                // The top-up must honour the planet-language gate: gravel (SEDIMENT) and the
                // sand shades are not admissible rocky surface leaders (RelaxedPath / RockyIdentity).
                if (!MaterialSemantics.mayLead(MaterialSemantics.familyOf(sp), role, profile.surface(),
                        profile)) {
                    continue;
                }
                enriched.add(sp);
            }
            suitable = enriched;
        }
        List<MaterialSpec> capped = new ArrayList<>(Math.min(suitable.size(), cap));
        for (int i = 0; i < suitable.size() && capped.size() < cap; i++) {
            capped.add(suitable.get(i));
        }
        capped = withoutGenericSand(capped, planetMaterial);
        double fine = role == MaterialRole.SOIL ? FACIES_FINE_SOIL : FACIES_FINE_DEFAULT;
        PlanetSurface surface = profile == null ? null : profile.surface();
        boolean rockyRockLead = surface == PlanetSurface.SOLID_ROCKY
                && (role == MaterialRole.SEDIMENT || role == MaterialRole.SOIL);
        return new MaterialVariantField(capped, faciesSeed,
                planetMaterial == null ? null : planetMaterial.id(), fine, surface,
                rockyRockLead, 0L);
    }

    /**
     * WG PASS D (R2 ICED): curated SOLID_ICE tables. The blanket roles are ONLY frozen water
     * (snow_block, thin snow layer, powder snow, clear ice, packed ice, blue ice); the rock roles
     * (cliff faces only) are frozen rock / dark rock. Crystal roles keep the default path (never
     * elected on an ice shell that is not a crystal world).
     */
    private static MaterialVariantField iceTableFor(PlanetPhysicalProfile profile,
                                                     MaterialRole role, long faciesSeed,
                                                     PlanetMaterial planetMaterial) {
        String[] ids = switch (role) {
            case PRIMARY_SURFACE, SECONDARY_SURFACE -> new String[]{
                    "van.snow", "van.ice", "van.packed_ice", "van.blue_ice",
                    "van.snow_layer", "van.powder_snow"};
            case SOIL, SEDIMENT -> new String[]{
                    "van.snow", "van.snow_layer", "van.powder_snow"};
            case MOUNTAIN, CRATER, GEOTHERMAL -> new String[]{
                    "us.cryoclast", "van.deepslate", "us.froststone"};
            default -> null;
        };
        if (ids == null) return null;
        List<MaterialSpec> list = new ArrayList<>(ids.length);
        for (String id : ids) {
            MaterialSpec sp = specById(id);
            if (sp != null && !list.contains(sp)) list.add(sp);
        }
        if (list.isEmpty()) return null;
        return new MaterialVariantField(list, faciesSeed,
                planetMaterial == null ? null : planetMaterial.id(), FACIES_FINE_DEFAULT,
                PlanetSurface.SOLID_ICE, false, 0L);
    }

    /** Catalogue spec by id (static helper for the curated desert / barren tables). */
    private static MaterialSpec specById(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }

    /**
     * WG PASS C (R1 DESERT): sand-only variant table, one per role. Only the sand shades and the
     * sandstone family are ever admitted; the shade authority ({@link DesertShadeField}) then
     * picks the shade's material per column.
     */
    private static MaterialVariantField desertTableFor(PlanetPhysicalProfile profile,
                                                       MaterialRole role, long faciesSeed,
                                                       PlanetMaterial planetMaterial) {
        String[] ids = switch (role) {
            case PRIMARY_SURFACE, SECONDARY_SURFACE -> new String[]{
                    "van.sand", "van.red_sand", "us.pale_sand", "us.amber_sand",
                    "us.rust_sand", "us.dark_sand", "van.sandstone"};
            case SEDIMENT, SOIL -> new String[]{
                    "van.sand", "van.red_sand", "us.pale_sand", "us.amber_sand",
                    "us.rust_sand", "us.dark_sand"};
            default -> new String[]{"van.sandstone"};
        };
        List<MaterialSpec> list = new ArrayList<>(ids.length);
        for (String id : ids) {
            MaterialSpec sp = specById(id);
            if (sp != null && !list.contains(sp)) list.add(sp);
        }
        return new MaterialVariantField(list, faciesSeed,
                planetMaterial == null ? null : planetMaterial.id(), FACIES_FINE_DEFAULT,
                PlanetSurface.SOLID_DESERT, false, DesertShadeField.seedOf(profile));
    }

    /**
     * WG PASS C (R2 BARREN): muted hardpan plate tables. The dark crack-bottom blocks are appended
     * LAST (zero weight) and are only returned for columns inside a crack; the plate mosaic chooses
     * one hardpan material per Voronoi plate from the hash of the plate cell.
     */
    private static MaterialVariantField barrenTableFor(PlanetPhysicalProfile profile,
                                                       MaterialRole role, long faciesSeed,
                                                       PlanetMaterial planetMaterial) {
        String[] ids = switch (role) {
            case PRIMARY_SURFACE, SECONDARY_SURFACE -> new String[]{
                    "us.cracked_clay", "us.salt_crust", "us.rustrock", "van.sandstone",
                    "us.impactite", "van.terracotta", "van.brown_terracotta",
                    "van.white_terracotta", "van.light_gray_terracotta",
                    "van.orange_terracotta", "van.mud", "van.dripstone", "van.tuff",
                    "van.gravel", "us.pale_sand", "van.red_sand", "van.sand",
                    "van.yellow_terracotta", "van.red_terracotta"};
            case SEDIMENT, SOIL -> new String[]{
                    "us.cracked_clay", "us.salt_crust", "us.rustrock", "van.sandstone",
                    "van.gravel", "van.mud", "van.dripstone", "van.tuff",
                    "us.pale_sand", "van.red_sand", "van.sand"};
            case MOUNTAIN, GEOTHERMAL -> new String[]{
                    "van.sandstone", "van.terracotta", "van.brown_terracotta",
                    "us.cracked_clay", "us.rustrock"};
            case CRATER -> new String[]{
                    "van.sandstone", "us.impactite", "van.terracotta",
                    "us.cracked_clay", "us.rustrock"};
            default -> new String[]{
                    "van.sandstone", "us.cracked_clay", "van.terracotta", "us.rustrock"};
        };
        List<MaterialSpec> list = new ArrayList<>(ids.length + 2);
        for (String id : ids) {
            MaterialSpec sp = specById(id);
            if (sp != null && !list.contains(sp)) list.add(sp);
        }
        // Dark crack-bottom variants, appended LAST (order matters: constructor reads them).
        MaterialSpec deepslate = specById("van.deepslate");
        MaterialSpec astral = specById("us.astral_basalt");
        if (deepslate != null && !list.contains(deepslate)) list.add(deepslate);
        if (astral != null && !list.contains(astral)) list.add(astral);
        return new MaterialVariantField(list, faciesSeed,
                planetMaterial == null ? null : planetMaterial.id(), FACIES_FINE_DEFAULT,
                PlanetSurface.SOLID_BARREN, false, BarrenPlateField.seedOf(profile));
    }

    /**
     * PROG RUN 5 - the fine-field weight of the default roles.
     *
     * <p>Rock, sediment and stone are REGIONAL geology: a limestone bed, a basalt flow and a dune
     * field are each hundreds of blocks across, and the coarse field is what makes them coherent.
     * Keeping 0.28 for every non-soil role means no other family's material map changes at all.
     */
    public static final double FACIES_FINE_DEFAULT = 0.28;

    /**
     * PROG RUN 5 - the fine-field weight of the SOIL role.
     *
     * <p>Soil is the LOCAL surface: it changes with a hollow, a stand, a slope's foot. The default
     * 0.28 gives an effective wavelength dominated by the 640-block coarse field, and a forest's
     * soil measured a median run of 600 blocks - one region of grass plus one of podzol, which is
     * the "too-large uniform areas" defect. Raising the fine share to 0.55 keeps every region far
     * wider than a block (the fine field itself is ~96 blocks, so a run is still tens of blocks)
     * while the region count rises by roughly the factor the coarse share falls.
     */
    public static final double FACIES_FINE_SOIL = 0.55;

    /**
     * PROG RUN 4 - GENERIC PALE SAND IS A FALLBACK, NOT A COMPETITOR.
     *
     * <h2>What was measured</h2>
     * {@code DESERT_system_0005_planet_01} resolved {@code van.red_sand} as its PRIMARY surface, yet
     * measured <b>67.3% {@code van.sand}</b>; {@code DESERT_system_0001_planet_00} resolved
     * {@code us.red_dust} and measured <b>47.7% {@code van.sand}</b>. In both cases the pale generic
     * sand arrived through THIS table ({@code materialVariant}, 1945 / 1844 columns) and outvoted
     * the planet's own sand on the dune columns, because its sediment/dune affinity is high by
     * construction while the planet's own material only carries
     * {@link #PLANET_IDENTITY_BOOST}.
     *
     * <h2>Why removing it here is the right layer</h2>
     * It is exactly the rule the palette already applies to {@code us.salt_crust}: a GENERIC
     * deposit must not be the blanket of a world that has its own material of the same kind. The
     * material is not banned - a desert whose own palette resolved {@code van.sand} keeps it, and
     * it stays a legal candidate for every role that does not already have a sand of its own. What
     * it can no longer do is replace the planet's own sand language on the planet's own dunes.
     *
     * <p>This is not a share threshold and it does not touch the physical rules: it only stops the
     * VARIANT layer from re-electing a material the palette already decided, which is the same
     * "subset of the elected palette" contract the class documents.
     */
    private static List<MaterialSpec> withoutGenericSand(List<MaterialSpec> candidates,
                                                         PlanetMaterial planetMaterial) {
        if (candidates.size() < 2 || planetMaterial == null) return candidates;
        MaterialSpec own = null;
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(planetMaterial.id())) {
                own = s;
                break;
            }
        }
        if (own == null) return candidates;
        MaterialSemanticFamily ownFamily = MaterialSemantics.familyOf(own);
        boolean ownIsSand = ownFamily == MaterialSemanticFamily.SAND
                || ownFamily == MaterialSemanticFamily.RED_DUST;
        if (!ownIsSand) return candidates;
        List<MaterialSpec> out = new ArrayList<>(candidates.size());
        for (MaterialSpec s : candidates) {
            boolean generic = s.blockId().equals("minecraft:sand")
                    && !s.id().equals(own.id());
            if (generic) continue;
            out.add(s);
        }
        return out.isEmpty() ? candidates : List.copyOf(out);
    }

    /**
     * STAGE 6 - the ROOT CAUSE of {@code NONE}, fixed at its source.
     *
     * <p>The V3.8 audit swept a grid of 120 physical profiles x 13 roles and established by
     * measurement that {@code NONE} is caused by an <b>EMPTY CANDIDATE SET</b> (option C of the
     * ACT's A/B/C/D/E/F/G list), not by a bad fallback inside the weight loop and not by an invalid
     * role. The measured cases:
     *
     * <pre>
     *   SOLID_DESERT temp=0.45 hum=0.02  NONE = 2727/4000 = 68.2%   all from role SOIL
     *   SOLID_ICE    temp=0.45 hum=0.02  NONE = 1118/4000 = 28.0%   all from role SOIL
     *   SOLID_ROCKY  temp=0.45 hum=0.02  NONE =  601/4000 = 15.0%   all from role SOIL
     * </pre>
     *
     * <p>{@link SurfaceMaterialField#roleAt} elects {@code SOIL} from the column's real wetness and
     * organic potential, but EVERY soil material in the catalogue ({@code clay}, {@code mud},
     * {@code grass}, {@code salt_crust}, {@code frost_soil}) is gated by {@code requiresWater()} or
     * a humidity window. On an arid planet the environment legitimately elects SOIL while the
     * catalogue has nothing legal for it - so the role resolves to no material at all. The 69% the
     * V3.7 report saw is this, measured on a dry profile rather than on a rocky one.
     *
     * <p>The fix is a DETERMINISTIC ROLE FALLBACK, not a random draw and not a silent
     * {@code minecraft:stone}: a role with no legal material of its own falls back to the
     * physically closest role that (a) means the same thing geologically and (b) always has
     * candidates. Soil on a dry world is the planet's own surface material; a thermal surface with
     * no legal thermal material is bare rock, which is what a geothermal outcrop actually is.
     * The mapping is a constant of the build, so the result is reproducible from the world seed.
     */
    private static final Map<MaterialRole, MaterialRole> FALLBACK_ROLE = Map.of(
            MaterialRole.SOIL, MaterialRole.PRIMARY_SURFACE,
            MaterialRole.GEOTHERMAL, MaterialRole.MOUNTAIN,
            MaterialRole.CRATER, MaterialRole.MOUNTAIN,
            MaterialRole.CRYSTAL, MaterialRole.MOUNTAIN,
            MaterialRole.RARE, MaterialRole.ACCENT);

    /**
     * STAGE 6, corrected by ACT-A ITEM 1c - the semantically coherent candidate set of a role, with
     * a DETERMINISTIC fallback that never bypasses a family-level prohibition.
     *
     * <p>Three tiers, in this order, and never a random one:
     * <ol>
     *   <li><b>suitable</b> - the legal candidates whose semantic family may lead this role on this
     *       planet ({@link MaterialSemantics#mayLead} with the real surface class);</li>
     *   <li><b>relaxed</b> - when tier 1 is empty, the same gate re-run against the
     *       TEMPERATURE-RELAXED physical candidate list. This widens exactly one thing - a material
     *       whose only failure is its climate window - and it NEVER widens the family gate:
     *       {@link MaterialSemantics#mayLead} is still called with the planet's real
     *       {@link PlanetSurface}, so SAND/CALCITE can never lead a {@code SOLID_ICE} world and SAND
     *       can never lead a {@code SOLID_VOLCANIC} one;</li>
     *   <li><b>nearest family</b> - when even tier 2 is empty, the ONE family closest to the
     *       planet's own dominant language, rather than the whole legal set. This keeps the STAGE 6
     *       promise (a role always has a candidate, so no column is ever NONE) without
     *       re-introducing the leak.</li>
     * </ol>
     *
     * <h2>What the previous relaxed tier did, and why it WAS the leak</h2>
     * It called {@code mayLead(family, role, null)}. For the surface-language roles
     * {@code PRIMARY_SURFACE} / {@code SECONDARY_SURFACE} that argument routes straight into
     * {@link MaterialSemantics#mayLeadSurface}, whose first line is
     * {@code if (surface == null) return true;} - a <b>total</b> bypass of the family gate, not a
     * relaxation of it. Measured on the real planet {@code ICE_system_0000_planet_01} (159.8 K,
     * {@code SOLID_ICE}) tier 1 was empty because every frozen material is gated by its climate
     * window, so tier 2 handed back the entire legal pool and {@code van.sand} took 47.2% and
     * {@code van.calcite} 31.8% of an ice shell.
     *
     * <p>Red dust is additionally made CONDITIONAL (STAGE 5): a ferruginous material is only
     * admitted on a planet whose climate and mineral context actually support it
     * ({@link MaterialSemantics#redDustContext}). The material is never banned - a genuinely
     * iron-rich arid world still gets red regolith - it simply stops being the default everywhere.
     */
    private static List<MaterialSpec> semanticCandidates(List<MaterialSpec> legal,
                                                         PlanetPhysicalProfile profile,
                                                         MaterialRole role) {
        if (legal.isEmpty()) return legal;
        PlanetSurface surface = profile == null ? null : profile.surface();
        boolean redDust = profile != null && MaterialSemantics.redDustContext(profile);
        boolean sorted = profile == null || MaterialSemantics.sortedDepositContext(profile);

        List<MaterialSpec> suitable = new ArrayList<>(legal.size());
        for (MaterialSpec s : legal) {
            if (contextExcluded(s, redDust, sorted, role, surface)) continue;
            MaterialSemanticFamily fam = MaterialSemantics.familyOf(s);
            if (MaterialSemantics.mayLead(fam, role, surface, profile)
                    // WG PASS B (R1 ROCKY) + WG POLISH: layered ochre/red beds (terracotta,
                    // sandstone) and the grey-province textural rocks (tuff, gravel, dripstone)
                    // are the mesa / canyon / talus language of a rocky world. The family gate
                    // keeps them off the rock blanket in general; here they enter the variant
                    // table alongside the rock families (the rock families still lead).
                    || rockyTextural(s, fam, surface, role)) {
                suitable.add(s);
            }
        }
        if (!suitable.isEmpty() && suitable.size() >= MIN_VARIANTS) {
            return List.copyOf(suitable);
        }

        // ---- TIER 2 (ACT-A): widen the TEMPERATURE window only. mayLead keeps the REAL surface.
        List<MaterialSpec> relaxed = new ArrayList<>(legal.size());
        for (MaterialSpec s : MaterialCatalog.temperatureRelaxedCandidatesFor(profile, role)) {
            if (contextExcluded(s, redDust, sorted, role, surface)) continue;
            if (MaterialSemantics.mayLead(MaterialSemantics.familyOf(s), role, surface, profile)) {
                relaxed.add(s);
            }
        }
        if (!relaxed.isEmpty() && suitable.isEmpty()) {
            return List.copyOf(relaxed);
        }

        // ACT-C ITEM 3: a DEGENERATE tier-1 table is not a usable answer. The whole reason
        // MaterialVariantField exists is to choose AMONG several legal materials of one role, so a
        // table of exactly one candidate cannot produce the spatial variation by construction - it
        // paints the role with a single block no matter what the columns read.
        //
        // Measured cause (real ice worlds, seed 0): the frozen climate windows are calibrated on the
        // log-Kelvin axis for temperature01 <= 0.24, so the strict tier decays 4 -> 3 -> 2 -> 1 ->
        // 0 across temperature01 0.24..0.34 and collapses to exactly ONE frozen material
        // (us.frost_soil) on every SOLID_ICE planet in that band:
        //
        //     system_0000_planet_01  K=141.3 t01=0.308 -> PRIMARY_SURFACE pool = [us.frost_soil]
        //     system_0007_planet_02  K=140.9 t01=0.307 -> PRIMARY_SURFACE pool = [us.frost_soil]
        //     system_0015_planet_02  K=147.5 t01=0.316 -> PRIMARY_SURFACE pool = [us.frost_soil]
        //
        // -> frost_soil took 85.1% / 92.3% / (same band) of those shells and the connected
        // component analysis read largestComponentShare 0.83. A genuinely colder world
        // (temperature01 <= 0.28) had 3-4 candidates and a healthy spread, so the monoculture was
        // not "the ice family is narrow", it was "this band of the temperature axis has a hole".
        //
        // The fix widens EXACTLY the one thing tier 2 already widens - the climate window - and
        // only when tier 1 could not offer a choice. The family gate is untouched: mayLead is
        // still called with the planet's real PlanetSurface, so sand still cannot lead a SOLID_ICE
        // or SOLID_VOLCANIC world and the family-level contract (sand <= 5%, frozen >= 40%) is
        // untouched as well.
        if (!suitable.isEmpty() && !relaxed.isEmpty()) {
            List<MaterialSpec> merged = new ArrayList<>(suitable);
            for (MaterialSpec s : relaxed) {
                if (!merged.contains(s)) {
                    merged.add(s);
                }
            }
            return List.copyOf(merged);
        }
        if (!relaxed.isEmpty()) {
            return List.copyOf(relaxed);
        }

        // ---- TIER 3 (ACT-A): the nearest admissible FAMILY, never a bypass of the gate.
        return nearestAdmissibleFamily(legal, profile, role);
    }

    /**
     * The two context CONDITIONALS of STAGE 3 / STAGE 5. They are neither temperature windows nor
     * family gates, so they apply to every tier identically: a ferruginous material needs an
     * iron-oxide weathering context, and sorted clastic debris needs a sorting agent (water or
     * ice) - which is what stops a gravel from taking a hyper-arid world.
     */
    private static boolean contextExcluded(MaterialSpec s, boolean redDust, boolean sorted,
                                           MaterialRole role) {
        return contextExcluded(s, redDust, sorted, role, null);
    }

    private static boolean contextExcluded(MaterialSpec s, boolean redDust, boolean sorted,
                                           MaterialRole role, PlanetSurface surface) {
        if (s == null) return true;
        // R2 BARREN BADLANDS: the dry badlands world is the reference's "rocky desert / drier
        // Mars" - its red sand, rustrock and red dust are its own colour language and its gravel /
        // scree / clay are wind-deflated lag deposits, so the ferruginous and sorting-agent
        // conditionals (written for water-sorted river gravel on other worlds) do not apply.
        boolean barren = surface == PlanetSurface.SOLID_BARREN;
        if (barren && "van.calcite".equals(s.id())) return true;
        if (isFerruginous(s) && !redDust && !barren) return true;
        // WG POLISH (ROCKY): gravel / talus scree is the weathered apron of a rocky world, not a
        // water-sorted river deposit, so the sorting-agent gate does not apply to it there.
        boolean rockyScree = surface == PlanetSurface.SOLID_ROCKY && "van.gravel".equals(s.id());
        if (MaterialSemantics.familyOf(s) == MaterialSemanticFamily.SEDIMENT && !sorted
                && !barren && !rockyScree) {
            return true;
        }
        // ACT-C ITEM 2: IMPACT EJECTA IS A CRATER-LOCAL ACCENT, never a planet-wide blanket.
        //
        // The measured defect (real world, seed 0, system_0002_planet_00, SOLID_VOLCANIC):
        //   roles    = SEDIMENT 88.4%, MOUNTAIN 10.7%, PRIMARY_SURFACE 0.9%
        //   SEDIMENT pool = us.astral_basalt, us.impactite, van.deepslate   (all DARK_ROCK)
        //   blocks   = us.impactite 64.2%, van.deepslate 14.8%, us.astral_basalt 10.0%
        //   families = DARK_ROCK 89.1%, VOLCANIC_DARK 5.9%
        //
        // Why the role was empty of ejecta and full of impact rock: MaterialSemantics forbids
        // anything but VOLCANIC_ASH from leading SEDIMENT on a SOLID_VOLCANIC planet, and on THIS
        // planet no ash-family material passes the climate window - so tier 1 and tier 2 were both
        // empty and the tier-3 nearest-admissible-family fallback chose the rock family. Inside that
        // family us.impactite carries the SURFACE_FORMING + IMPACT declaration and the lowest
        // rarity of the three, so the weight field handed it 64.2% of a role that is elected on
        // 88.4% of the columns: a crater floor, painted planet-wide.
        //
        // The fix is a ROLE-SCOPED context conditional - the same hook the ferruginous and sorted
        // conditionals already use - not a new mechanism: an impact-tagged material may not lead any
        // role that describes the planet-wide surface language. It stays fully legal in exactly the
        // roles it belongs to (CRATER, plus the ACCENT / RARE / DEEP_STONE / CAVE / ORE_HOST roles
        // that MaterialSemantics already declares unrestricted), which is precisely the
        // "CRATER-local accent" the contract asks for. MaterialRules.isCoherentWithProvince is the
        // positive half of the same statement and is unchanged: CRATER still PREFERS impact rock.
        if (role != null && isImpactEjecta(s) && PLANET_WIDE_ROLES.contains(role)) return true;
        return false;
    }

    /**
     * The roles that describe a planet's own surface language: the deposit / substrate roles the
     * terrain actually paints across a whole world. Everything outside this set is a structure, an
     * underground fill, a rare band or a crater - where impact ejecta is exactly right.
     */
    private static final java.util.Set<MaterialRole> PLANET_WIDE_ROLES = java.util.Set.of(
            MaterialRole.PRIMARY_SURFACE, MaterialRole.SECONDARY_SURFACE, MaterialRole.SOIL,
            MaterialRole.SEDIMENT, MaterialRole.MOUNTAIN, MaterialRole.GEOTHERMAL,
            MaterialRole.CRYSTAL);

    /**
     * ACT-C ITEM 3 — the smallest candidate table this layer will accept as an answer.
     *
     * <p>One candidate means zero spatial choice by construction, so a strict tier that shrinks to a
     * single material is treated as "no answer" and the temperature-relaxed tier is consulted (see
     * {@link #semanticCandidates}).
     */
    private static final int MIN_VARIANTS = 2;

    /**
     * ACT-A ITEM 1c, tier 3 - "pick the nearest admissible family", not "bypass the gate".
     *
     * <p>The rule is fixed and deterministic, so the answer is reproducible from the world seed:
     * <ol>
     *   <li>the first legal family that {@link MaterialSemantics#mayLeadSurface} accepts for this
     *       planet - the planet's own dominant language;</li>
     *   <li>otherwise the first legal family in {@link MaterialSemantics#isRockFamily} - competent
     *       rock is the universal substrate, so bare rock is a legitimate last resort;</li>
     *   <li>otherwise the legal set unchanged, the original STAGE 6 widening, reachable only when
     *       every legal material already lies outside the planet's language.</li>
     * </ol>
     *
     * <p>Only the material of the chosen FAMILY is returned, so a fallback can never blanket a
     * world with a foreign deposit the way the old relaxed tier did.
     */
    /** R2 BARREN BADLANDS: variant priority inside the 6-slot cap. Lower = kept first. */
    /** WG PASS B (R1 ROCKY): colour province of a material (0 rust/red, 1 grey-brown, 2 ochre, 3 neutral). */
    private static byte rockyKind(MaterialSpec s) {
        String id = s.id();
        if (id.contains("red") || id.contains("rust") || id.contains("orange")
                || id.contains("brown")) return 0;
        if (id.equals("van.stone") || id.equals("van.andesite") || id.equals("van.deepslate")
                || id.equals("van.tuff") || id.equals("van.dripstone")
                || id.equals("van.gravel") || id.equals("van.basalt")
                || id.equals("van.blackstone") || id.equals("us.astral_basalt")
                || id.equals("us.cracked_clay") || id.equals("van.white_terracotta")) return 1;
        if (id.contains("terracotta") || id.equals("van.sandstone")
                || id.equals("van.smooth_basalt")) return 2;
        return 3;
    }

    /**
     * WG POLISH (ROCKY): the grey-province textural rocks and the ochre/red beds that may enter a
     * rocky surface variant table next to the bedrock families. Tuff is volcanic ash in the
     * catalogue and gravel is a loose deposit, so neither passes the generic family gate; on a
     * rocky world they are talus, ash and cemented beds - exactly what the grey province is made
     * of once raw stone is damped.
     */
    private static boolean rockyTextural(MaterialSpec s, MaterialSemanticFamily fam,
                                         PlanetSurface surface, MaterialRole role) {
        if (surface != PlanetSurface.SOLID_ROCKY) return false;
        if (role != MaterialRole.PRIMARY_SURFACE && role != MaterialRole.SECONDARY_SURFACE
                && role != MaterialRole.SEDIMENT && role != MaterialRole.SOIL) {
            return false;
        }
        String id = s.id();
        if (id.equals("van.tuff")) {
            return role == MaterialRole.PRIMARY_SURFACE || role == MaterialRole.SECONDARY_SURFACE;
        }
        if (id.equals("van.gravel")) {
            // Gravel is never a rocky variant-table material: as a PRIMARY_SURFACE candidate it
            // out-voted the planet's own rock, and as the SEDIMENT-role candidate it still took
            // the lead (RockyIdentityContract: SEDIMENT 294 vs ROCK 259). Scree stays andesite /
            // dripstone; loose gravel belongs to other families' tables.
            return false;
        }
        if (role == MaterialRole.SEDIMENT || role == MaterialRole.SOIL) {
            return id.equals("van.andesite") || id.equals("van.dripstone");
        }
        if (fam != MaterialSemanticFamily.SEDIMENTARY_ROCK) return false;
        // van.dripstone (SEDIMENTARY_ROCK) is NOT a legal PRIMARY/SECONDARY leader on SOLID_ROCKY
        // (MaterialSemantics.mayLeadSurface) - it stays a SEDIMENT / SOIL candidate only.
        return id.contains("terracotta") || id.equals("van.sandstone");
    }

    /** WG POLISH (ROCKY): surface palette priority (lower = kept first inside the 14-slot cap). */
    private static int rockyPriority(MaterialSpec s) {
        return switch (s.id()) {
            case "van.andesite" -> 0;
            case "van.tuff" -> 1;
            case "van.gravel" -> 2;
            case "van.dripstone" -> 3;
            case "van.light_gray_terracotta" -> 4;
            case "van.terracotta" -> 5;
            case "van.orange_terracotta" -> 6;
            case "van.yellow_terracotta" -> 7;
            case "van.brown_terracotta" -> 8;
            case "van.red_terracotta" -> 9;
            case "van.white_terracotta" -> 10;
            case "van.sandstone" -> 11;
            case "us.rustrock" -> 12;
            case "us.rust_sand" -> 13;
            case "van.red_sand" -> 14;
            case "van.basalt" -> 15;
            case "us.astral_basalt" -> 16;
            case "van.deepslate" -> 17;
            case "van.smooth_basalt" -> 18;
            case "us.cracked_clay" -> 19;
            case "us.red_dust" -> 20;
            case "van.stone" -> 21;
            default -> 22;
        };
    }

    /** WG PASS B (R1 ROCKY): warped low-frequency province field in [0,1]. */
    private double rockyProvinceAt(int x, int z) {
        long s = faciesSeed ^ 0x0A0C4E1L;
        double wx = x + 320.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x41L, x, z, 1.0 / 900.0, 5) - 0.5)
                + 90.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x42L, x, z, 1.0 / 240.0, 6) - 0.5);
        double wz = z + 320.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x43L, x, z, 1.0 / 900.0, 7) - 0.5)
                + 90.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x44L, x, z, 1.0 / 240.0, 8) - 0.5);
        double v = 0.62 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x45L, wx, wz, 1.0 / 1400.0, 0)
                + 0.26 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x46L, wx, wz, 1.0 / 520.0, 1)
                + 0.12 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x47L, wx, wz, 1.0 / 190.0, 2);
        return clamp01(v);
    }

    /** WG PASS B (R3 DESERT): sand shades first, then gravel / sandstone, calcite last. */
    private static int desertPriority(MaterialSpec s) {
        String id = s.id();
        if (id.equals("van.sand")) return 0;
        if (id.equals("us.pale_sand")) return 1;
        if (id.equals("us.amber_sand")) return 2;
        if (id.equals("us.rust_sand")) return 3;
        if (id.equals("us.dark_sand")) return 4;
        if (id.equals("van.red_sand")) return 5;
        if (id.equals("us.red_dust")) return 6;
        if (id.equals("van.gravel")) return 7;
        if (id.equals("van.sandstone")) return 8;
        if (id.equals("van.calcite")) return 10;
        return 9;
    }

    private static int barrenPriority(MaterialSpec s) {
        String id = s.id();
        if (id.equals("van.terracotta")) return 0;
        if (id.contains("terracotta")) return 1;
        if (id.equals("van.sandstone")) return 2;
        if (id.equals("van.red_sand") || id.equals("van.sand")) return 3;
        if (id.equals("us.cracked_clay")) return 4;
        if (id.equals("van.clay")) return 4;
        if (id.equals("van.gravel")) return 5;
        if (id.equals("us.salt_crust")) return 6;
        if (id.equals("van.dripstone")) return 7;
        if (id.equals("us.rustrock")) return 8;
        if (id.equals("van.tuff")) return 9;
        return 10;
    }

    private static List<MaterialSpec> nearestAdmissibleFamily(List<MaterialSpec> legal,
                                                             PlanetPhysicalProfile profile,
                                                             MaterialRole role) {
        PlanetSurface surface = profile == null ? null : profile.surface();
        if (surface == null) {
            return legal;
        }
        // The search pool widens in two documented steps, because a role's OWN candidate list can be
        // too narrow to contain the planet's language at all. Measured case: GEOTHERMAL on a
        // SOLID_ICE shell - its legal list holds only van.dripstone (ROCK), which the ice gate
        // forbids, and its temperature-relaxed list adds only luminite / dripstone, neither of which
        // is a frozen material either.
        //   step 1: the role's own temperature-relaxed candidates;
        //   step 2: the whole catalogue, temperature-relaxed and surface-coherent.
        // The second step is what actually finds froststone / packed ice, so a geothermal pocket on
        // a glacier reads as frozen rock instead of as a limestone bed.
        MaterialSemanticFamily chosen = firstLeadingFamily(
                MaterialCatalog.temperatureRelaxedCandidatesFor(profile, role), surface);
        if (chosen == null) {
            chosen = firstLeadingFamily(allTemperatureRelaxed(profile), surface);
        }
        if (chosen == null) {
            // The planet's own language has NO admissible material at all. This is a physically
            // contradictory planet - measured case: a SOLID_ICE identity at 430 K, where the
            // cold-only family ban is a HARD invariant ("a hot planet can never receive a cold-only
            // family") and the ice language is therefore genuinely unavailable. The STAGE 6 answer
            // is competent rock, which is what the existing FALLBACK_ROLE comment already calls
            // "what a geothermal outcrop actually is": it is the universal substrate, it is a
            // deterministic choice rather than a random draw, and it is NOT one of the families the
            // ACT names as forbidden (SAND / a cemented bed on ice, SAND on a volcanic world).
            chosen = firstRockFamily(allTemperatureRelaxed(profile));
        }
        if (chosen == null) {
            return legal;
        }
        List<MaterialSpec> out = new ArrayList<>(legal.size());
        for (MaterialSpec s : legal) {
            if (MaterialSemantics.familyOf(s) == chosen) {
                out.add(s);
            }
        }
        if (out.isEmpty()) {
            // The chosen family is admissible for the planet but is not in this role's legal list, so
            // take it from the relaxed pool: the FAMILY gate is satisfied, only the role clause is
            // relaxed, which is exactly what "nearest admissible family" means.
            for (MaterialSpec s : MaterialCatalog.temperatureRelaxedCandidatesFor(profile, role)) {
                if (MaterialSemantics.familyOf(s) == chosen) {
                    out.add(s);
                }
            }
        }
        if (out.isEmpty()) {
            for (MaterialSpec s : allTemperatureRelaxed(profile)) {
                if (MaterialSemantics.familyOf(s) == chosen) {
                    out.add(s);
                }
            }
        }
        // ACT-C ITEM 2: tier 3 widens the TEMPERATURE window, never the CONTEXT conditionals. The
        // ferruginous / sorted / impact-ejecta rules are physical reading conditions, so they apply
        // here exactly as they do in tiers 1 and 2. Without this the very fallback that is supposed
        // to rescue an empty role was handing back the impact rock it had just been asked to avoid -
        // which is how us.impactite reached 64.2% of the SEDIMENT role of a SOLID_VOLCANIC planet
        // elected on 88.4% of its columns.
        //
        // The filter may only NARROW the chosen family, never widen it: when it removes every member
        // the tier falls back to the UNFILTERED chosen family, and only an empty chosen family may
        // fall through to the raw legal list. Widening to `legal` here would hand a frozen or a sand
        // material back to a role whose family gate had just refused it - which is precisely the
        // failure this tier exists to prevent.
        boolean redDust = profile != null && MaterialSemantics.redDustContext(profile);
        boolean sorted = profile == null || MaterialSemantics.sortedDepositContext(profile);
        List<MaterialSpec> kept = new ArrayList<>(out.size());
        for (MaterialSpec s : out) {
            if (!contextExcluded(s, redDust, sorted, role)) {
                kept.add(s);
            }
        }
        if (!kept.isEmpty()) {
            return List.copyOf(kept);
        }
        return out.isEmpty() ? legal : List.copyOf(out);
    }

    /** The first family in {@code pool} that may lead this planet's surface, or {@code null}. */
    private static MaterialSemanticFamily firstLeadingFamily(List<MaterialSpec> pool,
                                                              PlanetSurface surface) {
        for (MaterialSpec s : pool) {
            MaterialSemanticFamily f = MaterialSemantics.familyOf(s);
            if (MaterialSemantics.mayLeadSurface(f, surface)) {
                return f;
            }
        }
        return null;
    }

    /** The first competent-rock family in {@code pool}, or {@code null}. */
    private static MaterialSemanticFamily firstRockFamily(List<MaterialSpec> pool) {
        for (MaterialSpec s : pool) {
            MaterialSemanticFamily f = MaterialSemantics.familyOf(s);
            if (MaterialSemantics.isRockFamily(f)) {
                return f;
            }
        }
        return null;
    }

    /** Every catalogue material that is physically admissible with the temperature window relaxed. */
    private static List<MaterialSpec> allTemperatureRelaxed(PlanetPhysicalProfile profile) {
        if (profile == null) {
            return List.of();
        }
        List<MaterialSpec> out = new ArrayList<>();
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (MaterialRules.isCompatibleRelaxingTemperature(s, profile)) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * A ferruginous (iron-oxide red) material: red sand, red dust, ferruginous rock.
     *
     * <p>Identified from the catalogue's OWN declared tags and family, never from a block id, so the
     * rule survives a rename and applies to the Unlimited Space {@code red_dust} as well as to
     * vanilla {@code red_sand}.
     */
    private static boolean isFerruginous(MaterialSpec s) {
        if (s == null) return false;
        if (s.hasTag(MaterialTag.FERRUGINOUS)) return true;
        MaterialFamily f = s.family();
        return f == MaterialFamily.SAND_RED;
    }

    /**
     * ACT-C ITEM 2 — whether a material is IMPACT EJECTA: rock the catalogue itself declares as
     * impact / fractured / metamorphic-by-impact, or that belongs to the {@code ROCK_IMPACT} family.
     *
     * <p>This is the same declaration {@link MaterialRules#isCoherentWithProvince} reads on the
     * positive side (a CRATER province PREFERS exactly these), read here on the negative side (these
     * must not become a planet-wide blanket). Both halves read one metadata source, so the two can
     * never disagree about what counts as impact rock.
     */
    private static boolean isImpactEjecta(MaterialSpec s) {
        if (s == null) return false;
        if (s.family() == MaterialFamily.ROCK_IMPACT) return true;
        return s.hasTag(MaterialTag.IMPACT);
    }

    /** Number of legal variants this role can resolve to (diagnostics / tests / preview). */
    public int size() {
        return variants.length;
    }

    /** The legal variant at an index, or {@code null} when the index is out of range. */
    public PlanetMaterial at(int index) {
        return index < 0 || index >= variants.length ? null : variants[index];
    }

    /**
     * THE spatial material variant of one column - the hot path.
     *
     * <p>Pure, allocation-free and O(k) over the bounded candidate table. Given the same
     * {@code (faciesSeed, x, z, role, column)} it returns a bit-identical result at any coordinate
     * magnitude and in any quadrant: it reads only the already-sampled column and two pure fields.
     * No {@code Random}, no per-column state, no string or object creation.
     *
     * @param col the already-sampled V3 column; never re-sampled and never mutated here
     * @param x   the world x of the column
     * @param z   the world z of the column
     * @return the chosen legal variant, or {@code null} when the role has no legal material
     */
    public PlanetMaterial variant(WorldgenColumnSample col, int x, int z) {
        int i = index(col, x, z);
        return i < 0 ? null : variants[i];
    }

    /**
     * The INDEX of the winning variant - the form the Minecraft adapter uses, because it can
     * resolve the candidate's {@link BlockState} ONCE per world and then do a pure array lookup per
     * column. Resolving a registry key per column would be both slow and allocating, so the hot
     * path never sees a {@code String}.
     *
     * @return the index into {@link #at(int)}, or {@code -1} when the role has no legal material
     */
    public int index(WorldgenColumnSample col, int x, int z) {
        if (variants.length == 0 || col == null) return -1;
        // WG PASS C (R2 BARREN): plate mosaic + dark crack bottoms, one authority for terrain and
        // material. The plate's Voronoi cell hash picks ONE hardpan material per plate; a crack
        // column returns the dark crack-bottom variant.
        if (barrenPlate) {
            long packed = BarrenPlateField.sample(fieldSeed, x, z);
            if (BarrenPlateField.isCrack(packed)) {
                int crack = BarrenPlateField.crackAstral(packed)
                        ? barrenCrackAstral : barrenCrackDeepslate;
                if (crack >= 0) return crack;
            }
            return barrenPlateIndex(packed);
        }
        // WG PASS C (R1 DESERT): the shade authority decides the sand shade directly, so the
        // visible biome name and the sand block always agree.
        if (desertSurface) return desertIndex(x, z);
        if (iceSurface && icePowderSlot >= 0 && col != null) {
            // WG PASS D (R2 ICED): powder snow sits in coherent wind drifts (a warped 3-octave
            // field mapped through a logistic CDF, so the threshold is a true area share), so it
            // reads as drifts on the snow fields, not as speckle.
            // WG PASS G (ICED): pockets are gated to SHELTERED ground - gentle slopes below the
            // exposed ridge crests - so powder snow fills hollows and lee pockets instead of
            // dusting cliffs and crests (where the wind-scoured ice lives).
            double drift = warpedUniform(faciesSeed ^ 0x504F57444552L, 0x11, ICE_DRIFT_SCALE, x, z);
            if (drift > ICE_DRIFT_THRESHOLD) {
                double sw = col.slopeWide >= 0.0 ? col.slopeWide : col.slope;
                if (sw < 0.26 && col.elevation01 < 0.66) return icePowderSlot;
            }
        }
        if (variants.length == 1) return 0;
        return weightedIndex(col, x, z);
    }

    /** WG PASS D: explicit base share of the SOLID_ICE curated tables. */
    private static double iceBaseWeight(String id) {
        return switch (id) {
            case "van.snow" -> 0.36;
            case "van.ice" -> 0.24;
            case "van.packed_ice" -> 0.28;
            case "van.blue_ice" -> 0.24;
            case "van.snow_layer" -> 0.24;
            case "van.powder_snow" -> 0.015;
            case "us.cryoclast" -> 0.42;
            case "van.deepslate" -> 0.38;
            case "us.froststone" -> 0.30;
            default -> 0.30;
        };
    }

    /**
     * WG PASS G (ICED): terrain-driven weights for the curated snow/ice table. Before this the
     * SOLID_ICE weights were constants, so the surface was one flat mix decided only by a
     * 96-block facies field. Now each material answers the column's own channels:
     * <ul>
     *   <li>{@code van.snow} (snow_block) - blanket tops, gentle-to-moderate ground;</li>
     *   <li>{@code van.snow_layer} - thin snow on the gentler sheltered tops;</li>
     *   <li>{@code van.ice} (clear ice) - low troughs and sheltered flats;</li>
     *   <li>{@code van.packed_ice} - wind-scoured exposed slopes and crests;</li>
     *   <li>{@code van.blue_ice} - ridge crests and the steepest faces;</li>
     *   <li>{@code van.powder_snow} - zero here: pockets are placed by the drift override in
     *       {@link #index} so they always sit on sheltered ground.</li>
     * </ul>
     * Rock ids (MOUNTAIN / CRATER / GEOTHERMAL tables) keep their base weight.
     */
    private double iceWeight(WorldgenColumnSample col, int i, int x, int z) {
        String id = variants[i].id();
        double base = baseWeight[i];
        if (col == null) return id.equals("van.powder_snow") ? 0.0 : base;
        double sw = col.slopeWide >= 0.0 ? col.slopeWide : col.slope;
        double steep = smooth01((sw - 0.09) / 0.21);
        double sl = smooth01((Math.max(col.slope, sw) - 0.16) / 0.30);
        double crest = smooth01((col.elevation01 - 0.54) / 0.22);
        double low = smooth01((0.46 - col.elevation01) / 0.20);
        double wind = clamp01(steep * 0.75 + crest * 0.55 + sl * 0.35);
        double shelter = clamp01((1.0 - steep) * (1.0 - 0.5 * crest));
        return switch (id) {
            case "van.snow" -> base * (0.85 + 0.35 * shelter + 0.15 * (1.0 - low));
            case "van.snow_layer" -> base * (0.50 + 0.85 * shelter * shelter);
            case "van.ice" -> base * (0.55 + 1.20 * low + 0.30 * (1.0 - steep));
            case "van.packed_ice" -> base * (0.35 + 1.20 * wind);
            case "van.blue_ice" -> base * (0.22 + 0.85 * wind + 1.20 * steep * steep + 0.55 * crest);
            case "van.powder_snow" -> 0.0;
            default -> base;
        };
    }

    /** Desert: shade material of the selected shade cell, plus a rare sandstone streak. */
    private int desertIndex(int x, int z) {
        int packed = DesertShadeField.samplePacked(fieldSeed, x, z);
        int shade = DesertShadeField.shadeOf(packed);
        int idx = shadeSlot[shade];
        if (idx < 0) {
            for (int k = 1; k < DesertShadeField.COUNT; k++) {
                int s2 = (shade + k) % DesertShadeField.COUNT;
                if (shadeSlot[s2] >= 0) {
                    idx = shadeSlot[s2];
                    break;
                }
            }
        }
        if (idx < 0) {
            return weightedIndex(null, x, z, true);
        }
        // Subtle same-shade micro-variation: coherent sandstone streaks over a few percent of a
        // biome (not other-shade spots), so the shade stays the overwhelming majority.
        if (sandstoneSlot >= 0
                && GlobalTerrainFields.value01d(fieldSeed ^ 0x5EED5A11L, x, z,
                        1.0 / 110.0, 4) > 0.945) {
            return sandstoneSlot;
        }
        return idx;
    }

    /** Barren: one hardpan material per Voronoi plate, weighted by the table's base weights. */
    private int barrenPlateIndex(long packed) {
        int limit = Math.max(1, Math.min(barrenPlateCount, variants.length));
        if (limit == 1) return 0;
        double total = 0.0;
        for (int i = 0; i < limit; i++) total += baseWeight[i];
        if (total <= 0.0) return 0;
        long h = BarrenPlateField.cellHash(packed) & 0xFFFFFFFFL;
        double target = ((h + 0.5) / 4294967296.0) * total;
        double acc = 0.0;
        for (int i = 0; i < limit; i++) {
            acc += baseWeight[i];
            if (target < acc) return i;
        }
        return limit - 1;
    }

    /** The original continuous-field variant choice (all non-desert, non-barren surfaces). */
    private int weightedIndex(WorldgenColumnSample col, int x, int z) {
        return weightedIndex(col, x, z, false);
    }

    private int weightedIndex(WorldgenColumnSample col, int x, int z, boolean forceDesertFacies) {
        double[] weight = this.weight.get();
        double total;
        if (forceDesertFacies) {
            // No column context (fallback path): uniform weights over the shade variants.
            total = 0.0;
            for (int i = 0; i < variants.length; i++) {
                weight[i] = 1.0;
                total += 1.0;
            }
        } else {
            total = computeWeights(col, x, z);
        }
        // ---- the NEAREST-WEIGHT CHOICE: where the coherent field falls inside that distribution ----
        // The candidate whose cumulative weight interval contains the field value wins. The
        // intervals are the weights, so the share of each material equals its weight share, and the
        // field is smooth, so each material forms a coherent region whose border is a CURVE that
        // follows the signals. A pure argmax would collapse to one block again (the V3.6 defect);
        // a per-column random roll would be salt-and-pepper. This is the continuous middle, and it
        // is a pure function of (faciesSeed, x, z, role, column): no Random, no per-column state.
        double target = ((desertShade || forceDesertFacies) ? desertFaciesAt(x, z)
                : iceSurface ? iceFaciesAt(x, z) : faciesAt(x, z)) * total;
        double acc = 0.0;
        for (int i = 0; i < variants.length; i++) {
            acc += weight[i];
            if (target < acc) return i;
        }
        return variants.length - 1;
    }

    /**
     * ACT-3 DIAGNOSTIC ONLY: the same decision, printed as numbers.
     *
     * <p>It exists because the ACT-3 mottle audit found that the alternating materials on the
     * worst real transect share ONE role - i.e. the visible speckle is decided by THIS class, not
     * by the role - and a cause has to be read off the actual channel values rather than guessed.
     * It calls {@link #computeWeights} and {@link #faciesAt}, the very functions {@link #index}
     * uses, so it can never drift from the hot path. Never called from worldgen.
     */
    public String explain(WorldgenColumnSample col, int x, int z) {
        if (variants.length == 0 || col == null) return "no-variants";
        double[] weight = this.weight.get();
        double[] channels = this.channels.get();
        double total = computeWeights(col, x, z);
        double facies = faciesAt(x, z);
        StringBuilder sb = new StringBuilder();
        sb.append("facies=").append(String.format(java.util.Locale.ROOT, "%.4f", facies))
                .append(" snow=").append(fmt(channels[CH_SNOW]))
                .append(" rock=").append(fmt(channels[CH_ROCK]))
                .append(" alpine=").append(fmt(channels[CH_ALPINE]))
                .append(" sed=").append(fmt(channels[CH_SEDIMENT]))
                .append(" thermal=").append(fmt(channels[CH_THERMAL]))
                .append(" crystal=").append(fmt(channels[CH_CRYSTAL]))
                .append(" spire=").append(fmt(channels[CH_SPIRE]))
                .append(" total=").append(fmt(total)).append(" ::");
        double acc = 0.0;
        for (int i = 0; i < variants.length; i++) {
            acc += weight[i];
            sb.append(' ').append(variants[i].id())
                    .append(" w=").append(fmt(weight[i]))
                    .append(" cum=").append(fmt(acc / Math.max(total, 1e-9)));
        }
        return sb.toString();
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }

    /**
     * WG PASS B (R3 DESERT): domain-warped, four-octave facies for desert sand-shade borders.
     * Smooth (continuous, no quantised step) yet irregular: two warp octaves displace the sample
     * point by up to +-150 blocks, and the 560/210/78/29 block octaves keep the border ragged at
     * the scale a player sees. Deterministic, allocation-free.
     */
    private double desertFaciesAt(int x, int z) {
        long s = faciesSeed ^ 0x0DE5E27AL;
        double wx = x + 120.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x31L, x, z, 1.0 / 230.0, 3) - 0.5)
                + 34.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x32L, x, z, 1.0 / 70.0, 4) - 0.5);
        double wz = z + 120.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x33L, x, z, 1.0 / 230.0, 5) - 0.5)
                + 34.0 * (com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x34L, x, z, 1.0 / 70.0, 6) - 0.5);
        double v = 0.44 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x35L, wx, wz, 1.0 / 560.0, 0)
                + 0.30 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x36L, wx, wz, 1.0 / 210.0, 1)
                + 0.18 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x37L, wx, wz, 1.0 / 78.0, 2)
                + 0.08 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(s + 0x38L, wx, wz, 1.0 / 29.0, 3);
        // A sum of uniform noises is bell-shaped around 0.5; the logistic CDF flattens it so each
        // shade's weight interval gets a comparable share of the map (no shade squeezed to the
        // tails). Still smooth and strictly monotonic: the border stays a continuous curve.
        double u = 1.0 / (1.0 + Math.exp(-(v - 0.5) / 0.075));
        return clamp01(u);
    }

    /**
     * WG PASS D (R2 ICED): warped 3-octave field mapped through a logistic CDF to a near-uniform
     * value in [0,1], so a weight interval's share of the map equals its weight share while the
     * regions stay coherent and organically bordered.
     */
    private static double warpedUniform(long s, int salt, double invScale, int x, int z) {
        double wx = x + 0.55 / invScale * (GlobalTerrainFields.value01d(s + 0x31L + salt, x, z,
                1.0 / 190.0, 3) - 0.5);
        double wz = z + 0.55 / invScale * (GlobalTerrainFields.value01d(s + 0x33L + salt, x, z,
                1.0 / 190.0, 5) - 0.5);
        double v = 0.52 * GlobalTerrainFields.value01d(s + 0x35L + salt, wx, wz, invScale, 0)
                + 0.31 * GlobalTerrainFields.value01d(s + 0x36L + salt, wx, wz, invScale * 2.6, 1)
                + 0.17 * GlobalTerrainFields.value01d(s + 0x37L + salt, wx, wz, invScale * 7.0, 2);
        double u = 1.0 / (1.0 + Math.exp(-(v - 0.5) / 0.075));
        return clamp01(u);
    }

    /**
     * WG PASS D (R2 ICED): coherent facies of the curated snow/ice surface table.
     * WG PASS G: four octaves (104 / 43 / 19 / 8 blocks) plus a two-scale domain warp, so the
     * borders are ragged at player scale and a 100x100 area shows several materials instead of
     * one large uniform patch.
     */
    private double iceFaciesAt(int x, int z) {
        long s = faciesSeed ^ 0x1CE5FAC1L;
        double wx = x + 46.0 * (GlobalTerrainFields.value01d(s + 0x21L, x, z, 1.0 / 140.0, 1) - 0.5)
                + 14.0 * (GlobalTerrainFields.value01d(s + 0x22L, x, z, 1.0 / 44.0, 2) - 0.5);
        double wz = z + 46.0 * (GlobalTerrainFields.value01d(s + 0x23L, x, z, 1.0 / 140.0, 3) - 0.5)
                + 14.0 * (GlobalTerrainFields.value01d(s + 0x24L, x, z, 1.0 / 44.0, 4) - 0.5);
        double v = 0.24 * GlobalTerrainFields.value01d(s + 0x25L, wx, wz, 1.0 / 104.0, 0)
                + 0.26 * GlobalTerrainFields.value01d(s + 0x26L, wx, wz, 1.0 / 43.0, 1)
                + 0.26 * GlobalTerrainFields.value01d(s + 0x27L, wx, wz, 1.0 / 19.0, 2)
                + 0.24 * GlobalTerrainFields.value01d(s + 0x28L, wx, wz, 1.0 / 8.0, 3);
        double u = 1.0 / (1.0 + Math.exp(-(v - 0.5) / 0.065));
        return clamp01(u);
    }

    /** The coherent facies position in [0,1] - one authority, read by {@link #index} and explain. */
    private double faciesAt(int x, int z) {
        double fine = fineFaciesWeight;
        return (1.0 - fine) * MaterialZoneMap.faciesCoarse01(faciesSeed, x, z)
                + fine * MaterialZoneMap.faciesFine01(faciesSeed, x, z);
    }

    /**
     * Fill {@link #weight} for every candidate and return the total. The channels are the
     * column's own already-sampled values; nothing is re-sampled and nothing is allocated.
     */
    private double computeWeights(WorldgenColumnSample col, int x, int z) {
        double[] weight = this.weight.get();
        double[] channels = this.channels.get();
        // ---- the CONTINUOUS channels of this column, all already paid for by the sampler ----
        // ACT-3: the WIDE-baseline snow. Its shed term is 1 - 0.65*clamp01(slope/EXPOSED_SLOPE), so
        // the 1-block slope of an integer height field makes it alternate 1.000 / 0.825 - a 17.5%
        // swing of the snow weight on ALTERNATING columns, measured as a 0.376 -> 0.310 STEP on
        // ROCKY_system_0002_planet_01. One such step moves a cumulative weight boundary by 0.013
        // while the facies field moves 0.0014 per block, so the boundary sweeps past the field and
        // the winning variant flips - run lengths of 2-8 blocks, worst 64-block window 10.9%. The
        // role layer keeps the sharp reading (SurfaceMaterialField.roleAt), so no relief, biome,
        // role or vegetation decision changes. See SurfaceMaterialField.snowAccumulationWide.
        double snow = SurfaceMaterialField.snowAccumulationWide(col);
        // ACT-3: the WIDE-baseline exposure. The 1-block slope of an integer height field
        // alternates 0.000 / 0.167 on a gentle ramp; at full gain that alone swung a rock-affine
        // candidate's weight by ~70% column by column, which was the measured cause of the mottle
        // (see WorldgenColumnSample.slopeWide). The role layer keeps the sharp reading, so no
        // relief, biome or role decision changes.
        double rock = SurfaceMaterialField.rockExposureWide(col);
        double alpine = clamp01((Math.abs(col.glacialRelief) - SurfaceMaterialField.GLACIAL_EXPOSURE)
                / SurfaceMaterialField.GLACIAL_EXPOSURE_SPAN);
        double sediment = clamp01(col.sedimentShare * (1.0 - snow));
        double thermal = clamp01(Math.max(col.volcanicIntensity, Math.abs(col.volcanicRelief) / 12.0));
        double crystal = clamp01(col.crystalIntensity);
        // ACT V4: the STRUCTURAL channel - non-zero only on a real spire body.
        double spire = clamp01(col.spireIntensity);
        channels[CH_SNOW] = snow;
        channels[CH_ROCK] = rock;
        channels[CH_ALPINE] = alpine;
        channels[CH_SEDIMENT] = sediment;
        channels[CH_THERMAL] = thermal;
        channels[CH_CRYSTAL] = crystal;
        channels[CH_SPIRE] = spire;

        // ---- ONE CONTINUOUS WEIGHT per candidate, and the total of those weights ----
        // The weights are pure functions of the column's real channels, so raising snow really
        // does raise the total snow-family weight, and raising exposure really does raise the total
        // rock-family weight. That is the correlation the ACT asks for, and it is measured on the
        // FAMILY, never on one block id.
        double total = 0.0;
        double rGrey = 0.0, rRed = 0.0, rOchre = 0.0;
        if (rockyProvince) {
            double q = rockyProvinceAt(x, z);
            rGrey = smooth01((q - 0.58) / 0.14);
            rRed = smooth01((0.42 - q) / 0.14);
            rOchre = Math.max(0.0, 1.0 - rGrey - rRed);
        }
        for (int i = 0; i < variants.length; i++) {
            if (iceSurface) {
                double w = iceWeight(col, i, x, z);
                weight[i] = w;
                total += w;
                continue;
            }
            double w = baseWeight[i]
                    * axisFactor(GAIN_SNOW, snowAffinity[i], snow)
                    * axisFactor(GAIN_ROCK, rockAffinity[i], rock)
                    * axisFactor(GAIN_SEDIMENT, sedimentAffinity[i], sediment)
                    * axisFactor(GAIN_THERMAL, thermalAffinity[i], thermal)
                    * axisFactor(GAIN_ALPINE, alpineAffinity[i], alpine)
                    * axisFactor(GAIN_CRYSTAL, crystalAffinity[i], crystal)
                    * axisFactor(GAIN_SPIRE, spireAffinity[i], spire);
            // ACT-2 ZONE-SCALE: the environmental term is applied at LOW EXPONENT.
            //
            // Measured (docs/diag/ACT2-FAMILY.md): the variant layer decided 51% of a VOLCANIC
            // world's columns and its median material run was 2 blocks, against a 398-block
            // province run on the same transect. The cause is arithmetic, not noise: the winner is
            // the candidate whose CUMULATIVE SHARE contains the facies value, so what moves a
            // decision is the RELATIVE weight - and a full-strength axis product swings it by up to
            // e^1.25 = 3.5x between neighbouring columns. The field was smooth; the distribution it
            // was indexed into was not.
            //
            // Raising the product to a small power keeps its DIRECTION (a higher snow / rock /
            // thermal reading still favours that family, and the sign of every axis is preserved)
            // while bounding its column-to-column swing to ~15%, so the coarse facies field decides
            // WHERE a material sits and the environment only tilts the odds inside a region.
            w = baseWeight[i] * Math.pow(w / Math.max(baseWeight[i], 1e-9), CHANNEL_EXPONENT);
            if (rockyProvince) {
                double pw = switch (rockyKind[i]) {
                    case 0 -> rRed;
                    case 1 -> rGrey;
                    case 2 -> rOchre;
                    default -> 0.5;
                };
                // WG POLISH: stronger province contrast (0.50..1.50 instead of 0.60..1.40).
                w *= 0.50 + 1.00 * pw;
            }
            if (w < MIN_WEIGHT) w = MIN_WEIGHT;
            weight[i] = w;
            total += w;
        }
        return total;
    }

    private static double smooth01(double t) {
        if (t <= 0.0) return 0.0;
        if (t >= 1.0) return 1.0;
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }

    /**
     * One bounded, CONTINUOUS environmental factor.
     *
     * <p>The affinity is signed: a material the channel suits is boosted, and a material the
     * channel physically argues against is damped. The result is clamped to a positive floor, so a
     * candidate can be strongly discouraged by its own environment but can never be driven to a
     * negative weight - which is what keeps the CDF below well defined and the whole mapping
     * continuous. There is no threshold and no branch here, so no banding can appear.
     */
    private static double axisFactor(double gain, double affinity, double signal) {
        return Math.max(0.05, 1.0 + gain * affinity * signal);
    }

    // ------------------------------------------------------------------ affinities (built once)
    //
    // These read the MATERIAL's own catalogue metadata (family / super-family / tags / visual
    // role) - the same metadata MaterialRules and MaterialCatalog already use - so the spatial
    // layer cannot invent a physical preference the catalogue does not already declare. They are
    // computed ONCE per candidate at construction, never per column.

    /**
     * The ICE first-principles check the ACT demands: a candidate is snow/ice-family ONLY if it
     * really is ice, packed ice, snow or frozen ground. {@code froststone} is
     * {@link MaterialFamily#ROCK_FROZEN} with visual role {@code FROZEN}: it is FROZEN ROCK, not
     * snow, so it gets a PARTIAL snow affinity and a real rock affinity. That is exactly why it
     * must not be the automatic single answer of the MOUNTAIN role - the substrate there is rock,
     * and a snow-family reading of it would hide the exposure the signal just proved.
     */
    private static double snowAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.ICE) {
            // Real ice / packed ice / blue ice: the strongest snow reading there is.
            return f == MaterialFamily.ICE ? 1.0 : 0.55;
        }
        // PROG RUN 4: SOIL_FROZEN 0.85 -> 1.0. A snow block and a frost soil ARE snow - filing them
        // a notch below solid ice made `van.packed_ice` the highest-weighted candidate of every ice
        // world's three surface roles at once, and the measured leading share of the degenerate world
        // `system_0007_planet_02` rose to 0.74 (ActCIceShellSpreadTest pins <= 0.65). The frozen
        // family is one material language, so all of it takes the full snow reading and the planet's
        // OWN resolved material - which carries the identity boost - is what stays the plurality.
        if (f == MaterialFamily.SOIL_FROZEN) return 1.0;       // snow block, frost soil
        if (f == MaterialFamily.ROCK_FROZEN) return 0.35;       // frozen ROCK: partly snow-covered
        if (s.visualRole() == MaterialVisualRole.FROZEN) return 0.30;
        if (f.isHotOnly()) return -0.90;                       // molten rock under snow: impossible
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.ORGANIC) return -0.70;
        // Stone / pale rock on a deeply snowed column: wind-scoured, not buried. The value is
        // NEGATIVE on purpose - a hard zero would be a threshold and would draw a visible line
        // across the map, whereas a damped weight makes the rock outcrop fade out as snow deepens.
        return -0.30;
    }

    /**
     * The rock reading of a candidate. A STONE-superfamily rock is what an exposed face actually
     * shows; a frozen rock is the glacial-rock reading of the same face; an ice or a loose
     * sediment is emphatically NOT rock and must never be rendered as the substrate of a cliff.
     */
    private static double rockAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        MaterialFamily.MaterialSuperFamily sf = f.superFamily();
        if (sf == MaterialFamily.MaterialSuperFamily.STONE) {
            return f == MaterialFamily.ROCK_FROZEN ? 0.80 : 1.0;
        }
        if (sf == MaterialFamily.MaterialSuperFamily.SEDIMENTARY) return 0.45;
        if (sf == MaterialFamily.MaterialSuperFamily.METALLIC) return 0.70;
        if (sf == MaterialFamily.MaterialSuperFamily.CRYSTALLINE) return 0.35;
        if (sf == MaterialFamily.MaterialSuperFamily.ICE) return 0.10;
        if (sf == MaterialFamily.MaterialSuperFamily.GRANULAR) return 0.20;
        return 0.15;
    }

    /**
     * The loose-sediment reading: AEOLIAN sand, not fluvial or cemented debris.
     *
     * <p>Only the GRANULAR super-family (sand, red sand, dust) is loose wind-transported sediment,
     * so it takes the full affinity. A ROCK_SEDIMENTARY candidate such as gravel or terracotta is
     * a sorted, often cemented deposit: real geology, but emphatically NOT the material of an erg.
     * Giving it the same affinity let a desert whose SEDIMENT role resolved to gravel become a
     * gravel world, which is exactly the "inappropriate material becomes dominant" outcome the ACT
     * forbids - and it was measured, not hypothesised.
     */
    private static double sedimentAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        MaterialFamily.MaterialSuperFamily sf = f.superFamily();
        if (sf == MaterialFamily.MaterialSuperFamily.GRANULAR) return 1.0;
        if (sf == MaterialFamily.MaterialSuperFamily.SEDIMENTARY) return 0.18;
        if (sf == MaterialFamily.MaterialSuperFamily.ORGANIC) return 0.35;
        return 0.0;
    }

    /**
     * ACT STAGE 2.1: the thermal reading of a CHEMICAL (sulfurous) crust.
     *
     * <p>Physical statement: a fumarole precipitate forms ON TOP OF a thermal surface - it is a
     * surface deposit of a fumarole, never the rock the edifice is made of. It therefore must not
     * read as the thermal substrate at all. Calibrated against the measured pool on a hot world
     * ({@code cinderstone}, {@code tuff}, {@code basalt}, {@code ember_basalt}, {@code magma},
     * {@code sulfurstone}): at {@code -0.40} sulfurstone still took 36.6% of the elected GEOTHERMAL
     * columns, because every hot-only family was pinned to the SAME reading by
     * {@code isHotOnly()} and the axis could not separate them. At this reading the axis factor on a
     * hot column collapses toward its 0.05 floor, so the crust survives only where the facies field
     * and its own rarity weight put it there - the "sparse chemical inclusion" the reference
     * contract asks for.
     */
    private static final double CHEMICAL_THERMAL_AFFINITY = -0.85;

    /** Heat / volcanism: basaltic, cinder, ash and sulfurous reading of a hot column. */
    private static double thermalAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        // ACT STAGE 2.1 — THE LEGAL / DOMINANT SPLIT, applied to this axis.
        //
        // `MaterialFamily.isHotOnly()` answers "may this material exist on a hot planet at all" —
        // an ADMISSIBILITY question, and this class is the DOMINANCE layer. Conflating them was the
        // defect: `isHotOnly()` short-circuits to the maximum reading 1.0, so EVERY hot-only family
        // (sulfuric, volcanic, basaltic, ash) received an IDENTICAL thermal affinity and the axis
        // could not tell the substrate from the accent at all. Measured on a hot world with
        // meanThermal = 0.88, sulfurstone took 38.6% of the elected GEOTHERMAL columns against
        // basalt's 37.3% — the material choice was being decided by catalogue order, not physics.
        //
        // So a chemically-altered crust is read FIRST and separately: a fumarole precipitate is a
        // surface deposit ON TOP of a thermal surface, never the rock the edifice is made of.
        if (s.visualRole() == MaterialVisualRole.CHEMICAL) return CHEMICAL_THERMAL_AFFINITY;
        if (f.isHotOnly()) return 1.0;
        if (s.visualRole() == MaterialVisualRole.LUMINOUS) return 0.85;
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.STONE) return 0.30;
        return 0.0;
    }

    /** Alpine / glacial: the cold, high, scoured reading - glacial rock and dense old ice. */
    private static double alpineAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        if (f == MaterialFamily.ROCK_FROZEN) return 0.85;
        if (f == MaterialFamily.ICE) return 0.70;
        if (f == MaterialFamily.SOIL_FROZEN) return 0.45;
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.STONE) return 0.35;
        return 0.10;
    }

    /** Crystal fields: the crystalline / geode reading, driven by the continuous crystal share. */
    private static double crystalAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.CRYSTALLINE) return 1.0;
        if (s.hasTag(MaterialTag.CRYSTALLINE)) return 0.70;
        if (s.visualRole() == MaterialVisualRole.CRYSTALLINE) return 0.85;
        return 0.0;
    }

    /**
     * ACT V4: the STRUCTURAL SPIRE reading of a candidate - what a spire's own BODY is made of.
     *
     * <p>It is deliberately narrower than {@link #crystalAffinity}: a crystal province is a
     * geological region and admits every crystalline material in it, whereas a spire is a specific
     * structural body grown from glassy, columnar rock. So the glossy / glassy declaration of the
     * material is what earns the full affinity here, and dull or loose materials are damped rather
     * than merely unboosted - a spire must not be surfaced with snow, sand or soil when the very
     * deformation proves the column is a rock structure.
     */
    private static double spireAffinity(MaterialSpec s) {
        MaterialFamily f = s.family();
        if (f == null) return 0.0;
        MaterialFamily.MaterialSuperFamily sf = f.superFamily();
        boolean glossy = s.hasTag(MaterialTag.GLOSSY);
        boolean crystalline = s.hasTag(MaterialTag.CRYSTALLINE)
                || sf == MaterialFamily.MaterialSuperFamily.CRYSTALLINE;
        if (crystalline && glossy) return 1.0;      // prismstone / crystalstone: the spire body
        if (crystalline) return 0.75;               // the crystalline bed a spire grows out of
        if (glossy) return 0.65;                    // glassy rock (impact glass, obsidian)
        if (sf == MaterialFamily.MaterialSuperFamily.STONE) return 0.30;
        if (sf == MaterialFamily.MaterialSuperFamily.METALLIC) return 0.25;
        if (sf == MaterialFamily.MaterialSuperFamily.ICE) return -0.60;
        if (sf == MaterialFamily.MaterialSuperFamily.GRANULAR
                || sf == MaterialFamily.MaterialSuperFamily.ORGANIC) return -0.70;
        return -0.20;
    }
}
