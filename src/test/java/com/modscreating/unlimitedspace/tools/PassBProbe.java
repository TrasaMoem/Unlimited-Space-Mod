package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.stars.StarSystemId;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.DesertPlainField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.terrain.WindDirectionField;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/** WG PASS B diagnostic probe (desert biome scores / ice material pools). Not an audit. */
class PassBProbe {

    @Test
    void iceWorldSurfaces() {
        long seed = 0L;
        for (int[] id : new int[][]{{0, 1}, {7, 2}, {15, 2}, {0, 2}, {0, 4}}) {
            var p = PlanetWorldgenProfile.from(PlanetId.of(StarSystemId.of(id[0]), id[1]), seed);
            System.out.println("[PROBE] ICEWORLD " + id[0] + "_" + id[1] + " type="
                    + p.properties().type() + " surface=" + p.properties().surface()
                    + " temp=" + p.geology().physical().temperature() + " hum="
                    + p.geology().physical().humidity());
        }
        // all SOLID_ICE planets in systems 0..40 at seed 0
        for (int s = 0; s < 40; s++) {
            var g = com.modscreating.unlimitedspace.core.galaxy.Galaxy.from(seed);
            if (!g.exists(s)) continue;
            var sys = g.getStarSystem(g.systemId(s));
            int orbit = 0;
            for (var obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != com.modscreating.unlimitedspace.core.galaxy.ObjectKind.PLANET) continue;
                var pp = obj.planet();
                if (pp.properties().surface()
                        == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ICE) {
                    var pr = PlanetWorldgenProfile.from(pp.id(), seed);
                    System.out.println("[PROBE] ICELIST " + s + "," + orbit + " " + pp.id().code()
                            + " temp=" + pr.geology().physical().temperature()
                            + " hum=" + pr.geology().physical().humidity());
                }
                orbit++;
            }
        }
        // habitability seed 20260000 systems 0..6: types and rejection reasons
        long hseed = 20260000L;
        var hg = com.modscreating.unlimitedspace.core.galaxy.Galaxy.from(hseed);
        for (int s = 0; s < 6; s++) {
            var sys = hg.getStarSystem(hg.systemId(s));
            var res = com.modscreating.unlimitedspace.core.habitability.SystemHabitability.of(sys);
            for (int o = 0; o < sys.planetCount(); o++) {
                var pl = sys.getPlanet(o);
                var ans = com.modscreating.unlimitedspace.core.habitability.HabitabilityValidator
                        .validate(com.modscreating.unlimitedspace.core.habitability
                                .HabitabilityProfile.ofPlanet(pl.properties()));
                System.out.println("[PROBE] HAB " + pl.id().code() + " type="
                        + pl.properties().type() + " actual=" + res.isActuallyHabitable(o)
                        + " physical=" + ans.physicallyHabitable() + " reasons=" + ans.rejections());
            }
        }
    }

    @Test
    void rockyTables() {
        long seed = 19234L;
        for (int[] id : new int[][]{{0, 1}, {2, 0}, {7, 1}, {4, 0}}) {
            PlanetWorldgenProfile p = PlanetWorldgenProfile.from(
                    PlanetId.of(StarSystemId.of(id[0]), id[1]), seed);
            if (p.properties().surface()
                    != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ROCKY) continue;
            var tables = MaterialPreviewChannels.tablesFor(p.geology().physical(), p.materialSeed());
            var phys = p.geology().physical();
            var shp = TerrainShaper.create(null, p.planetSeed(), phys, p.geology().provinces(),
                    p.geology().terrainSignature(), p.baseHeight(), p.amplitude(), null,
                    p.geology().geography(), p.geology().climate());
            System.out.println("[PROBE] ROCKY " + p.planetId().code() + " t=" + phys.temperature()
                    + " h=" + phys.humidity() + " met=" + phys.metallicity() + " cry="
                    + phys.crystalAbundance() + " organicW=" + shp.character().weights().organicWeight()
                    + " erosion=" + phys.erosion()
                    + " h(0,0)=" + shp.surfaceHeight(0, 0));
            for (var role : new com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole[]{
                    com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.PRIMARY_SURFACE,
                    com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SECONDARY_SURFACE,
                    com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SOIL,
                    com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SEDIMENT,
                    com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.MOUNTAIN}) {
                var f = tables[role.ordinal()];
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < f.size(); i++) sb.append(f.at(i).id()).append(' ');
                System.out.println("[PROBE]   " + role + " pool(" + f.size() + "): " + sb);
            }
            if (p.planetId().code().equals("system_0004_planet_00")) {
                var sampler = FinalWorldgenPackage.samplerFor(p);
                var col = new WorldgenColumnSample();
                var rc = new java.util.TreeMap<String, Integer>();
                var bc = new java.util.TreeMap<String, Integer>();
                for (int iz = 0; iz < 24; iz++) {
                    for (int ix = 0; ix < 24; ix++) {
                        int x = (ix - 12) * 96, z = (iz - 12) * 96;
                        sampler.sampleColumn(x, z, col);
                        if (col.materialRole == null) continue;
                        rc.merge(col.materialRole.name(), 1, Integer::sum);
                        var f = tables[col.materialRole.ordinal()];
                        int idx = f.index(col, x, z);
                        if (idx >= 0) bc.merge(f.at(idx).id(), 1, Integer::sum);
                    }
                }
                System.out.println("[PROBE] ROLE4 " + rc + " blocks=" + bc);
            }
        }
    }

    @Test
    void desertBiomeScores() {
        long seed = 19234L;
        for (int[] id : new int[][]{{10, 1}, {43, 1}}) {
            PlanetWorldgenProfile p = PlanetWorldgenProfile.from(
                    PlanetId.of(StarSystemId.of(id[0]), id[1]), seed);
            var phys = p.geology().physical();
            TerrainShaper shaper = TerrainShaper.create(null, p.planetSeed(), phys,
                    p.geology().provinces(), p.geology().terrainSignature(), p.baseHeight(),
                    p.amplitude(), null, p.geology().geography(), p.geology().climate());
            PlanetCharacter ch = shaper.character();
            ClimateField cf = new ClimateField(p.geology().climate(), ch,
                    new WindDirectionField(p.planetSeed()));
            BiomeMaskField bm = new BiomeMaskField(ch, cf, BiomeMaskField.candidatesFor(
                    PlanetAdmissibility.of(phys, p.properties().surface()),
                    p.properties().surface()));
            V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(p);
            WorldgenColumnSample col = new WorldgenColumnSample();
            int plainHits = 0, total = 0;
            for (int z = -1600; z <= 1600; z += 80) {
                for (int x = -1600; x <= 1600; x += 80) {
                    total++;
                    if (DesertPlainField.mask(ch, x, z) > 0.5) plainHits++;
                }
            }
            System.out.println("[PROBE] " + p.planetId().code() + " plainMask>0.5 share="
                    + String.format(Locale.ROOT, "%.3f", plainHits / (double) total));
            int shown = 0;
            for (int z = -1600; z <= 1600 && shown < 10; z += 400) {
                for (int x = -1600; x <= 1600 && shown < 10; x += 800) {
                    sampler.sampleColumn(x, z, col);
                    double mask = DesertPlainField.mask(ch, x, z);
                    StringBuilder sc = new StringBuilder();
                    for (var cand : bm.candidates()) {
                        sc.append(cand.id()).append('=').append(String.format(Locale.ROOT, "%.2f",
                                bm.score(cand, col))).append(' ');
                    }
                    System.out.println(String.format(Locale.ROOT,
                            "[PROBE] (%d,%d) biome=%s mask=%.2f h=%d elev=%.2f slope=%.3f duneRel=%.2f lf=%s/%.2f sed=%.2f rock=%.2f :: %s",
                            x, z, col.biome.id(), mask, col.height, col.elevation01, col.slope,
                            col.duneRelief, col.landform, col.landformStrength, col.sedimentShare,
                            col.rockShare, sc));
                    shown++;
                }
            }
        }
    }
}
