package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateArchetypeSelector;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceMap;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyPalette;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetColorTheme;
import com.modscreating.unlimitedspace.core.worldgen.profile.TemperatureBand;
import com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics.familyOf;

/**
 * PROG RUN 5 diagnostic for the two long-standing {@code MaterialSpatialVariationTest} debts.
 *
 * <p>Both constraints build an {@code iceShell()} fixture (temp 0.10, humidity 0.50,
 * {@code SOLID_ICE}) and then ask whether a signal correlates with a family. The measured failure
 * is {@code rockFamilyShare 0.0/0.0} and {@code snowFamilyShare 1.0/1.0}: on that fixture every
 * reachable material is frozen, so one family is absent and the other is saturated. This probe
 * prints what the fixture actually resolves, per role and per family, so the cause is recorded
 * rather than guessed.
 */
@Tag("audit")
public class Probe8IceShellMix {

    private static PlanetPhysicalProfile iceShell() {
        return new PlanetPhysicalProfile(
                0.10, null, 0.50, 0.6, null, 0.50, 0.25, 0.5, 0.20, 0.10, 0.15,
                0.30, 0.2, 0.4, 0.3, 0.15, 0.35, 0.1, 0.2, 0.5, 0.5, null,
                PlanetSurface.SOLID_ICE);
    }

    @Test
    void whatDoesTheIceShellFixtureResolve() {
        PlanetPhysicalProfile p = iceShell();
        for (long seed : new long[]{0x1d7e37L, 0x51AB1EL}) {
            V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed, p, ReliefArchetype.GLACIAL);
            PlanetGeologyPalette palette =
                    PlanetGeologyPalette.create(
                            seed, p,
                            GeologicalProvinceMap.create(seed, p),
                            PlanetColorTheme
                                    .select(
                                            TemperatureBand.of(p.temperature()),
                                            ClimateArchetypeSelector.create(seed, p),
                                            seed));
            MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
            for (MaterialRole role : MaterialRole.values()) {
                tables[role.ordinal()] = MaterialVariantField.forRole(p, role, seed,
                        palette.materialFor(role));
            }
            WorldgenColumnSample col = new WorldgenColumnSample();
            Map<MaterialRole, Map<String, Integer>> byRole = new TreeMap<>();
            Map<MaterialRole, Integer> roleCount = new TreeMap<>();
            int n = 12000;
            for (int i = 0; i < n; i++) {
                int x = (int) ((i * 149L) % 12000L) - 6000;
                int z = (int) ((i * 271L) % 12000L) - 6000;
                sampler.sampleColumn(x, z, col);
                MaterialRole role = col.materialRole;
                MaterialVariantField field = role == null ? null : tables[role.ordinal()];
                PlanetMaterial m = field == null ? null : field.variant(col, x, z);
                String id = m == null ? "NONE" : m.id();
                byRole.computeIfAbsent(role, k -> new TreeMap<>()).merge(id, 1, Integer::sum);
                roleCount.merge(role, 1, Integer::sum);
            }
            System.out.println("== seed=0x" + Long.toHexString(seed) + " surface=" + p.surface());
            for (Map.Entry<MaterialRole, Integer> e : roleCount.entrySet()) {
                System.out.println(String.format(Locale.ROOT, "   role %-16s %5d (%.1f%%)",
                        e.getKey(), e.getValue(), 100.0 * e.getValue() / n));
                for (Map.Entry<String, Integer> f : byRole.getOrDefault(e.getKey(),
                        new TreeMap<>()).entrySet()) {
                    System.out.println(String.format(Locale.ROOT, "        %-28s %5d (%.2f%% of role)",
                            f.getKey(), f.getValue(), 100.0 * f.getValue() / e.getValue()));
                }
            }
            // The MOUNTAIN table, spelled out, so an absent candidate is visible as an absence.
            MaterialVariantField mountain = tables[MaterialRole.MOUNTAIN.ordinal()];
            System.out.println("   MOUNTAIN table size=" + mountain.size());
            for (int i = 0; i < mountain.size(); i++) {
                PlanetMaterial m = mountain.at(i);
                System.out.println(String.format(Locale.ROOT, "        cand %-28s family=%-14s",
                        m.id(), familyOf(m)));
            }
            System.out.println("   rockExposure range on fixture: "
                    + exposureRange(sampler));
        }
    }

    private static String exposureRange(V3ColumnSampler sampler) {
        WorldgenColumnSample col = new WorldgenColumnSample();
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (int i = 0; i < 2000; i++) {
            int x = (int) ((i * 149L) % 12000L) - 6000;
            int z = (int) ((i * 271L) % 12000L) - 6000;
            sampler.sampleColumn(x, z, col);
            double e = SurfaceMaterialField.rockExposure(col);
            lo = Math.min(lo, e);
            hi = Math.max(hi, e);
        }
        return String.format(Locale.ROOT, "%.3f .. %.3f", lo, hi);
    }
}
