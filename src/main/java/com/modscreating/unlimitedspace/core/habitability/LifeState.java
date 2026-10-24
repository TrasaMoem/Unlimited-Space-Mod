package com.modscreating.unlimitedspace.core.habitability;

/**
 * ACT 2 — the derived LIFE/WORLD state of one planet or moon.
 *
 * <pre>
 * SYSTEM PATTERN (A) ──► physical validation (B) ──► ACTUALLY HABITABLE ──► this (C)
 * </pre>
 *
 * <p>The three concepts stay strictly separate:
 * <ol>
 *   <li><b>SYSTEM CANDIDATE</b> — selected by the deterministic pattern 1–4;</li>
 *   <li><b>PHYSICALLY HABITABLE</b> — {@link HabitabilityValidator} accepts the body's physics;</li>
 *   <li><b>ACTUALLY HABITABLE</b> — candidate AND physically habitable.</li>
 * </ol>
 *
 * <p>A physically suitable but non-selected planet is NOT habitable for life, vegetation,
 * mobs or structures. "Habitable" never implies "has mobs" — the 20% mob lottery is separate.
 *
 * <p>Pure domain: no Minecraft types. Deterministic from its inputs.
 */
public record LifeState(
        boolean actualHabitable,
        boolean vegetationPermitted,
        boolean mobsEnabled,
        boolean structureEligible) {

    /** Canonical factory from the actual-habitability verdict and the per-world mob lottery. */
    public static LifeState of(boolean actualHabitable, boolean mobsEnabled) {
        return new LifeState(actualHabitable,
                actualHabitable,          // vegetation: permitted on every actually habitable world
                actualHabitable && mobsEnabled,
                actualHabitable);         // structures: architecturally permitted (no new structures here)
    }

    /**
     * ACT-3 C1: the same state with vegetation decided SEPARATELY from the slot verdict.
     *
     * <p>It exists for exactly one world class — {@code PlanetType.FOREST} — whose surface is a
     * living surface by IDENTITY: a forest world that passes the canonical REC validator grows
     * vegetation even when the system pattern drew no habitable slot at all (PATTERN 4). That draw
     * is the user's table and is left untouched, so the two statements stay separate instead of one
     * being bent to fit the other: {@code actualHabitable} keeps meaning "the pattern selected this
     * world", and {@code vegetationPermitted} means "this world can carry plants".
     *
     * <p>Mobs and structures remain bound to {@code actualHabitable}: a forest world that no
     * pattern selected gets trees, not a settlement.
     */
    public static LifeState of(boolean actualHabitable, boolean vegetationPermitted,
                               boolean mobsEnabled) {
        return new LifeState(actualHabitable, vegetationPermitted,
                actualHabitable && mobsEnabled, actualHabitable);
    }

    /** Everything off — the state of every non-habitable body. */
    public static LifeState notHabitable() {
        return new LifeState(false, false, false, false);
    }
}
