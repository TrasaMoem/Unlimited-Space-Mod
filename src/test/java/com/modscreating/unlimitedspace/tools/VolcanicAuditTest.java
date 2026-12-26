package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** R2: runs {@link VolcanicAudit} on two seeds and writes {@code docs/diag/R2-VOLCANIC.txt}. */
class VolcanicAuditTest {

    @Test
    void theVolcanicAuditIsWritten() throws Exception {
        File out = new File("docs/diag/R2-VOLCANIC.txt");
        VolcanicAudit.run(19234L, 80, 3, out);
        assertTrue(out.isFile() && out.length() > 0, "R2-VOLCANIC.txt must exist");
    }
}
