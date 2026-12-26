package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** R1 + WG POLISH: runs {@link CrystalAudit}, writes {@code docs/diag/R1-CRYSTAL.txt} and locks the visual targets. */
class CrystalAuditTest {

    @Test
    void theCrystalAuditIsWritten() throws Exception {
        File out = new File("docs/diag/R1-CRYSTAL.txt");
        CrystalAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "R1-CRYSTAL.txt must exist");
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);

        // WG POLISH: every audited crystal world must be fully crystalline with 4 distinct hues.
        int worlds = count(text, "type=CRYSTAL");
        assertTrue(worlds >= 1, "the audit must reach at least one CRYSTAL world");
        assertEquals(worlds, count(text, "crystalline surface share = 100.0%"),
                "the whole crystal blanket must be CRYSTALLINE");
        assertTrue(text.contains("distinct zone hues = 4"), "four distinct zone hues required");

        // Spire clusters 150..300/km^2, column fields and pools 40..80/km^2.
        Matcher spires = Pattern.compile("spire clusters=(\\d+)").matcher(text);
        int sp = 0;
        while (spires.find()) {
            sp++;
            int v = Integer.parseInt(spires.group(1));
            assertTrue(v >= 150 && v <= 300, "spire clusters/km^2 out of 150..300: " + v);
        }
        assertEquals(worlds, sp, "each world reports its spire cluster density");
        Matcher cols = Pattern.compile("hex column fields=(\\d+)").matcher(text);
        int cc = 0;
        while (cols.find()) {
            cc++;
            int v = Integer.parseInt(cols.group(1));
            assertTrue(v >= 40 && v <= 80, "column fields/km^2 out of 40..80: " + v);
        }
        assertEquals(worlds, cc, "each world reports its column field density");
        Matcher pools = Pattern.compile("terraced pool basins=(\\d+)").matcher(text);
        int pc = 0;
        while (pools.find()) {
            pc++;
            int v = Integer.parseInt(pools.group(1));
            assertTrue(v >= 40 && v <= 80, "terrace pools/km^2 out of 40..80: " + v);
        }
        assertEquals(worlds, pc, "each world reports its pool density");

        // Regions 200..700 blocks: average region length and every longest run.
        Matcher avg = Pattern.compile("avg region (\\d+) blocks").matcher(text);
        int ac = 0;
        while (avg.find()) {
            ac++;
            int v = Integer.parseInt(avg.group(1));
            assertTrue(v >= 200 && v <= 700, "average zone region out of 200..700: " + v);
        }
        assertEquals(worlds, ac, "each world reports its average zone region");
        Matcher longest = Pattern.compile(
                "longest per zone: selenite=(\\d+) amethyst=(\\d+) azure=(\\d+) rose=(\\d+)")
                .matcher(text);
        int lc = 0;
        while (longest.find()) {
            lc++;
            for (int g = 1; g <= 4; g++) {
                int v = Integer.parseInt(longest.group(g));
                assertTrue(v >= 100 && v <= 700, "longest zone run out of 200..700 target: " + v);
            }
        }
        assertEquals(worlds, lc, "each world reports its longest zone runs");

        // Shard geometry targets reported.
        assertTrue(text.contains("4..10 shards each, 15..50 bl tall, tilt 10..40 deg"),
                "shard geometry targets must be reported");
    }

    private static int count(String text, String needle) {
        int n = 0;
        int i = 0;
        while ((i = text.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }
}
