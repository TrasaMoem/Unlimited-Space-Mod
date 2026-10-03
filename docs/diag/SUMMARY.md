# DIAG-H Measurement Report — Rerun (measurements only)

**Mode:** measurement only. Production code NOT modified in the final state (`git diff HEAD --stat` empty after the p.7 revert). Test-tree changes: `DiagHMeasurement` harness added; `MaterialSemanticDistributionTest` NOT edited.
**Harness:** `src/test/java/com/modscreating/unlimitedspace/core/worldgen/DiagHMeasurement.java`, 9 `@Test` methods, asserts nothing.
**Date:** 03.10.2026
**Rule applied:** every number below is stdout of this harness on the current tree, keyed by (seed, id). No figure is taken from `run/` previews or old logs as a current-tree measurement. Anything not measured says so and gives the reason.

## 0. Repository state

**Fact**
- `git status` at start: only untracked `DiagHMeasurement.java` and `tools/`. Production tree clean.
- `git log --oneline -8` at start: `0c6526d`, `36407c6`, `2bfee10`, `8c29e8f`, `f87fe43`, `124124c`, `d97f427`, `8de404c`.
- `ReliefRelativeTerrainTest.java` was already tracked and committed in `36407c6` (113 insertions / 260 deletions). It required no new commit.
- Harness WIP committed as `ce8bcbb` before the p.7 revert, as the brief required.
- After the p.7 revert run, `git checkout HEAD -- MaterialVariantField.java` restored production; `git diff HEAD --stat` is empty.

**Fact** — Toolchain: `java` on PATH is 1.8 and unusable; Gradle 9.2.1 needs 21. Runs used `JAVA_HOME=C:\Users\trasa\.jdks\openjdk-25.0.1` with the Gradle-provisioned toolchain 21.

---

## 1. Population by PlanetType, seeds 0 and 403244903253430305

**Fact** — 48 systems scanned per seed, canonical `Galaxy.from(seed)` -> `canonicalCelestialObjects()` -> `PlanetWorldgenProfile.from(id, seed)`. `allowsLiquidRivers` is the real method call on the world's own production `HydrologyField`. `noShpr` (shaper/hydrology missing) = 0 on every row, so no world was skipped.

### seed 0 — 151 worlds

| PlanetType | n | waterPhase | organicPossible | liquidWaterPossible | allowsLiquidRivers | noShpr |
|---|---|---|---|---|---|---|
| ROCKY | 27 | LIQUID=2/NONE=6/SOLID=19 | 0 | 2 | 2 | 0 |
| DESERT | 12 | NONE=12 | 0 | 0 | 0 | 0 |
| OCEAN | 5 | LIQUID=4/SOLID=1 | 4 | 4 | 4 | 0 |
| ICE | 34 | SOLID=34 | 0 | 0 | 0 | 0 |
| VOLCANIC | 15 | LIQUID=1/NONE=8/VAPOR=6 | 0 | 1 | 1 | 0 |
| FOREST | 4 | NONE=2/SOLID=2 | 0 | 0 | 0 | 0 |
| BARREN | 39 | NONE=28/SOLID=11 | 0 | 0 | 0 | 0 |
| GAS_GIANT | 15 | NONE=15 | 0 | 0 | 0 | 0 |

Counters: `FOREST = 4`; `LIQUID && non-OCEANIC = 3`; `surface == OCEANIC = 5`.

### seed 403244903253430305 — 170 worlds

| PlanetType | n | waterPhase | organicPossible | liquidWaterPossible | allowsLiquidRivers | noShpr |
|---|---|---|---|---|---|---|
| ROCKY | 21 | LIQUID=2/MIXED=1/NONE=5/SOLID=13 | 1 | 3 | 3 | 0 |
| DESERT | 9 | NONE=9 | 0 | 0 | 0 | 0 |
| OCEAN | 9 | LIQUID=4/SOLID=5 | 4 | 4 | 4 | 0 |
| ICE | 64 | SOLID=64 | 0 | 0 | 0 | 0 |
| VOLCANIC | 5 | NONE=1/VAPOR=4 | 0 | 0 | 0 | 0 |
| FOREST | 9 | LIQUID=1/NONE=3/SOLID=5 | 1 | 1 | 1 | 0 |
| BARREN | 38 | NONE=24/SOLID=14 | 0 | 0 | 0 | 0 |
| GAS_GIANT | 15 | NONE=15 | 0 | 0 | 0 | 0 |

Counters: `FOREST = 9`; `LIQUID && non-OCEANIC = 4`; `surface == OCEANIC = 9`.

**Fact** — `allowsLiquidRivers` equals `liquidWaterPossible` on every row of both seeds.

**Fact** — the two worlds p.2 names are not `PlanetType.FOREST` in general: `system_0014_p01` is `type=ROCKY`, `system_0034_p00` is `type=FOREST` (both `surface=SOLID_ROCKY`).

---

## 2. riverMaskShare / lakeMaskShare at three gates, seed 403244903253430305

**Fact** — grid 100x100, step 160 blocks (identical to `FinalWorldgenPackage`), 10 000 columns per world.

### EARTHLIKE_system_0014_planet_01 — surface=SOLID_ROCKY, type=ROCKY, amplitude 16.5058

| gate | riverMaskShare | lakeMaskShare | max(river,lake) >= gate | both zero |
|---|---|---|---|---|
| > 0 | 0.0015 | 0.0789 | 0.0804 | 0.9196 |
| >= 0.02 | 0.0007 | 0.0789 | 0.0796 | 0.9204 |
| >= 0.05 | 0.0003 | 0.0415 | 0.0418 | 0.9582 |

### EARTHLIKE_system_0034_p00 — surface=SOLID_ROCKY, type=FOREST, amplitude 12.1803

| gate | riverMaskShare | lakeMaskShare | max(river,lake) >= gate | both zero |
|---|---|---|---|---|
| > 0 | 0.0218 | 0.0649 | 0.0865 | 0.9135 |
| >= 0.02 | 0.0142 | 0.0649 | 0.0791 | 0.9209 |
| >= 0.05 | 0.0070 | 0.0649 | 0.0719 | 0.9281 |

### Quoted feature-audit.txt lines and file mtime

**Fact** — quoted verbatim from `run/final-worldgen/feature-audit.txt`:
```
## EARTHLIKE_system_0014_planet_01
duneReliefShare=0.1938 glacialReliefShare=0.0000 volcanicReliefShare=0.0248 spireSignalShare=0.0000
lavaMaskShare=0.0000 riverMaskShare=0.0009 lakeMaskShare=0.0499

## EARTHLIKE_system_0034_planet_00
duneReliefShare=0.3039 glacialReliefShare=0.0000 volcanicReliefShare=0.0255 spireSignalShare=0.0000
lavaMaskShare=0.0000 riverMaskShare=0.0267 lakeMaskShare=0.0707
```
**Fact** — `ls -la` equivalent: `run/final-worldgen/feature-audit.txt` (5477 bytes) and `run/final-worldgen/material-audit.txt` (12940 bytes) both have `LastWriteTime = 02.10.2026 16:04:40` (UTC 13:04:40).

**Fact** — that file's own gate is 0.05 (`FinalWorldgenPackage.HYDROLOGY_GATE`), so its `lakeMaskShare` is the >= 0.05 column above. Like-for-like: 0014_p01 0.0499 vs 0.0415; 0034_p00 0.0707 vs 0.0649. The audit file is not the current tree — same worlds, same grid, different numbers.

### The 0.876 figure

**Fact** — `run/final-worldgen/material-audit.txt` line 166 (block `EARTHLIKE_system_0014_planet_01`):
```
blockShare=van.stone 45.6%, van.basalt 42.0%, van.mud 6.2%, us.astral_basalt 2.0%, van.calcite 1.9%, van.grass 1.7%, van.clay 0.6%, van.tuff 0.1%
```
45.6% + 42.0% = **87.6%**. That is the origin of 0.876: stone + basalt block share. It is not a rock-delta and not a rock share.

---

## 3. Water ablation and river incision

### 3a. Ablation on the two seed-B worlds

**Fact — NOT MEASURED: the `setBlockState` stage of `applyHydrologyWater`.** The harness probe printed the actual failure:
```
NOT REACHABLE from the JUnit lane: java.lang.NoClassDefFoundError: net/minecraft/world/level/LevelHeightAccessor
cause: java.lang.ClassNotFoundException: net.minecraft.world.level.LevelHeightAccessor
```
Reason: `PlanetFeaturePlacer` lives in the Minecraft-coupled source set and the plain JUnit lane has no `net.minecraft.world.level` classes on its runtime classpath (`testRuntimeClasspath` holds Create / Registrate / ponder, not Minecraft). A live `ChunkAccess` and a bootstrapped registry would be required.

**Fact** — what IS measured: the column-level decision the production gate makes, gate 0.02, `sea = (int) round(profile.seaLevel())`.

| World | sea | mask >= 0.02 AND h > sea | mask == 0 | 0 < mask < 0.02 | mask >= 0.02 AND h <= sea |
|---|---|---|---|---|---|
| system_0014_planet_01 | 74 | 52 (0.0052) | 9196 (0.9196) | 8 (0.0008) | 744 (0.0744) |
| system_0034_p00 | 41 | 16 (0.0016) | 9135 (0.9135) | 74 (0.0074) | 775 (0.0775) |

**Fact** — the `mask == 0` cohort writes 0 standing liquid blocks by the gate itself, which rejects it before touching any block: 91.96% and 91.35% of all columns.

### 3b. River incision depth before / after ACT-D (c), real worlds with A < 40

**Fact** — subjects chosen by the real `HydrologyField.allowsLiquidRivers()`: of the amplitude < 40 worlds of seed 0, **7** satisfy it; first three, 10 000 columns each. "BEFORE" recomputes the same measured channels (`riverStrength`, `valleyEnvelope`) with the pre-ACT-D constant budget `RIVER_CARVE_MAX_BLOCKS = 12.0`; "AFTER" is the production `riverCarve(x, z, valley)` call.

| World | amplitude | riverCells | budget AFTER | max BEFORE | max AFTER | mean BEFORE | mean AFTER |
|---|---|---|---|---|---|---|---|
| system_0011_planet_03 | 31.0347 | 137 | 9.6229 | 2.6054 | 2.0893 | 0.4418 | 0.3543 |
| system_0012_planet_00 | 33.9935 | 602 | 12.0000 | 10.0010 | 10.0010 | 0.8707 | 0.8707 |
| system_0018_planet_00 | 8.9566 | 121 | 3.3367 | 3.2733 | 0.9102 | 0.5006 | 0.1392 |

**Fact** — ACT-D (c) did not increase incision on any of the three: equal on one, lower on two.

---

## 4. Volcanic worlds (ACT-C VOLCANIC_WORLDS, current tree, seed 0)

**Fact** — all five are `SOLID_VOLCANIC`. Grid 100x100, step 160.

| World | surfaceCategoryShare | blockShare | familyShare | largestComponentShare |
|---|---|---|---|---|
| system_0002_planet_00 | DUSTY 74.0%, ROCKY 26.0% | us.cinderstone 88.1%, van.basalt 5.9%, van.blackstone 3.1%, van.stone 2.2%, van.terracotta 0.5%, us.astral_basalt 0.2% | VOLCANIC_ASH 88.1%, VOLCANIC_DARK 9.0%, ROCK 2.7%, DARK_ROCK 0.2% | 0.8581 (410 comp.) |
| system_0004_planet_00 | DUSTY 57.7%, ROCKY 26.5%, VOLCANIC 15.8% | us.cinderstone 57.3%, van.basalt 26.8%, van.stone 7.4%, van.tuff 4.1%, us.ember_basalt 2.5%, us.sulfurstone 1.2%, van.blackstone 0.7% | VOLCANIC_ASH 62.6%, VOLCANIC_DARK 30.0%, ROCK 7.4% | 0.4594 (901) |
| system_0006_planet_01 | ROCKY 53.1%, ASHEN 23.6%, FROZEN 23.2%, MUDDY 0.1% | us.cinderstone 48.5%, van.basalt 42.4%, van.tuff 5.2%, us.astral_basalt 3.5%, van.blackstone 0.3%, van.stone 0.2% | VOLCANIC_ASH 53.7%, VOLCANIC_DARK 42.6%, DARK_ROCK 3.5% | 0.4813 (1019) |
| system_0011_planet_02 | ROCKY 46.1%, FROZEN 23.4%, ASHEN 17.9%, DUSTY 12.6% | us.cinderstone 51.6%, van.basalt 40.0%, van.tuff 3.2%, us.astral_basalt 2.6%, van.blackstone 1.5%, van.stone 1.1% | VOLCANIC_ASH 54.7%, VOLCANIC_DARK 41.6%, DARK_ROCK 2.6%, ROCK 1.2% | 0.3374 (938) |
| system_0014_planet_02 | ROCKY 78.5%, ASHEN 20.0%, DUSTY 1.4%, MUDDY 0.1% | us.cinderstone 47.0%, van.basalt 42.7%, van.blackstone 3.3%, van.tuff 2.9%, us.sulfurstone 2.3%, us.astral_basalt 0.8%, van.stone 0.8% | VOLCANIC_ASH 52.2%, VOLCANIC_DARK 46.0%, ROCK 1.0%, DARK_ROCK 0.8% | 0.1109 (1183) |

**Fact** — `SANDY` appears in the surfaceCategoryShare of **none** of the five on the current tree. The previously reported `SANDY 0.1691` is not reproduced here.

**Fact** — `largestComponentShare` spans 0.1109 … 0.8581 across the five.

---

## 5. ICED worlds (ICE_WORLDS, current tree, seed 0)

**Fact** — all five are `SOLID_ICE`.

| World | blockShare | dark rock / stone | calcite | gravel | largestComponentShare |
|---|---|---|---|---|---|
| system_0000_planet_01 | van.packed_ice 46.4%, us.froststone 29.6%, us.crystalstone 13.2%, van.snow 4.0%, us.frost_soil 3.2%, us.prismstone 2.0%, van.amethyst 1.6%, van.stone 0.0% | FROZEN_ROCK 29.6%, ROCK 0.0% | 0.0% | 0.0% | 0.1854 (792) |
| system_0007_planet_02 | van.packed_ice 50.4%, us.froststone 30.4%, us.crystalstone 6.7%, van.snow 5.8%, us.frost_soil 3.4%, us.prismstone 2.5%, van.amethyst 0.7%, van.stone 0.0% | FROZEN_ROCK 30.4%, ROCK 0.0% | 0.0% | 0.0% | 0.4263 (913) |
| system_0015_planet_02 | van.stone 31.9%, van.packed_ice 21.9%, us.froststone 17.3%, us.crystalstone 9.0%, us.astral_basalt 6.4%, us.salt_crust 4.0%, van.gravel 3.0%, van.snow 2.0%, us.frost_soil 1.5%, van.amethyst 1.2% | ROCK 32.7%, FROZEN_ROCK 17.3%, DARK_ROCK 6.4% | 0.0% | 3.0% | 0.5256 (1138) |
| system_0000_planet_02 | us.frost_soil 59.5%, van.packed_ice 26.3%, us.crystalstone 7.6%, us.froststone 2.9%, van.amethyst 2.6%, us.prismstone 0.9%, van.stone 0.1%, us.astral_basalt 0.1% | FROZEN_ROCK 2.9%, ROCK 0.1%, DARK_ROCK 0.1% | 0.0% | 0.0% | 0.6526 (516) |
| system_0000_planet_04 | van.packed_ice 65.8%, us.frost_soil 26.7%, us.crystalstone 3.6%, van.snow 3.3%, us.prismstone 0.3%, van.amethyst 0.2%, us.froststone 0.2% | FROZEN_ROCK 0.2%, DARK_ROCK 0.0% | 0.0% | 0.0% | 0.5815 (559) |

**Fact** — `van.calcite` is 0.0% on all five ice worlds. `van.gravel` occurs only on `system_0015_planet_02`, at 3.0%.

---

## 6. Rocky system_0001_p00, seed 0

**Fact** — `surface=SOLID_ROCKY`, `type=BARREN`, amplitude 13.0190, baseHeight 42.7341, seaLevel 37.4392.

- surfaceCategoryShare: **ROCKY 78.5%**, FROZEN 13.5%, **SANDY 8.0%**
- blockShare: van.stone 38.5%, van.basalt 26.6%, van.terracotta 16.6%, van.sandstone 11.4%, van.calcite 4.7%, us.astral_basalt 2.2%, van.tuff 0.1%
- familyShare: ROCK 71.1%, VOLCANIC_DARK 26.6%, DARK_ROCK 2.2%, VOLCANIC_ASH 0.1%
- roleShare: PRIMARY_SURFACE 70.0%, SEDIMENT 27.6%, MOUNTAIN 2.4%, GEOTHERMAL 0.1%
- largestComponentShare 0.0880 (1796 components, 5 distinct variants)

**Fact** — SANDY columns: 795 of 10 000 = **7.95%**, so the measured share is 8.0%, not ~10%. Composition of those 795 columns:
- blocks: **van.terracotta 63.1%, van.sandstone 36.9%** — no sand, no dust
- role: **SEDIMENT 100.0%**
- biome: tundra 76.5%, rocky_highland 22.8%, alpine_snow 0.8%
- macro geology: CRATER 57.0%, PLAINS 18.1%, BASIN 13.3%, MOUNTAIN 11.6%

**Fact** — the SANDY share on this world is entirely SEDIMENT-role terracotta and sandstone; no aeolian sand is involved.

---

## 7. contextExcluded regression: MaterialVariantField HEAD vs f87fe43

**Fact** — run twice with the same harness method `p7_materialHistogramsForFourFamilies`, 2 real worlds per surface class, seed 0, 10 000 columns each: ROCKY, DESERT, ICE, OCEANIC = 8 worlds. The "before" run used `git checkout f87fe43 -- MaterialVariantField.java` after WIP commit `ce8bcbb`; production was restored afterwards.

**Shifts > 3 pp — exactly one, in one world:**

| World | Metric | BEFORE (f87fe43) | AFTER (HEAD) | shift |
|---|---|---|---|---|
| `ICE_system_0000_planet_01` | FROZEN_SNOW | 83.3% | 7.2% | **-76.1 pp** |
| | FROZEN_ICE | 0.0% | 46.4% | +46.4 pp |
| | FROZEN_ROCK | 0.0% | 29.6% | +29.6 pp |
| | `us.frost_soil` block | 83.3% | 3.2% | -80.1 pp |
| | largestComponentShare | 0.8467 | 0.1854 | -0.6613 |

**Fact** — the other seven worlds (ROCKY x2, DESERT x2, ICE `system_0000_planet_02`, OCEANIC x2) are identical between the two revisions: every blockShare, familyShare, roleShare, surfaceCategoryShare and largestComponentShare line matches.

**Fact — `us.impactite`: 0 columns on all eight worlds, in BOTH revisions.** The block appears in neither histogram, so the > 3 pp shift list has no impactite entry. The ACT-C impact-ejecta change is not observable on this population.

**Fact** — the previously reported 8.45 pp `biomeVsProvinceDelta` shift is **not measured here**: that metric name occurs nowhere the harness reads or writes. Not reproducible, so no number is offered for it.

---

## 8. familyLevelCorrelationsHold

**Fact** — one `auditTest` run on the current tree. The test FAILED:
```
MaterialSemanticDistributionTest > familyLevelCorrelationsHold() FAILED
org.opentest4j.AssertionFailedError: VOLCANIC volcanicIntensity -> dark/ash dominance on volcanic-2:
the high-signal half must lead, low=0.947 high=0.935 ==> expected: <true> but was: <false>
```
low/high printed by the test for each world it reached before failing:

| World | seed | low | high |
|---|---|---|---|
| desert-1 | 0x38e100 | 0.0 | 0.956 |
| desert-2 | 0x38ffef | 0.0 | 0.999 |
| desert-3 | 0x391ede | 0.0 | 0.997 |
| desert-4 | 0x393dcd | 0.0 | 0.992 |
| desert-5 | 0x395cbc | 0.0 | 0.943 |
| volcanic-1 | 0x38e200 | 1.0 | 1.0 |
| **volcanic-2** | 0x3900ef | **0.947** | **0.935** |

**Fact** — an independent harness measurement of the same five synthetic worlds (same seeds, same 6000-column grid, `p8_volcanicFamilyCorrelationAndOutsideMaterials`) reproduces volcanic-2 exactly: low 0.9470, high 0.9350, min 0.9350. The numbers are a property of the tree, not of the test's own sampling.

**Fact** — materials outside the volcanic family on **volcanic-2**:

| Half | Outside-family materials |
|---|---|
| LOW (3000 cols) | van.stone[ROCK] 4.4%, us.astral_basalt[DARK_ROCK] 0.9% |
| HIGH (3000 cols) | **van.stone[ROCK] 6.1%**, us.astral_basalt[DARK_ROCK] 0.4% |

**Fact** — the outside-family share **grows** from low to high (5.3% -> 6.5%): `van.stone` rises 4.4% -> 6.1% while the volcanic family falls. The family is not saturated here (`min(low, high) = 0.935 < 0.999`), so the test's saturated-family exemption cannot apply.

**Fact** — `van.stone` is `MaterialSemanticFamily.ROCK` and `us.astral_basalt` is `DARK_ROCK`; neither is `VOLCANIC_DARK` or `VOLCANIC_ASH`. The non-volcanic material is largest exactly where the volcanic signal is highest.

**Verdict: known failure (a leak), not a legitimate shortfall.** The evidence is measured: the family is not saturated, the shortfall is 0.012, and the non-family material grows toward the high-signal half. Under the brief's rule the 0.02 tolerance is **not proposed** — it is granted only for a legitimate shortfall, and this is not one. The defect belongs in the material layer, not in the test.

**Not measured** — the ICE and ROCKY halves of `familyLevelCorrelationsHold`: the test aborts at volcanic-2, so it never reached them in this run. No number is given for them.

---

## 9. Guards on auditTest

**Fact** — actual numbers printed by the guard tests in the same `auditTest` run.

`V3BoundaryIrregularityTest` (limit `longestRun <= 60`):

| seed | transitions | rowsWithTransition | longestRun | shortRunShare |
|---|---|---|---|---|
| 0xc100 | 1352 | 80/80 | **32** | 0.8666 |
| 0xc101 | 1561 | 80/80 | **55** | 0.9141 |
| 0xc102 | 1493 | 80/80 | **37** | 0.9046 |

Worst = 55 on 0xc101, limit 60, margin 5.

`V4BoundaryTransitionTest` (floor `aggregate turnsGain > 0.02`):
```
[V3.4-A] aggregate turnsGain=0.041 pocketGain=31 contactGain=141
         worstLengthRatio=1.004 worstTurnsRatio=1.216
```
`turnsGain = 0.041`, floor 0.02, margin 0.021.

**Fact** — both guards pass on the current tree. `turnsGain` is a boundary-layer metric and does not depend on the river budget, so the earlier "turnsGain <= 0 for A < 40" statement does not describe this guard.

**Fact** — `Act6TerrainFlatStripTest` printed, for the record: `across chunk seams: levelRun=68`, `calm world longest level run: 124`, `plateau world longest level run: 60 (morphology=VOLCANIC)`, `worst level run pinned on a height bound: 0 blocks`, `ordinary terrain longest level run: 196`.

---

## 10. Lane results

| Lane | tests | failures | errors | skipped | verdict |
|---|---|---|---|---|---|
| `fastTest` | 598 | 0 | 0 | 0 | **passed** |
| `worldgenTest` | 987 | 0 | 0 | 0 | **passed** |
| `auditTest` | 215 | 1 | 0 | 0 | **failed** |

Counts read from `build/test-results/<lane>/TEST-*.xml` after the runs. The single `auditTest` failure is `MaterialSemanticDistributionTest.familyLevelCorrelationsHold` (p.8). `auditTest` includes the 9 `DiagHMeasurement` harness tests (0 failures), so 215 is the total with the harness present.

---

## Conclusions (facts only)

1. **Fact** — `familyLevelCorrelationsHold` is red on `volcanic-2` (low 0.947 / high 0.935) and the shortfall is a family leak: `van.stone` (ROCK) rises 4.4% -> 6.1% toward the high-signal half. Known failure; no tolerance proposed.
2. **Fact** — ACT-D (c) did not raise river incision on any of the three measured A < 40 river worlds: max 2.6054 -> 2.0893, 10.0010 -> 10.0010, 3.2733 -> 0.9102.
3. **Fact** — standing-liquid candidates on the two seed-B worlds are 0.52% and 0.16% of columns; the `mask == 0` cohorts (91.96% / 91.35%) write nothing by the gate.
4. **Fact** — the `SANDY 0.1691` volcanic figure and the "87.6% rock-delta" claim are both refuted: no volcanic world shows SANDY on the current tree, and 87.6% is `van.stone 45.6% + van.basalt 42.0%` in an audit file that predates the current tree.
5. **Fact** — `system_0001_p00` SANDY is 7.95% and is 100% SEDIMENT-role terracotta + sandstone; no sand or dust is involved.
6. **Fact** — the only > 3 pp contextExcluded shift is on `ICE_system_0000_planet_01` (`us.frost_soil` 83.3% -> 3.2%); the other seven worlds are identical, and `us.impactite` is 0 columns on all eight in both revisions.
7. **Not measured** — the `applyHydrologyWater` block-writing stage (no Minecraft runtime in the JUnit lane), the ICE/ROCKY halves of `familyLevelCorrelationsHold` (the test aborts at volcanic-2), and any `biomeVsProvinceDelta` figure (the metric does not exist in the current tree).

*Report generated from harness stdout on the current tree. Production code unchanged in the final state.*
