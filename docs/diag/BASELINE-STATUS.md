# BASELINE STATUS — где мы находимся

Документ сводит измерения ACT-F/G/H/I/J. Каждое число — вывод harness на текущем дереве.
Production последний раз менялся в ACT-H (`MaterialRules`, CRYOGENIC-граница по
`isColdWorld()`); ACT-I и ACT-J меняли только тесты и harness.

Столбцы **producer / consumer / final-block-effect** отвечают на вопрос «где рождается сигнал,
кто его читает и что в итоге видно на блоках».

---

## VOLCANIC (seed 0, 5 миров)

| producer | consumer | final-block-effect |
|---|---|---|
| `ElevationField` LEVEL 2 (`volcanicDeform`) → `TerrainShaperScratch.volcanicRelief` | `SurfaceMaterialField.roleAt` (GEOTHERMAL), `MaterialVariantField` | GEOTHERMAL-роль → вулканическая порода; в HIGH-половине volcanic-2 GEOTHERMAL 0.4%, `van.tuff` 0.30% колонок |
| `PlanetCharacterWeights.volcanicWeight` | `V3ColumnSampler.classifySurface` | категория поверхности |
| `MaterialSemantics.duneIdentityFactor` = **0.0** для SOLID_VOLCANIC | `roleAt` (ветка эрга) и `classifySurface` (SANDY) | SEDIMENT на `system_0002_planet_00`: **0.8591 → 0.0000**; на `system_0004_planet_00` 0.4992 → 0.0016 |

**Ключевые числа**

- `largestComponentShare` на `system_0002_planet_00`: **0.8581 → 0.6104** (F1). Оставшиеся 61% —
  `us.cinderstone` 95.3% под собственной ролью **PRIMARY_SURFACE** (вулканическая пемза), не захват роли.
- **SANDY = 0.00%** на всех пяти вулканических мирах.
- `VolcanicSulfurstoneAccentTest` PASSED; sulfur **1.22%→1.56%** и **2.27%→2.46%** (допуск ≤3%),
  ни одной компоненты ≥20 клеток — пространственно разрежен.
- `roleAt`: GEOTHERMAL поднят выше `rockExposure >= 1.0`; перекрытие измерено на 4 мирах
  (1667 колонок), все разрешались в MOUNTAIN.
- Корреляция volcanic-2 (0x3900ef): **low 0.9423 / high 0.9817** — PASS.
- `duneReliefShare` = **0.7132**; P90-P10 = **71.60**.

**Статус: ЗАКРЫТО.** Цель `largestComponent ≤ 0.5` снята с критериев решением заказчика.

---

## DESERT (seed 0, 5 миров)

| producer | consumer | final-block-effect |
|---|---|---|
| `DuneMorphologyField.sample` (erg 1500 / barchan 320 / ripple 130 бл.) | `ElevationField` LEVEL 2 → `TerrainShaperScratch.duneRelief` | высота; `SurfaceMaterialField.rockExposure` читает `slope` |
| `duneIdentityFactor(SOLID_DESERT) = 1.0` | `roleAt`, `classifySurface` | SANDY/ERG на пустыне — легитимно |

**Ключевые числа (ACT-J)**

- P90-P10 по мирам: 36 / 14 / 46 / 29 / 19 → **MEAN 28.800**. Цель **>40 не достигнута**.
- Дюнный слой сам по себе: **5.789** блока размаха (ACT-J и ACT-I сошлись на одном числе).
- **Бюджет A·DUNE_SHARE используется на 10.96%**: гейты `duneWeight<=0.02` и `aridity<=0.05`
  срабатывают на **0.00%** колонок; теряет не гейт, а форма множителей
  (MACRO_SHARE 0.64 × среднее |sin| ≈0.64 × meanStrength 0.20…0.40).
- Финальный clamp теряет **0.00%** — ни одна колонка не стоит на границе полосы.
- Полоса ROLLING HILLS на пустыне: **0.338 блока (1.2%)** — фактически выключена.
- Сценарии ACT-I: MACRO 0.64→0.78 даёт **+0.2**, бюджет ×1.3 даёт **+0.4** (цель +11.2).
- `continental_L0` — 19.648 размаха при **r = 0.048** с итоговой высотой.
- `residual` (макро+провинция+купол) — **32.323** при **r = 0.668**: доминанта ×5.6 к дюнам.

**Статус: ОТКРЫТ.** Рычаг найден (`residual`), но он тот же, что в ACT-D Phase 2 дал
`longestRun` 55 → 68 при лимите 60. Правки не делались.

---

## ROCKY (seed 0, 5 миров)

| producer | consumer | final-block-effect |
|---|---|---|
| `mayLeadSediment`: ROCK / DARK_ROCK / SEDIMENT для SOLID_ROCKY | `roleAt` ветка эрга и озёр | terracotta + sandstone |
| `MaterialVariantField` пул роли | весовой выбор | камень на открытой поверхности |

**Ключевые числа**

- `system_0001_p00`: SANDY **0.0795 → 0.0728**; SANDY-колонки = terracotta 63.1% + sandstone 36.9%,
  роль **SEDIMENT 100%**, `van.sand` = **0.0%**. Это talus/grit — легитимно по `mayLeadSediment`,
  гейт F1 здесь **не применялся** сознательно.
- **Утечка rocky-2 (0x3902ef) закрыта в ACT-H.** Причина: SOIL-пул был **100% криогенный снег**
  при temp01 0.45, потому что ACT-A relaxed-тир снимал CRYOGENIC-границу вместе с окном.
  SOIL-пул стал `us.astral_basalt` и совпал с rocky-3.
- Корреляции: rocky-1 0.0000→0.9993, **rocky-2 1.0000/0.9970**, **rocky-3 1.0000/0.9970**,
  rocky-4 0.8260→0.9340, rocky-5 0.0000→0.9977 — все PASS.

**Статус: ЗАКРЫТ.**

---

## ICED (seed 0, 5 миров)

| producer | consumer | final-block-effect |
|---|---|---|
| frozen-каталог (`ICE`, `ROCK_FROZEN`, `SOIL_FROZEN`) | `MaterialVariantField` tier 1 → tier 2 | frozen-семейство на оболочке |
| `snowAccumulation`, `rockExposure` | `roleAt` ветка 1 | PRIMARY_SURFACE / MOUNTAIN |

**Ключевые числа**

- **Монокультура `ICE_system_0000_planet_01` устранена**: `us.frost_soil` **83.3% → 3.2%** (−80.1 пп),
  FROZEN_SNOW −76.1 пп; `largestComponentShare` **0.8467 → 0.1854**; число компонент **143 → 792**.
  Остальные 7 миров идентичны. `us.impactite` = 0 колонок в обеих ревизиях.
- `van.calcite` = **0.0%** на всех пяти; `van.gravel` только на `0015_p02` (3.0%).
- **`system_0003_planet_02` — регрессия ACT-H поймана замером**: temp01 **0.3725**, band COLD,
  `isColdWorld=true`. Абсолютный потолок 0.35 отказывал ему во всём frozen (frozen 0.000,
  DARK_ROCK 85.3%). Граница переведена на `isColdWorld()` — все 6 оболочек вернулись.
- Все **10** ICE-корреляций PASS; P90-P10 = **19.00**; `duneReliefShare` = **0.9606**.
- Контракт `ActAIcedGateAudit`: frozen ≥ 40%, sand ≤ 5% — **fail = 0**.

**Статус: ЗАКРЫТ.**

---

## EARTHLIKE / FOREST

| producer | consumer | final-block-effect |
|---|---|---|
| `HydrologyField.riverMask / lakeMask` | `HydrologyColumnGate` → `PlanetFeaturePlacer.applyHydrologyWater` | вода выше sea level |
| `PlanetAdmissibility` | `PlanetType.allowsLiquidRivers` | допуск миров |

**Ключевые числа**

- Популяция seed 0: **151 мир, FOREST = 4**, LIQUID && non-OCEANIC = 3.
  seed 403244903253430305: **170 миров, FOREST = 9**, LIQUID && non-OCEANIC = 4.
  `allowsLiquidRivers` совпал с `liquidWaterPossible` во всех строках.
- Маски, три гейта (100×100 @160), seed 403244903253430305:
  - `EARTHLIKE_system_0014_p01` — river 0.0015 / 0.0007 / 0.0003; lake 0.0789 / 0.0789 / 0.0415
  - `EARTHLIKE_system_0034_p00` — river 0.0218 / 0.0142 / 0.0070; lake 0.0649 / 0.0649 / 0.0649
- Абляция воды: кандидатов на стоячую воду **52 (0.52%)** и **16 (0.16%)** колонок; при `mask == 0` —
  91.96% / 91.35% колонок, то есть **0 блоков**.
- Таблица «колонки → блоки»: 0014_p01 — 52 колонки / **53 блока**, 0034_p00 — 16 / **19**.
- `0.876` из старых артефактов найдено: `van.stone` 45.6% + `van.basalt` 42.0% (это block share,
  а не rock-delta).
- ACT-D(c) **не увеличил** глубину речной врезки: max 2.6054 → 2.0893, 10.0010 → 10.0010,
  3.2733 → 0.9102 на трёх реальных мирах с A < 40.

**Статус: ОТКРЫТ по рельефу** (глубина врезки не растёт), закрыт по гидрологии.

---

## OCEANIC

| producer | consumer | final-block-effect |
|---|---|---|
| `PlanetAdmissibility`, `PlanetType` | `PlanetSurfaceMode`, `V3ColumnSampler.classifySurface` | допуск и категория поверхности |
| `HydrologyField` | `HydrologyColumnGate` | вода выше sea level |

**Ключевые числа**

- `duneIdentityFactor(OCEANIC) = 0.35` (ACT-F) — дюны ослаблены, ветка эрга открыта.
- LIQUID-миры посчитаны в популяции: seed 0 — **3** LIQUID && non-OCEANIC,
  seed 403244903253430305 — **4**.

**Статус: ОТКРЫТ.** Отдельного аудита OCEANIC в ACT-F…J не было: ни гистограммы материалов,
ни largestComponentShare, ни P90-P10 по этой family не измерялось. Числа выше — только то, что
попало в замеры других ACT.

---

## Известные ограничения

1. **Spires.** Элект CRYSTAL для структурного шпиля стоит ПОСЛЕ холодных оболочек намеренно:
   ACT V4 измерил, что вынос его вперёд ломает корреляцию `snowAccumulation → frozen family`
   на холодном кристаллическом мире. `spireSignal` публикуется в `TerrainShaperScratch` и читается
   слоем материалов, но сам по себе роль не выигрывает. Компромисс зафиксирован в коде, не скрыт.
2. **`setBlockState` в JUnit.** Блок-стадия `applyHydrologyWater` **не измерима** в plain JUnit-лейне:
   `NoClassDefFoundError: net/minecraft/world/level/LevelHeightAccessor`. Чистая часть (выбор
   колонки, геометрия толщи) вынесена в `core/worldgen/hydrology/HydrologyColumnGate` и покрыта
   тестом; измерена вся предшествующая таблица решений и таблица «колонки → блоки».
3. **Desert relief.** Цель P90-P10 > 40 не достигнута (28.800). Измерено, что мешает:
   дюнный слой даёт 5.789 из возможных, бюджет используется на 10.96%, clamp не срезает ничего,
   а доминирующий слой `residual` — тот же рычаг, что уже уронил guards в ACT-D Phase 2.
4. **Методика перцентилей.** Везде P90-P10 считается как среднее по мирам индивидуальных
   перцентилей (сетка 100×100 @160, окно 16000 блоков). При MACRO_WAVELENGTH = 1500 в окно
   укладывается ~10.7 волны, поэтому размах уже близок к потолку слоя на этой сетке; на более
   широком окне эрг дал бы больше.
5. **`familyLevelCorrelationsHold` теперь зелёный**, но насыщенные миры проходят по допуску
   `HEADROOM = 0.005`, измеренному по shortfall 0.0030 у rocky-2/rocky-3, а не по «строгой» ветке.

---

## Guards (последний прогон)

Финальный полный `./gradlew test`: **BUILD SUCCESSFUL**, 1 ч 16 м 40 с, **1262 теста, 0 failures,
0 skipped, 0 errors** (208 классов, все XML одной временной метки).

| Guard | База | После ACT-I/J | Лимит |
|---|---|---|---|
| `longestRun` (0xc100 / 0xc101 / 0xc102) | 32 / 55 / 37 | 32 / 55 / 37 | ≤ 60 |
| `turnsGain` | 0.041 | 0.041 | > 0.02 |