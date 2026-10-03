package com.modscreating.unlimitedspace.core.worldgen.hydrology;

import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-F F2 — the extracted hydrology gate, measured WITHOUT a Minecraft classpath.
 *
 * <p>The point of the extraction is that these two contracts are now checkable at all: before it,
 * {@code applyHydrologyWater} could not be invoked from a plain JUnit lane (measured: {@code
 * NoClassDefFoundError: net/minecraft/world/level/LevelHeightAccessor}), so the "which column gets
 * water, and how deep" question had no answer anywhere except an old preview file.
 */
@Tag("worldgen")
class HydrologyColumnGateTest {

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTF2] " + s);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    /** World floor / ceiling the chunk generator hands to the method (its own -64..384 frame). */
    private static final int WORLD_FLOOR = -64 + 1;
    private static final int WORLD_CEIL = 384 - 2;

    // ------------------------------------------------------------------ contracts

    @Test
    void aColumnWithNoMaskWritesNothing() {
        assertTrue(!HydrologyColumnGate.accepts(0.0, 0.0),
                "a column with no river and no lake is not a water column");
        assertNull(HydrologyColumnGate.columnFor(0.0, 0.0, 100, 60, WORLD_FLOOR, WORLD_CEIL),
                "mask == 0 must produce no body at all — this is the F3a contract in one line");
        assertNull(HydrologyColumnGate.columnFor(1.0, 1.0, 60, 60, WORLD_FLOOR, WORLD_CEIL),
                "a full-strength mask exactly AT sea level is owned by the sea");
    }

    @Test
    void theGateIsTheMaximumOfTheTwoProductionChannels() {
        // Production reads `if (mask < 0.02) continue`, so 0.02 is the first ACCEPTED value.
        assertTrue(HydrologyColumnGate.accepts(0.02, 0.0), "the threshold itself is accepted");
        assertTrue(!HydrologyColumnGate.accepts(0.0199, 0.0), "just below it is refused");
        assertTrue(HydrologyColumnGate.accepts(0.03, 0.0));
        assertTrue(HydrologyColumnGate.accepts(0.0, 0.03),
                "either channel alone can carry the column above the gate");
        assertTrue(HydrologyColumnGate.accepts(0.0, 0.02), "the lake channel is not second-class");
    }

    @Test
    void depthGrowsWithTheMaskAndIsBoundedByTheWorldFrame() {
        // depth = 1 + floor(mask * 5), so the ladder is 1..6 blocks.
        assertEquals(1, HydrologyColumnGate.columnFor(0.05, 0, 100, 60, WORLD_FLOOR, WORLD_CEIL)
                .depth(), "a barely-threshold channel is one block deep");
        assertEquals(3, HydrologyColumnGate.columnFor(0.5, 0, 100, 60, WORLD_FLOOR, WORLD_CEIL)
                .depth(), "mask 0.5 -> 1 + floor(2.5) = 3");
        assertEquals(6, HydrologyColumnGate.columnFor(1.0, 0, 100, 60, WORLD_FLOOR, WORLD_CEIL)
                .depth(), "a trunk course at mask 1.0 is 1 + floor(5) = 6 blocks");
        // A body at the world floor must clamp, never reach below the buildable frame.
        HydrologyColumnGate.Column low =
                HydrologyColumnGate.columnFor(1.0, 0, WORLD_FLOOR + 2, -1000, WORLD_FLOOR, WORLD_CEIL);
        assertNotNull(low);
        assertTrue(low.floor() >= WORLD_FLOOR,
                "a deep basin at the world floor must clamp to the floor: " + low.floor());
        // The written span is top-floor+1 blocks; it equals depth whenever the frame did not clamp.
        assertEquals(low.top() - low.floor() + 1, Math.min(low.depth(), low.top() - low.floor() + 1),
                "the clamped span must not exceed the nominal depth");
        HydrologyColumnGate.Column mid =
                HydrologyColumnGate.columnFor(1.0, 0, 100, 60, WORLD_FLOOR, WORLD_CEIL);
        assertEquals(mid.depth(), mid.top() - mid.floor(),
                "an unclamped body writes exactly depth blocks: floor..top-1");
    }

    // ------------------------------------------------------------------ F3b measurement

    /**
     * F3b — the columns -> blocks table on the two named LIQUID worlds of seed 403244903253430305.
     *
     * <p>This is the number DIAG-H could not produce: it drives the real sampler, reads the real
     * profile's sea level, and asks the PRODUCTION gate. The block WRITE itself still needs a
     * ChunkAccess and stays out of the plain JUnit lane; what is measured here is every decision
     * that precedes it.
     */
    @Test
    void theColumnToBlocksTableOnRealLiquidWorlds() throws IOException {
        long seed = 403244903253430305L;
        int grid = 100;
        int step = 160;
        LINES.clear();
        out("### ACT-F F2/F3b COLUMN -> BLOCKS TABLE (measured, current tree)");
        out("grid " + grid + "x" + grid + " step " + step + "  seed " + seed);
        out("worldFloor=" + WORLD_FLOOR + " worldCeil=" + WORLD_CEIL);
        int[][] worlds = {{14, 1}, {34, 0}};
        for (int[] w : worlds) {
            PlanetWorldgenProfile p = PlanetWorldgenProfile.from(
                    com.modscreating.unlimitedspace.core.planets.PlanetId.of(
                            com.modscreating.unlimitedspace.core.stars.StarSystemId.of(w[0]), w[1]),
                    seed);
            V3ColumnSampler sampler = com.modscreating.unlimitedspace.core.worldgen
                    .DiagHMeasurementHarnessAccess.samplerFor(p);
            out("");
            out("== (seed=" + seed + ", " + p.planetId().code() + ")  surface=" + p.properties().surface()
                    + "  sea=" + (int) Math.round(p.seaLevel()));
            if (sampler == null) {
                out("   sampler == null -> NOT MEASURED");
                continue;
            }
            int n = grid * grid;
            int half = grid / 2;
            int zeroMask = 0, belowGate = 0, belowSea = 0, written = 0;
            long blocks = 0;
            int[] depthHist = new int[16];
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < grid; iz++) {
                for (int ix = 0; ix < grid; ix++) {
                    sampler.sampleColumn((ix - half) * step, (iz - half) * step, col);
                    double mask = Math.max(col.riverMask, col.lakeMask);
                    if (mask == 0.0) {
                        zeroMask++;
                    }
                    HydrologyColumnGate.Column body = HydrologyColumnGate.columnFor(
                            col.riverMask, col.lakeMask, col.height, (int) Math.round(p.seaLevel()),
                            WORLD_FLOOR, WORLD_CEIL);
                    if (body == null) {
                        if (mask > 0.0) {
                            belowGate++;
                        }
                        continue;
                    }
                    written++;
                    blocks += body.depth();
                    if (body.depth() < depthHist.length) {
                        depthHist[body.depth()]++;
                    }
                }
            }
            belowSea = belowGate;
            out("   columns mask == 0            : " + zeroMask + "  -> blocks 0");
            out("   columns mask > 0 but no body: " + belowSea + "  (below the 0.02 gate or at/below sea)");
            out("   columns with a standing body: " + written
                    + "   liquid blocks = " + blocks);
            StringBuilder hist = new StringBuilder();
            for (int d = 1; d < depthHist.length; d++) {
                if (depthHist[d] > 0) {
                    hist.append(" depth=").append(d).append(" -> ").append(depthHist[d]).append(";");
                }
            }
            out("   depth histogram: " + hist);
            out("   NOTE: the setBlockState write itself is NOT MEASURED here — it needs a live"
                    + " ChunkAccess; this is the complete pre-write decision table.");
        }
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        Files.write(new File(dir, "actf-F2-columns-to-blocks.txt").toPath(),
                LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTF2] WRITTEN " + new File(dir, "actf-F2-columns-to-blocks.txt")
                .getAbsolutePath());
    }
}