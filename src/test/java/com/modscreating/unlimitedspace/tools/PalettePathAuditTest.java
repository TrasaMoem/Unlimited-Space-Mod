package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-Q PHASE A: writes {@code docs/diag/PALETTE-PATHS.md} — the per-path, per-material census
 * of the visible top block on three real worlds of every family, plus the palette-level legality
 * table. Audit lane (thousands of real columns):
 * {@code ./gradlew auditTest --tests "*PalettePathAuditTest*"}.
 */
@Tag("audit")
class PalettePathAuditTest {

    static final long SEED = 19234L;

    @Test
    void palettePathsAreWritten() throws Exception {
        File out = new File("docs/diag/PALETTE-PATHS.md");
        PalettePathAudit.run(SEED, 48, out);
        assertTrue(out.isFile() && out.length() > 0, "PALETTE-PATHS.md must be written");
    }
}
