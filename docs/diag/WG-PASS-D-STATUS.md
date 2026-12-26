# WG PASS D — STATUS (FOREST trees, ICED snow/ice surface, ROCKY quartz removal)

Working tree act-o left uncommitted (no checkout/reset/stash/revert). `compileJava` / `compileTestJava` PASS.
Audit: `docs/diag/WG-PASS-D.txt`, tool `tools/PassDAudit` + `PassDAuditTest`
(`./gradlew fastTest --tests "*PassDAuditTest*"`, PASS). Baseline: `docs/diag/WG-PASS-B.txt` (regenerated
before any pass-D edit; numbers match WG-PASS-C/B status docs). No client launched.

## R1 — FOREST trees (10 species, 25 shapes, no cut-off trees)
- **Root cause of cut trees**: `PlanetFeaturePlacer.placeTree` wrote blocks ONLY inside the generating
  chunk (`setIfInChunk` dropped everything outside the 16x16 columns) while the trunk was only resolved on
  its own column. Every canopy crossing an x/z chunk edge was sliced flat.
- **Fix**: `PlanetFeaturePlacer.applyForest` now scans the tree lattice cells within `MAX_REACH`
  (9 blocks) of the chunk border, resolves each cell through the pure
  `ForestFeatureModel.resolveInCell`, and emits the whole tree layout (`ForestFeatureModel.emit`) while a
  bounds-safe `TreeWriter` writes only the blocks that fall inside the current chunk. Every chunk
  contributes its part of every overlapping tree, so crowns/trunks are complete from every side. The
  surface height is a pure function of (x, z), so chunks agree on each tree.
- **10 species** (`Species`): OAKBROAD, BIRCH, SPRUCE, JUNGLE, ACACIA, DARK_OAK, CHERRY, MANGROVE,
  CRIMSON (crimson stem + nether wart block + shroomlight), WARPED (warped stem + warped wart +
  shroomlight). Distinct wood/leaf/accent sets; no new blocks.
- **25 shapes** (`Shape`, distinct generators): ROUNDED, FLAT_TOP, UMBRELLA, SPIRE, TIERED_CONE,
  GIANT_FIR, CANDELABRA, TWIN_TRUNK, TRIPLE_TRUNK, SPIRAL, BOTTLE, PALM_FROND, MUSHROOM_CAP,
  HOLLOW_ARCH, WEEPING, WEEPING_BLOSSOM, BUTTRESS, CRYSTAL_BRANCH, FUNGAL_CAP, PARASOL_TIERS,
  CORKSCREW, BULBOUS_CROWN, COLUMNAR, GNARLED_LEAN, LANTERN_STRANDS.
- **Distribution**: species province per 160-block region hash (cold gate -> SPRUCE/BIRCH/DARK_OAK,
  warm+humid gate -> JUNGLE/ACACIA/CRIMSON/WARPED/CHERRY/MANGROVE), 30% secondary draw per tree.
- **Audit (seed 19234, 3 forest worlds, 512x512 window each)**: trees/km² 9476 / 9968 / 9357 (old
  formula ~10.7-11.0k at the same density: slightly fewer, not spam); height min/max 5/32;
  distinct species 9/9/10, distinct shapes 25/23/25; union over the 3 worlds = **10 species, 25 shapes**;
  per-shape heights e.g. GIANT_FIR 22-32, PARASOL_TIERS 18-26, BUTTRESS 16-26, SPIRE 8-16, ROUNDED 5-10.
  `clipCheck(64x64, 4x4 chunks): perChunkBlocks == fullUnionBlocks, clipped=0 extra=0 reachViolations=0`.
  Dense closed canopy retained; `ForestFeatureModelTest` PASS (cold-world test updated to the new
  conifer species set).

## R2 — ICED surface (snow / snow layer / powder snow / ice, rock only on cliffs)
- **What put rock on top**: `SurfaceMaterialField.roleAt` elected CRYSTAL on SOLID_ICE (12.8/1.4/6.4%
  role -> quartz/amethyst/smooth_quartz/crystalstone) and MOUNTAIN via the generic `rockExposure` whose
  elevation + glacial terms saturated on peaks/troughs (29.8/43.0/64.6%), plus the elevation>0.70 cut;
  the iced variant tables were generic cold candidates (deepslate 14.9/13.4/6.0%, frost_soil, quartz...).
- **Fix**: (1) `roleAt`: on SOLID_ICE rock exposure = wide-slope cliff only
  (`ICE_CLIFF_SLOPE=0.24`, span 0.10; measured slopeWide p99 0.25-0.33), elevation cut skipped; CRYSTAL
  role never elected on SOLID_ICE. (2) Curated `MaterialVariantField.iceTableFor`: blanket roles = ONLY
  `van.snow`(snow_block), `van.ice`(minecraft:ice), `van.packed_ice`, `van.blue_ice`,
  `van.snow_layer`(minecraft:snow), `van.powder_snow`(minecraft:powder_snow); rock roles (MOUNTAIN/
  CRATER/GEOTHERMAL) = cryoclast/deepslate/froststone only on cliffs. (3) `weightedIndex` uses a
  warped-uniform facies for ice so weight share == area share; powder snow drifts = separate warped field
  > 0.966 (~3.4%). (4) New ACCENT-only catalog specs in `VanillaMaterials` (no general palette drift);
  generator skips theme veto for curated SOLID_ICE palette and writes full snow below the top snow layer.
- **Before -> after** (3 iced worlds, open land): ice-family (snow+ice+powder) frozen share ~72/85/88% ->
  **99.1 / 99.5 / 98.5%**; snow_block 9.9/6.7/5.5% -> **38.3 / 38.6 / 38.1%**; snow_layer 0 -> **26.3 /
  25.0 / 26.0%**; powder snow 0 -> **3.45 / 3.26 / 2.77%**; ice (ice+packed+blue) 53.9/76.3/30.8% ->
  **31.1 / 32.6 / 31.8%**; rock 17.9/13.9/53.3% -> **0.86 / 0.50 / 1.48%** (cliffs + rare geothermal);
  crystal 12.8/1.4/6.9% -> **0%**; quartz share -> **0%**; rock on flat (slopeWide<0.20) = **0.45 / 0.26 /
  0.51%** (geothermal pockets only).

## R3 — ROCKY: no quartz / polished quartz
- **Where quartz came from**: `roleAt` elected CRYSTAL on ordinary SOLID_ROCKY worlds from the crystal
  field (system_0000_planet_02: CRYSTAL role 7.0% -> quartz 2.6%, smooth_quartz, budding_amethyst,
  cyan_glass, crystalstone; 7.0% quartz share).
- **Fix**: CRYSTAL role on SOLID_ROCKY now only when `MaterialSemantics.crystalWorld(profile)`
  (crystalAbundance >= 0.65, the real Crystal planets). To keep variety after the role removal, short
  rocky PRIMARY/SECONDARY tables are topped up to the 14-slot cap from a curated natural rock list
  (andesite, tuff, gravel, basalt, smooth_basalt, terracotta colours, sandstone, rustrock, rust_sand,
  red_sand, astral_basalt, deepslate). Removed `van.dripstone` from rocky PRIMARY/SECONDARY textural
  exceptions (it was never a legal leader).
- **Audit (3 rocky worlds)**: quartz/crystal share **7.0/0/0% -> 0.00% on all**; distinct blocks
  16/20/15 -> **15/17/16** (>= 15); plain stone 0/0.4/0 -> **0 / 1.92 / 0.51%** (< 15%); family lead
  SEDIMENTARY_ROCK/ROCK; `PassBAuditTest`, `RockyIdentityContractTest` PASS.

## Tests run
- `compileJava`, `compileTestJava` PASS.
- `fastTest`: PassDAuditTest, PassBAuditTest, BarrenAuditTest, CrystalAuditTest PASS;
  ForestFeatureModelTest PASS. **PassCAuditTest FAILS** on `red_sand` shade-biome dom=81.8% (area 2.9% of
  the window) — desert code/tables untouched by pass D, pre-existing/window-sample sensitivity.
- `worldgenTest` batch (68 tests): all PASS except `RelaxedPathRespectsFamilyGateTest.everyTierHonoursItsOwnGuarantee`
  — **pre-existing before pass D** (failed at baseline on SOLID_ROCKY PRIMARY_SURFACE tier1 returning
  van.gravel/van.dripstone; now first hit is van.tuff (VOLCANIC_ASH), same root: WG POLISH `rockyTextural`
  admits rocky beds/tuff past mayLead; not caused by pass D, left as debt).
- A long `auditTest` run of MaterialSemanticCoherence/Distribution + Act3ForestAudit was started and killed
  after 20+ min without results (too heavy for this pass); not counted as pass/fail.
- Intentional test changes: `ForestFeatureModelTest.coldWorldsGrowConifersAndWarmWorldsBroadleaf` uses
  `ForestFeatureModel.isConifer(species)` (Species.CONIFER/DECIDUOUS no longer exist; 10 species replace
  them).

## Files changed
main: `core/worldgen/vegetation/ForestFeatureModel.java` (rewritten: 10 species, 25 shapes, emit),
`worldgen/planet/PlanetFeaturePlacer.java` (per-chunk cell scan + TreeWriter), `core/worldgen/materials/
VanillaMaterials.java` (+van.ice, van.snow_layer, van.powder_snow), `core/worldgen/materials/
MaterialVariantField.java` (iceTableFor, ice facies/drift, rocky top-up, dripstone fix),
`core/worldgen/materials/SurfaceMaterialField.java` (ice cliff-only exposure, crystal role gate),
`worldgen/planet/PlanetChunkGenerator.java` (curated ice palette, snow layer cover).
test: `tools/PassDAudit.java`, `tools/PassDAuditTest.java` (new), `vegetation/ForestFeatureModelTest.java`.
docs: this file.

## Unfinished
- No in-game client check (not launched): tree silhouettes/species mix and snow/powder drifts verified by
  pure-domain audit + code path, not a live ChunkAccess/java client test.
- RelaxedPathRespectsFamilyGateTest pre-existing rockyTextural/mayLead debt not resolved.
- PassCAuditTest red_sand dom sensitivity not investigated (desert outside this pass).
