package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG PASS F: runs {@link CaveAudit} and writes {@code docs/diag/WG-PASS-F.txt}. */
class CaveAuditTest {

    @Test
    void theCaveAuditIsWritten() throws Exception {
        File out = new File("docs/diag/WG-PASS-F.txt");
        CaveAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-F.txt must exist");
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);

        Matcher cave = Pattern.compile(
                "cave: (\\w+) \\S+ surface=(\\w+)(?:\\(crystal\\))? .*carvedShare=([0-9.]+)% "
                        + "entrances=(\\d+) entrancesPerKm2=([0-9.]+) .*openingShare=([0-9.]+)% "
                        + "topTouchedShare=([0-9.]+)% surfaceUntouched=([0-9.]+)% maxRun=(\\d+)")
                .matcher(text);
        int worlds = 0;
        while (cave.find()) {
            worlds++;
            String type = cave.group(1);
            String surface = cave.group(2);
            double carvedShare = Double.parseDouble(cave.group(3));
            int entrances = Integer.parseInt(cave.group(4));
            double openingShare = Double.parseDouble(cave.group(6));
            double untouched = Double.parseDouble(cave.group(8));
            int maxRun = Integer.parseInt(cave.group(9));
            assertTrue(carvedShare >= 2.0 && carvedShare <= 9.0,
                    type + " carved share must be in the cave band, got " + carvedShare + "%");
            assertTrue(entrances >= 1, type + " must expose cave entrances, got " + entrances);
            assertTrue(openingShare <= 2.0,
                    type + " surface openings must stay small, got " + openingShare + "%");
            assertTrue(untouched >= 94.0,
                    type + " surface must stay mostly untouched, got " + untouched + "%");
            assertTrue(maxRun >= 3, type + " must carve real spans, got " + maxRun);
        }
        assertTrue(worlds >= 6, "audit must reach at least 6 solid worlds, got " + worlds);

        Matcher untouched = Pattern.compile("untouchedCheck: (\\w+) enabled=(\\w+)").matcher(text);
        int u = 0;
        while (untouched.find()) {
            u++;
            assertTrue(untouched.group(2).equals("false"),
                    untouched.group(1) + " must stay untouched by caves");
        }
        assertTrue(u >= 2, "audit must check OCEANIC and GASEOUS untouched");

        Matcher timing = Pattern.compile("timing: ").matcher(text);
        int t = 0;
        while (timing.find()) t++;
        assertTrue(t >= 6, "audit must print per-type chunk timing, got " + t);
    }
}
