package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * R2 - VOLCANIC LANDFORMS: the deterministic placement authority for every volcanic form a
 * volcanic world carries besides the plain magma sea. Pure domain (no Minecraft types), so the
 * chunk generator, the terrain composer and the headless audit read the SAME functions and can
 * never disagree about where a form is.
 *
 * <h2>The distinct forms (all deterministic functions of the world feature seed)</h2>
 * <ol>
 *   <li><b>Stratovolcano</b> - terrain edifice (ElevationField, 220..340 blocks wide, 40..120
 *       tall) with a summit crater; the crater holds an open lava lake fed by a magma conduit
 *       (the block pass in PlanetFeaturePlacer reads {@code ElevationField.volcanicEdificeAt}).</li>
 *   <li><b>Shield volcano</b> - broad low edifice variant (about 1.2x wider, 0.65x the height,
 *       shallow summit caldera) drawn per edifice cell; its caldera is flooded by the same lake
 *       pass, which makes it the caldera + lava lake form.</li>
 *   <li><b>Cinder cone</b> - small scoria cone field with a summit crater ({@link #cinderConeField}).</li>
 *   <li><b>Maar / tuff ring</b> - low wide explosion crater: a tuff ring rim around a shallow
 *       lava-floored basin ({@link #maarAt}).</li>
 *   <li><b>Lava tube / skylight</b> - a roofed trench with glowing lava at the bottom and open
 *       skylights ({@link #tubeAt}).</li>
 *   <li><b>Fissure vent</b> - an oriented lava crack 40..140 blocks long ({@link #fissureAt}).</li>
 *   <li><b>Fumarole field</b> - a cluster of 3..6 sulfur vents around one cell centre
 *       ({@link #fumaroleDistance}).</li>
 *   <li><b>Hot spring terrace</b> - concentric travertine/sulfur terraces with a thermal pool
 *       ({@link #springAt}).</li>
 *   <li><b>Ash ripple plain</b> - wind-aligned ash ripples, a sub-block relief field
 *       ({@link #ashRippleField}).</li>
 *   <li><b>Basalt column field</b> - a cluster of 1..4 block tall basalt columns
 *       ({@link #columnFieldAt}, {@link #basaltColumnHeight}).</li>
 *   <li><b>Obsidian dome / plug</b> - a steep glassy dome with a magma throat ({@link #domeAt}).</li>
 *   <li><b>Lava delta / pillow field</b> - basalt + magma pillows on low ground near the magma
 *       sea ({@link #pillowFieldAt}).</li>
 *   <li><b>Crater chain</b> - a line of 3..5 small explosion craters ({@link #chainAt}).</li>
 *   <li><b>Hornito</b> - a spatter mound with an open lava throat at the top ({@link #hornitoAt}).</li>
 * </ol>
 */
public final class VolcanicLandforms {

    /** Fissure lattice cell in blocks (192 -> 27 cells/km2). */
    public static final int FISSURE_CELL = 192;
    /** Fraction of fissure cells that host a crack. */
    public static final double FISSURE_CHANCE = 0.30;

    /** Fumarole FIELD lattice cell in blocks. */
    public static final int FUMAROLE_CELL = 320;
    /** Fraction of fumarole cells that host a field. */
    public static final double FUMAROLE_CHANCE = 0.30;
    /** Minimum / maximum vents in one fumarole field. */
    public static final int FUMAROLE_FIELD_MIN = 3;
    public static final int FUMAROLE_FIELD_MAX = 6;

    /** Cinder-cone lattice cell in blocks (not a multiple of the 160-block audit grid). */
    public static final int CINDER_CELL = 176;
    /** Fraction of cinder-cone cells that host a cone. */
    public static final double CINDER_CHANCE = 0.22;

    /** Maar / tuff ring lattice. */
    public static final int MAAR_CELL = 256;
    public static final double MAAR_CHANCE = 0.22;

    /** Lava tube lattice. */
    public static final int TUBE_CELL = 256;
    public static final double TUBE_CHANCE = 0.26;

    /** Hot spring terrace lattice. */
    public static final int SPRING_CELL = 320;
    public static final double SPRING_CHANCE = 0.20;

    /** Basalt column field lattice. */
    public static final int COLUMN_CELL = 192;
    public static final double COLUMN_CHANCE = 0.32;

    /** Obsidian dome lattice. */
    public static final int DOME_CELL = 384;
    public static final double DOME_CHANCE = 0.24;

    /** Pillow lava field lattice. */
    public static final int PILLOW_CELL = 320;
    public static final double PILLOW_CHANCE = 0.24;

    /** Crater chain lattice. */
    public static final int CHAIN_CELL = 384;
    public static final double CHAIN_CHANCE = 0.20;

    /** Hornito lattice. */
    public static final int HORNITO_CELL = 192;
    public static final double HORNITO_CHANCE = 0.18;

    private VolcanicLandforms() {}

    // ------------------------------------------------------------------ fissures

    /** One fissure site of a cell. */
    public record Fissure(boolean present, long seed, double centerX, double centerZ,
                          double dirX, double dirZ, double halfLength, double halfWidth) {
        static Fissure none() {
            return new Fissure(false, 0L, 0, 0, 1, 0, 0, 0);
        }
    }

    /** The fissure of a cell (world-aligned; deterministic). */
    public static Fissure fissureAt(long seed, int cellX, int cellZ) {
        long h = Seeds.derive(seed, "us.volcanic.fissure", cellX, cellZ);
        if (Seeds.fraction(h, 0) >= FISSURE_CHANCE) return Fissure.none();
        double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.6) * FISSURE_CELL;
        double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.6) * FISSURE_CELL;
        double angle = Seeds.fraction(h, 3) * Math.PI;
        double halfLength = 20.0 + 50.0 * Seeds.fraction(h, 4);
        double halfWidth = 1.0 + 1.0 * Seeds.fraction(h, 5);
        return new Fissure(true, h, cx, cz, Math.cos(angle), Math.sin(angle),
                halfLength, halfWidth);
    }

    /** Fissure intensity at (x, z): 0 outside, 1 on the centreline, linear falloff to the wall. */
    public static double fissureMask(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, FISSURE_CELL);
        int cz0 = Math.floorDiv(z, FISSURE_CELL);
        double best = 0.0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Fissure f = fissureAt(seed, cx0 + dx, cz0 + dz);
                if (!f.present()) continue;
                double px = x - f.centerX();
                double pz = z - f.centerZ();
                double along = px * f.dirX() + pz * f.dirZ();
                if (Math.abs(along) > f.halfLength()) continue;
                double across = -px * f.dirZ() + pz * f.dirX();
                // Taper toward the tips so the crack is a lens, not a ruler cut.
                double taper = 1.0 - Math.pow(Math.abs(along) / f.halfLength(), 2.0);
                double w = Math.max(0.9, f.halfWidth() * taper);
                double m = 1.0 - Math.abs(across) / w;
                if (m > best) best = m;
            }
        }
        return best;
    }

    /** True when the column is in the open (lava-carrying) core of a fissure. */
    public static boolean fissureCore(long seed, int x, int z) {
        return fissureMask(seed, x, z) >= 0.45;
    }

    /**
     * WG PASS E: true when (x, z) carries a lava SOURCE of a fissure river. Sources sit on the
     * centreline ({@code |across| <= 0.6}) and are spaced 3..5 blocks along the crack, so the
     * carved fissure trough between them fills with flowing lava instead of static source blocks.
     */
    public static boolean fissureLavaSource(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, FISSURE_CELL);
        int cz0 = Math.floorDiv(z, FISSURE_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Fissure f = fissureAt(seed, cx0 + dx, cz0 + dz);
                if (!f.present()) continue;
                double px = x + 0.5 - f.centerX();
                double pz = z + 0.5 - f.centerZ();
                double along = px * f.dirX() + pz * f.dirZ();
                if (Math.abs(along) > f.halfLength()) continue;
                double across = -px * f.dirZ() + pz * f.dirX();
                double taper = 1.0 - Math.pow(Math.abs(along) / f.halfLength(), 2.0);
                double w = Math.max(0.9, f.halfWidth() * taper);
                double m = 1.0 - Math.abs(across) / w;
                if (m < 0.45) continue;
                if (Math.abs(across) > 0.6) continue;
                int spacing = 3 + (int) (Seeds.fraction(f.seed(), 6) * 3.0);
                double offset = Seeds.fraction(f.seed(), 7) * spacing;
                return Math.floorMod((long) Math.floor(along - offset), spacing) == 0;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ fumarole fields

    /** One fumarole site (kept for API compatibility with the single-vent probe). */
    public record Fumarole(boolean present, long seed, int centerX, int centerZ, double radius) {
        static Fumarole none() {
            return new Fumarole(false, 0L, 0, 0, 0);
        }
    }

    /**
     * A fumarole FIELD of a cell: 3..6 vents scattered inside a 10..22 block cluster. The vents
     * are not a separate lattice - they are derived from the field's own hash so a field is one
     * coherent place (the reference shows clusters, not evenly spaced vents).
     */
    private static long fumaroleFieldSeed(long seed, int cellX, int cellZ) {
        return Seeds.derive(seed, "us.volcanic.fumarole.field", cellX, cellZ);
    }

    private static boolean fumaroleFieldPresent(long fieldHash) {
        return Seeds.fraction(fieldHash, 0) < FUMAROLE_CHANCE;
    }

    /** The field centre of a cell (world coordinates). */
    private static int[] fumaroleFieldCentre(long fieldHash, int cellX, int cellZ) {
        int half = FUMAROLE_CELL / 2 - 26;
        int cx = cellX * FUMAROLE_CELL + FUMAROLE_CELL / 2
                + (int) Math.round(Seeds.rangeDouble(fieldHash, 1, -half, half));
        int cz = cellZ * FUMAROLE_CELL + FUMAROLE_CELL / 2
                + (int) Math.round(Seeds.rangeDouble(fieldHash, 2, -half, half));
        return new int[]{cx, cz};
    }

    /** One fumarole vent of a field (world coordinates), as the veins/magma stage sees it. */
    public record FumaroleVent(double x, double z, double radius, long hash, double distance) {}

    /**
     * The nearest vent of the 3x3 fumarole-field neighbourhood, regardless of its radius (the
     * magma vein stage needs vents a dozen blocks away), or null when no field is nearby.
     */
    public static FumaroleVent nearestFumaroleVent(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, FUMAROLE_CELL);
        int cz0 = Math.floorDiv(z, FUMAROLE_CELL);
        FumaroleVent best = null;
        double bestD = Double.MAX_VALUE;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                long fh = fumaroleFieldSeed(seed, cx0 + dx, cz0 + dz);
                if (!fumaroleFieldPresent(fh)) continue;
                int[] c = fumaroleFieldCentre(fh, cx0 + dx, cz0 + dz);
                int vents = FUMAROLE_FIELD_MIN + (int) (Seeds.fraction(fh, 3)
                        * (FUMAROLE_FIELD_MAX - FUMAROLE_FIELD_MIN + 1));
                if (vents > FUMAROLE_FIELD_MAX) vents = FUMAROLE_FIELD_MAX;
                double spread = 8.0 + 12.0 * Seeds.fraction(fh, 4);
                for (int v = 0; v < vents; v++) {
                    long vh = Seeds.derive(fh, "vent", v);
                    double ang = Seeds.fraction(vh, 0) * Math.PI * 2.0;
                    double rr = spread * Math.sqrt(Seeds.fraction(vh, 1));
                    double vx = c[0] + Math.cos(ang) * rr;
                    double vz = c[1] + Math.sin(ang) * rr;
                    double radius = 1.6 + 1.6 * Seeds.fraction(vh, 2);
                    double d = Math.hypot(x - vx, z - vz);
                    if (d < bestD) {
                        bestD = d;
                        best = new FumaroleVent(vx, vz, radius, vh, d);
                    }
                }
            }
        }
        return best;
    }

    /** Radial distance (blocks) to the nearest vent of the nearest field, or -1 when none. */
    public static double fumaroleDistance(long seed, int x, int z) {
        FumaroleVent v = nearestFumaroleVent(seed, x, z);
        return v != null && v.distance() <= v.radius() ? v.distance() : -1.0;
    }

    /** True when (x, z) is a fumarole field centre's vent crust (diagnostics). */
    public static boolean inFumaroleField(long seed, int x, int z) {
        return fumaroleDistance(seed, x, z) >= 0.0;
    }

    /** Number of vents in the fumarole field of cell (cellX, cellZ), 0 when absent (audit). */
    public static int fumaroleFieldVents(long seed, int cellX, int cellZ) {
        long fh = fumaroleFieldSeed(seed, cellX, cellZ);
        if (!fumaroleFieldPresent(fh)) return 0;
        int vents = FUMAROLE_FIELD_MIN + (int) (Seeds.fraction(fh, 3)
                * (FUMAROLE_FIELD_MAX - FUMAROLE_FIELD_MIN + 1));
        return Math.min(vents, FUMAROLE_FIELD_MAX);
    }

    // ------------------------------------------------------------------ cinder cones

    /**
     * Cinder-cone relief in BLOCKS at (x, z). Small scoria cones (4..11 blocks tall, 10..24
     * blocks in radius) with a summit crater; gated to the volcanic surface by its only caller.
     */
    public static double cinderConeField(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, CINDER_CELL);
        int cz0 = Math.floorDiv(z, CINDER_CELL);
        double total = 0.0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.cinder", cx, cz);
                if (Seeds.fraction(h, 0) >= CINDER_CHANCE) continue;
                double ox = (cx + 0.15 + 0.70 * Seeds.fraction(h, 1)) * CINDER_CELL;
                double oz = (cz + 0.15 + 0.70 * Seeds.fraction(h, 2)) * CINDER_CELL;
                double radius = 10.0 + 14.0 * Seeds.fraction(h, 3);
                double d = Math.hypot(x - ox, z - oz) / radius;
                if (d >= 1.0) continue;
                double height = 4.0 + 7.0 * Seeds.fraction(h, 4);
                double cone = height * Math.pow(1.0 - d, 1.5);
                // Summit crater: the centre dips below the rim ring, so the form reads as a cone
                // with a vent rather than a smooth pimple.
                double crater = 0.65 * height * smoothstep01((0.34 - d) / 0.34);
                total += cone - crater;
            }
        }
        return total;
    }

    /** Cinder-cone site hit at (x, z): returns the cone radius fraction or -1 outside. */
    public static double cinderConeDistance(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, CINDER_CELL);
        int cz0 = Math.floorDiv(z, CINDER_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.cinder", cx, cz);
                if (Seeds.fraction(h, 0) >= CINDER_CHANCE) continue;
                double ox = (cx + 0.15 + 0.70 * Seeds.fraction(h, 1)) * CINDER_CELL;
                double oz = (cz + 0.15 + 0.70 * Seeds.fraction(h, 2)) * CINDER_CELL;
                double radius = 10.0 + 14.0 * Seeds.fraction(h, 3);
                double d = Math.hypot(x - ox, z - oz) / radius;
                if (d < 0.22) return d;
            }
        }
        return -1.0;
    }

    // ------------------------------------------------------------------ maar / tuff ring

    /** One maar / tuff ring of a cell. */
    public record Maar(boolean present, long seed, int centerX, int centerZ, double radius,
                       double rimHeight, int lavaDepth) {
        static Maar none() {
            return new Maar(false, 0L, 0, 0, 0, 0, 0);
        }
    }

    /** The maar of a cell, or none. Deterministic. */
    public static Maar maarAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, MAAR_CELL);
        int cz0 = Math.floorDiv(z, MAAR_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.maar", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= MAAR_CHANCE) continue;
                int cx = cellX * MAAR_CELL + MAAR_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 1, -0.32, 0.32) * MAAR_CELL);
                int cz = cellZ * MAAR_CELL + MAAR_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 2, -0.32, 0.32) * MAAR_CELL);
                double radius = 13.0 + 17.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius * 1.14) continue;
                double rim = 2.0 + 3.0 * Seeds.fraction(h, 4);
                int lava = 1 + (int) (2.0 * Seeds.fraction(h, 5));
                return new Maar(true, h, cx, cz, radius, rim, lava);
            }
        }
        return Maar.none();
    }

    // ------------------------------------------------------------------ lava tube / skylight

    /** One lava tube segment of a cell. */
    public record Tube(boolean present, long seed, double centerX, double centerZ,
                       double dirX, double dirZ, double halfLength, double halfWidth) {
        static Tube none() {
            return new Tube(false, 0L, 0, 0, 1, 0, 0, 0);
        }
    }

    /** The tube of a cell (deterministic). */
    public static Tube tubeAt(long seed, int cellX, int cellZ) {
        long h = Seeds.derive(seed, "us.volcanic.tube", cellX, cellZ);
        if (Seeds.fraction(h, 0) >= TUBE_CHANCE) return Tube.none();
        double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.55) * TUBE_CELL;
        double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.55) * TUBE_CELL;
        double angle = Seeds.fraction(h, 3) * Math.PI;
        double halfLength = 16.0 + 20.0 * Seeds.fraction(h, 4);
        double halfWidth = 2.2 + 1.4 * Seeds.fraction(h, 5);
        return new Tube(true, h, cx, cz, Math.cos(angle), Math.sin(angle), halfLength, halfWidth);
    }

    /** Tube cross-section at (x, z): 0 outside, >0 inside (1 = centreline). */
    public static double tubeMask(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, TUBE_CELL);
        int cz0 = Math.floorDiv(z, TUBE_CELL);
        double best = 0.0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Tube t = tubeAt(seed, cx0 + dx, cz0 + dz);
                if (!t.present()) continue;
                double px = x - t.centerX();
                double pz = z - t.centerZ();
                double along = px * t.dirX() + pz * t.dirZ();
                if (Math.abs(along) > t.halfLength()) continue;
                double across = -px * t.dirZ() + pz * t.dirX();
                double w = Math.max(1.2, t.halfWidth() * (1.0 - 0.35 * Math.abs(along) / t.halfLength()));
                double m = 1.0 - Math.abs(across) / w;
                if (m > best) best = m;
            }
        }
        return best;
    }

    /**
     * Skylight pattern: along the tube a roof hole opens every ~14 blocks on a hash roll; the
     * hole is a 2-3 block gap over the lava channel. True when the roof is open at (x, z).
     */
    public static boolean tubeSkylight(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, TUBE_CELL);
        int cz0 = Math.floorDiv(z, TUBE_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Tube t = tubeAt(seed, cx0 + dx, cz0 + dz);
                if (!t.present()) continue;
                double px = x - t.centerX();
                double pz = z - t.centerZ();
                double along = px * t.dirX() + pz * t.dirZ();
                if (Math.abs(along) > t.halfLength()) continue;
                double across = -px * t.dirZ() + pz * t.dirX();
                if (Math.abs(across) > t.halfWidth() * 0.62) continue;
                long h = Seeds.derive(seed, "us.volcanic.tube.sky", dx + cx0, dz + cz0,
                        (long) Math.floor(along / 7.0));
                return Seeds.fraction(h, 0) < 0.26;
            }
        }
        return false;
    }

    /**
     * WG PASS E: true when (x, z) carries a lava SOURCE of a lava tube. Sources sit on the tube
     * centreline every 4 blocks along the tube; the roofed tunnel between them fills by flow.
     */
    public static boolean tubeLavaSource(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, TUBE_CELL);
        int cz0 = Math.floorDiv(z, TUBE_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Tube t = tubeAt(seed, cx0 + dx, cz0 + dz);
                if (!t.present()) continue;
                double px = x + 0.5 - t.centerX();
                double pz = z + 0.5 - t.centerZ();
                double along = px * t.dirX() + pz * t.dirZ();
                if (Math.abs(along) > t.halfLength()) continue;
                double across = -px * t.dirZ() + pz * t.dirX();
                double w = Math.max(1.2, t.halfWidth()
                        * (1.0 - 0.35 * Math.abs(along) / t.halfLength()));
                if (Math.abs(across) > w * 0.55 || Math.abs(across) > 0.6) continue;
                double offset = Seeds.fraction(t.seed(), 6) * 4.0;
                return Math.floorMod((long) Math.floor(along - offset), 4) == 0;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ hot spring terraces

    /** One hot spring terrace site of a cell. */
    public record Spring(boolean present, long seed, int centerX, int centerZ, double radius,
                         int terraces) {
        static Spring none() {
            return new Spring(false, 0L, 0, 0, 0, 0);
        }
    }

    /** The hot spring of a cell, or none. Deterministic. */
    public static Spring springAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, SPRING_CELL);
        int cz0 = Math.floorDiv(z, SPRING_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.spring", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= SPRING_CHANCE) continue;
                int cx = cellX * SPRING_CELL + SPRING_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 1, -0.33, 0.33) * SPRING_CELL);
                int cz = cellZ * SPRING_CELL + SPRING_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 2, -0.33, 0.33) * SPRING_CELL);
                double radius = 6.0 + 5.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius) continue;
                int terraces = 2 + (int) (1.99 * Seeds.fraction(h, 4));
                return new Spring(true, h, cx, cz, radius, terraces);
            }
        }
        return Spring.none();
    }

    // ------------------------------------------------------------------ ash ripple plain

    /**
     * Wind-aligned ash ripples in BLOCKS (0..~0.9). A pure micro-relief field: the volcanic plain
     * between cones is an ash sheet, and the wind carves low parallel ripples into it. Never tall
     * enough to register as a peak (sub-block amplitude) - it only breaks the flat bench.
     */
    public static double ashRippleField(long seed, int x, int z) {
        long h = Seeds.derive(seed, "us.volcanic.ripple");
        double angle = Seeds.fraction(h, 0) * Math.PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double along = x * cos + z * sin;
        double across = -x * sin + z * cos;
        double warp = Math.sin(across / 61.0 + Seeds.fraction(h, 1) * 6.283) * 2.4;
        double primary = Math.sin((along + warp) / 10.5);
        double secondary = Math.sin((along * 0.87 + warp * 1.7) / 23.0 + 1.1);
        return 0.55 * (0.5 + 0.5 * primary) + 0.30 * (0.5 + 0.5 * secondary);
    }

    // ------------------------------------------------------------------ basalt column field

    /** One basalt column field of a cell. */
    public record ColumnField(boolean present, long seed, int centerX, int centerZ,
                              double radius) {
        static ColumnField none() {
            return new ColumnField(false, 0L, 0, 0, 0);
        }
    }

    /** The basalt column field of a cell, or none. */
    public static ColumnField columnFieldAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, COLUMN_CELL);
        int cz0 = Math.floorDiv(z, COLUMN_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.columns", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= COLUMN_CHANCE) continue;
                int cx = cellX * COLUMN_CELL + COLUMN_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 1, -0.30, 0.30) * COLUMN_CELL);
                int cz = cellZ * COLUMN_CELL + COLUMN_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 2, -0.30, 0.30) * COLUMN_CELL);
                double radius = 5.0 + 6.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius) continue;
                return new ColumnField(true, h, cx, cz, radius);
            }
        }
        return ColumnField.none();
    }

    /**
     * Height of the basalt column at (x, z), 0 when none. Columns are 2x2-block prisms with a
     * per-prism hash height 1..4 and a 25% gap, so the field reads as clustered hexagonal-ish
     * columnar basalt, not a flat slab.
     */
    public static int basaltColumnHeight(long seed, int x, int z) {
        ColumnField f = columnFieldAt(seed, x, z);
        if (!f.present()) return 0;
        double d = Math.hypot(x - f.centerX(), z - f.centerZ()) / f.radius();
        if (d > 1.0) return 0;
        int px = Math.floorDiv(x, 2);
        int pz = Math.floorDiv(z, 2);
        long h = Seeds.derive(f.seed(), "col", px, pz);
        if (Seeds.fraction(h, 0) < 0.25) return 0;
        int maxH = d < 0.45 ? 4 : (d < 0.75 ? 3 : 2);
        return 1 + (int) (Seeds.fraction(h, 1) * maxH);
    }

    // ------------------------------------------------------------------ obsidian dome / plug

    /** One obsidian dome / plug of a cell. */
    public record Dome(boolean present, long seed, double centerX, double centerZ,
                       double radius, double height) {
        static Dome none() {
            return new Dome(false, 0L, 0, 0, 0, 0);
        }
    }

    /** The obsidian dome of a cell, or none. */
    public static Dome domeAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, DOME_CELL);
        int cz0 = Math.floorDiv(z, DOME_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.dome", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= DOME_CHANCE) continue;
                double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.6) * DOME_CELL;
                double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.6) * DOME_CELL;
                double radius = 8.0 + 8.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius) continue;
                double height = 4.0 + 6.0 * Seeds.fraction(h, 4);
                return new Dome(true, h, cx, cz, radius, height);
            }
        }
        return Dome.none();
    }

    /** Dome relief (blocks) at (x, z): a steep-sided glassy plug, 0 outside. */
    public static double domeHeight(long seed, int x, int z) {
        Dome d = domeAt(seed, x, z);
        if (!d.present()) return 0.0;
        double t = Math.hypot(x - d.centerX(), z - d.centerZ()) / d.radius();
        if (t >= 1.0) return 0.0;
        double k = 1.0 - t * t;
        return d.height() * Math.pow(k, 0.65);
    }

    // ------------------------------------------------------------------ pillow lava field

    /** One pillow lava field of a cell (low ground near the magma sea). */
    public record PillowField(boolean present, long seed, int centerX, int centerZ,
                              double radius) {
        static PillowField none() {
            return new PillowField(false, 0L, 0, 0, 0);
        }
    }

    /** The pillow lava field of a cell, or none. */
    public static PillowField pillowFieldAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, PILLOW_CELL);
        int cz0 = Math.floorDiv(z, PILLOW_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.pillow", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= PILLOW_CHANCE) continue;
                int cx = cellX * PILLOW_CELL + PILLOW_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 1, -0.30, 0.30) * PILLOW_CELL);
                int cz = cellZ * PILLOW_CELL + PILLOW_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 2, -0.30, 0.30) * PILLOW_CELL);
                double radius = 6.0 + 7.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius) continue;
                return new PillowField(true, h, cx, cz, radius);
            }
        }
        return PillowField.none();
    }

    /** Pillow height (1..3) at (x, z), 0 outside: rounded lava pillows. */
    public static int pillowHeight(long seed, int x, int z) {
        PillowField f = pillowFieldAt(seed, x, z);
        if (!f.present()) return 0;
        double d = Math.hypot(x - f.centerX(), z - f.centerZ()) / f.radius();
        if (d >= 1.0) return 0;
        long h = Seeds.derive(f.seed(), "pillow", Math.floorDiv(x, 2), Math.floorDiv(z, 2));
        if (Seeds.fraction(h, 0) < 0.22) return 0;
        return d < 0.5 ? 2 + (int) (Seeds.fraction(h, 1) * 2.0) : 1 + (int) (Seeds.fraction(h, 1) * 2.0);
    }

    // ------------------------------------------------------------------ crater chain

    /** One crater chain of a cell: 3..5 small explosion craters in a line. */
    public record CraterChain(boolean present, long seed, double centerX, double centerZ,
                              double dirX, double dirZ, double spacing, int count,
                              double radius, int depth) {
        static CraterChain none() {
            return new CraterChain(false, 0L, 0, 0, 1, 0, 0, 0, 0, 0);
        }
    }

    /** The crater chain of a cell, or none. */
    public static CraterChain chainAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, CHAIN_CELL);
        int cz0 = Math.floorDiv(z, CHAIN_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.chain", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= CHAIN_CHANCE) continue;
                double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.5) * CHAIN_CELL;
                double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.5) * CHAIN_CELL;
                double angle = Seeds.fraction(h, 3) * Math.PI;
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                double spacing = 15.0 + 8.0 * Seeds.fraction(h, 4);
                int count = 3 + (int) (2.99 * Seeds.fraction(h, 5));
                double radius = 5.0 + 4.0 * Seeds.fraction(h, 6);
                int depth = 2 + (int) (2.99 * Seeds.fraction(h, 7));
                double reach = spacing * (count - 1) * 0.5 + radius * 1.15;
                double px = x - cx;
                double pz = z - cz;
                double along = px * dirX + pz * dirZ;
                double across = -px * dirZ + pz * dirX;
                if (Math.abs(along) > reach || Math.abs(across) > radius * 1.15) continue;
                return new CraterChain(true, h, cx, cz, dirX, dirZ, spacing, count, radius, depth);
            }
        }
        return CraterChain.none();
    }

    /**
     * The crater-chain hit at (x, z): returns {@code {index, normalisedDistance}} of the nearest
     * crater in the chain, or null outside every crater's rim.
     */
    public static double[] chainHit(long seed, int x, int z) {
        CraterChain c = chainAt(seed, x, z);
        if (!c.present()) return null;
        double px = x - c.centerX();
        double pz = z - c.centerZ();
        double along = px * c.dirX() + pz * c.dirZ();
        double across = -px * c.dirZ() + pz * c.dirX();
        double best = Double.MAX_VALUE;
        int bestIndex = -1;
        for (int i = 0; i < c.count(); i++) {
            double o = (i - (c.count() - 1) * 0.5) * c.spacing();
            double d = Math.hypot(along - o, across) / c.radius();
            if (d < 1.14 && d < best) {
                best = d;
                bestIndex = i;
            }
        }
        if (bestIndex < 0) return null;
        return new double[]{bestIndex, best};
    }

    // ------------------------------------------------------------------ hornito

    /** One hornito (lava spatter mound with an open throat) of a cell. */
    public record Hornito(boolean present, long seed, double centerX, double centerZ,
                          double radius, double height) {
        static Hornito none() {
            return new Hornito(false, 0L, 0, 0, 0, 0);
        }
    }

    /** The hornito of a cell, or none. */
    public static Hornito hornitoAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, HORNITO_CELL);
        int cz0 = Math.floorDiv(z, HORNITO_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.hornito", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= HORNITO_CHANCE) continue;
                double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.7) * HORNITO_CELL;
                double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.7) * HORNITO_CELL;
                double radius = 2.2 + 1.8 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius) continue;
                double height = 3.0 + 3.0 * Seeds.fraction(h, 4);
                return new Hornito(true, h, cx, cz, radius, height);
            }
        }
        return Hornito.none();
    }

    /** Hornito wall height (blocks) at (x, z), 0 outside; the throat is the inner 45% radius. */
    public static double hornitoHeight(long seed, int x, int z) {
        Hornito h = hornitoAt(seed, x, z);
        if (!h.present()) return 0.0;
        double t = Math.hypot(x - h.centerX(), z - h.centerZ()) / h.radius();
        if (t >= 1.0) return 0.0;
        return h.height() * Math.pow(1.0 - t, 0.9);
    }

    /** True when (x, z) is inside the open throat of a hornito (lava-filled). */
    public static boolean hornitoThroat(long seed, int x, int z) {
        Hornito h = hornitoAt(seed, x, z);
        if (!h.present()) return false;
        return Math.hypot(x - h.centerX(), z - h.centerZ()) <= h.radius() * 0.45;
    }

    /** True when the hornito cell (cellX, cellZ) holds a hornito (audit/diagnostics). */
    public static boolean hornitoCellPresent(long seed, int cellX, int cellZ) {
        long h = Seeds.derive(seed, "us.volcanic.hornito", cellX, cellZ);
        return Seeds.fraction(h, 0) < HORNITO_CHANCE;
    }

    /**
     * The hornito whose centre is nearest to (x, z) within {@code maxDist} blocks, or none. The
     * magma vein stage needs the hornito a few blocks away from the mound, which
     * {@link #hornitoAt} (inside the mound only) cannot answer.
     */
    public static Hornito nearestHornito(long seed, int x, int z, double maxDist) {
        int cx0 = Math.floorDiv(x, HORNITO_CELL);
        int cz0 = Math.floorDiv(z, HORNITO_CELL);
        Hornito best = null;
        double bestD = maxDist;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.volcanic.hornito", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= HORNITO_CHANCE) continue;
                double cx = (cellX + 0.5 + (Seeds.fraction(h, 1) - 0.5) * 0.7) * HORNITO_CELL;
                double cz = (cellZ + 0.5 + (Seeds.fraction(h, 2) - 0.5) * 0.7) * HORNITO_CELL;
                double radius = 2.2 + 1.8 * Seeds.fraction(h, 3);
                double d = Math.hypot(x - cx, z - cz);
                if (d <= bestD) {
                    bestD = d;
                    double height = 3.0 + 3.0 * Seeds.fraction(h, 4);
                    best = new Hornito(true, h, cx, cz, radius, height);
                }
            }
        }
        return best == null ? Hornito.none() : best;
    }

    // ------------------------------------------------------------------ crater lake of an edifice

    /**
     * Lava depth (blocks) of the summit crater lake of a stratovolcano / caldera. Drawn from the
     * crater's own depth (craterFraction * height) so a deeper crater holds a deeper lake, and
     * always shallower than the crater so the hole above the lake stays open.
     */
    public static int craterLakeDepth(double craterFraction, double height) {
        double craterDepth = Math.max(2.0, craterFraction * height);
        return Math.max(1, (int) Math.round(Math.min(craterDepth * 0.40, 2.0 + craterDepth * 0.18)));
    }

    /** Depth (blocks) of the magma conduit below a crater lake. */
    public static int conduitDepth(double height, long seed) {
        long h = Seeds.derive(seed, "us.volcanic.conduit");
        return (int) Math.round(12.0 + Math.max(0.0, height) * 0.18 + 10.0 * Seeds.fraction(h, 0));
    }

    /** True when the edifice at this hash is the broad SHIELD variant (shallow caldera). */
    public static boolean isShieldEdifice(long edificeHash) {
        return Seeds.fraction(edificeHash, 9) < 0.35;
    }

    private static double smoothstep01(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }
}
