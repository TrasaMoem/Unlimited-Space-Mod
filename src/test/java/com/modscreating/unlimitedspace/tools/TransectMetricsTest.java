package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M2 harness - measures REAL worlds of every family against the acceptance criteria in
 * {@code docs/spec/*.md} and writes {@code run/transect/}: a summary of all metrics plus
 * cross-sections (CSV + PNG line graphs, never top-down maps). Diagnostics only, no
 * worldgen change; the pipeline mapping lives in {@code docs/diag/COLUMN-TO-BLOCK.md}.
 *
 * <p>Tagged {@code audit}: a heavy real-planet scan belongs in the audit lane, exactly like
 * {@link FinalWorldgenPackageTest}. Run it targeted:
 * {@code ./gradlew auditTest --tests "*TransectMetricsTest*"}.
 */
@Tag("audit")
class TransectMetricsTest {

    /** The running world's seed (same as FinalWorldgenPackageTest / V34FamilyScanTest). */
    static final long RUNNING_WORLD_SEED = 403244903253430305L;

    @Test
    void theTransectPackageIsWrittenToDisk() throws Exception {
        // M3: writing a numeric seed into run/transect-seed.txt re-runs the package on that
        // world seed into run/transect-<seed>/ (extra-swap measurements), without weakening
        // the strict default run on the running world's seed.
        long seed = RUNNING_WORLD_SEED;
        File out = new File("run", "transect");
        File override = new File("run", "transect-seed.txt");
        boolean swapped = override.isFile();
        if (swapped) {
            seed = Long.parseLong(Files.readString(override.toPath()).trim());
            out = new File("run", "transect-" + seed);
        }
        TransectMetrics.run(seed, 48, out);

        File summary = new File(out, "summary.txt");
        assertTrue(summary.isFile() && summary.length() > 0, "summary.txt must exist");
        if (swapped) {
            return; // extra seed: the M2/M3 report reads summary.txt and does the asserting
        }
        String text = Files.readString(summary.toPath(), StandardCharsets.UTF_8);
        for (String family : new String[]{"DESERT", "VOLCANIC", "ICE", "ROCKY",
                "EARTHLIKE", "OCEANIC"}) {
            assertTrue(text.contains("## " + family + "_"),
                    "no real world of family " + family + " was found in the scan; "
                            + "the M2 report must record found=0 instead of inventing numbers");
        }
        assertTrue(desertCrossSectionsExist(out),
                "cross-section directory with CSV + PNG must exist");
    }

    private static boolean desertCrossSectionsExist(File out) {
        File[] children = out.listFiles();
        if (children == null) {
            return false;
        }
        for (File c : children) {
            if (c.isDirectory() && c.getName().startsWith("DESERT_")) {
                return new File(c, "cross-section-x.csv").isFile()
                        && new File(c, "cross-section-x.png").isFile();
            }
        }
        return false;
    }
}
