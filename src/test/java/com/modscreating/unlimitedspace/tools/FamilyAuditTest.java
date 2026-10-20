package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-2: runs {@link FamilyAudit} on the running world seed and writes
 * {@code docs/diag/ACT2-FAMILY.md}. Diagnostics only - it asserts that the report was produced,
 * never that a metric is "good": the report is where the numbers are judged.
 */
@Tag("audit")
class FamilyAuditTest {

    @Test
    void theFamilyAuditIsWritten() throws Exception {
        long seed = 19234L;
        File out = new File("docs/diag/ACT2-FAMILY.md");
        FamilyAudit.run(seed, 24, out);
        assertTrue(out.isFile() && out.length() > 0, "ACT2-FAMILY.md must exist");
    }
}
