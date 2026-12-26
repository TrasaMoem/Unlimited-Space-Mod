# WG PASS E — STATUS (VOLCANIC live lava + structured magma)

Working tree act-o left uncommitted (no checkout/reset/stash/revert). Scope: `core/worldgen/**`,
`worldgen/planet/**`, tests/probes. No client launched.

## Root cause of "lava does not flow"
- Every lava block was a SOURCE placed to the brim: outflow channels were a solid ribbon of
  sources embedded flush in the terrain (`placeSupportedLava`), lakes/crater lakes/maar pools were
  filled to the surface with sources, fissure cores were solid source ribbons. With no air in the
  channel and no head difference vanilla fluid ticks have nothing to do -> static "frozen" lava.
- Dimension type `procedural_planet_surface.json`: `ultrawarm: false` -> overworld lava rules
  (tick delay 30, drop-off 2, spreads 3 blocks on flat ground, water does not evaporate).

## Plan (in progress)
1. `LavaChannelModel` (pure): downhill thalweg walk + source spacing 3..6 + downhill metric.
2. `carveTrench` helper: carve a 2-deep trench with a verified solid bed, place ONE source on the
   bed only at source steps; `settleLava` kept as the final no-floating invariant.
3. Outflow: real carved channel from a rim breach, sparse sources, terminal pool.
4. Crater lake: full source pool below rim + one breached flank channel (live spill) + side flow.
5. Fissure / lava tube / maar / crater chain: sparse sources in carved floor.
6. `MagmaStructures` (pure): crack networks on cooled lava fields, radiating veins at fumarole
   vents/hornitos, crater shore crust ring + radial crater cracks, lava-sea shoreline crust, lake
   shore ring + rafts. Remove random speckle (flank crack 4%, crater crack 10%, pillow 35%).
7. Extend `VolcanicAudit` with V12 (lava sources/km2, spacing, downhill share, flowing share) and
   V13 (magma share, isolated %, structures/km2, before/after).
