package com.modscreating.unlimitedspace.core.planets;

/**
 * High-level surface category of a planet. Deliberately not block-specific; it is a
 * semantic flag for future climate/surface-rule profiles.
 */
public enum PlanetSurface {
    SOLID_ROCKY,
    /**
     * ACT-2: a HABITABLE rocky world - the menu's "Forest". It shares the ROCKY mineral
     * substrate but not its surface language: its blanket is soil, grass and leaf litter, and
     * bare stone is what a cliff exposes, not what the world is made of.
     *
     * <p>Before this value existed, {@code ROCKY}, {@code FOREST} and {@code BARREN} all
     * resolved to {@link #SOLID_ROCKY}, so the ONE material authority could not tell a forest
     * from a dead moon and answered "rock" for both - which is why a Forest world generated as
     * white calcite with no vegetation at all (measured: 0% organic top blocks).
     */
    SOLID_FOREST,
    /**
     * ACT-2: an ATMOSPHERE-FREE rocky world (Moon / Mercury). Its language is grey regolith and
     * impact ejecta: no organics, no sand seas, no ferruginous dust, no crystal beds.
     */
    SOLID_BARREN,
    SOLID_ICE,
    SOLID_DESERT,
    SOLID_VOLCANIC,
    OCEANIC,
    GASEOUS;
}
