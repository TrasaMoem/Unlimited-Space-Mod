package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * ACT-3 DIAGNOSTIC — the shape of the dune channel on the ROCKY world that broke the identity
 * contract. Locks nothing; it prints the distribution the acceptance decision has to be based on.
 */
@Tag("audit")
class Act3DuneShape {

    @Test
    void duneReliefDistributionOnTheRockyOutlier() {
        long seed = 19234L;
        Galaxy galaxy = Galaxy.from(seed);
        List<String> out = new ArrayList<>();
        for (int system = 0; system < 8; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                var profile = PlanetWorldgenProfile.from(obj.planet().id(), seed);
                if (profile.properties() == null
                        || profile.properties().surface() != PlanetSurface.SOLID_ROCKY
                        || profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                PlanetPhysicalProfile phys = profile.geology().physical();
                if (!profile.planetId().code().equals("system_0002_planet_01")) {
                    
                continue;
                }
                PlanetCharacter character = PlanetCharacter.of(phys);
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    out.add(profile.planetId() + ": NO SAMPLER");
                    continue;
                }
                out.add(profile.planetId() + "  T=" + round(phys.temperature()) + " K"
                        + "  surface=" + profile.properties().surface()
                        + "  amplitude=" + round(profile.amplitude())
                        + "  baseHeight=" + profile.baseHeight()
                        + "  duneWeight=" + round(character.duneWeight())
                        + "  arid=" + round(character.aridWeight())
                        + "  sediment=" + round(character.sedimentWeight())
                        + "  phase=" + character.waterPhase()
                        + "  duneFactor="
                        + MaterialSemantics.duneIdentityFactor(profile.properties().surface()));

                WorldgenColumnSample col = new WorldgenColumnSample();
                List<Double> all = new ArrayList<>();
                List<Double> body = new ArrayList<>();
                Map<String, Integer> bodyBiome = new TreeMap<>();
                int[] heights = new int[2];
                heights[0] = Integer.MAX_VALUE;
                heights[1] = Integer.MIN_VALUE;
                int step = 96;
                int half = 1104;
                for (int z = -half; z <= half; z += step) {
                    for (int x = -half; x <= half; x += step) {
                        sampler.sampleColumn(x, z, col);
                        heights[0] = Math.min(heights[0], col.height);
                        heights[1] = Math.max(heights[1], col.height);
                        double d = Math.abs(col.duneRelief);
                        all.add(d);
                        if (d > 3.0) {
                            body.add(d);
                            bodyBiome.merge(col.biome == null ? "-" : col.biome.id(), 1,
                                    Integer::sum);
                        }
                    }
                }
                all.sort(null);
                body.sort(null);
                out.add("   columns=" + all.size()
                        + "  |duneRelief| p50=" + q(all, 0.50)
                        + " p90=" + q(all, 0.90) + " p99=" + q(all, 0.99)
                        + " max=" + q(all, 1.0));
                out.add("   > 3.0 blocks: " + body.size() + " columns"
                        + "  (of those) p50=" + q(body, 0.50) + " p90=" + q(body, 0.90)
                        + " max=" + q(body, 1.0));
                out.add("   body biomes: " + bodyBiome);
                out.add("   (grid step=" + step + " half=" + half + ") height range: " + heights[0] + " .. " + heights[1]
                        + "  (span " + (heights[1] - heights[0]) + ")");
                out.add("   budget A*DUNE_SHARE=" + round(profile.amplitude() * 0.88)
                        + "  -> identity-scaled body threshold would be "
                        + round(3.0 / Math.max(1e-9,
                        MaterialSemantics.duneIdentityFactor(profile.properties().surface())))
                        + " blocks");
            }
        }
        out.forEach(System.out::println);
    }

    private static String q(List<Double> v, double p) {
        if (v.isEmpty()) return "-";
        int i = (int) Math.round((v.size() - 1) * p);
        return String.valueOf(round(v.get(Math.max(0, Math.min(v.size() - 1, i)))));
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
