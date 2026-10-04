package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-N N1 lane entry point: walks real planets of the four ACT-N seeds and writes the
 * identity map to {@code run/actn-identity.txt}. Diagnostics only — no assertion on
 * production behaviour, so the scan can be run before and after the N1 fix unchanged.
 */
@Tag("audit")
class ActNIdentityScanTest {

    @Test
    void theIdentityMapIsWrittenToDisk() throws Exception {
        String text = ActNIdentityScan.report(ActNIdentityScan.SEEDS, 48);
        File out = new File("run", "actn-identity.txt");
        Files.createDirectories(out.toPath().getParent());
        Files.writeString(out.toPath(), text, StandardCharsets.UTF_8);
        assertTrue(text.contains("## seed 19234"), "the report must cover seed 19234");
        assertTrue(text.contains("surface -> mode table"), "the report must carry the mode table");
        System.out.println("ACT-N identity map: " + out.getAbsolutePath());
    }
}
