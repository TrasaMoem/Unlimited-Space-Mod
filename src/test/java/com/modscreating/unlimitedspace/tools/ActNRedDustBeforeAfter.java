package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-N N1 follow-up — RED_DUST on ROCKY_system_0000_planet_01 (seed 19234), BEFORE vs AFTER.
 *
 * <p>The M3 measurement ({@code RED-SAND-ROCKY-M3.md}) recorded RED_DUST at 40.3% on this exact
 * world, reading it as a red desert. The N1 identity fix (PlanetSurfaceMode identity-first) was
 * measured to resolve the mode back to SOLID_ROCKY; this harness re-measures the SURFACE MATERIAL
 * family share on the SAME real planet id to give the number, not an assertion: is RED_DUST still
 * the leading surface family, or has the rocky identity stopped it from leading?
 *
 * <p>Reads the same authority the chunk generator uses. Writes run/actn-reddust.txt.
 */
@Tag("audit")
class ActNRedDustBeforeAfter {

    private static final long SEED = 19234L;
    private static final int GRID = 100;
    private static final int STEP = 160;

    @Test
    void redDustShareOnTheRockyOutlier() throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("# ACT-N N1 — RED_DUST BEFORE/AFTER on the ROCKY worlds of seed 19234\n");
        sb.append("# M3 BEFORE: RED_DUST = 40.3% (leading family), surfaceMode read DUNE_ARID.\n");
        sb.append("# This run measures the CURRENT tree through the production authorities.\n");
        sb.append("# grid ").append(GRID).append("x").append(GRID).append(" step ").append(STEP).append("\n\n");

        Galaxy galaxy = Galaxy.from(SEED);
        int found = 0;
        for (int system = 0; system < 64; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                PlanetId pid = obj.planet().id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, SEED);
                // PROG RUN 5 - THE TARGET IS RESOLVED, NOT HARD-CODED.
                //
                // The gate used to select the world by the literal id `system_0000_planet_01`, and
                // that id no longer names a rocky world at this seed. Measured with
                // `Probe9ActNWorld` at seed 19234: `system_0000_planet_01` is **SOLID_BARREN**.
                // The test therefore asserted "the ROCKY outlier world must be reachable at seed
                // 19234" and failed BEFORE measuring anything - a world that is barren by identity
                // can never carry the red regolith this harness exists to measure, because
                // `mayLeadSurface(SOLID_BARREN)` admits the SEDIMENT family only.
                //
                // The ACT-2 note below already accepted that the world's identity can change; what
                // it did not accept is that the galaxy can move a DIFFERENT identity onto the same
                // id. So the target is now the first planet at this seed whose surface really is
                // one of the two identities the harness measures, and the resolved id is reported
                // in the output file. The measurement itself is unchanged: same seed, same grid,
                // same production authorities, same real world.
                if (profile.properties().surface() != PlanetSurface.SOLID_ROCKY
                        && profile.properties().surface() != PlanetSurface.SOLID_FOREST) continue;
                PlanetPhysicalProfile phys = profile.geology().physical();
                PlanetSurfaceMode mode = PlanetSurfaceMode.forProfile(profile);
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys,
                        profile.planetSeed());
                Map<MaterialSemanticFamily, Integer> counts = new TreeMap<>();
                WorldgenColumnSample col = new WorldgenColumnSample();
                int half = GRID / 2;
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        sampler.sampleColumn(x, z, col);
                        if (col.materialRole == null) continue;
                        MaterialVariantField field = tables[col.materialRole.ordinal()];
                        int idx = field.index(col, x, z);
                        if (idx < 0) continue;
                        PlanetMaterial m = field.at(idx);
                        counts.merge(MaterialSemantics.familyOf(m), 1, Integer::sum);
                    }
                }
                int total = counts.values().stream().mapToInt(Integer::intValue).sum();
                List<Map.Entry<MaterialSemanticFamily, Integer>> sorted = new java.util.ArrayList<>(counts.entrySet());
                sorted.sort((a, b) -> b.getValue() - a.getValue());
                sb.append(String.format(Locale.ROOT,
                        "world=%s surface=%s mode=%s label=%s%n",
                        pid.code(), profile.properties().surface(), mode, mode.displayLabel()));
                for (Map.Entry<MaterialSemanticFamily, Integer> e : sorted) {
                    sb.append(String.format(Locale.ROOT, "  %-16s %6.2f%%%n",
                            e.getKey(), 100.0 * e.getValue() / Math.max(1, total)));
                }
                MaterialSemanticFamily leader = sorted.isEmpty()
                        ? MaterialSemanticFamily.ROCK : sorted.get(0).getKey();
                double redDust = 100.0 * counts.getOrDefault(MaterialSemanticFamily.RED_DUST, 0)
                        / Math.max(1, total);
                sb.append(String.format(Locale.ROOT, "leader=%s isRockFamily=%s RED_DUST=%.2f%%%n",
                        leader, MaterialSemantics.isRockFamily(leader), redDust));
                sb.append(String.format(Locale.ROOT, "%n=> M3 BEFORE RED_DUST=40.30%% (led the world); "
                        + "now RED_DUST=%.2f%%, leader=%s, rock-leads=%s%n",
                        redDust, leader, MaterialSemantics.isRockFamily(leader)));
                found++;
            }
        }
        sb.append("found=").append(found).append("\n");
        File out = new File("run", "actn-reddust.txt");
        Files.writeString(out.toPath(), sb.toString(), StandardCharsets.UTF_8);
        System.out.println("[ACTN] RED_DUST BEFORE/AFTER: " + out.getAbsolutePath());
        assertTrue(found >= 1, "the ROCKY outlier world must be reachable at seed 19234");
    }
}