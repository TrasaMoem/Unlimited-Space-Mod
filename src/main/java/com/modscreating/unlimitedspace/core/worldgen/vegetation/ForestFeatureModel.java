package com.modscreating.unlimitedspace.core.worldgen.vegetation;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * ACT-2 / WG PASS D - the FOREST canopy model: WHICH tree grows at a lattice cell, which SPECIES
 * and which of 25 SHAPES it has, and the pure-domain block layout of that shape.
 *
 * <h2>Why this class exists</h2>
 * The reported defect was "a Forest world with no vegetation at all". Two independent causes:
 * <ol>
 *   <li>the material identity could not tell a forest from a dead moon (fixed at
 *       {@code PlanetSurface.SOLID_FOREST});</li>
 *   <li>the ONLY vegetation the generator could place was a SINGLE FLOWER.</li>
 * </ol>
 *
 * <p>WG PASS D: the user reported trees still looked "cut off" and asked for ~10 alien species and
 * ~25 different shapes instead of "always the vanilla form". The cut-off look had TWO causes:
 * <ul>
 *   <li>the block writer only wrote inside the generating chunk, so every crown straddling a chunk
 *       border was sliced flat. Fixed by making the layout a PURE FUNCTION of the lattice cell
 *       ({@link #emit}) so every chunk can render its own part of every overlapping tree
 *       ({@link #MAX_REACH} is the guarantee the writer relies on);</li>
 *   <li>a single oak-log/spruce-log blob cannot read as alien. This class now resolves
 *       {@link Species} (10, each mapped to a distinct wood/leaf set) and {@link Shape} (25
 *       distinct generators: spire, umbrella, mushroom cap, layered conifer, weeping, twin/triple
 *       trunk, candelabra, spiral, bottle, palm fronds, flat top, hollow arch, crystal-tree, ...).</li>
 * </ul>
 *
 * <h2>Determinism and allocation</h2>
 * Tree positions come from a JITTERED LATTICE; species mix comes from a coarse region hash so
 * neighbouring areas show different species mixes. No allocation on the query path - the result is
 * written into a caller-owned {@link Tree} instance. {@link #emit} drives a caller-owned
 * {@link Sink} with relative offsets so the block writer and the audit rasterise the SAME layout.
 */
public final class ForestFeatureModel {

    private static final String NS = "us.vegetation.tree";
    private static final String NS_REGION = "us.vegetation.region";

    /**
     * Tree lattice cell, in blocks. One candidate tree per cell, jittered inside it.
     *
     * <p>6 blocks with the acceptance below gives roughly one tree per 60-65 blocks², and crowns of
     * radius 2-5 touch: that is what makes a FOREST read as a closed canopy from 100 blocks up.
     */
    public static final int CELL = 6;
    /** Species-province region side, in blocks. Deterministic; warped by the species hash. */
    public static final int REGION = 160;
    /** Maximum horizontal reach (in blocks) of any emitted block from the trunk column. */
    public static final int MAX_REACH = 9;

    /** Species of a tree. NONE means "no tree at this column". */
    public enum Species {
        /** Broadleaf oak: rounded / flat-top / umbrella crowns. */
        OAKBROAD,
        /** Slender birch: columnar, twin trunk, weeping. */
        BIRCH,
        /** Conifer spruce: spire, layered cone, giant fir. */
        SPRUCE,
        /** Giant jungle: parasol tiers, buttress, bottle trunk, palm fronds. */
        JUNGLE,
        /** Acacia: umbrella, flat top, candelabra, palm fronds. */
        ACACIA,
        /** Dark oak: mushroom cap, hollow arch, giant fir, bulbous crown. */
        DARK_OAK,
        /** Cherry blossom: weeping blossom, corkscrew, gnarled lean, rounded. */
        CHERRY,
        /** Mangrove: buttress roots, hollow arch, weeping, candelabra. */
        MANGROVE,
        /** Alien crimson fungus-tree: crystal branches, fungal cap, twin/triple trunk, mushroom. */
        CRIMSON,
        /** Alien warped fungus-tree: crystal branches, fungal cap, spiral, corkscrew, lanterns. */
        WARPED,
        NONE
    }

    /** The 25 distinct shape generators. Each generates a different silhouette. */
    public enum Shape {
        ROUNDED, FLAT_TOP, UMBRELLA, SPIRE, TIERED_CONE, GIANT_FIR, CANDELABRA, TWIN_TRUNK,
        TRIPLE_TRUNK, SPIRAL, BOTTLE, PALM_FROND, MUSHROOM_CAP, HOLLOW_ARCH, WEEPING,
        WEEPING_BLOSSOM, BUTTRESS, CRYSTAL_BRANCH, FUNGAL_CAP, PARASOL_TIERS, CORKSCREW,
        BULBOUS_CROWN, COLUMNAR, GNARLED_LEAN, LANTERN_STRANDS
    }

    /** Block role of an emitted block: trunk/wood, leaves/cap, or glowing/blossom accent. */
    public enum Kind { LOG, LEAVES, ACCENT }

    /** Receives one block of a tree, at an offset relative to the trunk base (0, 0, 0). */
    public interface Sink {
        void put(int dx, int dy, int dz, Kind kind);
    }

    private static final Shape[] OAKBROAD_SHAPES = {
            Shape.ROUNDED, Shape.FLAT_TOP, Shape.UMBRELLA, Shape.BULBOUS_CROWN};
    private static final Shape[] BIRCH_SHAPES = {
            Shape.COLUMNAR, Shape.TWIN_TRUNK, Shape.WEEPING, Shape.SPIRE};
    private static final Shape[] SPRUCE_SHAPES = {
            Shape.SPIRE, Shape.TIERED_CONE, Shape.GIANT_FIR, Shape.COLUMNAR};
    private static final Shape[] JUNGLE_SHAPES = {
            Shape.PARASOL_TIERS, Shape.BUTTRESS, Shape.BOTTLE, Shape.PALM_FROND};
    private static final Shape[] ACACIA_SHAPES = {
            Shape.UMBRELLA, Shape.FLAT_TOP, Shape.CANDELABRA, Shape.PALM_FROND};
    private static final Shape[] DARK_OAK_SHAPES = {
            Shape.MUSHROOM_CAP, Shape.HOLLOW_ARCH, Shape.GIANT_FIR, Shape.BULBOUS_CROWN};
    private static final Shape[] CHERRY_SHAPES = {
            Shape.WEEPING_BLOSSOM, Shape.CORKSCREW, Shape.GNARLED_LEAN, Shape.ROUNDED};
    private static final Shape[] MANGROVE_SHAPES = {
            Shape.BUTTRESS, Shape.HOLLOW_ARCH, Shape.WEEPING, Shape.CANDELABRA};
    private static final Shape[] CRIMSON_SHAPES = {
            Shape.CRYSTAL_BRANCH, Shape.FUNGAL_CAP, Shape.TWIN_TRUNK, Shape.TRIPLE_TRUNK,
            Shape.MUSHROOM_CAP};
    private static final Shape[] WARPED_SHAPES = {
            Shape.CRYSTAL_BRANCH, Shape.FUNGAL_CAP, Shape.SPIRAL, Shape.CORKSCREW,
            Shape.LANTERN_STRANDS};

    private static final Species[] SPECIES = {
            Species.OAKBROAD, Species.BIRCH, Species.SPRUCE, Species.JUNGLE, Species.ACACIA,
            Species.DARK_OAK, Species.CHERRY, Species.MANGROVE, Species.CRIMSON, Species.WARPED};

    private static final int[] MIN_H = new int[Shape.values().length];
    private static final int[] MAX_H = new int[Shape.values().length];

    static {
        // Heights in trunk blocks. Small 5-8, medium 7-18, giant 18-32.
        range(Shape.ROUNDED, 5, 10);
        range(Shape.FLAT_TOP, 6, 10);
        range(Shape.UMBRELLA, 6, 11);
        range(Shape.SPIRE, 8, 16);
        range(Shape.TIERED_CONE, 10, 18);
        range(Shape.GIANT_FIR, 22, 32);
        range(Shape.CANDELABRA, 9, 15);
        range(Shape.TWIN_TRUNK, 8, 14);
        range(Shape.TRIPLE_TRUNK, 9, 16);
        range(Shape.SPIRAL, 10, 16);
        range(Shape.BOTTLE, 12, 20);
        range(Shape.PALM_FROND, 7, 11);
        range(Shape.MUSHROOM_CAP, 12, 20);
        range(Shape.HOLLOW_ARCH, 12, 18);
        range(Shape.WEEPING, 7, 13);
        range(Shape.WEEPING_BLOSSOM, 8, 14);
        range(Shape.BUTTRESS, 16, 26);
        range(Shape.CRYSTAL_BRANCH, 12, 24);
        range(Shape.FUNGAL_CAP, 7, 13);
        range(Shape.PARASOL_TIERS, 18, 26);
        range(Shape.CORKSCREW, 14, 22);
        range(Shape.BULBOUS_CROWN, 8, 12);
        range(Shape.COLUMNAR, 6, 12);
        range(Shape.GNARLED_LEAN, 7, 11);
        range(Shape.LANTERN_STRANDS, 10, 16);
    }

    private static void range(Shape s, int lo, int hi) {
        MIN_H[s.ordinal()] = lo;
        MAX_H[s.ordinal()] = hi;
    }

    /** A resolved tree. Mutable and reusable so the per-column query allocates nothing. */
    public static final class Tree {
        public Species species = Species.NONE;
        public Shape shape;
        /** Trunk height in blocks, from the ground block up (the ground block is not counted). */
        public int height;
        /** Crown radius in blocks (0 = no crown), an upper bound of the horizontal footprint. */
        public int crownRadius;
        /** Trunk thickness: 1 for a normal trunk, 2 for a large one. */
        public int trunkRadius;
        public int cellX;
        public int cellZ;
        public int trunkX;
        public int trunkZ;
        /** Per-tree hash: the seed of the shape's own micro-variation. */
        public long hash;
        /** Trunk lean (horizontal offset applied by the top of the trunk), in blocks. */
        public int leanX;
        public int leanZ;

        public boolean present() {
            return species != Species.NONE && height > 0;
        }

        void clear() {
            species = Species.NONE;
            shape = null;
            height = 0;
            crownRadius = 0;
            trunkRadius = 0;
            cellX = 0;
            cellZ = 0;
            trunkX = 0;
            trunkZ = 0;
            hash = 0L;
            leanX = 0;
            leanZ = 0;
        }
    }

    private ForestFeatureModel() {}

    /** Shapes available to a species (never empty for a real species). */
    public static Shape[] shapesFor(Species species) {
        if (species == null) return new Shape[0];
        switch (species) {
            case OAKBROAD: return OAKBROAD_SHAPES;
            case BIRCH: return BIRCH_SHAPES;
            case SPRUCE: return SPRUCE_SHAPES;
            case JUNGLE: return JUNGLE_SHAPES;
            case ACACIA: return ACACIA_SHAPES;
            case DARK_OAK: return DARK_OAK_SHAPES;
            case CHERRY: return CHERRY_SHAPES;
            case MANGROVE: return MANGROVE_SHAPES;
            case CRIMSON: return CRIMSON_SHAPES;
            case WARPED: return WARPED_SHAPES;
            default: return new Shape[0];
        }
    }

    /** The 10 real species, in ordinal order. */
    public static Species[] species() {
        return SPECIES.clone();
    }

    /** Whether the species is a conifer-type (cold forest) species. */
    public static boolean isConifer(Species s) {
        return s == Species.SPRUCE || s == Species.BIRCH || s == Species.DARK_OAK;
    }

    /**
     * Resolve the tree (if any) whose trunk starts at exactly {@code (x, z)}.
     *
     * <p>Pure function of the lattice cell that contains the column: the same column always answers
     * the same tree, and a neighbouring column of the same cell answers "no tree" unless it IS the
     * trunk column.
     */
    public static Tree resolve(long seed, int x, int z, double temperature01, double humidity01,
                               double organic01, double density01, double slope01, Tree out) {
        out.clear();
        if (organic01 <= 0.0 || density01 <= 0.0) {
            return out;
        }
        // A tree needs soil, not a cliff face: 0.62 is roughly "steeper than 32 degrees".
        if (slope01 > 0.62) {
            return out;
        }
        int cx = Math.floorDiv(x, CELL);
        int cz = Math.floorDiv(z, CELL);
        resolveInCell(seed, cx, cz, temperature01, humidity01, organic01, density01, out);
        if (!out.present() || out.trunkX != x || out.trunkZ != z) {
            out.clear();
        }
        return out;
    }

    /**
     * Resolve the tree of one lattice cell, WHETHER OR NOT the query column is its trunk. This is
     * what lets every chunk render its own part of every overlapping tree (no clipped crowns).
     * The slope gate is NOT applied here - the caller applies it at the trunk column, the same
     * pure-domain rule {@link #resolve} uses.
     */
    public static Tree resolveInCell(long seed, int cellX, int cellZ, double temperature01,
                                     double humidity01, double organic01, double density01,
                                     Tree out) {
        out.clear();
        if (organic01 <= 0.0 || density01 <= 0.0) {
            return out;
        }
        long h = Seeds.derive(seed, NS, cellX, cellZ);
        // Acceptance: a dense world is a closed stand, a sparse one is a savanna. The floor keeps
        // even a thin forest legible.
        double accept = 0.26 + 0.50 * clamp01(density01) * (0.45 + 0.55 * clamp01(organic01));
        if (Seeds.fraction(h, 1L) > accept) {
            return out;
        }
        int tx = cellX * CELL + (int) (Seeds.fraction(h, 2L) * CELL);
        int tz = cellZ * CELL + (int) (Seeds.fraction(h, 3L) * CELL);
        out.hash = h;
        out.cellX = cellX;
        out.cellZ = cellZ;
        out.trunkX = tx;
        out.trunkZ = tz;

        Species sp = pickSpecies(seed, tx, tz, temperature01, humidity01, organic01, h);
        out.species = sp;
        Shape[] shapes = shapesFor(sp);
        int si = (int) (Seeds.fraction(h, 4L) * shapes.length);
        if (si >= shapes.length) si = shapes.length - 1;
        Shape shape = shapes[si];
        out.shape = shape;
        int lo = MIN_H[shape.ordinal()];
        int hi = MAX_H[shape.ordinal()];
        double size = Seeds.fraction(h, 5L);
        out.height = lo + (int) Math.round(size * (hi - lo));
        out.trunkRadius = (shape == Shape.GIANT_FIR || shape == Shape.BUTTRESS
                || shape == Shape.MUSHROOM_CAP || shape == Shape.HOLLOW_ARCH) ? 2 : 1;
        out.crownRadius = crownRadiusOf(shape);
        // Lean: palm fronds, gnarled trees and corkscrews use a horizontal lean.
        double lx = Seeds.fraction(h, 6L) * 2.0 - 1.0;
        double lz = Seeds.fraction(h, 7L) * 2.0 - 1.0;
        if (shape == Shape.PALM_FROND || shape == Shape.GNARLED_LEAN || shape == Shape.CORKSCREW
                || shape == Shape.UMBRELLA) {
            out.leanX = (int) Math.round(lx * 1.2);
            out.leanZ = (int) Math.round(lz * 1.2);
        } else if (shape == Shape.COLUMNAR || shape == Shape.SPIRE) {
            out.leanX = 0;
            out.leanZ = 0;
        } else if (Seeds.fraction(h, 8L) < 0.25) {
            out.leanX = (int) Math.round(lx);
            out.leanZ = (int) Math.round(lz);
        }
        return out;
    }

    private static int crownRadiusOf(Shape shape) {
        switch (shape) {
            case GIANT_FIR:
            case PARASOL_TIERS:
            case BUTTRESS:
            case CRYSTAL_BRANCH:
                return 6;
            case MUSHROOM_CAP:
            case FUNGAL_CAP:
            case HOLLOW_ARCH:
            case BOTTLE:
            case CORKSCREW:
            case SPIRAL:
            case CANDELABRA:
            case UMBRELLA:
            case FLAT_TOP:
            case PALM_FROND:
                return 5;
            case ROUNDED:
            case BULBOUS_CROWN:
            case WEEPING:
            case WEEPING_BLOSSOM:
            case TWIN_TRUNK:
            case TRIPLE_TRUNK:
            case GNARLED_LEAN:
            case LANTERN_STRANDS:
                return 4;
            default:
                return 3;
        }
    }

    /**
     * Species pick: climate narrows the pool (cold -> conifer group, warm+humid -> tropical group),
     * and a coarse region hash picks WHICH species dominates that area, so different areas show
     * different mixes. 30% of the trees take a second weighted draw, giving each region a mix
     * instead of a monoculture.
     */
    private static Species pickSpecies(long seed, int tx, int tz, double temperature01,
                                       double humidity01, double organic01, long treeHash) {
        double[] base = climateWeights(temperature01, humidity01, organic01);
        int rx = Math.floorDiv(tx, REGION);
        int rz = Math.floorDiv(tz, REGION);
        long rh = Seeds.derive(seed, NS_REGION, rx, rz);
        Species dominant = weighted(base, Seeds.fraction(rh, 1L));
        if (Seeds.fraction(treeHash, 9L) < 0.30) {
            return weighted(base, Seeds.fraction(rh, 2L));
        }
        return dominant;
    }

    private static double[] climateWeights(double temperature01, double humidity01,
                                           double organic01) {
        double temp = clamp01(temperature01);
        double hum = clamp01(humidity01);
        double org = clamp01(organic01);
        double cold = clamp01((0.40 - temp) / 0.06);
        double warm = clamp01((temp - 0.54) / 0.08);
        double humid = clamp01((hum - 0.45) / 0.35);
        double[] w = new double[SPECIES.length];
        int i = 0;
        // temperate base mix
        w[i++] = 1.0;                                                    // OAKBROAD
        w[i++] = 0.8 + 0.5 * cold + 0.2 * humid;                         // BIRCH
        w[i++] = 0.7 + 1.2 * cold - 0.5 * warm;                          // SPRUCE
        w[i++] = 0.45 + 0.6 * humid + 0.7 * warm * (0.4 + 0.6 * humid);  // JUNGLE
        w[i++] = 0.45 + 0.9 * warm - 0.3 * cold;                         // ACACIA
        w[i++] = 0.7 + 0.5 * cold + 0.2 * humid;                         // DARK_OAK
        w[i++] = 0.45 + 0.6 * humid + 0.3 * (1.0 - Math.abs(temp - 0.55) * 3.0); // CHERRY
        w[i++] = 0.35 + 0.9 * humid;                                     // MANGROVE
        w[i++] = 0.35 + 0.4 * humid + 0.25 * org;                        // CRIMSON
        w[i++] = 0.35 + 0.4 * humid + 0.25 * org;                        // WARPED
        for (int k = 0; k < w.length; k++) {
            if (w[k] < 0.12) w[k] = 0.12;
        }
        // Cold gate: a cold forest is a conifer stand (same contract as ACT-2, now spread over three
        // conifer-type species instead of one).
        if (cold > 0.0) {
            double[] cg = new double[w.length];
            cg[Species.SPRUCE.ordinal()] = 0.52;
            cg[Species.BIRCH.ordinal()] = 0.26;
            cg[Species.DARK_OAK.ordinal()] = 0.14;
            for (Species s : SPECIES) {
                if (!isConifer(s)) cg[s.ordinal()] = 0.08 / 7.0;
            }
            for (int k = 0; k < w.length; k++) w[k] = (1.0 - cold) * w[k] + cold * cg[k];
        }
        // Warm+hurid gate: tropical species lead the mix.
        if (warm > 0.0 && humid > 0.0) {
            double t = warm * humid;
            double[] tg = new double[w.length];
            tg[Species.JUNGLE.ordinal()] = 0.34;
            tg[Species.ACACIA.ordinal()] = 0.22;
            tg[Species.CRIMSON.ordinal()] = 0.14;
            tg[Species.WARPED.ordinal()] = 0.10;
            tg[Species.CHERRY.ordinal()] = 0.10;
            tg[Species.MANGROVE.ordinal()] = 0.10;
            for (Species s : SPECIES) {
                if (tg[s.ordinal()] == 0.0) tg[s.ordinal()] = 0.03;
            }
            for (int k = 0; k < w.length; k++) w[k] = (1.0 - t) * w[k] + t * tg[k];
        }
        return w;
    }

    private static Species weighted(double[] w, double f) {
        double total = 0.0;
        for (double v : w) total += v;
        double target = f * total;
        double acc = 0.0;
        for (int i = 0; i < w.length; i++) {
            acc += w[i];
            if (target < acc) return SPECIES[i];
        }
        return SPECIES[SPECIES.length - 1];
    }

    // ============================================================================================
    // SHAPE GENERATORS - the pure-domain block layout of one tree
    // ============================================================================================

    /**
     * Emit the block layout of {@code t} to {@code sink}, as offsets relative to the ground block
     * of the trunk column: (dx, dy, dz) with dy = 1 being the block directly above the ground.
     * Every emitted block is inside [-MAX_REACH, MAX_REACH] horizontally.
     */
    public static void emit(Tree t, Sink sink) {
        if (t == null || !t.present() || t.shape == null) return;
        long h = t.hash;
        int H = t.height;
        int lx = t.leanX;
        int lz = t.leanZ;
        switch (t.shape) {
            case ROUNDED: emitRounded(sink, h, H, lx, lz); break;
            case FLAT_TOP: emitFlatTop(sink, h, H, lx, lz); break;
            case UMBRELLA: emitUmbrella(sink, h, H, lx, lz); break;
            case SPIRE: emitSpire(sink, h, H); break;
            case TIERED_CONE: emitTieredCone(sink, h, H); break;
            case GIANT_FIR: emitGiantFir(sink, h, H); break;
            case CANDELABRA: emitCandelabra(sink, h, H); break;
            case TWIN_TRUNK: emitTwinTrunk(sink, h, H); break;
            case TRIPLE_TRUNK: emitTripleTrunk(sink, h, H); break;
            case SPIRAL: emitSpiral(sink, h, H); break;
            case BOTTLE: emitBottle(sink, h, H); break;
            case PALM_FROND: emitPalmFrond(sink, h, H, lx, lz); break;
            case MUSHROOM_CAP: emitMushroomCap(sink, h, H); break;
            case HOLLOW_ARCH: emitHollowArch(sink, h, H); break;
            case WEEPING: emitWeeping(sink, h, H, lx, lz, false); break;
            case WEEPING_BLOSSOM: emitWeeping(sink, h, H, lx, lz, true); break;
            case BUTTRESS: emitButtress(sink, h, H); break;
            case CRYSTAL_BRANCH: emitCrystalBranch(sink, h, H); break;
            case FUNGAL_CAP: emitFungalCap(sink, h, H); break;
            case PARASOL_TIERS: emitParasolTiers(sink, h, H); break;
            case CORKSCREW: emitCorkscrew(sink, h, H, lx, lz); break;
            case BULBOUS_CROWN: emitBulbousCrown(sink, h, H, lx, lz); break;
            case COLUMNAR: emitColumnar(sink, h, H); break;
            case GNARLED_LEAN: emitGnarledLean(sink, h, H, lx, lz); break;
            case LANTERN_STRANDS: emitLanternStrands(sink, h, H); break;
            default: break;
        }
    }

    private static double rnd(long h, long salt) {
        return Seeds.fraction(h, salt);
    }

    private static int irnd(long h, long salt, int lo, int hi) {
        int span = hi - lo + 1;
        int v = (int) (Seeds.fraction(h, salt) * span);
        if (v >= span) v = span - 1;
        return lo + v;
    }

    private static int clampI(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static void put(Sink s, int x, int y, int z, Kind k) {
        if (y < 1) return;
        s.put(x, y, z, k);
    }

    private static void line(Sink s, double x0, double y0, double z0, double x1, double y1,
                             double z1, Kind k) {
        int steps = (int) Math.ceil(Math.max(Math.abs(x1 - x0),
                Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0))));
        if (steps < 1) steps = 1;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            put(s, (int) Math.round(x0 + (x1 - x0) * t), (int) Math.round(y0 + (y1 - y0) * t),
                    (int) Math.round(z0 + (z1 - z0) * t), k);
        }
    }

    /** Trunk column from y0..y1 at offset (ox, oz), thickness 1 or 2 (plus-shape), optional lean. */
    private static void trunkAt(Sink s, int ox, int oz, int y0, int y1, int radius, int leanX,
                                int leanZ, Kind k) {
        int len = Math.max(1, y1 - y0);
        for (int y = y0; y <= y1; y++) {
            double t = (double) (y - y0) / len;
            int cx = ox + (int) Math.round(leanX * t);
            int cz = oz + (int) Math.round(leanZ * t);
            put(s, cx, y, cz, k);
            if (radius >= 2) {
                put(s, cx + 1, y, cz, k);
                put(s, cx - 1, y, cz, k);
                put(s, cx, y, cz + 1, k);
                put(s, cx, y, cz - 1, k);
            }
        }
    }

    private static void disc(Sink s, int cx, int y, int cz, double r, Kind k) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                if (dx * dx + dz * dz <= r * r + 0.35) put(s, cx + dx, y, cz + dz, k);
            }
        }
    }

    private static void blob(Sink s, int cx, int cy, int cz, double rx, double ry, double rz,
                             Kind k) {
        int ix = (int) Math.ceil(rx);
        int iy = (int) Math.ceil(ry);
        int iz = (int) Math.ceil(rz);
        for (int dy = -iy; dy <= iy; dy++) {
            for (int dx = -ix; dx <= ix; dx++) {
                for (int dz = -iz; dz <= iz; dz++) {
                    double d = (dx * dx) / (rx * rx) + (dy * dy) / (ry * ry)
                            + (dz * dz) / (rz * rz);
                    if (d <= 1.0) put(s, cx + dx, cy + dy, cz + dz, k);
                }
            }
        }
    }

    // 1. ROUNDED - straight trunk under a wide rounded crown.
    private static void emitRounded(Sink s, long h, int H, int lx, int lz) {
        trunkAt(s, 0, 0, 1, H, 1, lx, lz, Kind.LOG);
        double r = 2.4 + rnd(h, 20L);
        blob(s, lx, H - 1, lz, r, r * 0.8 + 0.6, r, Kind.LEAVES);
        blob(s, lx + irnd(h, 21L, -1, 1), H + 1, lz + irnd(h, 22L, -1, 1), r * 0.65, 1.1,
                r * 0.65, Kind.LEAVES);
    }

    // 2. FLAT_TOP - wide flat pad on a straight trunk with two supporting limbs.
    private static void emitFlatTop(Sink s, long h, int H, int lx, int lz) {
        trunkAt(s, 0, 0, 1, H, 1, lx, lz, Kind.LOG);
        double r = 3.2 + 0.9 * rnd(h, 20L);
        disc(s, lx, H, lz, r, Kind.LEAVES);
        disc(s, lx, H - 1, lz, r - 0.9, Kind.LEAVES);
        disc(s, lx, H + 1, lz, r - 1.7, Kind.LEAVES);
        line(s, lx, H - 2, lz, lx + 2, H - 0.5, lz + irnd(h, 23L, -1, 1), Kind.LOG);
        line(s, lx, H - 2, lz, lx - 2, H - 0.5, lz + irnd(h, 24L, -1, 1), Kind.LOG);
    }

    // 3. UMBRELLA - leaning trunk, branches, flat-topped umbrella canopy.
    private static void emitUmbrella(Sink s, long h, int H, int lx, int lz) {
        trunkAt(s, 0, 0, 1, H, 1, lx, lz, Kind.LOG);
        double r = 4.2 + 0.8 * rnd(h, 20L);
        disc(s, lx, H, lz, r, Kind.LEAVES);
        disc(s, lx, H - 1, lz, r - 1.4, Kind.LEAVES);
        disc(s, lx, H + 1, lz, r - 1.6, Kind.LEAVES);
        if (lx != 0 || lz != 0) {
            line(s, 0, H - 3, 0, lx, H - 1, lz, Kind.LOG);
        }
        line(s, lx, H - 2, lz, lx + 2, H - 1, lz, Kind.LOG);
        line(s, lx, H - 2, lz, lx - 2, H - 1, lz, Kind.LOG);
    }

    // 4. SPIRE - tall narrow cypress cone with a bare lower trunk.
    private static void emitSpire(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        int y0 = (int) Math.ceil(H * 0.38);
        for (int y = y0; y <= H + 1; y++) {
            double t = (double) (y - y0) / Math.max(1.0, H + 1 - y0);
            double rr = 2.9 * (1.0 - t) + 0.3;
            disc(s, 0, y, 0, rr, Kind.LEAVES);
        }
    }

    // 5. TIERED_CONE - layered conifer whorls with air between the tiers.
    private static void emitTieredCone(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        int y0 = (int) Math.ceil(H * 0.32);
        int tiers = 4;
        double step = (H + 1.0 - y0) / tiers;
        for (int k = 0; k < tiers; k++) {
            int yy = (int) Math.round(y0 + k * step);
            double rr = 3.6 * (1.0 - (double) k / tiers) + 0.6;
            disc(s, 0, yy, 0, rr, Kind.LEAVES);
            disc(s, 0, yy - 1, 0, rr * 0.72, Kind.LEAVES);
        }
        put(s, 0, H + 1, 0, Kind.LEAVES);
    }

    // 6. GIANT_FIR - 22..32 tall, 2x2-thick trunk, wide whorls with gaps.
    private static void emitGiantFir(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 2, 0, 0, Kind.LOG);
        int y0 = (int) Math.ceil(H * 0.32);
        int whorls = 7;
        for (int k = 0; k < whorls; k++) {
            int yy = (int) Math.round(y0 + k * (H - y0) / (double) whorls);
            double rr = 6.0 * (1.0 - (double) k / whorls) + 0.8;
            int ri = (int) Math.ceil(rr);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    double d2 = dx * dx + dz * dz;
                    if (d2 > rr * rr + 0.3) continue;
                    // ragged whorl: a few holes so light passes through the giant
                    if (d2 > 2.0 && Seeds.fraction(h ^ (dx * 0x9E3779B97F4A7C15L ^ dz * 0x632BE59BD9B4E019L
                            ^ yy), 31L) < 0.14) continue;
                    put(s, dx, yy, dz, Kind.LEAVES);
                    if (d2 <= (rr * 0.72) * (rr * 0.72)) put(s, dx, yy - 1, dz, Kind.LEAVES);
                }
            }
        }
        disc(s, 0, H + 1, 0, 1.4, Kind.LEAVES);
        put(s, 0, H + 2, 0, Kind.LEAVES);
    }

    // 7. CANDELABRA - trunk splits into 3-4 upward-angled arms, each with a leaf tuft.
    private static void emitCandelabra(Sink s, long h, int H) {
        int splitY = Math.max(2, (int) Math.round(H * 0.55));
        trunkAt(s, 0, 0, 1, splitY, 1, 0, 0, Kind.LOG);
        int arms = irnd(h, 20L, 3, 4);
        for (int a = 0; a < arms; a++) {
            double ang = 2.0 * Math.PI * a / arms + (rnd(h, 21L) - 0.5) * 0.5;
            double reach = 2.6 + 0.9 * rnd(h, 22L + a);
            int ex = clampI((int) Math.round(Math.cos(ang) * reach), -4, 4);
            int ez = clampI((int) Math.round(Math.sin(ang) * reach), -4, 4);
            if (ex == 0 && ez == 0) ex = 2;
            int ey = H + irnd(h, 30L + a, -1, 1);
            line(s, 0, splitY, 0, ex, ey, ez, Kind.LOG);
            blob(s, ex, ey + 1, ez, 1.9, 1.3, 1.9, Kind.LEAVES);
        }
    }

    // 8. TWIN_TRUNK - two diverging trunks merging into one shared crown.
    private static void emitTwinTrunk(Sink s, long h, int H) {
        int sep = irnd(h, 20L, 1, 2);
        trunkAt(s, -sep, 0, 1, H, 1, -2, 0, Kind.LOG);
        trunkAt(s, sep, 0, 1, H - 1, 1, 2, 0, Kind.LOG);
        blob(s, 0, H, 0, 3.2, 2.2, 2.8, Kind.LEAVES);
        blob(s, -(sep + 2), H + 1, 0, 2.0, 1.6, 2.0, Kind.LEAVES);
        blob(s, sep + 2, H, 1, 2.0, 1.6, 2.0, Kind.LEAVES);
        line(s, -sep, H - 2, 0, 0, H - 1, 0, Kind.LOG);
        line(s, sep, H - 3, 0, 0, H - 1, 0, Kind.LOG);
    }

    // 9. TRIPLE_TRUNK - three trunks splaying from one base, three crown tufts.
    private static void emitTripleTrunk(Sink s, long h, int H) {
        int sep = irnd(h, 20L, 1, 2);
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        trunkAt(s, -sep, 0, 1, H - 1, 1, -2, 0, Kind.LOG);
        trunkAt(s, sep, 0, 1, H - 2, 1, 2, 0, Kind.LOG);
        blob(s, 0, H, 0, 2.6, 2.0, 2.6, Kind.LEAVES);
        blob(s, -(sep + 2), H, 0, 2.0, 1.6, 2.0, Kind.LEAVES);
        blob(s, sep + 2, H - 1, 0, 2.0, 1.6, 2.0, Kind.LEAVES);
        line(s, 0, H - 2, 0, -sep, H - 1, 0, Kind.LOG);
        line(s, 0, H - 3, 0, sep, H - 2, 0, Kind.LOG);
    }

    // 10. SPIRAL - helix trunk winding around the axis, crown at the top.
    private static void emitSpiral(Sink s, long h, int H) {
        double px = 0, pz = 0;
        for (int y = 1; y <= H; y++) {
            double ang = y * 0.62 + rnd(h, 20L) * 2.0;
            double ox = 1.45 * Math.cos(ang);
            double oz = 1.45 * Math.sin(ang);
            line(s, px, y, pz, ox, y, oz, Kind.LOG);
            px = ox;
            pz = oz;
            if (y > H * 0.62 && (y % 3) == 0) {
                blob(s, (int) Math.round(ox), y + 1, (int) Math.round(oz), 1.8, 1.2, 1.8,
                        Kind.LEAVES);
            }
        }
        int tx = (int) Math.round(px);
        int tz = (int) Math.round(pz);
        blob(s, tx, H + 1, tz, 2.6, 1.8, 2.6, Kind.LEAVES);
    }

    // 11. BOTTLE - trunk swollen into a bottle shape mid-height, tufted crown.
    private static void emitBottle(Sink s, long h, int H) {
        int lo = Math.max(2, (int) Math.round(H * 0.28));
        int hi = (int) Math.round(H * 0.62);
        for (int y = 1; y <= H; y++) {
            int rad = (y >= lo && y <= hi) ? 2 : 1;
            trunkAt(s, 0, 0, y, y, rad, 0, 0, Kind.LOG);
            if (y >= lo && y <= hi && y % 2 == 0) {
                put(s, 2, y, 1, Kind.LOG);
                put(s, -2, y, 1, Kind.LOG);
                put(s, 1, y, 2, Kind.LOG);
                put(s, 1, y, -2, Kind.LOG);
            }
            // re-center the swelling around (0,0): the plus trunk already does that
            if (y >= lo && y <= hi) {
                put(s, 0, y, 0, Kind.LOG);
            }
        }
        blob(s, 0, H + 1, 0, 2.9, 2.0, 2.9, Kind.LEAVES);
        disc(s, 0, H, 0, 2.0, Kind.LEAVES);
    }

    // 12. PALM_FROND - curved leaning trunk with 6-7 drooping fronds.
    private static void emitPalmFrond(Sink s, long h, int H, int lx, int lz) {
        int ex = clampI(lx * 2, -3, 3);
        int ez = clampI(lz * 2, -3, 3);
        line(s, 0, 1, 0, ex * 0.35, H * 0.55, ez * 0.35, Kind.LOG);
        line(s, ex * 0.35, H * 0.55, ez * 0.35, ex, H, ez, Kind.LOG);
        disc(s, 0, 1, 0, 1.2, Kind.LOG);
        int fronds = irnd(h, 20L, 6, 7);
        for (int f = 0; f < fronds; f++) {
            double ang = 2.0 * Math.PI * f / fronds + 0.35 * (rnd(h, 21L) - 0.5);
            double len = 4.0 + 0.8 * rnd(h, 22L + f);
            int steps = (int) Math.round(len);
            for (int i = 1; i <= steps; i++) {
                double t = (double) i / steps;
                int fx = clampI((int) Math.round(ex + Math.cos(ang) * len * t), -8, 8);
                int fz = clampI((int) Math.round(ez + Math.sin(ang) * len * t), -8, 8);
                int fy = H + (int) Math.round(1.6 * Math.sin(t * Math.PI))
                        - (int) Math.round(2.2 * t);
                put(s, fx, fy, fz, Kind.LEAVES);
                if ((i & 1) == 1) put(s, fx, fy - 1, fz, Kind.LEAVES);
            }
        }
        put(s, ex, H + 1, ez, Kind.LEAVES);
    }

    // 13. MUSHROOM_CAP - thick trunk with a domed cap and an accent gill ring.
    private static void emitMushroomCap(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 2, 0, 0, Kind.LOG);
        disc(s, 0, H, 0, 4.8, Kind.LEAVES);
        disc(s, 0, H + 1, 0, 3.6, Kind.LEAVES);
        disc(s, 0, H + 2, 0, 2.0, Kind.LEAVES);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 >= 17.0 && d2 <= 25.0
                        && rnd(h ^ (dx * 31L + dz * 17L), 41L) < 0.55) {
                    put(s, dx, H - 1, dz, Kind.ACCENT);
                }
            }
        }
    }

    // 14. HOLLOW_ARCH - two legs joined by a leaf-topped arch, hollow passage below.
    private static void emitHollowArch(Sink s, long h, int H) {
        int span = 4;
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        trunkAt(s, span, 0, 1, H - 2, 1, 0, 0, Kind.LOG);
        line(s, 0, H, 0, 2, H + 2, 0, Kind.LOG);
        line(s, 2, H + 2, 0, span, H - 2, 0, Kind.LOG);
        blob(s, 2, H + 3, 0, 2.4, 1.6, 2.4, Kind.LEAVES);
        blob(s, 0, H + 1, 0, 1.9, 1.3, 1.9, Kind.LEAVES);
        blob(s, span, H - 1, 0, 1.9, 1.3, 1.9, Kind.LEAVES);
    }

    // 15/16. WEEPING / WEEPING_BLOSSOM - dome with hanging strands (blossom variant uses accents).
    private static void emitWeeping(Sink s, long h, int H, int lx, int lz, boolean blossom) {
        trunkAt(s, 0, 0, 1, H, 1, lx, lz, Kind.LOG);
        blob(s, lx, H, lz, 3.1, 1.9, 3.1, Kind.LEAVES);
        Kind strand = blossom ? Kind.ACCENT : Kind.LEAVES;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 < 5 || d2 > 11) continue;
                long hv = h ^ (dx * 0x51EDL + dz * 0x9E37L);
                double chance = blossom ? 0.5 : 0.72;
                if (rnd(hv, 51L) > chance) continue;
                int len = blossom ? irnd(hv, 52L, 1, 4) : irnd(hv, 52L, 2, 5);
                for (int k = 1; k <= len; k++) {
                    put(s, lx + dx, H - 1 - k, lz + dz, k == len && blossom ? Kind.ACCENT : strand);
                }
                if (!blossom) put(s, lx + dx, H - 1, lz + dz, Kind.LEAVES);
            }
        }
    }

    // 17. BUTTRESS - giant 2-thick trunk with splayed buttress roots and a broad crown.
    private static void emitButtress(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 2, 0, 0, Kind.LOG);
        int roots = 8;
        for (int d = 0; d < roots; d++) {
            double ang = 2.0 * Math.PI * d / roots + (rnd(h, 20L) - 0.5) * 0.4;
            if (rnd(h, 21L + d) > 0.88) continue;
            double cs = Math.cos(ang);
            double sn = Math.sin(ang);
            double reach = 3.2 + 0.8 * rnd(h, 30L + d);
            line(s, Math.round(cs), 2, Math.round(sn),
                    Math.round(cs * reach), 1, Math.round(sn * reach), Kind.LOG);
            line(s, Math.round(cs * 1.5), 3, Math.round(sn * 1.5),
                    Math.round(cs * 2.6), 2, Math.round(sn * 2.6), Kind.LOG);
        }
        blob(s, 0, H, 0, 4.6, 2.6, 4.6, Kind.LEAVES);
        blob(s, 2, H - 2, 1, 2.6, 1.8, 2.6, Kind.LEAVES);
        blob(s, -2, H - 2, -1, 2.6, 1.8, 2.6, Kind.LEAVES);
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                if (dx * dx + dz * dz >= 10 && rnd(h ^ (dx * 7L + dz * 13L), 61L) < 0.35) {
                    put(s, dx, H - 3, dz, Kind.LEAVES);
                    put(s, dx, H - 4, dz, Kind.LEAVES);
                }
            }
        }
    }

    // 18. CRYSTAL_BRANCH - angular shard-tree: steep straight arms ending in glowing tips.
    private static void emitCrystalBranch(Sink s, long h, int H) {
        int stem = Math.max(3, (int) Math.round(H * 0.42));
        trunkAt(s, 0, 0, 1, stem, 1, 0, 0, Kind.LOG);
        int branches = irnd(h, 20L, 4, 6);
        for (int b = 0; b < branches; b++) {
            double ang = 2.0 * Math.PI * b / branches + (rnd(h, 21L) - 0.5) * 0.6;
            double reach = 2.6 + 1.5 * rnd(h, 22L + b);
            int ex = clampI((int) Math.round(Math.cos(ang) * reach), -4, 4);
            int ez = clampI((int) Math.round(Math.sin(ang) * reach), -4, 4);
            if (ex == 0 && ez == 0) ex = 3;
            int sy = clampI(stem - irnd(h, 30L + b, 0, 4), 2, H);
            int ey = clampI(H + irnd(h, 40L + b, -2, 2), stem + 2, H + 2);
            line(s, 0, sy, 0, ex, ey, ez, Kind.LOG);
            // crystalline leaf shards at the tip
            put(s, ex, ey + 1, ez, b % 2 == 0 ? Kind.ACCENT : Kind.LEAVES);
            put(s, ex, ey, ez, Kind.LEAVES);
            if (ex != 0) put(s, ex - Integer.signum(ex), ey + 1, ez, Kind.LEAVES);
            if (ez != 0) put(s, ex, ey + 1, ez - Integer.signum(ez), Kind.LEAVES);
            int mx = ex / 2;
            int mz = ez / 2;
            int my = (sy + ey) / 2;
            put(s, mx, my + 1, mz, Kind.LEAVES);
        }
        put(s, 0, stem + 1, 0, Kind.LEAVES);
    }

    // 19. FUNGAL_CAP - wide flat toadstool disc with an accent rim.
    private static void emitFungalCap(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        disc(s, 0, H, 0, 4.4, Kind.LEAVES);
        disc(s, 0, H + 1, 0, 2.8, Kind.LEAVES);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 >= 14.0 && d2 <= 22.0
                        && rnd(h ^ (dx * 29L + dz * 11L), 71L) < 0.5) {
                    put(s, dx, H - 1, dz, Kind.ACCENT);
                }
            }
        }
    }

    // 20. PARASOL_TIERS - tall jungle giant with 4 widely spaced umbrella storeys.
    private static void emitParasolTiers(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        for (int k = 0; k < 4; k++) {
            int yy = (int) Math.round(H * (0.52 + 0.16 * k));
            if (yy > H + 1) yy = H + 1;
            double rr = 4.6 - 0.9 * k;
            disc(s, 0, yy, 0, rr, Kind.LEAVES);
            disc(s, 0, yy - 1, 0, rr * 0.6, Kind.LEAVES);
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 >= (rr - 0.9) * (rr - 0.9) && d2 <= (rr + 0.4) * (rr + 0.4)
                            && rnd(h ^ (dx * 13L + dz * 23L + yy), 81L) < 0.22) {
                        int len = 1 + irnd(h ^ (dx * 13L + dz * 23L), 82L, 0, 2);
                        for (int j = 1; j <= len; j++) put(s, dx, yy - 1 - j, dz, Kind.LEAVES);
                    }
                }
            }
        }
        blob(s, 0, H + 2, 0, 2.2, 1.4, 2.2, Kind.LEAVES);
    }

    // 21. CORKSCREW - tightly wound corkscrew trunk with leaf puffs on the upper turns.
    private static void emitCorkscrew(Sink s, long h, int H, int lx, int lz) {
        double px = 0;
        double pz = 0;
        for (int y = 1; y <= H; y++) {
            double ang = y * 0.72;
            double ox = 1.7 * Math.cos(ang);
            double oz = 1.7 * Math.sin(ang);
            line(s, px, y - 1 < 1 ? 1 : y - 1, pz, ox, y, oz, Kind.LOG);
            px = ox;
            pz = oz;
            if (y > H * 0.68 && y % 4 == 0) {
                blob(s, (int) Math.round(ox), y + 1, (int) Math.round(oz), 1.9, 1.3, 1.9,
                        Kind.LEAVES);
            }
        }
        blob(s, (int) Math.round(px), H + 1, (int) Math.round(pz), 2.5, 1.8, 2.5, Kind.LEAVES);
    }

    // 22. BULBOUS_CROWN - straight trunk carrying a large teardrop balloon of leaves.
    private static void emitBulbousCrown(Sink s, long h, int H, int lx, int lz) {
        trunkAt(s, 0, 0, 1, H, 1, lx, lz, Kind.LOG);
        blob(s, lx, H + 1, lz, 3.4, 4.0, 3.4, Kind.LEAVES);
        blob(s, lx, H - 1, lz, 2.4, 2.0, 2.4, Kind.LEAVES);
        blob(s, lx, H + 5, lz, 1.3, 1.3, 1.3, Kind.LEAVES);
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                put(s, lx + dx, H, lz + dz, Kind.ACCENT);
            }
        }
    }

    // 23. COLUMNAR - poplar/cypress: leaves sheathing the trunk in a tall narrow column.
    private static void emitColumnar(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        int y0 = Math.max(2, (int) Math.ceil(H * 0.25));
        for (int y = y0; y <= H + 1; y++) {
            double t = (double) (y - y0) / Math.max(1.0, H + 1 - y0);
            double rr = 1.15 + 1.75 * Math.sin(Math.min(1.0, t * 1.1) * Math.PI * 0.8);
            int ri = (int) Math.ceil(rr);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 == 0 || d2 > rr * rr + 0.3) continue;
                    put(s, dx, y, dz, Kind.LEAVES);
                }
            }
        }
        put(s, 0, H + 2, 0, Kind.LEAVES);
    }

    // 24. GNARLED_LEAN - strongly leaning kinked trunk with asymmetric leaf clumps.
    private static void emitGnarledLean(Sink s, long h, int H, int lx, int lz) {
        int ex = clampI(lx * 2, -4, 4);
        int ez = clampI(lz * 2, -4, 4);
        if (ex == 0) ex = 2;
        int midX = ex / 2 + irnd(h, 20L, -1, 1);
        int midZ = ez / 2 + irnd(h, 21L, -1, 1);
        int midY = Math.max(2, H / 2);
        line(s, 0, 1, 0, midX, midY, midZ, Kind.LOG);
        line(s, midX, midY, midZ, ex, H, ez, Kind.LOG);
        blob(s, ex, H, ez, 2.6, 1.9, 2.6, Kind.LEAVES);
        blob(s, midX, midY + 1, midZ, 2.0, 1.5, 2.0, Kind.LEAVES);
        int bx = clampI(ex + irnd(h, 22L, -3, 3), -5, 5);
        int bz = clampI(ez + irnd(h, 23L, -3, 3), -5, 5);
        line(s, midX, midY, midZ, bx, H - 1, bz, Kind.LOG);
        blob(s, bx, H - 1, bz, 1.8, 1.3, 1.8, Kind.LEAVES);
    }

    // 25. LANTERN_STRANDS - crown with glowing lanterns hung on short leaf strands.
    private static void emitLanternStrands(Sink s, long h, int H) {
        trunkAt(s, 0, 0, 1, H, 1, 0, 0, Kind.LOG);
        blob(s, 0, H, 0, 2.5, 1.8, 2.5, Kind.LEAVES);
        int strands = irnd(h, 20L, 4, 6);
        for (int k = 0; k < strands; k++) {
            double ang = 2.0 * Math.PI * k / strands + (rnd(h, 21L) - 0.5) * 0.5;
            int ex = clampI((int) Math.round(Math.cos(ang) * 2.8), -3, 3);
            int ez = clampI((int) Math.round(Math.sin(ang) * 2.8), -3, 3);
            put(s, ex, H - 1, ez, Kind.LEAVES);
            put(s, ex, H - 2, ez, Kind.LEAVES);
            put(s, ex, H - 3 - irnd(h, 30L + k, 0, 2), ez, Kind.ACCENT);
        }
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }
}
