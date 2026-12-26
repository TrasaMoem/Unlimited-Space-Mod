package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** R2: runs {@link BarrenAudit} and writes {@code docs/diag/R2-BARREN.txt}. */
class BarrenAuditTest {

    @Test
    void theBarrenAuditIsWritten() throws Exception {
        File out = new File("docs/diag/WG-PASS-C-BARREN.txt");
        BarrenAudit.run(19234L, 80, 3, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-C-BARREN.txt must exist");
    }
}
