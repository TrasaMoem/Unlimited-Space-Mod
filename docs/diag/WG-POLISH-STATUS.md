# WG POLISH — STATUS (CRYSTAL visual rework + ROCKY palette rework)

Seed 19234, branch act-o WIP untouched (no checkout/reset/stash/revert). No client launched.
Audits: `docs/diag/R1-CRYSTAL.txt`, `docs/diag/WG-PASS-B.txt`.

## 1) CRYSTAL — from "grey stone hills" to crystal language

Files: `core/worldgen/features/CrystalZones.java`, `core/worldgen/materials/VanillaMaterials.java`
(+`van.purple_glass`), `worldgen/planet/PlanetChunkGenerator.java`,
`worldgen/planet/PlanetFeaturePlacer.java`, `core/worldgen/terrain/TerrainShaper.java`,
`tools/CrystalAudit.java`, `tools/CrystalAuditTest.java`.

- **Zone blankets are saturated crystal mosaics**, not one flat block. Each zone has a coherent
  3-block palette (dominant / secondary / glow accent, ~55-60 / 33-40 / 3-7% measured) chosen by
  a domain-warped two-octave field (`CrystalZones.zoneVariantIndex`), read identically by the
  generator and the audit. `smooth_quartz` is no longer the selenite blanket.
  - selenite: `us.crystalstone` + `van.quartz` + `van.cyan_glass` (pale blue glass)
  - amethyst: `van.amethyst` + `van.purple_glass` (new `minecraft:purple_stained_glass`) + `van.budding_amethyst`
  - azure: `us.prismstone` + `van.cyan_glass` + `us.luminite_rock`
  - rose: `van.pink_glass` + `van.quartz` + `us.crystalstone`
- **Zone regions** `CELL_BLOCKS` 320 -> 256: measured avg region 278 / 291 / 278 blocks, longest
  runs 266-646 blocks (target 200-700), zone shares ~22-28% each, 4 distinct hues.
- **Crystal growth dominates the silhouette** (constants shared in `CrystalZones`):
  - spire clusters 62-74 -> **174-185 /km²**, 4-10 shards (was 3-6), 15-50 blocks tall (was
    10-37), tilt 10-40° (was 6-24°), brighter crystal palette + glowing core heart per cluster;
  - hex column fields 25-27 -> **70-73 /km²**, radius 5-10, height 4-16, crystal alt blocks + glow caps;
  - terraced pools 22-29 -> **41-56 /km²**, rim now `quartz_block` (not smooth quartz), flatness gate 10->12;
  - cliff glow accents 4.5% -> 6% per steep column, zone glow now `us.luminite_rock` on
    selenite/azure/rose, `budding_amethyst` on amethyst.
- **Terrain**: `TerrainShaper.plateauBenchesAllowed()` now returns false for
  `crystalAbundance >= 0.60` (the `PlanetSurfaceMode.CRYSTAL` threshold), removing the staircase
  bench quantisation on crystal surfaces.
- **Audit (extended)**: reports crystalline vs non-crystalline surface share (100.0% / 0.0% on
  all 3 worlds), per-zone hue + block names, per-zone block mix, clusters/km² + shard/height/tilt
  range, columns/km², pools/km², region lengths. `CrystalAuditTest` asserts all targets.
- Note: calcite was left out of the selenite palette on purpose (spec forbids calcite as leading
  crystal surface and it is grey-white, the very look being fixed); `crystalstone`/`quartz`/pale
  blue glass carry the white zone.

## 2) ROCKY — away from plain grey stone

Files: `core/worldgen/materials/MaterialVariantField.java`,
`worldgen/planet/PlanetChunkGenerator.java`, `tools/PassBAudit.java`, `tools/PassBAuditTest.java`,
`tools/PassBProbe.java`.

- **Plain stone damped** (`van.stone` x0.18 on rocky), grey province lifted onto
  `andesite` / `tuff` / `gravel` / `dripstone`; `tuff`, `gravel`, `dripstone` admitted to the
  rocky surface candidate set (local `rockyTextural` rule; family gate untouched).
- **Rocky surface table** reordered (`rockyPriority`: grey textural rocks -> terracotta/sandstone/
  ochre/rust beds -> dark rock -> stone last) and cap 10 -> 14; stronger province contrast
  (0.50..1.50 vs 0.60..1.40).
- **SOIL/SEDIMENT on rocky** admit andesite/dripstone/gravel and boost rock families x3 so a
  rocky world's deposit/soil columns still lead with rock (keeps `RockyIdentityContract`).
- **Strata** (`PlanetChunkGenerator.rockyBandState`): 6-block beds (target 4-8), 11 contrasting
  colours (red/white/terracotta/light_gray/brown/orange/yellow terracotta, sandstone,
  red_sandstone, rustrock, basalt) — plain stone removed from the band palette.
- **Audit**: now reports `plainStone=` share; `PassBAuditTest` asserts plain stone < 15% and
  distinct blocks >= 15 for every audited rocky world. PassBAudit now uses `p.materialSeed()`
  (the generator's facies seed) instead of `p.planetSeed()`, so audit and game agree.
- **Before -> after** (3 rocky worlds):
  - plain stone 20.7 / 11.0 / 1.9% -> **0.0 / 0.4 / 0.0%** (target < 15%)
  - distinct blocks 12 / 19 / 13 -> **16 / 20 / 15** (target >= 15)
  - provinces rust-red 17.3 / 4.4 / 12.6% -> **31.7 / 18.6 / 38.4%**; ochre 28.7 / 38.4 / 44.0% ->
    **51.0 / 53.0 / 49.8%**; grey-brown 25.4 / 56.6 / 35.2% -> **15.5 / 28.4 / 7.4%**;
    basalt 28.7 / 0.6 / 8.2% -> **1.8 / 0.1 / 4.4%**
  - world 1 blocks now yellow_terracotta 29.4, light_gray 14.7, orange 12.5, brown 11.6,
    gravel 11.2, red_terracotta 7.4, sandstone 6.4, tuff 3.7, basalt 1.8, andesite 0.6 ...
  - world 3 now yellow_terracotta 27.2, brown 16.2, orange 13.2, light_gray 12.2, sandstone 9.8,
    red_terracotta 8.9, gravel 5.7, basalt 4.0, tuff 1.1, andesite 0.6 ...
  - `RockyIdentityContractTest` PASS.

## Tests / builds
- `compileJava`, `compileTestJava`: PASS.
- `fastTest --tests "*CrystalAuditTest*" --tests "*PassBAuditTest*"`: PASS (extended assertions).
- `worldgenTest --tests "*RockyIdentityContractTest*" --tests "*MaterialCatalogTest*"`: PASS.
- `worldgenTest` filters MaterialSpatialVariation / MaterialSemanticCoherence /
  MaterialSemanticDistribution / ColdRockyIdentity / ActCRealWorldIdentity / PlanetAdmissibility: PASS.
- `worldgenTest` filters Act2SemanticContract / PaletteSemanticsContract / ProvinceCoherence /
  ActCIceShellSpread / TerrainShaper: 24 passed, **2 failed, both pre-existing & untouched code**:
  `PaletteSemanticsContractTest.everyResolvedRoleMaterialIsSemanticallyAdmissible`
  (palette SOIL -> `rocky.subsurface` fallback on 5 SOLID_ROCKY worlds; PlanetGeologyPalette
  untouched) and `ProvinceCoherenceTest.spireEligibilityIsAContinuousGeologyDrivenIntensity`
  (`crystalIntensity` constant on planet 0,0; GeologicalProvinceContext untouched).
- Intentional test/tool changes: `CrystalAuditTest` (targets asserted), `PassBAuditTest` (rocky
  stone/distinct targets asserted), `PassBAudit` (materialSeed + plainStone), `PassBProbe`
  (materialSeed, world {4,0} + role dump). No existing contract was weakened.

## Unfinished / not verified
- No in-game client/screenshot verification (not launched per instructions): spire/column/pool
  visual density, zone hue separation and strata visibility are verified by audit/code only.
- Chunk-block write paths are verified by code reading + pure-domain audits, not a live
  ChunkAccess test.
