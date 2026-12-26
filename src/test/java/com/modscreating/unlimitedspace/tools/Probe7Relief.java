package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainMorphology;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaperScratch;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainSignature;
import com.modscreating.unlimitedspace.core.worldgen.TerrainGenerators;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * PROG RUN 5 - THE RELIEF CENSUS: what shape does each target world actually have?
 *
 * <p>Run 4 proved the palettes were fixed and the frames were still wrong. The remaining defect is
 * GEOMETRY, so the first thing to measure is which landform machinery each world actually engages:
 * the primary {@link TerrainMorphology} (which decides whether the PLATEAU bench - the source of the
 * reported "stepped cone" - runs at all), the effective feature strengths the composer multiplies
 * against, and the measured height statistics over a real 512x512 block window.
 *
 * <p>It exists because "the relief is wrong" has several mutually exclusive causes - no canyon
 * strength, a PLATEAU morphology where a canyon was wanted, an amplitude too small for the forms,
 * or a bench that quantises a gentle slope - and they are fixed in different places. The number has
 * to be read rather than guessed.
 *
 * <p>Tagged {@code audit}. Output is stdout only.
 */
@Tag("audit")
public final class Probe7Relief {

    private static final long SEED = 19234L;

    private static final String[][] TARGETS = {
            {"FOREST", "system_0013_planet_01"},
            {"ICE", "system_0000_planet_03"},
            {"OCEANIC", "system_0001_planet_01"},
            {"ROCKY", "system_0002_planet_01"},
            {"VOLCANIC", "system_0000_planet_00"},
            {"DESERT", "system_0005_planet_01"},
    };

    /** Window: 512x512 at 8-block steps = 64x64 columns, the scale a frame actually shows. */
    private static final int HALF = 256;
    private static final int STEP = 8;

    @Test
    void printReliefCensus() {
        Galaxy galaxy = Galaxy.from(SEED);
        for (String[] t : TARGETS) {
            PlanetWorldgenProfile profile = null;
            for (int system = 0; system < 24 && profile == null; system++) {
                if (!galaxy.exists(system)) continue;
                for (var obj : galaxy.getStarSystem(galaxy.systemId(system)).canonicalCelestialObjects()) {
                    if (obj.kind() == com.modscreating.unlimitedspace.core.galaxy.ObjectKind.PLANET
                            && obj.planet().id().code().equals(t[1])) {
                        profile = PlanetWorldgenProfile.from(obj.planet().id(), SEED);
                        break;
                    }
                }
            }
            if (profile == null) {
                System.out.println("MISSING " + t[1]);
                continue;
            }
            com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile g =
                    profile.geology();
            TerrainShaper shaper = TerrainShaper.create(
                    TerrainGenerators.from(profile), profile.planetSeed(), g.physical(),
                    g.provinces(), g.terrainSignature(), profile.baseHeight(), profile.amplitude(),
                    null, g.geography(), g.climate());
            TerrainSignature sig = shaper.signature();
            if (t[0].equals("DESERT") || t[0].equals("ROCKY") || t[0].equals("ICE")) {
                System.out.println("   candidates:");
                for (var c : com.modscreating.unlimitedspace.core.worldgen.terrain
                        .TerrainSignatureSelector.candidates(g.physical(), profile.properties().surface())) {
                    System.out.println(String.format(Locale.ROOT, "      %-14s score=%.4f", c.morphology(), c.score()));
                }
                long sd = com.modscreating.unlimitedspace.core.seed.Seeds.derive(
                        profile.planetSeed(), "us.terrain.signature");
                System.out.println(String.format(Locale.ROOT, "      canonicalDraw=%.4f",
                        com.modscreating.unlimitedspace.core.seed.Seeds.fraction(
                                com.modscreating.unlimitedspace.core.seed.Seeds.derive(sd, "us.terrain.canonical"), 99101L)));
            }

            List<Integer> h = new ArrayList<>();
            List<Double> delta = new ArrayList<>();
            List<Double> dune = new ArrayList<>();
            List<Double> glac = new ArrayList<>();
            List<Double> volc = new ArrayList<>();
            TerrainShaperScratch sc = new TerrainShaperScratch();
            for (int dz = -HALF; dz <= HALF; dz += STEP) {
                for (int dx = -HALF; dx <= HALF; dx += STEP) {
                    shaper.surfaceHeightInto(dx, dz, sc);
                    h.add(sc.height);
                    dune.add(sc.duneRelief);
                    glac.add(sc.glacialRelief);
                    volc.add(sc.volcanicRelief);
                    if (dx > -HALF && dz > -HALF) {
                        // local 1-block-scale step over the 8-block sample lattice
                        delta.add(Math.abs((double) sc.height - last));
                    }
                    last = sc.height;
                }
            }
            Collections.sort(h);
            int p10 = h.get((int) Math.round(0.10 * (h.size() - 1)));
            int p50 = h.get(h.size() / 2);
            int p90 = h.get((int) Math.round(0.90 * (h.size() - 1)));
            Collections.sort(delta);
            double dMed = delta.isEmpty() ? 0 : delta.get(delta.size() / 2);
            double d90 = delta.isEmpty() ? 0 : delta.get((int) Math.round(0.90 * (delta.size() - 1)));

            System.out.println(String.format(Locale.ROOT,
                    "== %s %s surface=%s A=%.1f base=%d",
                    t[0], t[1], profile.properties().surface(),
                    shaper.amplitudeBound(), (int) profile.baseHeight()));
            System.out.println(String.format(Locale.ROOT,
                    "   primary=%s  crestSharp=%.2f rim=%.2f peak=%.2f slope=%.2f ero=%.2f",
                    sig == null ? "-" : sig.primary(),
                    sig == null ? 0 : sig.crestSharpness(),
                    sig == null ? 0 : sig.rimStrength(),
                    sig == null ? 0 : sig.centralPeakMul(),
                    sig == null ? 0 : sig.slopeSteepness(),
                    sig == null ? 0 : sig.erosionDepth()));
            System.out.println(String.format(Locale.ROOT,
                    "   canyon=%.3f crater=%.3f volcanic=%.3f",
                    sig == null ? 0 : sig.effectiveCanyonStrength(),
                    sig == null ? 0 : sig.effectiveCraterDensity(),
                    sig == null ? 0 : sig.effectiveVolcanicStrength()));
            System.out.println(String.format(Locale.ROOT,
                    "   H: min=%d p10=%d p50=%d p90=%d max=%d  span=%d",
                    h.get(0), p10, p50, p90, h.get(h.size() - 1), h.get(h.size() - 1) - h.get(0)));
            System.out.println(String.format(Locale.ROOT,
                    "   step(8bl): med=%.2f p90=%.2f", dMed, d90));
            System.out.println(String.format(Locale.ROOT,
                    "   duneRelief: |med|=%.2f |p90|=%.2f |max|=%.2f",
                    medAbs(dune), p90Abs(dune), maxAbs(dune)));
            System.out.println(String.format(Locale.ROOT,
                    "   glacialRelief: |med|=%.2f |p90|=%.2f |max|=%.2f",
                    medAbs(glac), p90Abs(glac), maxAbs(glac)));
            System.out.println(String.format(Locale.ROOT,
                    "   volcanicRelief: |med|=%.2f |p90|=%.2f |max|=%.2f",
                    medAbs(volc), p90Abs(volc), maxAbs(volc)));
            System.out.println();
        }
    }

    private int last;

    private static double medAbs(List<Double> v) {
        List<Double> c = new ArrayList<>();
        for (double d : v) c.add(Math.abs(d));
        Collections.sort(c);
        return c.isEmpty() ? 0 : c.get(c.size() / 2);
    }

    private static double p90Abs(List<Double> v) {
        List<Double> c = new ArrayList<>();
        for (double d : v) c.add(Math.abs(d));
        Collections.sort(c);
        return c.isEmpty() ? 0 : c.get((int) Math.round(0.90 * (c.size() - 1)));
    }

    private static double maxAbs(List<Double> v) {
        double m = 0;
        for (double d : v) m = Math.max(m, Math.abs(d));
        return m;
    }
}
