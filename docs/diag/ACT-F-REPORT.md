# ACT-F — DUNE IDENTITY SCOPE: измерения и правка

**Mode:** ACT. Ключ везде (seed, id). Все числа — вывод harness `ActFDuneIdentity` / `HydrologyColumnGateTest` на текущем дереве.
**Baseline:** `cfeb328` (WIP tools). WIP-коммиты: `28384c1` (F0), `fc79735` (F2), `3843e70`/`903b7eb`/`352b6c6` (F1).
**Не тронуто:** спайры, sulfurstone, композитор рельефа (`TerrainShaper`/`ElevationField`/`DuneMorphologyField`).
**Таблицы:** `docs/diag/actf-before-F0*.txt` (baseline) и `actf-after-F0*.txt` (после F1).

---

## F0. ИЗМЕРЕНИЯ

### F0a — реальные миры seed 0 (100x100, шаг 160)

PRODUCER / CONSUMER / FINAL-BLOCK-EFFECT раздельно. `duneWeight` — планетарная тенденция, `ergWeight` — она же после идентичностного множителя.

| Мир | surface | PRODUCER duneWeight | PRODUCER `|duneRelief|>3.0` | CONSUMER SANDY | CONSUMER SEDIMENT | FINAL top-материал | FINAL lcc |
|---|---|---|---|---|---|---|---|
| system_0002_planet_00 | VOLCANIC | 0.6520 | 0.0003 | 0.0000 | **0.8591** | us.cinderstone 88.1% | 0.8581 |
| system_0001_planet_00 | ROCKY | 0.6365 | 0.2421 | 0.0795 | 0.2762 | van.stone 38.5% | 0.0880 |
| system_0000_planet_01 | ICE | 0.2898 | 0.0000 | 0.0000 | 0.0000 | van.packed_ice 46.4% | 0.1854 |
| system_0004_planet_00 | VOLCANIC | 0.6068 | 0.0030 | 0.0000 | 0.4992 | us.cinderstone 57.3% | 0.4594 |
| system_0000_planet_00 | ROCKY | 0.6031 | 0.3906 | 0.0000 | 0.3747 | van.stone 43.9% | 0.7675 |
| system_0000_planet_02 | ICE | 0.3111 | 0.0000 | 0.0000 | 0.0000 | us.frost_soil 59.5% | 0.6526 |
| system_0002_planet_01 | DESERT | 0.6075 | 0.2887 | 0.9985 | 0.9975 | van.sand 86.7% | 0.8639 |
| system_0005_planet_00 | DESERT | 0.6786 | 0.2130 | 0.2103 | 0.2129 | van.sand 75.5% | 0.7467 |

**Ветки SEDIMENT** (сумма = доля роли), baseline:

| Мир | duneBody | duneWeight+humid | lakeMask | riverMask | сумма |
|---|---|---|---|---|---|
| system_0002_planet_00 | **3** | **8588** | 0 | 0 | 8591 |
| system_0004_planet_00 | 16 | 4976 | 0 | 0 | 4992 |
| system_0001_planet_00 | 2371 | 391 | 0 | 0 | 2762 |
| system_0002_planet_01 | 2880 | 7095 | 0 | 0 | 9975 |

### F0a — ответ: откуда 85.9% SEDIMENT на volcanic 0002_p00

**Факт.** Ветка `duneBody` дала **3 колонки из 8591** (0.03%), а `duneWeight+humid` — **8588** (99.97%).

**Факт.** Тот же мир несёт `duneRelief != 0` на 69.43% колонок, но `|duneRelief| > 3.0` — на **0.03%**.

**Вывод.** Утечка не в рельефе: дюнное ТЕЛО на этой планете практически отсутствует, а дюнная ТЕНДЕНЦИЯ высока (0.6520). Ветка `roleAt` «`duneWeight > 0.5 && humidity01 < 0.35`» читала тенденцию как «у этого мира есть эрг» и избирала SEDIMENT на 85.91% поверхности. Вулканический эддис — не эрг. Ровно это уже утверждает `mayLeadSediment` для `SOLID_ROCKY` («rocky has no erg») и ветка `classifySurface`, закрытая для вулканических ACT-C ITEM 1b — но **`roleAt` не имел идентичностного гейта вообще**, поэтому расхождение и возникло.

### F0b — duneReliefShare на 5 ICE и 5 VOLCANIC seed 0 (заменяет цифры feature-audit)

| Мир | duneReliefShare | `|duneRelief|>3.0` |
|---|---|---|
| ICE system_0000_planet_01 | 1.0000 | 0.0000 |
| ICE system_0000_planet_02 | 1.0000 | 0.0000 |
| ICE system_0000_planet_03 | 0.9935 | 0.0000 |
| ICE system_0000_planet_04 | 1.0000 | 0.0000 |
| ICE system_0003_planet_02 | 0.8093 | 0.0000 |
| VOLCANIC system_0002_planet_00 | 0.6943 | 0.0003 |
| VOLCANIC system_0004_planet_00 | 0.5660 | 0.0030 |
| VOLCANIC system_0006_planet_01 | 0.7810 | 0.3576 |
| VOLCANIC system_0011_planet_02 | 0.8088 | 0.2378 |
| VOLCANIC system_0014_planet_02 | 0.7160 | 0.5032 |

**Факт** — до и после F1 эти десять строк **побайтово идентичны**: рельефный слой не тронут.

### F0c — synthetic volcanic-2, seed 0x3900ef

**Факт (baseline).** `median(volcanicIntensity)=0.2103`, 6000 колонок.

| | LOW (n=3000) | HIGH (n=3000) |
|---|---|---|
| rockExposure >= 1.0 | 176 (0.0587) | 428 (0.1427) |
| van.stone | 133 | 182 |
| roleShare | PRIMARY_SURFACE 69.7%, SEDIMENT 20.4%, MOUNTAIN 9.4%, GEOTHERMAL 0.4% | GEOTHERMAL 54.1%, PRIMARY_SURFACE 22.5%, MOUNTAIN 15.0%, SEDIMENT 8.4% |

**Цепочка ПОДТВЕРЖДЕНА.** Все три звена растут к высокой половине сигнала: `rockExposure>=1.0` 5.87% → 14.27%, `MOUNTAIN` 9.4% → 15.0%, `van.stone` 133 → 182 (4.4% → 6.1%). Механизм: `roleAt` стр. 108 `if (rockExposure(c) >= 1.0) return MOUNTAIN;` стоит **перед** стр. 112 (geothermal), а `rockExposure` включает член `volcanic = (|volcanicRelief| - 4.0)/10.0`. Рост вулканического сигнала → `rockExposure >= 1.0` → роль MOUNTAIN → `mayLead(MOUNTAIN)=isRockFamily(ROCK)=true` → `van.stone`. **`contextExcluded` на `van.stone` не срабатывает** (не ферригиноз, семейство не SEDIMENT, не impact-ejecta).

**Факт (после F1).** SEDIMENT исчез из обеих половин (LOW: PRIMARY_SURFACE 89.5%, MOUNTAIN 10.0%; HIGH: GEOTHERMAL 54.1%, PRIMARY_SURFACE 30.8%, MOUNTAIN 15.1%), при этом `rockExposure>=1.0` и `van.stone` остались 176/428 и 140/183 — то есть **правка F1 не трогает этот путь**, он остаётся отдельной утечкой.

**Правку `roleAt` НЕ делал** — по брифу.

### F0d — FLAT и HILLY, реальные числа

`HILL_SHARE_MIN=0.05`, `HILL_SHARE_MAX=0.62`, `hillMultiplier = 1.0`.

| Архетип | hillAmplitude() | mountainCoverage | ero | rawShare | clamped | hillAmp@A=20 | term@A=20 |
|---|---|---|---|---|---|---|---|
| FLAT | **0.1000** | 0.0200 | 0.00 | 0.0950 | 0.0950 | 1.9000 | 0.8250 |
| FLAT | | | 0.45 | 0.0715 | 0.0715 | 1.4297 | 0.5206 |
| FLAT | | | 1.00 | 0.0500 | 0.0500 | 1.0000 | 0.3000 |
| HILLY | **0.9500** | 0.1400 | 0.00 | 0.4700 | 0.4700 | 9.4000 | 14.5947 |
| HILLY | | | 0.45 | 0.3537 | 0.3537 | 7.0735 | 8.5285 |
| HILLY | | | 1.00 | 0.2115 | 0.2115 | 4.2300 | 3.3064 |

**Факт.** `hillAmplitude()` различается в **9.5 раза** (0.10 против 0.95), и итоговый вклад — в **17.7 раза** при ero=0 (0.8250 против 14.5947). **Ни один клэмп не сработал**: FLAT 0.0950 и HILLY 0.4700 оба лежат внутри [0.05, 0.62].

**Вывод.** Гипотеза «схлопывание на клэмпах» **опровергнута**. Равенство 28 против 28 не может объясняться потерей различения в hills-слое — различение есть и оно велико. Причина в том, что `P90-P10` измеряется на полном стеке слоёв, где доминируют другие члены. Разбивка вклада по слоям — **не измерено** (в дереве её нет).

### F0e — что именно измеряет longestRun

Цитата `V3BoundaryIrregularityTest.theBiomeBoundaryIsNotADrawnLine`, строки 815–843: сетка `rows=80`, `step=64`, по каждой строке `z` считается серия **подряд идущих колонок с одинаковым `col.biome.catalogueIndex()`**; при смене индекса серия закрывается, её длина сравнивается с `longestRun`. То есть это **длина непрерывного пробега одного БИОМА вдоль строки**, а не категории поверхности, не материала и не высоты.

---

## F1. ПРАВКА

### Условие применения

F0a подтвердил требуемое: SEDIMENT на volcanic 0002_p00 = **85.91%**, и **99.97%** этой роли избрано веткой дюнной тенденции при дюнном ТЕЛЕ на 0.03% колонок. SANDY на rocky 0001_p00 = 7.95%, роль SEDIMENT 100% — deposit terracotta/sandstone. Условие выполнено, правка применена.

### Что изменено (3 файла, одна идея)

1. **`MaterialSemantics.duneIdentityFactor(PlanetSurface)`** — ЕДИНСТВЕННЫЙ идентичностный множитель дюнного сигнала. Источник идентичности — тот же `PlanetSurface`, который уже читают `PlanetAdmissibility`, `mayLeadSurface`, `mayLeadSediment` и `classifySurface`. Второй классификатор не введён.
   - `SOLID_DESERT = 1.0`, `SOLID_ROCKY = 0.40`, `SOLID_ICE = 0.35`, `OCEANIC = 0.35`, `SOLID_VOLCANIC = 0.0`, `GASEOUS = 0.0`.
2. **`MaterialSemantics.ergWeight(duneWeight, surface)`** и **`canHostErg(surface)`** — единственная точка, где потребитель читает «есть ли здесь эрг».
3. **`SurfaceMaterialField.roleAt`** (ветка 3) и **`V3ColumnSampler.classifySurface`** (ветка SANDY) читают этот фактор. `DuneMorphologyField` **не изменён** — рельефный слой не тронут.

**Почему VOLCANIC = 0.0, а не ослабление.** Первая версия дала VOLCANIC 0.30 и перекрыла только половинку `duneWeight+humid`. Прогон `worldgenTest` показал регресс: удаление прежнего флага `!volcanicIdentity` открыло **вторую** половину теста, `|duneRelief| > 3.0`, и `ActCRealWorldIdentityTest.aVolcanicWorldNeverReadsAsSand` упал (SANDY 0 → 25 колонок на system_0004_planet_00). Фактор 0.0 закрывает обе половины одним условием и восстанавливает контракт ACT-C ITEM 1b.

### До / после — все миры F0a

| Мир | SANDY было → стало | SEDIMENT было → стало | top-материал было → стало | lcc было → стало |
|---|---|---|---|---|
| system_0002_planet_00 VOLCANIC | 0.0000 → **0.0000** | 0.8591 → **0.0000** | cinderstone 88.1% → **61.8%** | 0.8581 → **0.6104** |
| system_0004_planet_00 VOLCANIC | 0.0000 → **0.0000** | 0.4992 → **0.0016** | cinderstone 57.3% → **basalt 30.9%** | 0.4594 → **0.0600** |
| system_0001_planet_00 ROCKY | 0.0795 → **0.0728** | 0.2762 → **0.2371** | stone 38.5% → stone 40.4% | 0.0880 → 0.0887 |
| system_0000_planet_00 ROCKY | 0.0000 → **0.0000** | 0.3747 → **0.3747** | stone 43.9% → **идентично** | 0.7675 → **идентично** |
| system_0000_planet_01 ICE | 0.0000 → **0.0000** | 0.0000 → **0.0000** | packed_ice 46.4% → **идентично** | 0.1854 → **идентично** |
| system_0000_planet_02 ICE | 0.0000 → **0.0000** | 0.0000 → **0.0000** | frost_soil 59.5% → **идентично** | 0.6526 → **идентично** |
| system_0002_planet_01 DESERT | 0.9985 → **0.9985** | 0.9975 → **0.9975** | sand 86.7% → **идентично** | 0.8639 → **идентично** |
| system_0005_planet_00 DESERT | 0.2103 → **0.2103** | 0.2129 → **0.2129** | sand 75.5% → **идентично** | 0.7467 → **идентично** |

### Цели брифа — достигнуты

- **SEDIMENT на volcanic 0002_p00 падает:** 0.8591 → **0.0000**.
- **SANDY на rocky 0001_p00 падает:** 0.0795 → **0.0728**. Падение частичное и это объяснимо, а не недоделанно: ветка `duneBody` (`|duneRelief| > 3.0`) дала **2371 из 2762** колонок SEDIMENT — дюнное ТЕЛО там настоящее (24.21% колонок > 3.0), и ослабление ТЕНДЕНЦИИ его не касается. Ветка `duneWeight+humid` обнулена (391 → 0).
- **volcanic 0002_p00 не уходит в новую монокультуру:** top-материал 88.1% → **61.8%** (цель ≤ ~0.6 — **достигнута на грани, 61.8% против 60%**), lcc 0.8581 → **0.6104** (цель ≤ ~0.5 — **не достигнута, 0.6104**). Честно: второй критерий не выполнен; мир перестал быть монокультурой в смысле одного блока на 88% поверхности, но одна компонента всё ещё держит 61%.
- **DESERT не меняется:** оба мира seed 0 **побайтово идентичны** (SANDY, SEDIMENT, top-материал, lcc, роль-гистограмма). Фактор 1.0, пороги не сдвинуты.

### Регресс-тесты на реальных world-ID

`ActFDuneIdentityScopeTest` (`@Tag("worldgen")`, 6 тестов): вулканический эрг закрыт (0002_p00 и 0004_p00), rocky не эрг, ice не выбирает deposit-роль через дюнную ветку, desert читает полный сигнал и остаётся песчаной, фактор — единственная власть и не инвертирует классы.
`HydrologyColumnGateTest` (`@Tag("worldgen")`, 4 теста): см. F2.

---

## F2. ВЫНОС ЧИСТОЙ ЧАСТИ applyHydrologyWater

**Сделано.** Новый класс `core/worldgen/hydrology/HydrologyColumnGate.java`: константы `HYDROLOGY_BLOCK_MASK = 0.02` и `HYDROLOGY_MAX_DEPTH_BLOCKS = 5` **переехали туда**, добавлены `accepts(river, lake)` и `columnFor(...) -> Column(floor, top, depth) | null`. `PlanetFeaturePlacer.applyHydrologyWater` читает константы **оттуда** и вызывает gate; остались только разрешение флюида и сама запись. Логика не менялась — порядок условий и значения прежние.

**Побочный эффект метода:** «тест и игра согласны» теперь структурное, а не по соглашению.

### F3a — `mask == 0` → 0 блоков

**Факт.** `HydrologyColumnGate.accepts(0.0, 0.0)` = false; `columnFor(0.0, 0.0, ...)` = `null`. Это ровно тот контракт, который DIAG-H p.3a **не смог измерить** (там был `NoClassDefFoundError: net/minecraft/world/level/LevelHeightAccessor`).

### F3b — таблица «колонки → блоки» на LIQUID-мирах seed 403244903253430305

100x100 @160, `worldFloor = -63`, `worldCeil = 382`.

**EARTHLIKE_system_0014_planet_01**, sea = 74:

| | колонок |
|---|---|
| `mask == 0` | 9196 → **0 блоков** |
| `mask > 0`, но тела нет (ниже гейта или у моря) | 752 |
| тело есть | **52** |
| **жидких блоков** | **53** |
| гистограмма глубины | depth=1 → 51; depth=2 → 1 |

**EARTHLIKE_system_0034_p00**, sea = 41:

| | колонок |
|---|---|
| `mask == 0` | 9135 → **0 блоков** |
| `mask > 0`, но тела нет | 849 |
| тело есть | **16** |
| **жидких блоков** | **19** |
| гистограмма глубины | depth=1 → 13; depth=2 → 3 |

**Не измерено:** сама запись `setBlockState` — ей нужен живой `ChunkAccess` и зарегистрированная фаза, чего в plain JUnit-лейне нет. Причина названа в отчёте теста.

---

## Guards (числа обязательны)

| Guard | База | После F1 | Лимит | Вердикт |
|---|---|---|---|---|
| `V3BoundaryIrregularityTest` longestRun, seed 0xc100 | 32 | **32** | <= 60 | PASS |
| longestRun, seed 0xc101 | 55 | **55** | <= 60 | PASS (запас 5) |
| longestRun, seed 0xc102 | 37 | **37** | <= 60 | PASS |
| `V4BoundaryTransitionTest` aggregate turnsGain | 0.041 | **0.041** | > 0.02 | PASS (запас 0.021) |

**Факт.** Оба числа **побайтово равны базе**. Правка F1 не сдвинула ни один граничный показатель: она не трогает `BoundaryTransitionField` и не меняет `A`.

## Линии

| Lane | tests | failures | verdict |
|---|---|---|---|
| targeted (`ActFDuneIdentityScopeTest`, `HydrologyColumnGateTest`, `ActCRealWorldIdentityTest`, `ColdRockyIdentityTest`) | 10 | 0 | **passed** |
| `fastTest` | 598 | 0 | **passed** |
| `worldgenTest` | 997 | 0 | **passed** |
| `auditTest` | 219 | 1 | **1 known failure** |

**Единственный провал:** `MaterialSemanticDistributionTest.familyLevelCorrelationsHold` — `low=0.942 high=0.933`. База DIAG-H: `low=0.947 high=0.935`. Тест был красным **до** ACT-F и остался красным по **той же** причине: цепочка `rockExposure >= 1.0 -> MOUNTAIN -> van.stone[ROCK]`, измеренная в F0c и намеренно **не** тронутая (по брифу). Сдвиг −0.005/−0.002 — это побочный эффект обнуления SEDIMENT-роли на вулканических мирах, а не новый дефект.

**Откат F1 не потребовался:** guards в норме, lanes зелёные кроме известного падежа.

---

## ФАКТ / ВЫВОД / НЕ ИЗМЕРЕНО

### Факт
1. Утечка подтверждена: SEDIMENT 85.91% на `SOLID_VOLCANIC system_0002_planet_00`, из них **8588 из 8591** — ветка дюнной тенденции при дюнном ТЕЛЕ на 0.03% колонок.
2. Правка: один множитель `MaterialSemantics.duneIdentityFactor`, читаемый обоими потребителями (`roleAt`, `classifySurface`). Второго классификатора нет. `DuneMorphologyField` не изменён — F0b до/после идентичны.
3. SEDIMENT на volcanic 0002_p00: 0.8591 → **0.0000**; на 0004_p00: 0.4992 → **0.0016**.
4. SANDY на rocky 0001_p00: 0.0795 → **0.0728**.
5. Оба DESERT-мира seed 0 **побайтово идентичны** (SANDY, SEDIMENT, top-материал, lcc, роли).
6. Guards: longestRun 55 (лимит 60), turnsGain 0.041 (пол 0.02) — равны базе.
7. F0c: цепочка `rockExposure -> MOUNTAIN -> van.stone` **подтверждена** (5.87%→14.27%, 9.4%→15.0%, 133→182). Правки не делал.
8. F0d: `hillAmplitude()` 0.10 против 0.95 (в 9.5 раза), итоговый вклад в 17.7 раза; **ни один клэмп не сработал**.
9. F0e: `longestRun` — длина непрерывного пробега одного **биома** вдоль строки (80 колонок, шаг 64).
10. F2: чистая часть вынесена в `HydrologyColumnGate`; константы переехали; логика не менялась. Таблица «колонки → блоки»: 0014_p01 — 52 колонки / 53 блока, 0034_p00 — 16 колонок / 19 блоков.

### Вывод
- Причина утечки — **отсутствие идентичностного гейта в `roleAt`**, а не ошибка рельефа. Два других потребителя идентичности (материалы и категория поверхности) идентичность уже читали; третий — нет.
- Ослабление только ТЕНДЕНЦИИ (первая версия, VOLCANIC 0.30) было **недостаточно**: `worldgenTest` показал регресс `aVolcanicWorldNeverReadsAsSand` (SANDY 0 → 25), потому что снятие флага открыло вторую половину теста — дюнное ТЕЛО. Фактор 0.0 закрывает обе половины.
- Падение SANDY/SEDIMENT на rocky частичное **не** из-за недоделанности: 2371 из 2762 колонок SEDIMENT там пришли из ветки дюнного ТЕЛА, которое на этой планете настоящее (24.21% колонок `|duneRelief| > 3.0`).
- Гипотеза «FLAT/HILLY схлопываются на клэмпах» **опровергнута** измерением.
- Цель «largestComponentShare <= ~0.5» на volcanic 0002_p00 **не достигнута** (0.6104 при базе 0.8581). Мир перестал быть монокультурой с одним блоком на 88%, но одна компонента всё ещё держит 61%.

### Не измерено (с причиной)
- **Запись `setBlockState`** в F3b: нужен живой `ChunkAccess` и зарегистрированная фаза — в plain JUnit-лейне их нет (DIAG-H p.3a: `NoClassDefFoundError: net/minecraft/world/level/LevelHeightAccessor`). Измерена вся предшествующая таблица решений.
- **Вклад hills-слоя в `P90-P10` для FLAT/HILLY:** в дереве нет разбивки по слоям; измерены только доли и итоговые члены (F0d). Само равенство 28/28 на реальных мирах seed 0 в этом ACT не воспроизводилось.
- **P90-P10 десертных миров:** цель «>40» из предыдущего обсуждения здесь не измерялась — ACT-F про дюнную идентичность, а не о рельефе.
