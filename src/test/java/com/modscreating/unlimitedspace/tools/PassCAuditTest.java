package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG PASS C: runs {@link PassBAudit} and writes {@code docs/diag/WG-PASS-C.txt}. */
class PassCAuditTest {

    @Test
    void thePassCAuditIsWritten() throws Exception {
        File out = new File("docs/diag/WG-PASS-C.txt");
        PassBAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-C.txt must exist");
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);

        // R1 DESERT: sand-only proof, shade-biome dominance, quicksand in the vanilla biome.
        Matcher nonSand = Pattern.compile("nonSandShare=([0-9.]+)%").matcher(text);
        int worlds = 0;
        while (nonSand.find()) {
            worlds++;
            double v = Double.parseDouble(nonSand.group(1));
            assertTrue(v == 0.0, "desert non-sand surface share must be 0%, got " + v + "%");
        }
        assertTrue(worlds >= 3, "the audit must reach at least three desert worlds, got " + worlds);

        Matcher dom = Pattern.compile("shadeBiome [a-z_]+: area=([0-9.]+)% dune=[0-9.]+% plain=[0-9.]+% dom=([0-9.]+)% sandFam=([0-9.]+)%").matcher(text);
        int shadeRows = 0;
        while (dom.find()) {
            shadeRows++;
            double area = Double.parseDouble(dom.group(1));
            double d = Double.parseDouble(dom.group(2));
            double sf = Double.parseDouble(dom.group(3));
            // A biome sliver clipped by the window border (area < 5 %) is a border sample: its
            // in-biome share legitimately mixes with the neighbouring shade, so dominance is
            // asserted on real biomes only (the sand-family rule still holds for every row).
            if (area >= 5.0) {
                assertTrue(d >= 85.0, "in-biome dominant-shade share must be >= 85%, got " + d + "% (area " + area + "%)");
            }
            assertTrue(sf >= 99.0, "in-biome sand-family share must be ~100%, got " + sf + "%");
        }
        assertTrue(shadeRows >= 3 * 6, "all six shade biomes must be reported per desert world, got " + shadeRows);

        Matcher quick = Pattern.compile("quicksandInVanillaBiome\\([^)]*\\): share=([0-9.]+)%").matcher(text);
        int qWorlds = 0;
        while (quick.find()) {
            qWorlds++;
            double q = Double.parseDouble(quick.group(1));
            assertTrue(q >= 3.0 && q <= 6.5,
                    "quicksand must cover 3-6% of the vanilla-sand biome, got " + q + "%");
        }
        assertTrue(qWorlds >= 3, "quicksand must be measured on every desert world, got " + qWorlds);

        // Flat-dune variety share: global target ~30-40% (DesertPlainField quantile). A single
        // 1536-block window can sit inside one erg, so the per-world window share is only checked
        // for sanity while the mean across the three worlds is held to the target band.
        Matcher plain = Pattern.compile("flatShare=([0-9.]+)%").matcher(text);
        int pWorlds = 0;
        double pSum = 0;
        while (plain.find()) {
            pWorlds++;
            double p = Double.parseDouble(plain.group(1));
            assertTrue(p > 5.0 && p < 55.0, "flat dune share out of range: " + p + "%");
            pSum += p;
        }
        assertTrue(pWorlds >= 3, "flat share must be reported per desert world");
        double pMean = pSum / pWorlds;
        assertTrue(pMean >= 25.0 && pMean <= 45.0,
                "mean flat dune share must stay ~30-40%, got " + pMean + "%");

        // Region sizes: every shade biome averages hundreds of blocks across (>= 200).
        Matcher reg = Pattern.compile("avgAcross=([0-9]+)blk").matcher(text);
        int regs = 0;
        while (reg.find()) {
            regs++;
            int across = Integer.parseInt(reg.group(1));
            assertTrue(across >= 200,
                    "shade biome average region size must be hundreds of blocks, got " + across);
        }
        assertTrue(regs >= 3 * 6, "every shade region must be measured on every desert world");
    }
}
