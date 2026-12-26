# Worldgen chunk-generation crash — status

## Root cause (confirmed)

`PlanetChunkGenerator` holds ONE `WorldgenColumnSample columnSample` instance field. Chunk
generation workers share that generator, so several threads called
`surfaceCategoryAt` / `applyMaterialVariant` / `applyBoundaryDither` / `v3Column` on the SAME
`WorldgenColumnSample`. `WorldgenColumnSample.reset()` sets `provinceShares = null`; thread A
reset the sample while thread B was between the null/length check and the write in
`V3ColumnSampler.sampleGeology` (`out.provinceShares[i] = share`) →
`NullPointerException: Cannot store to double array because "out.provinceShares" is null`
→ `ReportedException: Exception generating new chunk` → server crash.

The same shared-instance pattern existed in every collaborator on the `fillFromNoise` path
(single sampler / shaper / variant tables shared by all workers, scratch kept in plain fields).

## All shared mutable state found and fixed

All converted to per-thread scratch (`ThreadLocal`), keeping the zero-allocation hot path and
identical numbers (pure functions of the column):

| File | Shared scratch (before) | Fix |
|---|---|---|
| `worldgen/planet/PlanetChunkGenerator.java` | `WorldgenColumnSample columnSample` (the crash) | `ThreadLocal<WorldgenColumnSample> columnSampleTl` + `columnSample()` accessor; used in `surfaceCategoryAt`, `applyMaterialVariant`, `applyBoundaryDither`, `v3Column` |
| `worldgen/planet/PlanetChunkGenerator.java` | `ensureProfile()` published `profile = p` FIRST, before `shaper`/`v3Sampler`/`columns`/`geology`/`surface` were written (double-checked locking could let a second worker skip init and read nulls) | `profile = p` now assigned LAST (volatile release of all resolved fields); same reorder in `from(...)` |
| `core/worldgen/biome/V3ColumnSampler.java` | `shaperScratch`, `macroScratch`, `provinceScratch` fields; shared `heightMemoKey`/`heightMemoValue` arrays (key/value pair could tear under concurrent eviction) | `ThreadLocal` for all four; memo wrapped in per-thread `HeightMemo` |
| `core/worldgen/terrain/TerrainShaper.java` | `macroSample`, `provinceWeights`, `elevationScratch`, `sampleScratch`, `envelopeScratch` | `ThreadLocal` for all five; `elevationScratch()` returns the thread's scratch |
| `core/worldgen/terrain/ProvinceTerrainModifier.java` | `double[] scratch` written by `sample(x,z)` | `ThreadLocal<double[]>` |
| `core/worldgen/terrain/MountainSystemField.java` | `double[] envelopeScratch` written by `sample(...)` | `ThreadLocal<double[]>` |
| `core/worldgen/hydrology/HydrologyField.java` | `ElevationScratch fillScratch` used in `buildTile` (called concurrently on tile-cache miss) | `ThreadLocal<ElevationScratch>`; `tileCache` was already `ConcurrentHashMap` |
| `core/worldgen/materials/MaterialVariantField.java` | `double[] weight`, `double[] channels` written per `index(...)` | `ThreadLocal<double[]>` for both |
| `core/worldgen/geology/GeologyColumns.java` | `macroScratch`, `provinceScratch` (shared via generator `columns`) | `ThreadLocal` for both |

Audited and found stateless / already thread-safe (no change): `ClimateField`, `BiomeMaskField`,
`SurfaceMaterialField`, `FeaturePlacementField`, `SubBiome`, `GeologicalProvinceMap` /
`ProvinceField` (caller-owned scratch), `MacroGeography` / `MacroSiteLattice` (lattice expanded
in constructor), `ElevationField` / `DuneMorphologyField` / `GlacierFlowField` / `LandformField`,
`MaterialZoneMap`, `PlanetMaterialRoleSelector`, `CrystalZones`, `SurfaceStrata`,
`PlanetFeaturePlacer` (no mutable statics). `DesertPlainField.THRESHOLDS` is a
`ConcurrentHashMap`.

## Files changed

- `src/main/java/com/modscreating/unlimitedspace/worldgen/planet/PlanetChunkGenerator.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/biome/V3ColumnSampler.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/terrain/TerrainShaper.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/terrain/ProvinceTerrainModifier.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/terrain/MountainSystemField.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/hydrology/HydrologyField.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/materials/MaterialVariantField.java`
- `src/main/java/com/modscreating/unlimitedspace/core/worldgen/geology/GeologyColumns.java`
- NEW `src/test/java/com/modscreating/unlimitedspace/core/worldgen/biome/V3ColumnSamplerConcurrencyTest.java`

## Test evidence

- `./gradlew compileJava compileTestJava --console=plain` → BUILD SUCCESSFUL.
- `./gradlew fastTest --tests "*V3ColumnSamplerConcurrencyTest*" --console=plain` → 2 tests PASSED:
  - `concurrentSampleColumnOnSharedSamplerIsThreadSafeAndDeterministic` — one shared
    `V3ColumnSampler`/`TerrainShaper` hammered by 4 threads x 6 rounds x 64 columns with
    per-thread `WorldgenColumnSample`; asserts no NPE and every key field equals the
    single-threaded baseline.
  - `concurrentMaterialVariantIndexOnSharedTableIsDeterministic` — shared `MaterialVariantField`
    `index()` from 4 threads; every variant index equals the single-threaded baseline.
- `./gradlew fastTest --tests "*PlanetColumnScratchIsolationTest*" --console=plain` → PASSED
  (existing DH probe still reproduces the shared-sample race by design and passes).

## Risk / notes

- No gameplay/number changes intended: all scratch objects are overwritten in place exactly as
  before, only their ownership moved from per-generator to per-thread; no formulas touched.
- Per-thread `HeightMemo` is 4096 longs + 4096 ints (~48 KB) per chunk-worker thread; bounded by
  worker thread count and acceptable.
- `ensureProfile()` now publishes `profile` last, closing a second (startup) race where a worker
  could observe `profile != null` while `shaper`/`v3Sampler`/`columns` were still null.
- Not run: full `test` suite / in-game client (per instructions); heavy audits were not re-run.
- Did not touch `compat/dh/**`, `command/**`, `nav/**`, `client/**`, `block/**`,
  `PlanetMaterialBlocks.java`, `PlanetType.java`.
