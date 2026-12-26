package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG PASS B + WG POLISH: runs {@link PassBAudit}, writes {@code docs/diag/WG-PASS-B.txt}. */
class PassBAuditTest {

    @Test
    void thePassBAuditIsWritten() throws Exception {
        File out = new File(System.getProperty("passb.out", "docs/diag/WG-PASS-B.txt"));
        PassBAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-B.txt must exist");
        // WG POLISH ROCKY targets: plain stone < 15% of the surface, >= 15 distinct blocks.
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile(
                "ROCKY provinces: .* distinctBlocks=(\\d+) plainStone=([0-9.]+)%").matcher(text);
        int worlds = 0;
        while (m.find()) {
            worlds++;
            int distinct = Integer.parseInt(m.group(1));
            double stone = Double.parseDouble(m.group(2));
            assertTrue(distinct >= 15, "rocky distinct blocks must be >= 15, got " + distinct);
            assertTrue(stone < 15.0, "rocky plain stone must be < 15%, got " + stone + "%");
        }
        assertTrue(worlds >= 3, "the audit must reach at least three rocky worlds, got " + worlds);
    }
}
