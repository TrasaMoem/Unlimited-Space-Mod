package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.terrain.GlobalTerrainFields;

/**
 * R1 - CRYSTAL COLOUR ZONES as real REGIONS, and the single pure-domain authority for the
 * crystal surface language (zone blanket palettes, zone glow accents and the feature lattice).
 *
 * <p>The brief (Crystal_description.txt) names four colour provinces - white selenite, violet
 * amethyst, cyan/blue, pink - and requires them as REGIONS rather than a uniform noise mix.
 * This class is the single pure-domain authority for those regions: a deterministic Voronoi
 * lattice of {@link #CELL_BLOCKS}-block cells, each hosting one zone id in {@code 0..3}.
 * Neighbouring cells are hundreds of blocks wide, so a player walks from one colour language
 * into the next across a coherent border; every consumer (chunk surface override, crystal
 * spire features, headless audit) reads the SAME function, so the block under the player and
 * the colour of the spire growing out of it always agree.
 *
 * <p>WG POLISH: each zone is no longer a single flat block. Inside a zone the ground is a
 * coherent mosaic of 2-3 saturated crystal blocks (dominant + secondary + glowing accent), so
 * a selenite plain reads as white/pale-blue crystal rather than as smooth grey stone, and the
 * amethyst / azure / rose regions each carry their own clearly different hue.
 *
 * <p>Pure domain: no Minecraft types, closed-form deterministic function of (seed, x, z).
 */
public final class CrystalZones {

    /** Number of colour zones (selenite / amethyst / azure / rose). */
    public static final int ZONE_COUNT = 4;
    /** Voronoi cell side in blocks: regions are 200-700 blocks across. */
    public static final double CELL_BLOCKS = 256.0;

    /** Zone ids. */
    public static final int SELENITE = 0;
    public static final int AMETHYST = 1;
    public static final int AZURE = 2;
    public static final int ROSE = 3;

    /**
     * Per-zone ground palette, ordered dominant -> secondary -> accent. Every entry is a
     * saturated CRYSTALLINE catalogue material (the audit verifies the family of each block):
     * <ul>
     *   <li>selenite - white/pale-blue crystal: crystalstone + quartz, pale blue glass accents;</li>
     *   <li>amethyst - violet: amethyst block + purple stained glass, budding amethyst glow;</li>
     *   <li>azure - cyan/blue: prismstone + light-blue glass, luminite rock glow;</li>
     *   <li>rose - pink/white: pink stained glass + quartz/crystalstone mix.</li>
     * </ul>
     */
    private static final String[][] ZONE_PALETTES = {
            {"us.crystalstone", "van.quartz", "van.cyan_glass"},           // selenite
            {"van.amethyst", "van.purple_glass", "van.budding_amethyst"},  // amethyst
            {"us.prismstone", "van.cyan_glass", "us.luminite_rock"},       // azure
            {"van.pink_glass", "van.quartz", "us.crystalstone"}            // rose
    };

    /** Short labels used by diagnostics. */
    private static final String[] ZONE_NAMES = {"selenite", "amethyst", "azure", "rose"};
    /** Human-readable hue labels (diagnostics). */
    private static final String[] ZONE_HUES = {
            "white/pale-blue", "violet/purple", "cyan/blue", "pink/white"
    };

    /**
     * Glowing accent block of each zone, used for spire cores, tips, column caps and cliff
     * druses. Selenite/azure/rose use the luminous crystal rock; amethyst its budding druse.
     */
    private static final String[] ZONE_ACCENTS = {
            "us.luminite_rock", "van.budding_amethyst", "us.luminite_rock", "us.luminite_rock"
    };

    // ---- Feature lattice (shared by PlanetFeaturePlacer and the headless audit) -------------
    /** Spire cluster lattice cell in blocks. */
    public static final int SPIRE_CELL = 64;
    /** Chance a spire cell hosts a cluster (~185 clusters/km^2). */
    public static final double SPIRE_CHANCE = 0.72;
    /** Hexagonal column field lattice cell in blocks. */
    public static final int COLUMN_CELL = 96;
    /** Chance a column cell hosts a field (~70 fields/km^2). */
    public static final double COLUMN_CHANCE = 0.58;
    /** Terraced pool lattice cell in blocks. */
    public static final int TERRACE_CELL = 112;
    /** Chance a terrace cell hosts a pool (~49 pools/km^2). */
    public static final double TERRACE_CHANCE = 0.60;

    /** Shards per spire cluster. */
    public static final int SPIRE_SHARDS_MIN = 4;
    public static final int SPIRE_SHARDS_MAX = 10;
    /** Shard height range in blocks. */
    public static final int SPIRE_HEIGHT_MIN = 15;
    public static final int SPIRE_HEIGHT_MAX = 50;
    /** Shard tilt range as horizontal drift per vertical block (tan 10 deg .. tan 40 deg). */
    public static final double SPIRE_TILT_MIN = 0.18;
    public static final double SPIRE_TILT_MAX = 0.84;

    private CrystalZones() {}

    /** The colour zone at world coordinates (x, z), in {@code 0..ZONE_COUNT-1}. */
    public static int zoneAt(long planetSeed, int x, int z) {
        double cell = CELL_BLOCKS;
        int cx = (int) Math.floor(x / cell);
        int cz = (int) Math.floor(z / cell);
        double best = Double.MAX_VALUE;
        int bestZone = 0;
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int gx = cx + ox;
                int gz = cz + oz;
                long h = Seeds.derive(planetSeed, "us.crystal.zone", gx, gz);
                // Jittered site inside the cell (10%..90%), so borders are organic, not a grid.
                double sx = (gx + 0.10 + 0.80 * Seeds.fraction(h, 1)) * cell;
                double sz = (gz + 0.10 + 0.80 * Seeds.fraction(h, 2)) * cell;
                double dx = x - sx;
                double dz = z - sz;
                double d = dx * dx + dz * dz;
                if (d < best) {
                    best = d;
                    bestZone = (int) (Seeds.fraction(h, 3) * ZONE_COUNT) % ZONE_COUNT;
                }
            }
        }
        return bestZone;
    }

    /** Dominant catalogue material id of a zone's blanket block (kept for compatibility). */
    public static String zoneMaterialId(int zone) {
        return ZONE_PALETTES[Math.floorMod(zone, ZONE_COUNT)][0];
    }

    /** The full per-zone ground palette (dominant, secondary, accent). */
    public static String[] zoneMaterialIds(int zone) {
        return ZONE_PALETTES[Math.floorMod(zone, ZONE_COUNT)].clone();
    }

    /** Human-readable zone name (diagnostics). */
    public static String zoneName(int zone) {
        return ZONE_NAMES[Math.floorMod(zone, ZONE_COUNT)];
    }

    /** Human-readable hue label of a zone (diagnostics). */
    public static String zoneHue(int zone) {
        return ZONE_HUES[Math.floorMod(zone, ZONE_COUNT)];
    }

    /** True when the zone's blanket is a translucent glass-like block. */
    public static boolean translucent(int zone) {
        return Math.floorMod(zone, ZONE_COUNT) == ROSE;
    }

    /**
     * Glowing accent material of a zone: the luminous / budding block used for spire cores,
     * druses and cliff lights inside that colour region.
     */
    public static String zoneAccentId(int zone) {
        return ZONE_ACCENTS[Math.floorMod(zone, ZONE_COUNT)];
    }

    /**
     * Coherent sub-variant index inside a zone's palette ({@code 0..palette.length-1}).
     * A domain-warped two-octave field (~52 and ~15 block features) chooses the dominant,
     * secondary or accent block, so the blanket is a faceted crystal mosaic rather than one
     * flat colour, and the same point always resolves to the same block in generator and audit.
     */
    public static int zoneVariantIndex(long materialSeed, int zone, int x, int z) {
        int zid = Math.floorMod(zone, ZONE_COUNT);
        int len = ZONE_PALETTES[zid].length;
        if (len <= 1) return 0;
        long s = materialSeed ^ (0x9E3779B97F4A7C15L * (zid + 1));
        double n = 0.60 * GlobalTerrainFields.value01d(s + 0x71L, x, z, 1.0 / 52.0, 3)
                + 0.40 * GlobalTerrainFields.value01d(s + 0x72L, x, z, 1.0 / 15.0, 4);
        if (n < 0.54) return 0;
        if (len == 2 || n < 0.76) return 1;
        return 2;
    }

    /** Concrete catalogue material id at (x, z) inside the given zone. */
    public static String zoneSurfaceId(long materialSeed, int zone, int x, int z) {
        int zid = Math.floorMod(zone, ZONE_COUNT);
        return ZONE_PALETTES[zid][zoneVariantIndex(materialSeed, zid, x, z)];
    }
}
