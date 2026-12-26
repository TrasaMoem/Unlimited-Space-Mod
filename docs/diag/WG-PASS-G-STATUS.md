# WG PASS G — STATUS (ICED glacial relief stack + mixed snow/ice/powder surface)

Working tree act-o left uncommitted (no checkout/reset/stash/revert). `compileJava` / `compileTestJava`
PASS. No client launched. Audit: `docs/diag/WG-PASS-G.txt` (baseline: `WG-PASS-G-before.txt`), tool
`tools/IceAudit` + `IceAuditTest`; `PassDAudit` regenerated (`docs/diag/WG-PASS-D.txt`).
Did not touch `compat/dh/**`, `command/**`, `nav/**`, `client/**`, `block/**`,
`PlanetMaterialBlocks.java`, `PlanetType.java`, `MaterialSemantics.java` / rocky/desert/barren parts.

## R1 — Glacial relief stack (`ElevationField.iceReliefStack` + `iceCrevasses`, LEVEL 2)
Root cause of "one flat ice sheet": the SOLID_ICE background (`surfaceBackgroundField` ridgeSheet)
lived only in the unpublished `background` channel and never reached the shaper; the production
surface was the legacy skeleton (A 28-32) + narrow crevasse cuts + sparse serac edifices.
- **macro**: 3-octave ridged multifractal arêtes/peaks (280/125/58 b wavelengths; 44/17/5.5 block
  coefficients → ~60 blocks on crests), glacial troughs (470 b field cut up to 21 blocks), ±10 b
  swell (720 b).
- **meso**: hummocky drifts / snow dunes (84/31/19 b wavelengths, 6.5/3.2/2.0 b amps, ±~11 b);
  serac fields / irregular ice terraces (gated ~45% area, bench height 3-8 b noise-varied,
  105 b base ±15 b, tilted risers so no contour lines).
- **micro**: oriented crevasse fields (3.4-6 b wide, 2.2-5 b deep, banded + segmented along a
  per-planet flow angle, wandering lines); snow ripples (1.1 b, ~10 b wavelength).
- `k = clamp(A/40, 1..1.6)`; `TerrainProfile.surfaceAmplitudeFloor(SOLID_ICE) 28 → 40`.
- Pure, deterministic, allocation-free; SOLID_ICE only; ~130 noise corner hashes/column.

## R2 — Surface mix (`MaterialVariantField`, `SurfaceMaterialField`, `PlanetChunkGenerator`)
- `iceWeight`: terrain-driven weights from `slopeWide`/`slope`/`elevation01`: snow_block on blanket
  tops, snow_layer on gentler sheltered tops, clear ice in low troughs, packed ice on wind-scoured
  slopes/crests, blue ice on ridge crests + steepest faces, rock only on MOUNTAIN cliff tables.
- `iceFaciesAt`: 4 octaves (104/43/19/8 b) + 2-scale warp → ragged borders, local variety.
- powder snow: drift field 1/36 b scale, threshold 0.945, gated to `slopeWide < 0.26` and
  `elevation01 < 0.66` (hollows/gentle low ground, never crests/cliffs); generator writes a
  1-block `minecraft:powder_snow` pocket on snow_block (no 2-4 block pits).
- `ICE_CLIFF_SLOPE` 0.24 → 0.30 (full rock at slopeWide 0.40) to keep rock < 2-3% on the steeper
  relief. Catalog already has `van.powder_snow` / `van.snow_layer` / `van.ice` / `packed` / `blue`.

## Measured (seed 19234; 400x400 window @4 b, 3 iced worlds; before → after)
| world | P90-P10 | slopeMean | grad4 | flat<0.20 | cliff>=0.24 | mono16 | distinct32 | entropy32 | powder |
|---|---|---|---|---|---|---|---|---|---|
| 0000_planet_03 | 20 → **60** | .058 → **.168** | .206 → **.604** | 99.1 → 70.3% | 0.0 → 17.8% | 33.5 → **8.4%** | 3.35 → **4.89** | 1.17 → **1.74** | 8.7 → 4.6% |
| 0000_planet_04 | 64 → **78** | .085 → **.137** | .308 → **.498** | 95.3 → 85.0% | 1.2 → 6.6% | 29.1 → **13.1%** | 3.50 → **4.65** | 1.27 → **1.64** | 3.3 → 4.5% |
| 0001_planet_02 | 36 → **74** | .060 → **.148** | .211 → **.541** | 99.3 → 80.1% | 0.1 → 8.2% | 19.8 → **7.1%** | 3.56 → **4.69** | 1.39 → **1.71** | 3.8 → 4.5% |
Mean slope +61..+190%; local context: blue_ice mean slope 0.165-0.23 > packed 0.16-0.19 >
snow/snow_layer 0.12-0.14; powder lowest slope (0.11-0.16).
Surface shares after (400x400, 3 worlds): snow 26.6-39.5%, snow_layer 14.6-19.4%, powder 4.5-4.6%,
ice 13.8-26.7%, packed 11.8-13.7%, blue 10.7-13.8%, rock 0.1-1.2%; no material > 45%.
World-wide PassDAudit (3 iced worlds): snow 29.9-32.2%, snow_layer 15.8-19.3%, powder 4.4-5.2%,
ice-family (ice+packed+blue) 42.6-46.8%, rock 0.83-1.98%, flat rock 0.18-0.55%, distinct 9,
slope p50 0.104-0.125 (was 0.042-0.063), p90 0.208-0.250 (was 0.125-0.146). Land share 91-93.5%
(was 92-93%): frozen sea/lakes stay sparse.

## Files changed
main: `core/worldgen/terrain/ElevationField.java` (iceReliefStack, iceCrevasses, LEVEL 2 wiring,
surfaceBackgroundField SOLID_ICE → 0), `core/worldgen/TerrainProfile.java` (ice floor 40),
`core/worldgen/materials/MaterialVariantField.java` (iceWeight, iceFaciesAt, powder gate, ice base
weights), `core/worldgen/materials/SurfaceMaterialField.java` (ICE_CLIFF_SLOPE 0.30),
`worldgen/planet/PlanetChunkGenerator.java` (1-block powder pocket on snow_block).
test: NEW `tools/IceAudit.java`, `tools/IceAuditTest.java` (relief/mix/variety contract).
docs: this file, `WG-PASS-G.txt`, `WG-PASS-G-before.txt`.

## Tests run
- `compileJava compileTestJava` PASS.
- `fastTest`: IceAuditTest, PassDAuditTest, CaveAuditTest, IcedSurfaceTest (4 tests) PASS.
- `worldgenTest --tests "*ActCIceShellSpreadTest*"` (3 tests) PASS.
- Not run: full `test`, `auditTest` (incl. ActKIcedGlacier), no client.

## Risks / unfinished
- No in-game verification (lead verifies): relief/mix checked by pure-domain audit only.
- IceAudit window is fixed at origin: world 0000_planet_03's window is ~53% frozen sea (local low);
  world-wide PassDAudit is the cross-check.
- Generator's `landformExposure > 0.60 → columnDeep` override still paints deep stone on extreme
  cuts; not counted by the variant-table audit (unchanged path).
- Ice relief cost not benchmarked in a full chunk run (~130 extra noise corners per SOLID_ICE column).
- PassCAuditTest red_sand pre-existing failure untouched.
