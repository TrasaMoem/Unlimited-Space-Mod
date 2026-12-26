# WG PASS F — STATUS (3D cave systems on solid planets + chunk-gen perf)

Working tree act-o left uncommitted (no checkout/reset/stash/revert). `compileJava` /
`compileTestJava` PASS. No client launched. Audit: `docs/diag/WG-PASS-F.txt`
(`./gradlew fastTest --tests "*CaveAuditTest*" --tests "*CaveFieldInvariantsTest*"`, PASS).
Did not touch `compat/dh/**`, `command/**`, `nav/**`, `client/**`, `block/**`,
`PlanetMaterialBlocks.java`, `PlanetType.java`, `MaterialSemantics.java`/`MaterialVariantField.java`.

## R1 — CAVES (new `core/worldgen/terrain/CaveField.java` + carve in `PlanetChunkGenerator.fillFromNoise`)
Enabled for SOLID_ROCKY (incl. crystal worlds), SOLID_DESERT, SOLID_BARREN, SOLID_VOLCANIC,
SOLID_ICE, SOLID_FOREST. `CaveField.enabled` returns false for OCEANIC and GASEOUS (never called).
Morphologies (pure functions of planet seed + surface + x,y,z):
- **cheese caverns**: 2-octave 3D value noise (freq 1/52 + 1/22.6) above threshold (blobby rooms);
- **spaghetti tunnels**: two independent 3D noise fields (freq 1/34), carved where both |n-0.5| < t;
- **vertical shafts/chimneys**: 2D cell lattice (112 b), r 2.0–5.2, depth 45–120 b below surface;
  60–62% reach the surface (funnel r*1.7 sinkholes), the rest are blind chimneys;
- **cave-mouth chambers**: 2D cell lattice (176 b): surface funnel mouth r 4.5–9 over an ellipsoid
  chamber r 9–15 centred 12–22 b below the surface.
Per-type flavour: params table per surface (VOLCANIC wider tunnels/lava tubes, ICE bigger rooms,
DESERT/BARREN more tunnels/shafts, FOREST/ROCKY base) + cave-floor lining: ICE snow_block (upper 40 b)
/ packed_ice (deep), FOREST moss_block, DESERT sandstone, VOLCANIC basalt near deep lava.
Entrances: only shafts/mouths breach the roof; everything else keeps `ROOF_THICKNESS = 4` solid blocks.
Block rules: carve only `minY+5 <= y <= h`, normal caves only `y <= h-4`; columns under fluid
(`hasWater && h < sea`) are skipped entirely (no draining lakes / lava seas); floor `minY..minY+4`
never carved; VOLCANIC deep caves `y <= minY+28` get a 1-block supported lava floor only when the
block below is solid (`!prevCarved`) -> settleLava no-floating invariant holds; heightmaps updated with
air so entrance heights are correct.
Performance: per-chunk 4×4×4 grid (5×5 columns × y step 4) from per-chunk lattice corner tables
(~400 corner hashes/chunk), bilinear per-column line + 1 lerp per block; all scratch in per-worker
`ThreadLocal<CaveField.Scratch>` (generator shared across workers; no static mutable state, no
per-block allocation).

### Measured (seed 19234, 384×384 window = 0.147 km², dry-land worlds, 2 per type except FOREST 1)
| type | carved share | entrances/km² (per 500×500) | surface opening | surface untouched | maxRun |
|---|---|---|---|---|---|
| ROCKY ×2 | 3.22 / 5.94% | 47.5 / 40.7 (12 / 10) | 0.86 / 0.62% | 99.14 / 99.38% | 97 / 116 |
| DESERT ×2 | 4.85 / 5.40% | 40.7 / 27.1 (10 / 7) | 0.75 / 0.48% | 99.25 / 99.53% | 116 / 124 |
| BARREN ×2 | 4.71 / 6.62% | 47.5 / 47.5 (12 / 12) | 0.73 / 0.73% | 99.27 / 99.27% | 118 / 119 |
| VOLCANIC ×2 | 4.29 / 5.20% | 20.3 / 40.7 (5 / 10) | 0.32 / 0.55% | 99.68 / 99.45% | 117 / 95 |
| ICE ×2 | 5.37 / 6.51% | 54.3 / 20.3 (14 / 5) | 0.88 / 0.31% | 99.12 / 99.69% | 115 / 68 |
| FOREST ×1 | 5.86% | 33.9 (8) | 0.62% | 99.38% | 96 |
Targets: carved 3–8% ✓, openings 0.3–1.5% ✓, entrances several per 500×500 ✓, untouched ~99% ✓.
Synthetic flat-world calibration (3 seeds, 512×512, all 6 types): carved 4.31–5.10%, openings
0.46–0.56%. OCEANIC/GASEOUS enabled=false.

## R2 — PERF (headless column-path probe in `CaveAudit.timing`)
Measured 64 chunks × 256 columns after warm-up, ms/chunk. No real `ChunkAccess` exists headlessly
(needs a live level), so the probe times the pure-domain work the generator does per chunk:
surfaceHeight (TerrainShaper), V3 `sampleColumn`, `landformExposure`, cave grid+carve, strata band.
- Baseline (old code path): surfaceHeight 2.5–3.4, V3 sample 21–28, exposure 0.06–0.24,
  rocky band 1.2–2.2 (per-block `value01d` + string-folded `Seeds.derive`).
- Cave cost added: **0.32–0.45 ms/chunk** (~1–2% of the column path).
- **Before -> after column path** (old: column loop = surfaceHeight + V3 + band, PLUS feature
  hydrology pass re-sampling V3 + surfaceHeight for every column; new: 1 V3 sample + cave + hoisted band):
  ROCKY 56.8 -> 25.7; DESERT 51.2 -> 23.4; BARREN 62.3 -> 28.2; VOLCANIC 49.9 -> 22.8;
  ICE 52.9 -> 24.3; FOREST 47.2 -> 21.5 ms/chunk (~2.1–2.2× cheaper; biggest remaining cost is the
  single V3 sampleColumn per column, 21–28 ms/chunk, untouched).
Cheap wins (behaviour-preserving, identical numbers):
1. `fillFromNoise`: one `v3Column` per column; its `height` feeds `finishHeight()` (Seabed + clamp),
   and `surfaceCategoryAt` reuses the already-sampled scratch (no second `sampleInto`).
2. Per-worker per-chunk height cache (`HeightCache`, keyed by chunk pos): feature stage
   `surfaceHeight(bx,bz,chunk)` is O(1) (hydrology + volcanic/rocky/etc. passes); out-of-chunk
   queries fall through to the shaper.
3. `applyHydrologyWater` (PlanetFeaturePlacer): reads the V3 river/lake masks cached by
   `fillFromNoise` (`cachedHydrologyMasks`) instead of calling `v3Column` for all 256 columns
   (removes a full second column sampler per chunk on liquid worlds).
4. Rocky strata band: warp hoisted per column (was per block), namespace hash precomputed,
   `derive1` instead of varargs `derive`, band state cached across 6-block beds (2.18 -> 0.33 ms).

## Files changed
main: NEW `core/worldgen/terrain/CaveField.java`; `worldgen/planet/PlanetChunkGenerator.java`
(cave carve, cave setup, height cache, single V3 sample, strata band); `worldgen/planet/PlanetFeaturePlacer.java`
(`applyHydrologyWater` reads cached masks).
test: NEW `tools/CaveAudit.java`, `tools/CaveAuditTest.java`,
`core/worldgen/terrain/CaveFieldInvariantsTest.java`.
docs: this file, `docs/diag/WG-PASS-F.txt`.

## Tests run
- `./gradlew compileJava compileTestJava --console=plain` PASS.
- `fastTest`: CaveAuditTest, CaveFieldInvariantsTest (4 tests), PlanetColumnScratchIsolationTest,
  V3ColumnSamplerConcurrencyTest PASS.
- `worldgenTest`: V3ArchitectureGuardV31Test (15), V3DeadFieldConsumerTest (3),
  V3GasGiantNoTerrainQueryTest (2), HydrologyReachesBlocksTest (3) PASS.
- Not run: full `test`, `auditTest`; no in-game client check.

## Risks / unfinished
- No live-chunk test: carving is exercised by the pure-domain audit + invariants, not by a real
  `ChunkAccess.fillFromNoise` (needs a bootstrapped level). Lead should verify in game.
- Cave mouths/sinkholes can remove the block a tree/structure sits on (features run after carving);
  openings are ~0.5–0.9% of the surface.
- FOREST audit window found only 1 dry-land candidate among 12 scanned worlds.
- `applyHydrologyWater` mask cache assumes the feature stage for a chunk runs on the same thread
  right after its `fillFromNoise` (true for vanilla/NeoForge chunk pipeline); on any other caller
  the cache misses and the old resample path runs.
- Remaining hotspot: one full V3 `sampleColumn` per column (21–28 ms/chunk) — architectural, not
  touched.
