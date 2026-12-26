package com.modscreating.unlimitedspace.tools;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG PASS D: runs {@link PassDAudit} and writes {@code docs/diag/WG-PASS-D.txt}. */
class PassDAuditTest {

    @Test
    void thePassDAuditIsWritten() throws Exception {
        File out = new File("docs/diag/WG-PASS-D.txt");
        PassDAudit.run(19234L, 80, out);
        assertTrue(out.isFile() && out.length() > 0, "WG-PASS-D.txt must exist");
        String text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);

        // R1 FOREST: 10 species, 25 shapes, no clipped tree blocks.
        Matcher f = Pattern.compile(
                "forest512: trees=(\\d+) treesPerKm2=(\\d+) heightMin=(\\d+) heightMax=(\\d+) distinctSpecies=(\\d+) distinctShapes=(\\d+)")
                .matcher(text);
        int fw = 0;
        while (f.find()) {
            fw++;
            int trees = Integer.parseInt(f.group(1));
            int species = Integer.parseInt(f.group(5));
            int shapes = Integer.parseInt(f.group(6));
            assertTrue(trees > 200, "forest must carry trees, got " + trees);
            assertTrue(species >= 8, "forest must show many species, got " + species);
            assertTrue(shapes >= 20, "forest must show many shapes, got " + shapes);
        }
        assertTrue(fw >= 3, "audit must reach at least three forest worlds, got " + fw);
        Matcher clip = Pattern.compile("clipped=(\\d+) extra=(\\d+) reachViolations=(\\d+)")
                .matcher(text);
        int cw = 0;
        while (clip.find()) {
            cw++;
            assertTrue(Integer.parseInt(clip.group(1)) == 0,
                    "no tree block may be clipped at a chunk border, got " + clip.group(1));
            assertTrue(Integer.parseInt(clip.group(2)) == 0,
                    "no tree block may lie outside its tree footprint, got " + clip.group(2));
            assertTrue(Integer.parseInt(clip.group(3)) == 0,
                    "no tree block may exceed MAX_REACH, got " + clip.group(3));
        }
        assertTrue(cw >= 3, "clip check must run on every forest world, got " + cw);
        Matcher totals = Pattern.compile("speciesSeen=(\\d+) shapesSeen=(\\d+)").matcher(text);
        assertTrue(totals.find(), "forest totals must be reported");
        assertTrue(Integer.parseInt(totals.group(1)) == 10,
                "all 10 tree species must be observed, got " + totals.group(1));
        assertTrue(Integer.parseInt(totals.group(2)) == 25,
                "all 25 tree shapes must be observed, got " + totals.group(2));

        // R2 ICED: ice family >= 90%, rock on flat ~0%, powder snow 2-6%.
        Matcher ice = Pattern.compile(
                "icedSurface: iceFamily=([0-9.]+)% snow=([0-9.]+)% snowLayer=([0-9.]+)% powder=([0-9.]+)% ice=([0-9.]+)% rock=([0-9.]+)% crystal=([0-9.]+)% quartzShare=([0-9.]+)%")
                .matcher(text);
        int iw = 0;
        while (ice.find()) {
            iw++;
            double fam = Double.parseDouble(ice.group(1));
            double powder = Double.parseDouble(ice.group(4));
            double rock = Double.parseDouble(ice.group(6));
            double crystal = Double.parseDouble(ice.group(7));
            assertTrue(fam >= 90.0, "iced ice-family share must be >= 90%, got " + fam + "%");
            assertTrue(rock <= 10.0, "iced rock share must be small, got " + rock + "%");
            assertTrue(crystal == 0.0, "iced world must carry no crystal surface, got " + crystal);
            assertTrue(powder >= 2.0 && powder <= 6.0,
                    "iced powder snow share must be 2-6%, got " + powder + "%");
        }
        assertTrue(iw >= 3, "audit must reach at least three iced worlds, got " + iw);
        Matcher flatRock = Pattern.compile(
                "icedSlope: [^\\n]*flatRockOrCrystal=(\\d+) \\(([0-9.]+)%\\)").matcher(text);
        int frw = 0;
        while (flatRock.find()) {
            frw++;
            double p = Double.parseDouble(flatRock.group(2));
            assertTrue(p <= 1.0, "rock on flat iced columns must be ~0%, got " + p + "%");
        }
        assertTrue(frw >= 3, "flat-rock check must run on every iced world, got " + frw);

        // R3 ROCKY: quartz share 0%, distinct blocks >= 15, plain stone ~0%.
        Matcher rk = Pattern.compile(
                "rockySurface: iceFamily=[^\n]*?quartzShare=([0-9.]+)% distinctBlocks=(\\d+) plainStone=([0-9.]+)%")
                .matcher(text);
        int rw = 0;
        while (rk.find()) {
            rw++;
            double q = Double.parseDouble(rk.group(1));
            int distinct = Integer.parseInt(rk.group(2));
            double stone = Double.parseDouble(rk.group(3));
            assertTrue(q == 0.0, "rocky quartz share must be 0%, got " + q + "%");
            assertTrue(distinct >= 15, "rocky distinct blocks must stay >= 15, got " + distinct);
            assertTrue(stone < 15.0, "rocky plain stone must stay ~0%, got " + stone + "%");
        }
        assertTrue(rw >= 3, "audit must reach at least three rocky worlds, got " + rw);
    }
}
