# Distant Horizons 3.5.0 compatibility for Unlimited Space planet worlds

Status: implemented; in-game verification found 3 defects (generator-scratch race, chunk-gen crash,
DH Y-origin mismatch), all fixed on the compat side (see section 6). Compile + headless tests pass.
Scope: `PlanetChunkGenerator` dimensions (`unlimitedspace:planet/*/surface` and the moon surface
generator, which also uses `PlanetChunkGenerator`). Other space dimensions (orbit/space/star/
asteroid) are untouched.

## 1. What DH does with a non-vanilla chunk generator (root cause)

All references are inside `devmods/DistantHorizons-3.5.0-1.21.1-fabric-neoforge.jar` (DH 3.5.0).

| DH class | Behaviour |
| --- | --- |
| `common/wrappers/worldGeneration/DhChunkGenerator_neoforge` | Constructor checks the level generator with `instanceof NoiseBasedChunkGenerator / DebugLevelSource / FlatLevelSource`. Anything else logs `Unknown Chunk Generator detected: [<class>], Distant Generation May Fail!` + the `PRE_EXISTING_ONLY` hint, then continues with generic code that assumes a noise-based density function. This is only a warning, not the failure itself. |
| `common/wrappers/worldGeneration/roughSurface/...` (`RoughChunkGeneratorWrapper_neoforge`, `DhRoughSurfaceHeightFinder_neoforge`, `DhRoughSurfaceDensitySampler_neoforge`) | Generic fallback ("rough surface"): samples the generator's noise/density router to find height. For `PlanetChunkGenerator` (analytic shaper, no vanilla density router) the log shows `No caveless density candidates found, using final density` and the sampled surface is meaningless -> empty/garbage far plane. |
| `core/generation/DhWorldGenerator` | DH's own `IDhApiWorldGenerator` for a level. `getPriority()` returns `-1`; `generateLod` splits `detailLevel < 0` (API arg is `sectionDetail - 6`) -> `generateChunksAsync` (threaded chunk gen, `NoiseBased`-oriented) and coarse levels -> `roughGenerator`. |
| `core/level/ServerLevelModule$LodRequestState.createRetrievalQueue` | On first world-gen request it asks `WorldGeneratorInjector.INSTANCE.get(levelWrapper)`; if an override is already bound it uses it, otherwise it instantiates `DhWorldGenerator` and binds it with priority `-1`. The resulting `WorldGenerationQueue` keeps that generator instance for the level's lifetime. |
| `coreapi/DependencyInjection/WorldGeneratorInjector` + `OverrideInjector` + `api/methods/override/DhApiWorldGeneratorOverrideRegister` | Per-level-wrapper override map. `IDhApiOverrideable.getPriority()` defaults to `10`, which beats `DhWorldGenerator`'s `-1`. An override must be registered **before** the first generation request; `DhApiLevelLoadEvent` fires synchronously right after `new DhServerLevel(...)`, while `LodRequestModule`'s ticker sleeps 500 ms before its first tick (`LodRequestModule.tickLoop`), so registering in that event wins the race (this is also the pattern DH's own `fabric/testing/TestWorldGenBindingEvent` uses). |
| `core/worldGeneration/queues/WorldGenerationQueue.startGenerationEvent` / `startApiDataSourceGenerationEvent` | With `IDhApiWorldGenerator.getReturnType() == API_DATA_SOURCES` every requested LOD level calls `generateLod(chunkX, chunkZ, sectionX, sectionZ, detailLevel, dataSource, mode, executor, consumer)`. `detailLevel` is the API detail level (`sectionDetailLevel - 6`; `0` = 1 block per data column, each step doubles the column width). |
| `core/dataObjects/fullData/sources/FullDataSourceV2` + `core/dataObjects/transformers/LodDataBuilder` | The data source always has `getWidthInDataColumns() == 64` (64 x 64 columns). `setApiDataPointColumn(x, z, list)` reverses the list into top-down order, validates it (`validateOrThrowApiDataColumn`: every point `detailLevel == 0`, `bottom < top`, height in `1..6095`, contiguous with no gaps/overlaps) and converts absolute block Y ranges. |
| `common/wrappers/block/BlockStateWrapper_neoforge` | Block states are serialized as `namespace:path` or `namespace:path_STATE_{prop:value}{prop2:value2}` (properties sorted by name). `IDhApiWrapperFactory.getDefaultBlockStateWrapper(serial, levelWrapper)` parses exactly that format. |
| `common/wrappers/block/ClientBlockStateColorCache_neoforge` | LOD colours are computed client-side from the block model's quad texture average (tinted quads use biome tint; optional `DhApiBlockColorOverrideEvent`). No colour registration is required for our blocks as long as their models/textures resolve; the only missing-state warning in the current log is vanilla `minecraft:snow_layer`. |

Why the user saw an empty far plane + wrong colours: DH never used `PlanetChunkGenerator`'s surface
data at all. It ran its density-based rough-surface fallback, which cannot evaluate our analytic
`surfaceHeight` / material-zone worldgen.

## 2. What was implemented

New package `src/main/java/com/modscreating/unlimitedspace/compat/dh/`:

* `DistantHorizonsCompat.java` - entry point. Registers a `DhApiLevelLoadEvent` listener via
  `DhApiEventRegister.on(...)`. On each level load it takes `event.value.levelWrapper`, checks
  `getWrappedMcObject() instanceof ServerLevel` and `getChunkSource().getGenerator() instanceof
  PlanetChunkGenerator`, creates a `DhPlanetWorldGenerator` and calls
  `DhApi.worldGenOverrides.registerWorldGeneratorOverride(levelWrapper, generator)`.
  Only loaded when `ModList.get().isLoaded("distanthorizons")`.
  * **Runtime dynamic levels (R26 fix):** DH only learns about server levels through NeoForge's
    `LevelEvent.Load` (`neoforge/NeoforgeServerProxy.serverLevelLoadEvent` ->
    `ServerLevelWrapper_neoforge.getWrapper(level)` -> `ServerApi.INSTANCE.serverLevelLoadEvent`).
    Levels created later by Dynamic Dimensions (`DynamicDimensionRegistryImpl.createDynamicLevel`
    -> `MinecraftServerMixin.registerLevel`) never fire that event and only fire DD's
    `DimensionAddedCallback`, so DH never created a `DhClientServerLevel`
    (`Started DhClientServerLevel for [...]`) for them and its `DH-Request Module Ticker` never ran.
    There is no public DH API to add a level at runtime; the supported internal entry point is
    `ServerApi.serverLevelLoadEvent(IServerLevelWrapper)`, which calls
    `DhServerWorld/DhClientServerWorld.getOrLoadLevel(wrapper)`, creates the DH level and fires
    the normal `DhApiLevelLoadEvent` handled above.
    `DistantHorizonsCompat.register()` now also registers a `DimensionAddedCallback`: for every
    level whose generator is `PlanetChunkGenerator` it calls
    `ServerLevelWrapper_neoforge.getWrapper(level)` and `ServerApi.INSTANCE.serverLevelLoadEvent`
    (identity-deduped per `ServerLevel`). If DH's server world is not loaded yet the level is
    queued and forwarded from a `DhApiWorldLoadEvent` listener; `DhApiWorldUnloadEvent` clears
    the sets. No `worldgen/**` file is touched by this hook.
* `DhPlanetWorldGenerator.java` - implements `IDhApiWorldGenerator`:
  * `getReturnType()` = `API_DATA_SOURCES`, detail range `0..26` (same shape as DH's own
    `DhWorldGenerator` surface path), `runApiValidation()` = `true`.
  * `generateLod(...)` runs on DH's executor, iterates the 64 x 64 data columns of the tile at
    `API detailLevel`, samples the column centre block per data column
    (`tileMin = sectionCoord * 64 << detailLevel`, `columnCentre = tileMin + col * 2^detailLevel
    + 2^(detailLevel-1)`), and writes one `List<DhApiTerrainDataPoint>` per column.
  * Block wrappers are built with `DhApi.Delayed.wrapperFactory.getDefaultBlockStateWrapper(
    serialString(state), levelWrapper)` and cached per `BlockState`; air comes from
    `getAirBlockStateWrapper()`, biome from `getBiomeWrapper("minecraft:plains", levelWrapper)`
    (only used for tint; our blocks are not tinted). `serialString` reproduces DH's exact
    `ns:path[_STATE_{prop:value}...]` format.
  * All sampling is serialized on one monitor per resolver instance (see section 6: the resolver
    owns all of its scratch; it never touches the generator's sampling fields).
* `PlanetColumnResolver.java` - resolves one column from our existing worldgen without modifying
  `worldgen/**`:
  * **Private sampling pipeline (section 6 fix):** the generator's `shaper`, `columns`,
    `v3Sampler`, `columnSample` and `MaterialVariantField`s hold mutable scratch shared with
    chunk-gen / DH chunk threads. The resolver builds its own private `TerrainGenerator`,
    `TerrainShaper`, `GeologyColumns`, `V3ColumnSampler`, `ClimateField`, `BiomeMaskField` and
    `MaterialVariantField` tables from the immutable `PlanetWorldgenProfile` (same construction
    as `PlanetChunkGenerator.ensureProfile()`) and samples only through those, with its own
    `MacroSample`/`WorldgenColumnSample` scratch. The generator is read once at construction for
    its resolved-once palette tables/flags (`profile`, `planetZoneSurfaceStates`,
    `planetSurfaceStates`, `planetSubsurfaceStates`, `crystalZoneStates`, `duneSandAllowed`,
    `duneSandState`, `deepState`, `surface`, `subsurface`, `fluid`, `hasWater`, `seaLevel`,
    `isGasGiant`) and is never called during LOD generation.
  * Height: mirrors `surfaceHeight` with the private shaper:
    `shaper.surfaceHeight` -> `SeabedProfile.apply` -> clamp `[minY, maxBuildHeight - 1]`.
    Gas giants produce an all-air column.
  * Surface block: mirrors the per-column selection in `PlanetChunkGenerator.fillFromNoise`
    (province context via static `PlanetChunkGenerator.provinceContextOf`, macro sample,
    `PlanetMaterialRoleSelector.zoneAt`, micro-facies, sub-biome ecology role for zone 1,
    boundary dither, material variant, crystal zones, dune sand override, landform exposure)
    against the resolver's own scratch and variant tables.
  * Subsurface/deep: the generator's `deepState` (rock) if present; fluid: the generator's global
    fluid when `hasWater`, top = `min(seaLevel, topY - 1) + 1`.
  * If any reflective handle is missing (worldgen refactor) it degrades gracefully to the primary
    `surface`/`subsurface`/`fluid` fields and logs once; it never throws into DH threads.
* `DhLodTileMath.java` - pure coordinate math + vertical segment builder (no MC/DH imports):
  emits contiguous, non-overlapping **top-down** `[bottomY, topY)` segments `[h+1, topY)` air,
  `[h+1, fluidTop)` fluid (if sea above surface), `[h, h+1)` surface, `[minY, h)` deep; gas
  giants emit a single all-air column `[minY, topY)`. `topY = getMinY() + getGenDepth()` (384
  for planets, minY -64). `dhRelativeY(absoluteY, minY)` converts to DH's stored Y (section 6).

LOD height comes from `getBaseHeight`; LOD colour comes from the real per-column surface block
state (plugged into DH's `BlockStateWrapper` -> client texture-average colour cache), so province
zones, crystal regions, dunes, dune sand and rocky exposure keep their in-game materials.

Build change (`build.gradle`): added
`compileOnly files("devmods/DistantHorizons-3.5.0-1.21.1-fabric-neoforge.jar")` next to the
existing `localRuntime` line; updated the comment. Entry point: `UnlimitedSpace` constructor calls
`DistantHorizonsCompat.register()` inside `if (ModList.get().isLoaded("distanthorizons"))` +
try/catch, so the mod still runs when DH is absent (the compat package is never class-loaded).

## 3. Config changes

None required. Current `run/config/DistantHorizons.toml` already works with the override:

* `[common.worldGenerator] generatorPlan = "SURFACE_THEN_CHUNKS"`, `chunkGeneratorMode =
  "FEATURES"` -> distant generation is enabled; our API generator ignores the generator mode and
  always answers requests (note: setting `PRE_EXISTING_ONLY` does **not** disable our LOD
  generation; to disable DH on planets set `generatorPlan = "DISABLED"` or remove DH).
* `[client.advanced.graphics.fog] enableDhFog = true`, `colorMode = "USE_WORLD_FOG_COLOR"` -> DH
  fog takes the dimension's own fog colour from our `UnlimitedSpaceSurfaceEffects`, so the far
  plane fades to the planet's sky/fog colour. Height fog defaults stay tasteful; lower
  `farFogDensity`/`enableDhFog` if it looks too thick on airless worlds.
* `dimensionEnabledCloudRenderingCsv = "minecraft:overworld"` -> DH clouds only in the overworld,
  so they do not appear on planets.

Since Play.bat uses the same `run/` folder, these settings apply automatically.

## 4. Verification

* `./gradlew compileJava --console=plain` -> BUILD SUCCESSFUL.
* `./gradlew test --tests "com.modscreating.unlimitedspace.compat.dh.DhLodTileMathTest"` -> 13/13
  passed (tile/column coordinate math, top-down segment contiguity for dry/water/fluid-at-ceiling/
  submerged/floor/ceiling/clamped-surface/gas-giant columns, exhaustive no-overlap check for every
  surface Y, DH relative-Y range and height limit).
* `./gradlew test --tests "com.modscreating.unlimitedspace.compat.dh.PlanetColumnScratchIsolationTest"`
  -> passed. Pure-domain probe: concurrently resetting a shared `WorldgenColumnSample` inside
  `V3ColumnSampler.sampleColumn` reproduces the `provinceShares` NPE, while a sample owned by the
  caller (as `PlanetColumnResolver.columnScratch` now is) never throws.
* Runtime dynamic levels (in game): after `/usp typetest <type>` and teleport, `run/logs/latest.log`
  should show, in order:
  `[unlimitedspace][DH] forwarding runtime planet level to DH [unlimitedspace:planet/system_XXXX_planet_YY/surface]`
  `Started DhClientServerLevel for [...system_XXXX_planet_YY/surface...]`
  `[unlimitedspace][DH] LOD generator created for [unlimitedspace:planet/system_XXXX_planet_YY/surface]: ...`
  `[unlimitedspace][DH] planet LOD generator registered for [unlimitedspace:planet/system_XXXX_planet_YY/surface]`
  `[DH-Request Module Ticker [unlimitedspace:planet/system_XXXX_planet_YY/surface] ...]` activity
  and no `[unlimitedspace][DH] planet column resolve failed` warning.

In game (singleplayer or LAN on the same `run/` folder):

1. Launch, enter a world, travel to a planet surface, wait for the "Loading terrain" to finish.
2. Look at `run/logs/latest.log`: after loading, expect
   `[unlimitedspace][DH] registered planet LOD generator hook (DhApiLevelLoadEvent).`
   `[unlimitedspace][DH] LOD generator created for [unlimitedspace:planet/.../surface]: minY=-64 topY=320 ...`
   `[unlimitedspace][DH] planet LOD generator registered for [unlimitedspace:planet/.../surface]`
   The `Unknown Chunk Generator detected` and `No caveless density candidates found` lines for
   the planet surface dimension should no longer appear (the planet level no longer builds a
   `DhWorldGenerator`; DH's message is emitted from `DhChunkGenerator_neoforge`, which is only
   built by `DhWorldGenerator`).
3. Fly up / look to the horizon: distant terrain should appear with the same silhouette and the
   planet's real surface colours (province zones, crystal regions, dunes, water/lava seas).
4. Walk/fly between provinces: LODs should update near the player and match the real chunks at
   the transition (no floating/dark tiles, no "Unable to find BlockState" warnings).
5. If anything looks wrong, check `run/config/DistantHorizons.toml` -> `generatorPlan` and the
   `[unlimitedspace][DH]` log lines; `[unlimitedspace][DH] planet column resolve failed` means
   the reflective column resolver hit an unexpected worldgen change and is using the primary
   surface block fallback.

## 5. Known limitations / risks

* The exact per-column material selection is mirrored from `PlanetChunkGenerator.fillFromNoise`
  via reflection into private fields/helpers. If those members are renamed/removed the resolver
  logs once and falls back to the planet's primary surface block (heights still correct, zone
  variety lost) - it will not crash.
* A tile samples 64 x 64 column centres; for coarse detail levels (`detailLevel > 0`) each
  column represents a `2^detailLevel`-block wide cell at its centre, so very coarse LODs smooth
  small cliffs/peaks (standard DH LOD approximation). Features (trees, crystal spires, structures,
  lava pools) are not modelled in LODs; only the base terrain column is.
* Fluid uses the planet's global fluid block (not per-province fluids) and the global sea level.
* Only `PlanetChunkGenerator` dimensions are overridden: planet and moon surfaces (incl. gas
  giants -> all-air). Orbit/space/star/asteroid dimensions keep DH's previous behavior.
* Sampling is serialized on one monitor per resolver instance because the resolver's own scratch
  state is reused per column; first-time LOD generation of a large area may take a while in the
  background.
* Biome wrapper is `minecraft:plains` (only affects grass/foliage tint; our surface materials are
  untinted).
* The runtime dynamic-level hook uses DH internal (non-API) classes
  `ServerApi`, `SharedApi`, `ServerLevelWrapper_neoforge` and DD's public `DimensionAddedCallback`.
  If a future DH/DD update renames them, registration logs a warning and only runtime-created
  levels lose LODs (startup/static levels keep working). `DimensionAddedCallback` runs while DD is
  registering the new `ServerLevel` (before its own `levels.put`), so DH's level wrapper is created
  one statement earlier than usual; DH only reads the `ServerLevel` itself (generator, dimension
  type, save folder), which is already fully constructed at that point.
* Only dynamic levels whose generator is `PlanetChunkGenerator` are forwarded; dynamic orbit /
  asteroid / star worlds keep DH's pre-existing behavior.
* `PlanetColumnResolver` now mirrors `applyBoundaryDither` / `applyMaterialVariant` locally because
  the generator's versions read its shared `columnSample`; if those rules change in
  `PlanetChunkGenerator`, the LOD surface colours may lag behind until mirrored (heights and base
  zone materials still match).

## 6. In-game verification fixes (real client, `/usp typetest forest`)

First in-game run: runtime forwarding, `LOD generator created` and `planet LOD generator
registered` all worked, but LOD generation failed. Three defects found and fixed:

1. **Generator-scratch dependency in the resolver.** `PlanetColumnResolver` called
   `generator.getBaseHeight` (`shaper` scratch), reflective `columnContext`, `columns.subBiomeAt`
   (shared `GeologyColumns` scratch) and `v3Sampler.sampleColumn` (shared sampler scratch and
   `MaterialVariantField.index` mutates shared `channels`/`weight`). Those objects are also used
   by chunk-gen / DH chunk threads, so concurrent sampling corrupted the shared scratch and
   produced `NullPointerException: Cannot store to double array because "out.provinceShares" is
   null` in `V3ColumnSampler.sampleGeology`. Fix: the resolver now builds its own private
   `TerrainGenerator`/`TerrainShaper`/`GeologyColumns`/`V3ColumnSampler`/`MaterialVariantField`
   pipeline from the immutable profile and reads only the generator's resolved-once palette tables
   at construction. It no longer calls any generator method or touches any generator scratch
   during LOD generation.
2. **Chunk-generation crash.** Right after the DH world-gen errors, `ReportedException: Exception
   generating new chunk` crashed the server with the same NPE in
   `PlanetChunkGenerator.surfaceCategoryAt -> V3ColumnSampler.sampleGeology`. DH's own
   `SURFACE_THEN_CHUNKS` path (`DhChunkGenerator_neoforge.generateDirect -> StepNoise_neoforge ->
   PlanetChunkGenerator.fillFromNoise`) runs on DH threads concurrently with vanilla chunk-gen
   workers; both used the generator's single `columnSample` scratch. The compat resolver no
   longer contributes to that race; the generator's own scratch was made thread-safe (ThreadLocal
   `columnSample`, `V3ColumnSampler`, `TerrainShaper`, `GeologyColumns`, `MaterialVariantField`
   scratch) by the concurrent worldgen fix.
3. **DH Y-origin mismatch (overlap / negative-size render columns).** `DhApiTerrainDataPoint`
   validation errors (`Y+:23 Y-:21 ... overlaps with Y+:22 Y-:21`, `Y+:17 Y-:16 ...`) and
   `Negative y size ... Y+:81 Y-:4032` came from passing absolute world Y. DH 3.5.0's
   `FullDataSourceV2.setApiDataPointColumn` packs `bottomY - 0` into a 12-bit field and the
   renderer adds `clientLevel.getMinHeight()` back, so API data points must be **relative to the
   level minimum build height** (`absoluteY - minY`). Our `-64` world floor wrapped to `4032`,
   colliding with other segments. Fix: `DhLodTileMath.appendVerticalSegments` now emits strictly
   contiguous, non-overlapping, **top-down** segments (air, fluid, one-block surface, deep) and
   `DhPlanetWorldGenerator` converts each range with `DhLodTileMath.dhRelativeY(segY, minY)`
   (0..384 for planets), with consistent `BL=0`, `SL=15` on every point. `DhLodTileMathTest`
   asserts top-down contiguity, pairwise non-overlap for every surface Y, and the relative-Y
   range.
