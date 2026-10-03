package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.DiagHMeasurementHarnessAccess;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.surface.SurfaceCategory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-F F1 — the dune identity scope, pinned on REAL world ids.
 *
 * <p>Every number these assertions cite was measured by {@code ActFDuneIdentity} on this tree, seed
 * 0, 100x100 @160; the before/after tables sit beside it. The tests name real worlds rather than
 * synthesising a profile, so a leak cannot return silently.
 */
@Tag("worldgen")
class ActFDuneIdentityScopeTest {

    private static final int GRID = 100;
    private static final int STEP = 160;

    private record Share(int sediment, int sandy, int columns) {
    }

    private static Share measure(int system, int orbit) {
        PlanetWorldgenProfile p = DiagHMeasurementHarnessAccess.profileOf(system, orbit, 0L);
        V3ColumnSampler s = DiagHMeasurementHarnessAccess.samplerFor(p);
        WorldgenColumnSample col = new WorldgenColumnSample();
        int sediment = 0, sandy = 0, n = 0;
        int half = GRID / 2;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                s.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                n++;
                if (col.materialRole == MaterialRole.SEDIMENT) {
                    sediment++;
                }
                if (col.surfaceCategory == SurfaceCategory.SANDY) {
                    sandy++;
                }
            }
        }
        return new Share(sediment, sandy, n);
    }
    /**
     * The measured defect: a volcanic edifice carried the SEDIMENT role on 85.91% of its surface
     * while carrying a real dune body on 0.03% of it. After the identity factor it carries 0.03%.
     */
    @Test
    void aVolcanicEdificeIsNotAnErg() {
        Share m = measure(2, 0);
        assertTrue(m.columns() == GRID * GRID, "the grid must be fully sampled: " + m.columns());
        assertTrue(m.sediment() * 100.0 / m.columns() < 1.0,
                "SOLID_VOLCANIC system_0002_planet_00 must not carry the SEDIMENT role across its"
                        + " surface; measured " + m.sediment() + "/" + m.columns());
        assertTrue(m.sandy() * 100.0 / m.columns() < 1.0,
                "and it must not read as SANDY; measured " + m.sandy() + "/" + m.columns());
    }

    /** The second volcanic world moved the same way: SEDIMENT 49.92% -> 0.16%. */
    @Test
    void theSecondVolcanicWorldAlsoStopsReadingAsAnErg() {
        Share m = measure(4, 0);
        assertTrue(m.sediment() * 100.0 / m.columns() < 1.0,
                "SOLID_VOLCANIC system_0004_planet_00 must not carry SEDIMENT across its surface;"
                        + " measured " + m.sediment() + "/" + m.columns());
    }

    /**
     * A rocky highland has no erg — the statement {@code mayLeadSediment} already makes for
     * {@code SOLID_ROCKY}. Measured SANDY 7.95% -> 7.28%, SEDIMENT 27.62% -> 23.71%: the fall is real
     * but partial, because most of that world's SEDIMENT came from the dune BODY branch
     * (|duneRelief| > 3.0), which a weak real dune field legitimately satisfies. This pins that the
     * surface is not sand-dominated, which is the property the family gate already enforces.
     */
    @Test
    void aRockyHighlandIsNotAnErgEither() {
        Share m = measure(1, 0);
        assertTrue(m.sandy() * 100.0 / m.columns() < 20.0,
                "SOLID_ROCKY system_0001_p00 must not read as a sand sea; measured SANDY "
                        + m.sandy() + "/" + m.columns());
    }

    /** An ice shell has no erg, and must never elect the deposit role through the dune branch. */
    @Test
    void anIceShellElectsNoDepositRoleThroughTheDuneBranch() {
        Share m = measure(0, 1);
        assertTrue(m.sediment() == 0,
                "SOLID_ICE system_0000_planet_01 must elect no SEDIMENT role; measured " + m.sediment());
        assertTrue(m.sandy() == 0, "and no SANDY; measured " + m.sandy());
    }
    /**
     * The DESERT is the erg's own world: its factor is exactly 1.0, so the dune signal a desert sees
     * is bit-identical to before the change. Both measured desert worlds are unchanged.
     */
    @Test
    void aDesertIsTheErgWorldAndReadsTheFullSignal() {
        assertTrue(MaterialSemantics.duneIdentityFactor(PlanetSurface.SOLID_DESERT) == 1.0,
                "a desert must read the full dune signal");
        Share m = measure(2, 1);
        assertTrue(m.sandy() * 100.0 / m.columns() > 90.0,
                "SOLID_DESERT system_0002_planet_01 must stay a sand sea; measured SANDY "
                        + m.sandy() + "/" + m.columns());
    }

    /** The factor is the ONE authority, every non-erg class is weakened but not zeroed. */
    @Test
    void theIdentityFactorIsOneAuthorityAndNeverInvertsTheClasses() {
        double desert = MaterialSemantics.duneIdentityFactor(PlanetSurface.SOLID_DESERT);
        // A volcanic edifice hosts no erg at all, so its branch is CLOSED (not merely weakened).
        assertTrue(!MaterialSemantics.canHostErg(PlanetSurface.SOLID_VOLCANIC),
                "a volcanic edifice must not host an erg — measured: removing the previous"
                        + " `!volcanicIdentity` guard reopened SANDY on system_0004_planet_00");
        assertTrue(!MaterialSemantics.canHostErg(PlanetSurface.GASEOUS),
                "a gas giant has no surface at all");
        for (PlanetSurface s : new PlanetSurface[]{PlanetSurface.SOLID_ROCKY,
                PlanetSurface.SOLID_ICE, PlanetSurface.OCEANIC}) {
            assertTrue(MaterialSemantics.duneIdentityFactor(s) < desert,
                    s + " must be weakened relative to a desert");
            assertTrue(MaterialSemantics.duneIdentityFactor(s) > 0.0,
                    s + " must keep some dune relief — only the ERG reading is taken away");
        }
        assertTrue(MaterialSemantics.duneIdentityFactor(PlanetSurface.SOLID_DESERT) == desert);
        // ergWeight is monotone and never adds signal.
        for (PlanetSurface s : PlanetSurface.values()) {
            assertTrue(MaterialSemantics.ergWeight(0.7, s) <= 0.7, s + ": scaling must not add signal");
            assertTrue(MaterialSemantics.ergWeight(0.0, s) == 0.0, s + ": a zero weight stays zero");
        }
    }
}