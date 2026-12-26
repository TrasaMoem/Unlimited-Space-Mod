package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

/**
 * WG PASS C (R2 BARREN) — THE cracked hardpan plate field.
 *
 * <p>The dominant landform of a Barren world is a tessellation of cracked polygonal plates of
 * hardened baked sand/clay (dried mud-flat / permafrost-polygon hardpan). Geometry is a cheap
 * deterministic hash Voronoi with a 3x3 neighbourhood lookup:
 * <ul>
 *   <li>lattice cells of {@link #CELL} blocks with jittered sites give plates typically 12-40
 *       blocks across;</li>
 *   <li>each plate is a flat top at an integer offset in [-1, +2], so neighbouring plates differ
 *       by 1-3 blocks;</li>
 *   <li>the Voronoi bisector zone ({@code d2 - d1 < 2*halfWidth}) is a narrow CRACK, 1 block wide
 *       (sometimes 2), carved 2-4 blocks deep;</li>
 *   <li>just inside a plate's border the surface lifts by up to ~0.85 block — an upturned rim.</li>
 * </ul>
 *
 * <p>The SAME packed sample is read by the terrain composer ({@link #relief(long, int, int)}) and
 * by the material layer (plate cell hash → plate material; crack → dark crack-bottom block), so
 * the dark crack lines in the surface blocks sit exactly on the troughs in the height field.
 *
 * <p>Pure domain, allocation-free. Namespace hashes are precomputed.
 */
public final class BarrenPlateField {

    /** Voronoi lattice spacing, in blocks (cells come out ~12-40 blocks across). */
    public static final int CELL = 32;
    private static final double JITTER_MIN = 0.18;
    private static final double JITTER_SPAN = 0.64;

    private static final long NS_SITE = Seeds.hash("us.barren.plate.site");

    private BarrenPlateField() {}

    public static long seedOf(PlanetCharacter character) {
        if (character == null || character.profile() == null) return 0L;
        return seedOf(character.profile());
    }

    public static long seedOf(PlanetPhysicalProfile p) {
        if (p == null) return 0L;
        return Double.doubleToLongBits(p.temperature() + 1.0)
                ^ Double.doubleToLongBits(p.humidity() + 3.0)
                ^ Double.doubleToLongBits(p.waterAbundance() + 7.0)
                ^ Double.doubleToLongBits(p.tectonicActivity() + 11.0)
                ^ Double.doubleToLongBits(p.erosion() + 13.0);
    }

    /*
     * Packed sample layout (positive long):
     *   bit 0       crack flag
     *   bits 1-2    crack depth minus 2 (0..2 => 2..4 blocks)
     *   bit 3       crack bottom variant (0 = deepslate, 1 = astral basalt)
     *   bits 4-35   32-bit cell hash (plate material pick, stable per plate)
     *   bits 36-37  plate top offset index (-1..+2)
     *   bits 38-45  rim lift quantised to 1/64 block (0..0.85)
     */
    public static long sample(long seed, int x, int z) {
        long s = seed ^ 0xBA22E47A7EL;
        double wx = x + 9.0 * (GlobalTerrainFields.value01d(s + 0x11L, x, z, 1.0 / 64.0, 5) - 0.5)
                + 2.5 * (GlobalTerrainFields.value01d(s + 0x12L, x, z, 1.0 / 21.0, 6) - 0.5);
        double wz = z + 9.0 * (GlobalTerrainFields.value01d(s + 0x13L, x, z, 1.0 / 64.0, 7) - 0.5)
                + 2.5 * (GlobalTerrainFields.value01d(s + 0x14L, x, z, 1.0 / 21.0, 8) - 0.5);
        int cx0 = (int) Math.floor(wx / CELL);
        int cz0 = (int) Math.floor(wz / CELL);
        double d1 = Double.MAX_VALUE;
        double d2 = Double.MAX_VALUE;
        long h1 = 0L;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive2(s, NS_SITE, cx, cz);
                double sx = (cx + JITTER_MIN + JITTER_SPAN * Seeds.fraction(h, 1L)) * CELL;
                double sz = (cz + JITTER_MIN + JITTER_SPAN * Seeds.fraction(h, 2L)) * CELL;
                double ex = wx - sx;
                double ez = wz - sz;
                double d = Math.sqrt(ex * ex + ez * ez);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    h1 = h;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
        double edge = d2 - d1;                       // ~2 * distance to the plate border, in blocks
        double halfWidth = 0.34 + 0.32 * Seeds.fraction(h1, 4L);   // crack half width 0.34..0.66
        int topIndex = (int) Math.round(3.0 * Seeds.fraction(h1, 2L));   // 0..3 => offset -1..+2
        long cellHash = (h1 ^ (h1 >>> 32)) & 0xFFFFFFFFL;
        long packed = (cellHash << 4) | ((long) topIndex << 36);
        if (edge < 2.0 * halfWidth) {
            int depthMinus2 = (int) (2.999 * Seeds.fraction(h1, 5L));
            if (depthMinus2 > 2) depthMinus2 = 2;
            int variant = Seeds.fraction(h1, 6L) < 0.45 ? 1 : 0;
            return packed | 1L | ((long) depthMinus2 << 1) | ((long) variant << 3);
        }
        // Upturned rim: a smooth lift over ~1.4 blocks inside the plate border.
        double rimSpan = 2.8;                        // edge units (2 * blocks)
        double t = 1.0 - (edge - 2.0 * halfWidth) / rimSpan;
        double rim = t > 0.0 ? 0.85 * t * t : 0.0;
        int rimQ = (int) Math.round(rim * 64.0);
        if (rimQ > 63) rimQ = 63;                    // clamp to 6 bits (0..0.98)
        return packed | ((long) rimQ << 38);
    }

    public static boolean isCrack(long packed) {
        return (packed & 1L) != 0L;
    }

    /** Crack depth in blocks (2..4); 0 on a plate. */
    public static int crackDepth(long packed) {
        if (!isCrack(packed)) return 0;
        return 2 + (int) ((packed >>> 1) & 3L);
    }

    /** True when the crack bottom is astral basalt, false for deepslate. */
    public static boolean crackAstral(long packed) {
        return ((packed >>> 3) & 1L) != 0L;
    }

    /** Stable 32-bit hash of the nearest plate cell. */
    public static int cellHash(long packed) {
        return (int) ((packed >>> 4) & 0xFFFFFFFFL);
    }

    public static int topOffset(long packed) {
        return (int) ((packed >>> 36) & 3L) - 1;
    }

    public static double rimLift(long packed) {
        return ((packed >>> 38) & 63L) / 64.0;
    }

    /** Additive plate relief in blocks (flat tops + rims - crack troughs). */
    public static double relief(long seed, int x, int z) {
        long p = sample(seed, x, z);
        if (isCrack(p)) {
            return topOffset(p) - crackDepth(p);
        }
        return topOffset(p) + rimLift(p);
    }
}
