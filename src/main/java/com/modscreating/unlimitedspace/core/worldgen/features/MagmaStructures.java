package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * WG PASS E - STRUCTURED MAGMA (pure domain).
 *
 * <h2>Why this exists</h2>
 * Magma used to be sprinkled as independent hash dots: 4% of every column inside a volcano's
 * base disc ("flank cracks"), 10% of the crater wall ("crater cracks") and 35% of every pillow
 * field block. In game that read as orange specks scattered over the whole dark world, and it
 * is not what a cooled lava surface looks like.
 *
 * <p>Magma is a COHERENT structural element. This class is the single authority for every
 * surface magma structure the volcanic feature stage places, so the generator and the audit
 * (V13) evaluate the very same predicates:
 *
 * <ul>
 *   <li><b>Crack networks</b> on cooled lava fields: 3..5 wiggly 1-block cracks (10..30 blocks
 *       long) crossing inside a 12..24 block patch, on a {@link #CRACK_CELL} lattice.</li>
 *   <li><b>Radiating hot-crack veins</b> around fumarole vents and hornitos: 3..5 one-block
 *       veins, 5..18 blocks long, leaving the vent and following the terrain (the placer lays
 *       them on the solid surface).</li>
 *   <li><b>Crater shore ring</b> - a wavy cooled crust band around the crater lava lake edge.</li>
 *   <li><b>Radial crater cracks</b> - 6..10 one-block cracks running up the inner crater wall
 *       from the lake shore.</li>
 *   <li><b>Lava-sea shoreline crust</b> - a continuous 1..2 block cooled rim on the first land
 *       column above the magma sea.</li>
 *   <li><b>Lake crust rafts</b> - 1..3 cooled crust plates (5..20 blocks) floating on a lava
 *       lake surface (placed by the basin pass on columns at least 2 deep).</li>
 * </ul>
 *
 * <p>Everything here is deterministic and pure: no Minecraft types, no world access.
 */
public final class MagmaStructures {

    /** Lattice cell of a cooled-lava-field crack network, in blocks. */
    public static final int CRACK_CELL = 128;
    /** Chance that a crack-network cell holds a cooled lava field. */
    public static final double CRACK_CHANCE = 0.40;
    /** Smallest crack-network patch radius, in blocks. */
    public static final double CRACK_MIN_RADIUS = 12.0;
    /** Largest crack-network patch radius, in blocks. */
    public static final double CRACK_MAX_RADIUS = 24.0;

    /** Half-width of a 1-block crack/vein line, in blocks. */
    private static final double LINE_HALF_WIDTH = 0.58;

    private MagmaStructures() {}

    // ------------------------------------------------------------------ crack networks

    /** True when the crack-network cell (cellX, cellZ) holds a cooled lava field (audit). */
    public static boolean crackFieldPresent(long featureSeed, int cellX, int cellZ) {
        long h = Seeds.derive(featureSeed, "us.magma.crackfield", cellX, cellZ);
        return Seeds.fraction(h, 0) < CRACK_CHANCE;
    }

    /**
     * True when (x, z) is on a crack network of a cooled lava field. A field is a disc of radius
     * 12..24 holding 3..5 straight-ish wiggly cracks crossing each other; each crack is one block
     * wide and clipped to the disc, so the network is a connected polygonal web, never a dot.
     */
    public static boolean crackFieldAt(long featureSeed, int x, int z) {
        int cx0 = Math.floorDiv(x, CRACK_CELL);
        int cz0 = Math.floorDiv(z, CRACK_CELL);
        double px = x + 0.5;
        double pz = z + 0.5;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(featureSeed, "us.magma.crackfield", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= CRACK_CHANCE) continue;
                double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.5) * CRACK_CELL;
                double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.5) * CRACK_CELL;
                double radius = CRACK_MIN_RADIUS
                        + (CRACK_MAX_RADIUS - CRACK_MIN_RADIUS) * Seeds.fraction(h, 3);
                double ddx = px - cx;
                double ddz = pz - cz;
                if (ddx * ddx + ddz * ddz > radius * radius) continue;
                int lines = 3 + (int) (Seeds.fraction(h, 4) * 3.0);
                for (int l = 0; l < lines; l++) {
                    long lh = Seeds.derive(h, "line", l);
                    double ang = Seeds.fraction(lh, 0) * Math.PI;
                    double dirX = Math.cos(ang);
                    double dirZ = Math.sin(ang);
                    double off = (Seeds.fraction(lh, 1) - 0.5) * radius * 1.1;
                    double ox = cx - dirZ * off;
                    double oz = cz + dirX * off;
                    double along = (px - ox) * dirX + (pz - oz) * dirZ;
                    if (Math.abs(along) > radius) continue;
                    double across = -(px - ox) * dirZ + (pz - oz) * dirX;
                    double wig = Math.sin(along * 0.42 + l * 2.1) * 1.1;
                    if (Math.abs(across - wig) <= LINE_HALF_WIDTH) return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ vent veins

    /**
     * True when (x, z) is on a radiating hot-crack vein of a fumarole vent or a hornito. Veins
     * start at the vent's edge and run outward 5..18 blocks, one block wide, gently wiggling.
     */
    public static boolean ventVeinAt(long featureSeed, int x, int z) {
        return ventVeinAt(VolcanicLandforms.nearestFumaroleVent(featureSeed, x, z), featureSeed, x,
                z);
    }

    /** {@link #ventVeinAt(long, int, int)} with the nearest fumarole vent already resolved. */
    public static boolean ventVeinAt(VolcanicLandforms.FumaroleVent v, long featureSeed, int x,
                                     int z) {
        if (v != null) {
            int count = 3 + (int) (Seeds.fraction(v.hash(), 40) * 3.0);
            if (veinHit(v.hash(), v.x(), v.z(), v.radius() * 0.75, count, 6.0, 18.0, x, z)) {
                return true;
            }
        }
        VolcanicLandforms.Hornito h = VolcanicLandforms.nearestHornito(featureSeed, x, z, 18.0);
        if (h.present()
                && veinHit(h.seed(), h.centerX(), h.centerZ(), h.radius() * 0.9, 3, 5.0, 12.0,
                        x, z)) {
            return true;
        }
        return false;
    }

    private static boolean veinHit(long seed, double cx, double cz, double startR, int count,
                                   double minLen, double maxLen, int x, int z) {
        double px = x + 0.5 - cx;
        double pz = z + 0.5 - cz;
        double d2 = px * px + pz * pz;
        double reach = startR + maxLen + 1.0;
        if (d2 > reach * reach) return false;
        if (d2 < (startR - 1.5) * (startR - 1.5)) return false;
        for (int k = 0; k < count; k++) {
            long vh = Seeds.derive(seed, "us.magma.vein", k);
            double ang = Seeds.fraction(vh, 0) * Math.PI * 2.0;
            double len = minLen + (maxLen - minLen) * Seeds.fraction(vh, 1);
            double dirX = Math.cos(ang);
            double dirZ = Math.sin(ang);
            double along = px * dirX + pz * dirZ;
            if (along < startR * 0.5 || along > startR + len) continue;
            double across = -px * dirZ + pz * dirX;
            double wig = Math.sin(along * 0.6 + k * 1.9) * 0.9;
            if (Math.abs(across - wig) <= LINE_HALF_WIDTH) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ crater shore + cracks

    /**
     * Wavy cooled-crust ring at the crater lava lake shore: a band 2..5 blocks wide around
     * {@code lakeFrac} (the crater-lake radius as a fraction of the crater radius).
     */
    public static boolean craterShoreRing(long edificeHash, double dc, double angle,
                                          double lakeFrac) {
        double wav = 0.045 * Math.sin(angle * 7.0 + Seeds.fraction(edificeHash, 31) * 6.2832)
                + 0.022 * Math.sin(angle * 13.0 + Seeds.fraction(edificeHash, 32) * 6.2832);
        double d = dc - (lakeFrac + wav);
        return d >= -0.035 && d <= 0.065;
    }

    /**
     * Radial hot cracks on the inner crater wall above the lake shore: 6..10 one-block cracks
     * climbing from the shore toward the rim, each 0.10..0.24 of the crater radius long.
     */
    public static boolean craterCrack(long edificeHash, double dc, double angle,
                                      double craterRadius, double lakeFrac) {
        double from = lakeFrac + 0.04;
        if (dc < from || dc > 0.995) return false;
        int cracks = 6 + (int) (Seeds.fraction(edificeHash, 33) * 5.0);
        double phase = Seeds.fraction(edificeHash, 34) * Math.PI * 2.0;
        double wobble = 0.06 * Math.sin(dc * 26.0 + phase);
        for (int k = 0; k < cracks; k++) {
            long kh = Seeds.derive(edificeHash, "us.magma.cratercrack", k);
            double a = (k + Seeds.fraction(kh, 0)) / cracks * Math.PI * 2.0 + phase;
            double da = Math.atan2(Math.sin(angle - a - wobble), Math.cos(angle - a - wobble));
            double across = Math.abs(da) * dc * craterRadius;
            double len = 0.10 + 0.14 * Seeds.fraction(kh, 1);
            if (dc - from <= len && across <= 0.6) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ lava-sea shoreline

    /**
     * Cooled crust rim of the magma sea: the first land column above the lava surface
     * ({@code h == sea + 1}) that actually TOUCHES the sea (a 4-neighbour at or below the lava
     * level) is crust, and 45% of the next ring ({@code h == sea + 2}) next to the sea makes the
     * rim ragged instead of a ruler line.
     *
     * <p>The neighbour test is essential: the volcanic plain is flat and height-quantised, so a
     * pure height contour {@code h == sea + 1} can cover an entire terrace hundreds of blocks
     * away from the sea (measured: 21% of a 384x384 window on system_0005). A shoreline crust
     * must be a shoreline.
     */
    public static boolean seaShoreCrust(java.util.function.IntBinaryOperator height,
                                        long featureSeed, int sea, int x, int z) {
        int h = height.applyAsInt(x, z);
        if (h != sea + 1 && h != sea + 2) return false;
        boolean touches = height.applyAsInt(x + 1, z) <= sea
                || height.applyAsInt(x - 1, z) <= sea
                || height.applyAsInt(x, z + 1) <= sea
                || height.applyAsInt(x, z - 1) <= sea;
        if (!touches) return false;
        if (h == sea + 1) return true;
        long hash = Seeds.derive(featureSeed, "us.magma.seashore", x, z);
        return Seeds.fraction(hash, 0) < 0.45;
    }

    // ------------------------------------------------------------------ lake crust rafts

    /**
     * Cooled crust raft on a lava lake surface: 1..3 irregular plates of radius 1.3..2.6 (5..20
     * blocks) floating inside the pool. The caller places them only on columns at least 2 deep,
     * so a raft never replaces the shore ring and always sits on lava.
     */
    public static boolean lakeRaft(long poolSeed, double poolRadius, int dx, int dz) {
        int rafts = 1 + (int) (Seeds.fraction(poolSeed, 60) * 2.6);
        double px = dx + 0.5;
        double pz = dz + 0.5;
        for (int k = 0; k < rafts; k++) {
            long rh = Seeds.derive(poolSeed, "us.magma.raft", k);
            double ang = Seeds.fraction(rh, 0) * Math.PI * 2.0;
            double rad = poolRadius * (0.12 + 0.50 * Seeds.fraction(rh, 1));
            double rcx = Math.cos(ang) * rad;
            double rcz = Math.sin(ang) * rad;
            double rr = 1.3 + 1.3 * Seeds.fraction(rh, 2);
            double ddx = px - rcx;
            double ddz = pz - rcz;
            double dist = Math.hypot(ddx, ddz);
            double edge = rr * (0.85 + 0.22 * Math.sin(Math.atan2(ddz, ddx) * 3.0 + k * 1.7));
            if (dist <= edge) return true;
        }
        return false;
    }
}
