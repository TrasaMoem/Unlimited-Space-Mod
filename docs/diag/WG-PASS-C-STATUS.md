# WG PASS C — STATUS (DESERT shade biomes + BARREN cracked hardpan plates)

Working tree act-o left uncommitted (no checkout/reset/stash). `compileJava` / `compileTestJava` PASS.

## R1 DESERT — sand-shade biomes, sand-only, quicksand in vanilla biome
- New authority `core/worldgen/terrain/DesertShadeField`: domain-warped Voronoi (CELL 512, 3x3
  hash sites, warp ±115+±34 blocks), 6 shades (vanilla_sand, red_sand, pale_sand, amber_sand,
  rust_sand, dark_sand), weighted 22/16/18/16/15/13%. Each shade has a dune and a flat-ripple
  variety (merged old `dune_plain`; flat split still `DesertPlainField` ~36%).
- `BiomeMaskField`: 12 shade candidates (`vanilla_sand_dunes`, `red_sand_erg`, `dark_sand_dunes`,
  `amber_dunes`, `rust_sand_dunes`, `pale_sand_plains`, ... + `*_plain`), admissible ONLY on
  SOLID_DESERT; shade bias uses edge confidence (0 at border → continuous scores). Mapped to
  DESERT_THEME in `PlanetBiomeIdentity`.
- `MaterialVariantField`: curated sand-only tables per desert role (6 shades + sandstone; shades
  only for SEDIMENT/SOIL; sandstone for MOUNTAIN/CRATER/GEOTHERMAL/CRYSTAL/...). `index()` picks
  the shade's sand directly from DesertShadeField (+ rare coherent sandstone streak).
- `MaterialSemantics`: desert whitelist (`isDesertSurfaceMaterial`), SOIL/CRATER/CRYSTAL desert
  clauses allow only sand/sandstone. `MaterialRules.coherentForSurface(DESERT)` = whitelist.
  `PlanetGeologyPalette`: desert palette legalize whitelist + sand/sandstone fallback.
  `SurfaceMaterialField`: no CRYSTAL role on desert. `PlanetMaterialPalette.desert()` sand-only.
- `PlanetChunkGenerator`: dune override disabled + theme veto skipped on desert (shade authority owns).
- Quicksand: `DesertLandforms` cell 72, prob 0.80, radius 4–14, warped 14+31 blk border;
  `applyDesertFeatures` places ONLY in vanilla-sand shade biome (DesertShadeField == VANILLA).
- Audit (`PassCAuditTest` → `docs/diag/WG-PASS-C.txt`), seed 19234, 3 desert worlds:
  nonSandShare **0.00%** all; in-biome dominant shade **98.6–100%**, sand-family 100%; all 6
  shades present per world (regionStats 4096²: avgAcross 280–652 blk); flatShare 33.4 / 42.4 /
  14.0% (window-dependent; global mask 36%); quicksand inside vanilla biome **4.62 / 4.89 /
  4.40%** (outside vanilla = not placed). Blocks: sand ~21–26%, red_sand 13–19%, pale 15–17%,
  amber 14–19%, rust 12–16%, dark 12–14%, sandstone 0.4–0.8%.
- `PassCAuditTest` PASS (asserts 0% non-sand, dom ≥85, quicksand 3–6.5%, flat mean 25–45%,
  avgAcross ≥200 blk).

## R2 BARREN — cracked hardpan plates
- New authority `core/worldgen/terrain/BarrenPlateField`: 3x3 hash Voronoi CELL 32, jitter,
  warp ±5.75+±1.25 blk; plates 12–40 across; flat tops −1..+2 blk; upturned rims ≤0.85 blk;
  cracks half-width 0.34–0.66 (1 blk, sometimes 2), depth 2–4 blk; packed sample gives crack
  flag/depth/variant, cell hash, top, rim. One authority for terrain relief + material mosaic.
- `ElevationField`: `barrenField` = plates + rare gated mesas (15–20%) − canyons + small dune
  patches (≤4 blk) + craters (32%); level4 ×0.12, duneRelief ×0.30 on barren.
- `MaterialVariantField.barrenTableFor`: curated hardpan tables per barren role; crack variants
  (`van.deepslate`, `us.astral_basalt`) appended last (weight 0), returned only in cracks; plate
  material chosen by plate cell hash (mosaic). `barrenTint` rewritten for hardpan weights.
  `PlanetChunkGenerator`: theme veto skipped on barren.
- `MaterialSemantics`: `isBarrenHardpanMaterial` / `isBarrenCrackMaterial`; `MaterialRules`
  coherentForSurface(BARREN) = hardpan whitelist; `PlanetGeologyPalette`: curated hardpan role
  picks + palette whitelist (CRYSTAL keeps crystalline identity); `PlanetMaterialPalette.barren()`
  clay/sandstone; `PlanetColorTheme.BADLANDS_THEME` repurposed to HARDPAN weights (GRANULAR 3.4,
  PALE_STONE 3.2, RED_ROCK 1.9, GLASSY 1.45, STONE 0.30, DARK_STONE 0.05), requiredRole=GRANULAR.
- `BarrenLandforms`: added `boulderHeightAt` / `screeAt`; `applyBarrenFeatures` places sparse dry
  boulders (1–2 blk) + gravel scree patches on plates (never in cracks); oasis unchanged.
- Audit (`BarrenAuditTest` → `docs/diag/WG-PASS-C-BARREN.txt`), seed 19234, 3 barren worlds:
  plates **86.0–86.2%**, cracks **13.8–14.0%**, mean crack depth 2.93–2.95; nonHardpan / stone /
  astral_basalt on open surface **0.00%**; plate cells meanAcross 28.0–28.4 blk, p10/p50/p90
  10.9–11.1 / 30.7–31.1 / 34.8–35.1; H_P90P10 34–101; plate blocks cracked_clay 21.8–35.9%,
  salt_crust 7.9–12.1%, rustrock 8.3–10.1%, sandstone 8.3–10.4%, impactite 4.6–7.2%, mud
  4.4–9.3%, muted terracottas ~15–18% total, gravel 2.9–3.9%, sand ~3–4%.
- `docs/spec/BARREN.md` updated.

## Tests run
- `./gradlew fastTest --tests "*PassCAuditTest*" --tests "*BarrenAuditTest*"` PASS.
- `./gradlew worldgenTest --tests "*PaletteSemanticsContractTest"` PASS (after barren CRYSTAL palette fix).
- `./gradlew fastTest --tests "*Act2SemanticContractTest" --tests "*Act3ForestAmbienceTest"` PASS.
- `worldgenTest` batch: MaterialCatalogTest, PlanetColorThemeTest, PlanetMaterialSelectorTest,
  V3ArchitectureGuardV31Test PASS. `RelaxedPathRespectsFamilyGateTest` FAILS on pre-existing
  SOLID_ROCKY gravel/rockyTextural issue (not touched by this pass; see report).
- `auditTest` MaterialSemanticCoherenceTest + MaterialSemanticDistributionTest: run pending.

## Files changed
main: `terrain/DesertShadeField.java` (new), `terrain/BarrenPlateField.java` (new),
`terrain/ElevationField.java`, `biome/BiomeMaskField.java`, `materials/MaterialVariantField.java`,
`materials/MaterialSemantics.java`, `materials/MaterialRules.java`,
`materials/PlanetColorTheme.java`, `materials/PlanetMaterialPalette.java`,
`materials/PlanetBiomeIdentity.java`, `materials/SurfaceMaterialField.java`,
`geology/PlanetGeologyPalette.java`, `features/DesertLandforms.java`,
`features/BarrenLandforms.java`, `worldgen/planet/PlanetChunkGenerator.java`,
`worldgen/planet/PlanetFeaturePlacer.java`.
test: `tools/PassBAudit.java` (desert metrics), `tools/PassCAuditTest.java` (new),
`tools/BarrenAudit.java` (rewritten), `tools/BarrenAuditTest.java` (output path).
docs: `docs/spec/BARREN.md`, this file.
