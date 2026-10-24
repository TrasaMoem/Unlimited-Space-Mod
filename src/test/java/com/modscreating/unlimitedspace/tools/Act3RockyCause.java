package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * ACT-3 DIAGNOSTIC — why a ROCKY world's leading surface family is not rock.
 *
 * <p>Locks nothing. It re-walks the SAME production pipeline {@code RockyIdentityContractTest}
 * uses (same sampler, same variant tables, same grid) and attributes every column to the exact
 * branch of {@link SurfaceMaterialField#roleAt} that elected its role, so the answer is a measured
 * count and not a guess about which threshold moved.
 */
@Tag("audit")
class Act3RockyCause {

    private static final long[] SEEDS = {19234L, 19251L};
    private static final int SYSTEMS = 8;
    private static final int GRID = 24;
    private static final int STEP = 96;

    @Test
    void attributeTheSedimentLeader() {
        List<String> out = new ArrayList<>();
        for (long seed : SEEDS) {
            Galaxy galaxy = Galaxy.from(seed);
            for (var profile : rockyProfiles(seed, galaxy)) {
                PlanetPhysicalProfile phys = profile.geology().physical();
                if (phys.crystalAbundance() >= 0.60) {
                    continue;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    continue;
                }
                var character = com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter
                        .of(phys);
                PlanetSurface surface = profile.properties().surface();
                double erg = MaterialSemantics.ergWeight(character.duneWeight(), surface);
                boolean canErg = MaterialSemantics.canHostErg(surface);
                MaterialVariantField[] tables =
                        MaterialPreviewChannels.tablesFor(phys, profile.planetSeed());

                Map<String, Integer> branches = new TreeMap<>();
                Map<MaterialRole, Integer> roles = new TreeMap<>();
                Map<MaterialSemanticFamily, Integer> families = new TreeMap<>();
                Map<String, Integer> sedimentMaterial = new TreeMap<>();
                Map<String, Integer> sedimentBiome = new TreeMap<>();

                WorldgenColumnSample col = new WorldgenColumnSample();
                int half = GRID / 2;
                int sampled = 0;
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        sampler.sampleColumn(x, z, col);
                        if (col.materialRole == null) {
                            continue;
                        }
                        sampled++;
                        String branch = branchOf(col, character, surface, canErg, erg);
                        branches.merge(branch, 1, Integer::sum);
                        roles.merge(col.materialRole, 1, Integer::sum);
                        MaterialVariantField field = tables[col.materialRole.ordinal()];
                        int idx = field.index(col, x, z);
                        if (idx < 0) {
                            continue;
                        }
                        var m = field.at(idx);
                        MaterialSemanticFamily fam = MaterialSemantics.familyOf(m);
                        families.merge(fam, 1, Integer::sum);
                        if (col.materialRole == MaterialRole.SEDIMENT) {
                            sedimentMaterial.merge(m.id() + " (" + fam + ")", 1, Integer::sum);
                            sedimentBiome.merge(col.biome == null ? "-" : col.biome.id(), 1,
                                    Integer::sum);
                        }
                    }
                }
                MaterialSemanticFamily leader = families.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey).orElse(null);
                out.add("== " + profile.planetId() + "  seed=" + seed + "  surface=" + surface
                        + "  sampled=" + sampled
                        + "  duneWeight=" + round(character.duneWeight())
                        + "  erg=" + round(erg)
                        + "  canErg=" + canErg
                        + "  organicWeight=" + round(character.organicWeight())
                        + "  phase=" + character.waterPhase()
                        + "  leader=" + leader
                        + (MaterialSemantics.isRockFamily(leader) ? "  OK" : "  *** NOT ROCK ***"));
                out.add("   branches : " + branches);
                out.add("   roles    : " + roles);
                out.add("   families : " + families);
                if (!sedimentMaterial.isEmpty()) {
                    out.add("   SEDIMENT materials : " + sedimentMaterial);
                    out.add("   SEDIMENT biomes    : " + sedimentBiome);
                }
            }
        }
        out.forEach(System.out::println);
    }

    /**
     * The branch of {@code roleAt} that claims this column. Mirrors the production order EXACTLY;
     * if the order changes there, this diagnostic becomes visibly wrong rather than silently so.
     */
    private static String branchOf(WorldgenColumnSample c,
                                   com.modscreating.unlimitedspace.core.worldgen.character
                                           .PlanetCharacter character,
                                   PlanetSurface surface, boolean canErg, double erg) {
        if (SurfaceMaterialField.snowAccumulation(c) > SurfaceMaterialField.SNOW_ACCUMULATION) {
            return "1 snow";
        }
        if (Math.abs(c.volcanicRelief) > 8.0
                || c.volcanicIntensity > SurfaceMaterialField.GEOTHERMAL_INTENSITY) {
            return "2 geothermal";
        }
        if (SurfaceMaterialField.rockExposure(c) >= 1.0) {
            return "3 rock";
        }
        if (canErg && Math.abs(c.duneRelief) > 3.0) {
            return "4a erg-body";
        }
        if (canErg && erg > 0.5 && c.humidity01 < 0.35) {
            return "4b erg-weight";
        }
        if (c.lakeMask > 0.30 || c.riverMask > 0.45) {
            return "5 water-bed";
        }
        if (character.waterPhase().allowsLiquid() && c.organicPotential > 0.25
                && c.wetness01 > SurfaceMaterialField.ORGANIC_WETNESS) {
            return "6 soil";
        }
        if (c.spireIntensity >= SurfaceMaterialField.SPIRE_STRUCTURE) {
            return "7 spire";
        }
        if (c.crystalIntensity > SurfaceMaterialField.CRYSTAL_INTENSITY) {
            return "8 crystal";
        }
        if (c.elevation01 > 0.70) {
            return "9 high-ground";
        }
        return "10 default";
    }

    private static List<PlanetWorldgenProfile> rockyProfiles(long seed, Galaxy galaxy) {
        List<PlanetWorldgenProfile> out = new ArrayList<>();
        for (int system = 0; system < SYSTEMS; system++) {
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
                out.add(profile);
            }
        }
        return out;
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
