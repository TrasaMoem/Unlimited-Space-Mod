# WG PASS B — STATUS (ROCKY / ICED / DESERT / FOREST)

Seed 19234, systems 0..79, 3 worlds per type. Branch act-o WIP untouched (no checkout/reset/stash).
No client launched. Audit: `docs/diag/WG-PASS-B.txt` (after), `docs/diag/WG-PASS-B-before.txt` (before),
tool `tools/PassBAudit` + `PassBAuditTest` (`./gradlew fastTest --tests "*PassBAuditTest*"`).

## R4 — FOREST (100% water fixed)
- **Root cause**: `PlanetWaterProfile.create` derives sea = `baseHeight + amp*(2*coverage-1)` assuming a
  uniform height histogram centred on baseHeight. The composed terrain is NOT centred there (valley
  carving, basins, glacial troughs pull the median 10-30 blocks below base). Measured below-sea share
  47.3 / 71.6 / 81.0 % at waterCoverage 0.485 / 0.461 / 0.439 -> 19-53% land (user saw "all water").
- **Fix**: `PlanetWaterProfile.effectiveSea(heights, surface, analyticSea, coverage)` — ONE authority
  used by `PlanetChunkGenerator.ensureProfile` and the audit. FOREST sets sea at the world's own
  terrain quantile `clamp(waterCoverage, 0.30, 0.42)`.
- **Before -> after**: water 47.3/71.6/81.0% -> **43.1/37.1/39.7%**; land 52.7/28.4/19.0% -> **56.9/62.9/60.3%**.
  Biomes forest/temperate_lowlands/steppe; `Act3ForestAudit` PASS (both forest worlds vegetation=YES ->
  `applyForest` runs on land `h > sea`).

## R2 — ICED (flat ice sheet reworked)
- **Root cause**: frozen water phase (SOLID -> `packed_ice`) filled every column below the analytic sea
  line: 68.4 / 45.7 / 98.8 % of the world was a perfectly flat packed-ice sheet at sea level. Materials
  were packed_ice 22-36%, frost_soil 12-29%, blue_ice **0.1-0.3%**, snow 1.5-2.8%.
- **Fix**: `effectiveSea` for SOLID_ICE = 7th percentile of the terrain (frozen lakes only);
  `ElevationField.crevasseField` (narrow fissure lines carved into LEVEL 2, published on the glacial
  channel); `van.blue_ice` gets PRIMARY_SURFACE (rarity 0.35->0.22); `MaterialVariantField` ice-shell
  lifts (blue_ice x1.55, snow x2.40, cryoclast/deepslate x1.20).
- **Before -> after**: frozen flat sheet (belowSea) 68.4/45.7/98.8% -> **7.1/6.9/6.4%**; blue ice 0.1/0.3/0.1%
  -> **27.2/30.7/13.6%**; snow 2.8/1.5/2.0% -> **10.5/9.0/8.5%**; rock outcrop (deepslate/cryoclast/etc.)
  15.0/18.3/4.1% -> 16.1/18.7/4.5% (unchanged to slightly up); rugged cells 97.7-100%; P90P10 111/169/91.

## R3 — DESERT (shades, flat-dune biome, quicksand, borders)
- **New materials** (catalog): `us.pale_sand` (SAND_PALE), `us.amber_sand` (SAND_PALE),
  `us.rust_sand` (SAND_RED -> RED_DUST), `us.dark_sand` (SAND_DARK), `us.quicksand` (SAND_DARK, ACCENT
  only so it never enters a role table). `CUSTOM_COUNT` 14 -> 19. SOLID_DESERT already admits
  SAND/RED_DUST; `us.rust_sand` (RED_DUST) is also legal on iron-rich SOLID_ROCKY.
- **Orange-blob circles / stepped edges**: root cause was the desert shade selection indexing the plain
  `MaterialZoneMap.facies*` value-noise level sets (rounded blobs around lattice corners, smooth-stepped
  rim). `MaterialVariantField.desertFaciesAt` now uses a 2-octave domain-warped (±150 blocks) 4-octave
  fBm (560/210/78/29 blocks) passed through a logistic CDF (uniform-ish shade shares, continuous border).
  Desert variant cap 6 -> 10, shades ordered first. Measured after: 5-46 connected components per
  1536-block window per shade, largest component 7-26% of that shade, circularity 4πA/P² 0.15-0.28
  (irregular; a circle is 1.0). All 7 shades present: 7-18% each (sand/red_sand/red_dust/pale/amber/rust/dark).
- **Flat dune plain biome**: `BiomeMaskField` candidate `dune_plain` + `DesertPlainField` (domain-warped
  mask, adaptive 64th-percentile threshold -> 36% of area, shared by terrain and biome). In
  `ElevationField` the mask damps L0/L1/edifice/background/dune relief by 62-92% and adds
  `dunePlainRipple` (1-4 block wind ripples + occasional 2-3 block barchans). Also fixed: desert
  `dune_sea`/`arid_rock` were filtered out by `adm.dunesPossible()` (near-vacuum pressure), so every
  desert was 100% `rocky_highland`; allowed on SOLID_DESERT in `BiomeMaskField.admissible`.
  Before -> after: dune_plain **28.7 / 40.5 / 10.7%** (third world's 1536-block window sits inside an
  erg; global mask share 36%); dune_sea 71.3/59.3/88.0%; low-relief cells 0.9/3.5/4.6% -> 17.4/23.8/38.0%.
- **Quicksand**: `DesertLandforms` (cell 80, p=0.45, radius 4-12, 14-block warped border) +
  `PlanetFeaturePlacer.applyDesertFeatures`: surface block = `unlimitedspace:quicksand`, same sand shade
  kept in the two blocks below; placed in `dune_plain` always, outside it 1 patch in 4. Measured patch
  share 1.88-2.17% of the desert map (~1% placed after the outside-plain gate; ~2% inside the plain).

## R1 — ROCKY (provinces, strata, landforms, craters, boulders)
- **Terrain**: `ElevationField.rockyField` (mesas/buttes terraced at 0.16A, wind-aligned yardang ridges
  ~160 blocks spacing, canyons cut 0.55A, large+small impact craters) routed through LEVEL 2 (the
  channel `TerrainShaper` applies; `out.background` is still dead in the live composer). `rockyField`
  is damped to 0 by organic cover as before.
- **Strata**: `PlanetChunkGenerator.rockyBandState` — below the surface cover, ROCKY columns fill with
  tilted (~3°) gently warped 4-block bands of terracotta / red_sandstone / stone / light_gray_terracotta
  / brown_terracotta / andesite / rustrock / basalt (visible on canyon walls & mesa cliffs).
- **Materials**: `MaterialVariantField` rocky colour provinces (rust-red / grey-brown / ochre, warped
  ~1400-block field) boost matching materials; ochre/red beds (terracotta*, sandstone) enter the
  PRIMARY/SECONDARY variant table through a SOLID_ROCKY-only SEDIMENTARY_ROCK exception (the
  `MaterialSemantics` family rule is untouched); rocky cap 10.
- **Features**: `RockyLandforms` + `PlanetFeaturePlacer.applyRockyFeatures`: boulder fields (0.09-0.13%
  of columns) and irregular basalt/astral_basalt patches (0.88-1.08%).
- **Before -> after** (3 rocky worlds): P90P10 60/62/157 -> **66/66/161**; std 23.8/27.4/58.9 ->
  **26.4/28.5/60.4**; cliff-edge share 49.2/55.2/63.8% -> **67.3/64.0/70.0%**; meanSlope 0.084/0.088/0.109
  -> 0.117/0.110/0.133; provinces rust/red 17.3/12.6/4.4%, ochre 28.7/44.0/38.4%, grey-brown
  25.4/35.2/56.6%, basalt 28.7/8.2/0.6%; distinct surface blocks 8-19 (stone/andesite/deepslate/basalt/
  astral_basalt/rustrock/terracotta colours/sandstone/red_sand/rust_sand/red_dust). `RockyIdentityContract`
  still passes (rock families lead).

## Tests / builds
- `compileJava` PASS.
- `fastTest` (full): **631 tests, 1 failed** — `Act6HabitabilityContentTest.habitablePlanetsAndMoonsReallyExistAndAreConsistent`
  (`habitable=0 sterile=20`). Diagnosed: at its seed 20260000 EVERY planet (incl. an OCEAN world) is
  rejected by `HabitabilityValidator` with WATER_PHASE/PRESSURE (and often TEMPERATURE) — a systemic
  planet-property/habitability issue outside worldgen, not a material/terrain regression. Left as
  pre-existing WIP. (The CRYSTAL archetype did shift the planet-type roll: seed-0 world `{7,2}` is now
  BARREN; it is the only reason `ActCIceShellSpreadTest` needed its fixture updated.)
- `worldgenTest` targeted: RockyIdentityContract PASS; ActCIceShellSpreadTest PASS; MaterialCatalogTest
  PASS; PlanetAdmissibilityTest PASS; ActFDuneIdentityScopeTest PASS; ColdRockyIdentityTest PASS;
  ActCRealWorldIdentityTest PASS; Act3ForestAmbienceTest PASS.
- `auditTest` targeted: Act3ForestAudit PASS; ActKIcedGlacier PASS; ActJDesertRelief PASS.
- Intentional test changes: `MaterialCatalogTest` custom count 14 -> 19; `ActCIceShellSpreadTest`
  fixture world `{7,2}` -> `{24,0}` (real SOLID_ICE world at seed 0 in the same degenerate band).

## Files changed (Pass B)
main: `core/worldgen/PlanetWaterProfile.java`, `biome/BiomeMaskField.java`,
`materials/CustomMaterialsExtra.java`, `materials/MaterialCatalog.java`,
`materials/MaterialVariantField.java`, `materials/VanillaMaterials.java`,
`terrain/ElevationField.java`, `terrain/DesertPlainField.java` (new), `features/DesertLandforms.java`
(new), `features/RockyLandforms.java` (new), `worldgen/planet/PlanetChunkGenerator.java`,
`worldgen/planet/PlanetFeaturePlacer.java`.
test: `tools/PassBAudit.java`, `tools/PassBAuditTest.java`, `tools/PassBProbe.java` (new),
`core/worldgen/ActCIceShellSpreadTest.java`, `materials/MaterialCatalogTest.java`.

## Unfinished / debt
- No in-game visual check: quicksand, boulders, basalt patches and strata bands are verified by code
  reading + pure-domain probes, not by a live `ChunkAccess` test (none exists in the repo).
- ROCKY ochre beds rely on the SOLID_ROCKY-only SEDIMENTARY_ROCK exception in `MaterialVariantField`;
  promote to a formal rule if the variant gate is audited again.
- `ElevationField.out.background` is still not consumed by `TerrainShaper` (pre-existing: BARREN
  badlands / VOLCANIC ash background fields are dead in the live composer). ROCKY and ICED were routed
  through LEVEL 2 instead; worth a dedicated follow-up.
- Adding 5 catalog entries changed `weightedPick` order -> some planet palettes shifted (e.g. ROCKY
  `system_0000_planet_01` surface andesite -> astral_basalt). Targeted contracts pass; a full
  `finalTest` was not run.
- DESERT dune_plain share is local-window dependent (10.7% in one erg-centred window, global 36%).
