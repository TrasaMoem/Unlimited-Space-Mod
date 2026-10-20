package com.modscreating.unlimitedspace.core.worldgen.vegetation;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * ACT-2 - the FOREST canopy model: WHICH tree grows at a column, how tall it is and how wide its
 * crown is.
 *
 * <h2>Why this class exists</h2>
 * The reported defect was "a Forest world with no vegetation at all". Two independent causes:
 * <ol>
 *   <li>the material identity could not tell a forest from a dead moon (fixed at
 *       {@code PlanetSurface.SOLID_FOREST});</li>
 *   <li>the ONLY vegetation the generator could place was a SINGLE FLOWER - {@code
 *       VegetationSelector.ecologyPlant} returns one block id (poppy / blue orchid / dead bush) and
 *       {@code PlanetFeaturePlacer.applyVegetation} writes exactly that one block. There was no
 *       trunk, no crown and no tree of any kind anywhere in the pipeline.</li>
 * </ol>
 *
 * <p>This is the decision layer of the tree stage, kept in the pure domain so it can be measured
 * without a Minecraft classpath: a deterministic function of {@code (seed, x, z, climate)} that
 * answers "is there a tree here, what species, how tall, how wide". The block writing stays in
 * {@code PlanetFeaturePlacer}.
 *
 * <h2>Determinism and allocation</h2>
 * The tree positions come from a JITTERED LATTICE, not a per-column roll: a lattice guarantees a
 * minimum spacing (a forest is a stand, not a scatter) and makes the density a property of the
 * cell size instead of a probability that has to be tuned. No allocation on the query path - the
 * result is written into a caller-owned {@link Tree} instance.
 */
public final class ForestFeatureModel {

    private static final String NS = "us.vegetation.tree";

    /**
     * Tree lattice cell, in blocks. One candidate tree per cell, jittered inside it.
     *
     * <p>6 blocks with a ~62% acceptance gives roughly one tree per 58 blocks² (≈3.4 per chunk),
     * and crowns of radius 2-3 therefore touch: that is what makes a FOREST read as a closed
     * canopy from 100 blocks up instead of as scattered shrubs.
     */
    public static final int CELL = 6;
    /** Jitter as a fraction of the cell, so the stand never reads as an orchard grid. */
    private static final double JITTER = 0.36;

    /** Species of a tree. NONE means "no tree at this column". */
    public enum Species {
        /** Broadleaf: a straight trunk under a wide, rounded crown. */
        DECIDUOUS,
        /** Conifer: a narrow trunk under a tall cone. */
        CONIFER,
        NONE
    }

    /** A resolved tree. Mutable and reusable so the per-column query allocates nothing. */
    public static final class Tree {
        public Species species = Species.NONE;
        /** Trunk height in blocks, from the ground block up (the ground block is not counted). */
        public int height;
        /** Crown radius in blocks (0 = no crown). */
        public int crownRadius;
        /** Trunk radius: 1 for a normal trunk, 2 for a large one. */
        public int trunkRadius;

        public boolean present() {
            return species != Species.NONE && height > 0;
        }

        void clear() {
            species = Species.NONE;
            height = 0;
            crownRadius = 0;
            trunkRadius = 0;
        }
    }

    private ForestFeatureModel() {}

    /**
     * Resolve the tree (if any) whose trunk stands at exactly {@code (x, z)}.
     *
     * <p>The query is a pure function of the lattice cell that contains the column, so the same
     * column always answers the same tree and a neighbouring column of the same cell answers
     * "no tree" unless it IS the trunk column. That is what keeps the trunk single-column.
     *
     * @param temperature01 normalized surface temperature (0.5 ≈ 288 K)
     * @param humidity01    normalized surface humidity
     * @param organic01     organic potential of the world, in [0,1]
     * @param density01     the planet's vegetation density, in [0,1]
     * @param slope01       local slope, in [0,1] - a cliff carries no tree
     * @param out           caller-owned result holder
     * @return {@code out}, always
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
        long h = Seeds.derive(seed, NS, cx, cz);

        // Acceptance: a dense world is a closed stand, a sparse one is a savanna. The floor keeps
        // even a thin forest legible (the user's acceptance is "trees visible in the frame").
        double accept = 0.30 + 0.55 * clamp01(density01) * (0.45 + 0.55 * clamp01(organic01));
        if (Seeds.fraction(h, 1L) > accept) {
            return out;
        }
        int tx = cx * CELL + (int) (Seeds.fraction(h, 2L) * CELL);
        int tz = cz * CELL + (int) (Seeds.fraction(h, 3L) * CELL);
        if (tx != x || tz != z) {
            return out;   // not the trunk column of this cell's tree
        }

        double pick = Seeds.fraction(h, 4L);
        // Species from the world's own thermal window: cold -> conifer, temperate -> mixed,
        // warm -> broadleaf. This is the same "climate modulates, geology decides" split the
        // rest of worldgen uses; a forest is still a forest at either end.
        boolean cold = temperature01 < 0.40;
        boolean warm = temperature01 > 0.55;
        double coniferShare = cold ? 0.90 : (warm ? 0.20 : 0.50);
        out.species = pick < coniferShare ? Species.CONIFER : Species.DECIDUOUS;

        double size = Seeds.fraction(h, 5L);
        if (out.species == Species.CONIFER) {
            out.height = 8 + (int) Math.round(size * 8.0);      // 8..16
            out.crownRadius = 1 + (int) Math.round(size * 1.6); // 1..3
        } else {
            out.height = 5 + (int) Math.round(size * 6.0);      // 5..11
            out.crownRadius = 2 + (int) Math.round(size * 1.8); // 2..4
        }
        // A humid world grows the occasional emergent: one tree in ~16 is large.
        if (Seeds.fraction(h, 6L) < 0.06 * (0.5 + humidity01)) {
            out.height += 3;
            out.crownRadius += 1;
            out.trunkRadius = 2;
        } else {
            out.trunkRadius = 1;
        }
        return out;
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }
}
