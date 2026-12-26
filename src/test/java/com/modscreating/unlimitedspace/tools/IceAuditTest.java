package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WG PASS G: runs {@link IceAudit} and writes {@code docs/diag/WG-PASS-G.txt}, then guards the
 * new ICED contract: rugged relief everywhere (P90-P10 >= 60, mean slope >= 0.12), a mixed
 * snow / ice / powder surface (no material > 45%, powder 4-8%, rock < 3%) and high local variety
 * (16x16 monoculture patches <= 20%, >= 4.2 distinct blocks per 32x32 patch).
 */
class IceAuditTest {

    @Test
    void theIceAuditIsWritten() throws Exception {
        File out = new File("docs/diag/WG-PASS-G.txt");
        IceAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-G.txt must exist");
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);

        // ---- relief ----
        Matcher relief = Pattern.compile(
                "relief400: [^\\n]*?P90P10=(\\d+) slopeMean=([0-9.]+)").matcher(text);
        int rw = 0;
        while (relief.find()) {
            rw++;
            int spread = Integer.parseInt(relief.group(1));
            double slope = Double.parseDouble(relief.group(2));
            assertTrue(spread >= 60, "iced relief P90-P10 must be >= 60 blocks, got " + spread);
            assertTrue(slope >= 0.12, "iced mean slope must be >= 0.12, got " + slope);
        }
        assertTrue(rw >= 3, "audit must reach at least three iced worlds, got " + rw);

        // ---- surface mix ----
        Matcher surf = Pattern.compile(
                "surface400: iceFamily=([0-9.]+)% snow=([0-9.]+)% snowLayer=([0-9.]+)% powder=([0-9.]+)% "
                        + "ice=([0-9.]+)% packed=([0-9.]+)% blue=([0-9.]+)% rock=([0-9.]+)%")
                .matcher(text);
        int sw = 0;
        while (surf.find()) {
            sw++;
            double fam = Double.parseDouble(surf.group(1));
            double snow = Double.parseDouble(surf.group(2));
            double layer = Double.parseDouble(surf.group(3));
            double powder = Double.parseDouble(surf.group(4));
            double ice = Double.parseDouble(surf.group(5));
            double packed = Double.parseDouble(surf.group(6));
            double blue = Double.parseDouble(surf.group(7));
            double rock = Double.parseDouble(surf.group(8));
            double max = Math.max(Math.max(snow, layer), Math.max(Math.max(ice, packed), blue));
            assertTrue(fam >= 90.0, "iced ice-family share must stay >= 90%, got " + fam);
            assertTrue(powder >= 4.0 && powder <= 8.0,
                    "iced powder snow share must be 4-8%, got " + powder);
            assertTrue(rock <= 3.0, "iced rock must stay on very steep faces only (<3%), got " + rock);
            assertTrue(max <= 45.0, "no single iced material may dominate >45%, got " + max);
            assertTrue(snow >= 15.0 && layer >= 8.0,
                    "snow_block and snow layers must both be visible, got " + snow + " / " + layer);
        }
        assertTrue(sw >= 3, "surface mix must be measured on every iced world, got " + sw);

        // ---- local variety ----
        Matcher local = Pattern.compile(
                "local400: [^\\n]*mono16=([0-9.]+)% patches32=\\d+ distinct32Mean=([0-9.]+) "
                        + "[^\\n]*entropy32Mean=([0-9.]+) bits").matcher(text);
        int lw = 0;
        while (local.find()) {
            lw++;
            double mono = Double.parseDouble(local.group(1));
            double distinct = Double.parseDouble(local.group(2));
            double entropy = Double.parseDouble(local.group(3));
            assertTrue(mono <= 20.0,
                    "16x16 monoculture patches must be <= 20% of the area, got " + mono);
            assertTrue(distinct >= 4.2,
                    "a 32x32 patch must show >= 4.2 distinct materials on average, got " + distinct);
            assertTrue(entropy >= 1.5,
                    "32x32 material entropy must be >= 1.5 bits, got " + entropy);
        }
        assertTrue(lw >= 3, "local variety must be measured on every iced world, got " + lw);
    }
}
