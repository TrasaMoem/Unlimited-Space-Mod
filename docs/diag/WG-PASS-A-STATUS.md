# WG PASS A — STATUS (VOLCANIC finish + BARREN rework)

Seed 19234. Branch act-o WIP untouched (no checkout/reset/stash). No client launched.

## A) VOLCANIC — verified / changed
- **Floating lava fixed**: single supported surface-lava helper (`placeSupportedLava` in
  `PlanetFeaturePlacer`) scans the real chunk column to solid ground and verifies the block under
  the deepest lava; `placeBasin` walks down to a solid floor; final `settleLava` invariant per
  chunk feeds any lava cell with air beneath down to solid (or removes it); `applyOutflow` now
  runs for every chunk the channel reaches (was cut at the lake chunk).
- **Lava pits randomized**: 17 `LavaPoolMorphology` families (size/rotation/asymmetry/depth) +
  outflow count 0 (30%) / 1 (45%) / 2–3 (25%), per-channel length 22–84, curl, taper and a
  seeded bulge (wider + 1 deeper).
- **Real volcanoes**: strat (65%) + broad shield/caldera (35%) via `ElevationField.
  volcanicEdificeParams`; crater lava lake + open magma conduit + magma floor/cracks + 1–2 flank
  lava flows via `ElevationField.volcanicEdificeAt` (same hash/centre/crater as terrain).
  Audit V9: rim 125/124/142, floor 113/108/116, craterDepth 12/16/26, lake 6/5/8, conduit 28/27/35,
  openHole=true on all 3 audited worlds.
- **Landforms (15)**: stratovolcano, shield/caldera, cinder cone, maar/tuff ring, lava tube/
  skylight, fissure vent + rivers, fumarole field (3–6 vents), hot spring terraces, ash ripples,
  basalt column field, obsidian dome/plug, pillow lava field/delta, crater chain, hornito,
  magma sea. Audit V10: 9–10 of 10 small forms present per window (fumarole 0.00% on 0014 is
  step-16 sampling). V11: craterLakeCols 957–1429, conduitCols 19–29, magmaFloorCols 308–460.
- **Magma**: crater floors, conduits, caldera/flank cracks, maar & chain floors, fumarole cores,
  hornito caps, pillow fields. `lavaSeaShare` 0.139–0.144.
- Specs/docs: `docs/spec/VOLCANIC.md` §8. Audit: `docs/diag/R2-VOLCANIC.txt`.

## B) BARREN — reworked
- New materials: 6 coloured terracottas (`VanillaMaterials`), `us.cracked_clay`
  (`CustomMaterials`, block `minecraft:clay`); PRIMARY_SURFACE roles added to sandstone, gravel,
  dripstone. `MaterialSemantics`/`MaterialRules`: BARREN leads with SEDIMENTARY_ROCK / SEDIMENT /
  SAND / RED_DUST / MARINE_DEPOSIT; ROCK & DARK_ROCK no longer lead; calcite excluded by id;
  dune factor 0.60. `MaterialVariantField`: Barren cap 14, badlands priority, tint. New
  `PlanetColorTheme.BADLANDS_THEME` (canonical for BARREN, requiredRole RED_ROCK).
  `PlanetMaterialPalette.barren()` = terracotta/sandstone/terracotta/red_sand/gravel.
- Terrain: `ElevationField.badlandsField` — terraced mesas, wind-carved canyons, dune patches,
  craters at 40% weight. Crystal role gated off on BARREN.
- Oasis: `BarrenLandforms` + `applyBarrenFeatures` (cell 384, chance 0.35, r 4–7, depth 9–15,
  water 5+ below rim, clay bed, sandstone/terracotta rim).
- Measured (`docs/diag/R2-BARREN.txt`): terracotta 38.0 / 70.3 / 40.4%, clay 7.6 / 2.6 / 12.5%,
  gravel 0.5 / 0.9 / 3.8%, sand+red_sand 31.4 / 7.8 / 16.3%, sandstone 22.6 / 18.4 / 27.1%,
  **stone 0.0% and astral_basalt 0.0% on all three** (before: stone 51–81%, astral 2.7–9.9%).
  Oases 0.03–0.05% of window columns. Spec: `docs/spec/BARREN.md` rewritten.

## Tests / builds
- `compileJava`, `compileTestJava`: PASS.
- `fastTest --tests "*VolcanicAuditTest*" --tests "*BarrenAuditTest*"`: PASS (audits rewritten).
- Full `fastTest`: 627 tests, **1 failed** — `Act6HabitabilityContentTest.
  habitablePlanetsAndMoonsReallyExistAndAreConsistent` (`habitable=0 sterile=20`); unrelated to
  this pass (habitability/planet-type physics, not materials/terrain) — pre-existing WIP.
- Intentional contract change: `Act2SemanticContractTest` — `aBarrenWorldHasNoLifeNoErgAndNoSand`
  → `aBarrenWorldHasNoLifeAndIsBadlandsNotStone` (SAND/RED_DUST/SEDIMENTARY_ROCK now lead BARREN;
  ROCK/DARK_ROCK do not; calcite ban checked at material level for BARREN).

## Unfinished / not verified
- No in-game screenshots/client check (lava lake visuals, crater look, Barren sky haze).
- Chunk-block write paths are verified by code reading + pure-domain probes, not a live ChunkAccess
  test (none exists in the repo).
