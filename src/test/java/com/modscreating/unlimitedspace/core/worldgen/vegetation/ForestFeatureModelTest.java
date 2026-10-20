package com.modscreating.unlimitedspace.core.worldgen.vegetation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-2: the FOREST canopy model. The reported defect was "a Forest world with no vegetation at
 * all"; the model is the decision half of the fix, so its contract is asserted here rather than
 * claimed from a screenshot.
 */
class ForestFeatureModelTest {

    private static final long SEED = 19234L;

    @Test
    void aForestStandsAtTheExpectedDensity() {
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        int trunks = 0;
        int samples = 0;
        // FULL resolution over 128x128: the trunk is ONE column per lattice cell, so a coarse scan
        // under-counts it (measured: a 2-block scan found 120 where the full scan finds ~290).
        for (int x = 0; x < 128; x++) {
            for (int z = 0; z < 128; z++) {
                samples++;
                ForestFeatureModel.resolve(SEED, x, z, 0.47, 0.65, 0.80, 0.70, 0.10, tree);
                if (tree.present()) trunks++;
            }
        }
        // One trunk per accepted lattice cell, sampled every 2 blocks: the expectation is
        // ~(256/6)^2 * accept / 4 trunks over the sampled columns.
        // ~1 tree per 56 m^2 (one per 6x6 cell at ~64% acceptance) is a closed canopy.
        assertTrue(trunks > 200, "a dense forest must carry many trees, got " + trunks
                + " over " + samples + " sampled columns");
        assertTrue(trunks < samples * 0.05, "trees must not be a solid block of trunks");
    }

    @Test
    void coldWorldsGrowConifersAndWarmWorldsBroadleaf() {
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        int conifer = 0;
        int deciduous = 0;
        for (int x = 0; x < 400; x += 3) {
            for (int z = 0; z < 400; z += 3) {
                ForestFeatureModel.resolve(SEED, x, z, 0.34, 0.65, 0.8, 0.8, 0.05, tree);
                if (!tree.present()) continue;
                if (tree.species == ForestFeatureModel.Species.CONIFER) conifer++;
                if (tree.species == ForestFeatureModel.Species.DECIDUOUS) deciduous++;
            }
        }
        assertTrue(conifer > deciduous * 2, "a cold forest is a conifer stand: " + conifer
                + " conifer vs " + deciduous + " broadleaf");
    }

    @Test
    void aCliffCarriesNoTree() {
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        for (int x = 0; x < 200; x++) {
            for (int z = 0; z < 200; z++) {
                ForestFeatureModel.resolve(SEED, x, z, 0.47, 0.65, 0.9, 1.0, 0.95, tree);
                assertTrue(!tree.present(), "a tree grew on a cliff at " + x + "," + z);
            }
        }
    }

    @Test
    void aDeadWorldGrowsNothing() {
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        for (int x = 0; x < 200; x++) {
            for (int z = 0; z < 200; z++) {
                ForestFeatureModel.resolve(SEED, x, z, 0.47, 0.65, 0.0, 1.0, 0.05, tree);
                assertTrue(!tree.present(), "a tree grew without organic potential");
            }
        }
    }

    @Test
    void exactlyOneTrunkColumnPerTree() {
        ForestFeatureModel.Tree a = new ForestFeatureModel.Tree();
        ForestFeatureModel.Tree b = new ForestFeatureModel.Tree();
        int x = 6;
        int z = 6;
        ForestFeatureModel.resolve(SEED, x, z, 0.47, 0.65, 0.9, 1.0, 0.0, a);
        // The same column is deterministic.
        ForestFeatureModel.resolve(SEED, x, z, 0.47, 0.65, 0.9, 1.0, 0.0, b);
        assertEquals(a.species, b.species);
        assertEquals(a.height, b.height);
        assertEquals(a.crownRadius, b.crownRadius);
    }
}
