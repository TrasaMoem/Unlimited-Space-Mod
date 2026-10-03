# ACT-G — ROLE ORDER FIX + VOLCANIC/ROCKY RESIDUALS

**Mode:** ACT. Ключ (seed, id). Все числа — вывод harness `ActGRoleOrder` на текущем дереве.
**База:** `5fea6a7` (ACT-F). Коммит G0+G1: `4d66086`. Таблицы: `actg-before-*.txt` / `actg-after-*.txt`.
**G1 применена** — условие G0c выполнено (перекрытие измерено и ненулевое).

---

## G0. ИЗМЕРЕНИЯ (production не менялся на момент замера)

### G0a — volcanic `system_0002_planet_00` после F1: что занимает компоненту 0.61

`roleShare`: PRIMARY_SURFACE 83.3%, MOUNTAIN 16.7%, GEOTHERMAL 0.0%
`blockShare`: us.cinderstone 61.8%, van.basalt 21.0%, us.astral_basalt 8.8%, van.blackstone 4.6%, van.stone 3.1%, van.terracotta 0.7%
`familyShare`: VOLCANIC_ASH 61.8%, VOLCANIC_DARK 25.6%, DARK_ROCK 8.8%, ROCK 3.8%
`largestComponentShare` = **0.6104**, 989 компонент

Крупнейшая компонента (6104 клетки, valueIndex=2):

| | |
|---|---|
| блок | **us.cinderstone 95.3%**, van.stone 4.7% |
| роль | PRIMARY_SURFACE 95.3%, MOUNTAIN 4.7% |
| макрогеология | CRATER 37.4%, MOUNTAIN 23.8%, CANYON 17.1%, PLAINS 14.9%, BASIN 6.8% |
| биом | dune_sea 50.3%, arid_rock 27.1%, rocky_highland 22.7% |
| категория | DUSTY 82.5%, ROCKY 17.5% |

**Факт.** Компонента 0.61 — это **не** остаток SEDIMENT и не rock-leak: это `us.cinderstone` под ролью PRIMARY_SURFACE, то есть вулканическая пемза в своём законном месте. GEOTHERMAL на этом мире 0.0%.

**Вывод.** Компонента объясняется сама по себе: пепло-выброс `us.cinderstone` — `MaterialFamily.ROCK_VOLCANIC` с тегом `VOLCANIC + POROUS + SURFACE_FORMING + REGOLITH`, классифицируемый в `VOLCANIC_ASH` — доминирующий на 61.8% поверхности. Это **не** дефект порядка ролей: роль там PRIMARY_SURFACE, а не MOUNTAIN. Критерий «largestComponentShare <= 0.5» из ACT-F на этом мире **не достигается правкой порядка ролей**, потому что 0.61 — это связность одного материала в одном регионе (CRATER + MOUNTAIN + CANYON), а не захват роли.

### G0b — rocky `system_0001_p00`: какая ветка выбирает SEDIMENT

PRODUCER: duneWeight 0.6365, ergWeight 0.2546, identityFactor 0.4000

| | колонок |
|---|---|
| CONSUMER SEDIMENT роль | 2371 (23.71%) |
| ветка **duneBody** (`|duneRelief| > 3.0`) | **2371 (100%)** |
| ветка erg+dry | 0 |
| lakeMask / riverMask / other | 0 / 0 / 0 |
| **сумма** | **2371** |

SANDY-категория: 728 (7.28%), ветка duneBody 728 (100%), из них роль SEDIMENT **100.0%**, макрогеология CRATER 57.0%, PLAINS 19.8%, MOUNTAIN 12.6%, BASIN 10.6%.

**Факт.** После ACT-F (G0c из ACT-F) ветка `erg+dry` обнулена, и **вся** оставшаяся SEDIMENT-роль приходит из ветки дюнного ТЕЛА `|duneRelief| > 3.0`.

### G0c — перекрытие rockExposure и геотермального гейта (РЕШАЮЩЕЕ)

A = `rockExposure(c) >= 1.0`, B = `|volcanicRelief| > 8.0 || volcanicIntensity > 0.35`

| Мир | A | B | **A AND B** | MOUNTAIN в перекрытии | GEOTHERMAL в перекрытии |
|---|---|---|---|---|---|
| system_0002_planet_00 | 1106 | 1 | **0** | 0 | 0 |
| system_0004_planet_00 | 2045 | 3584 | **752** | **752** | **0** |
| system_0006_planet_01 | 103 | 4576 | **84** | **84** | **0** |
| system_0011_planet_02 | 747 | 3912 | **350** | **350** | **0** |
| system_0014_planet_02 | 877 | 4554 | **481** | **481** | **0** |

**Факт. Перекрытие есть на 4 мирах из 5, суммарно 1667 колонок, и НИ ОДНА из них не дошла до GEOTHERMAL** — все разрешились в MOUNTAIN, потому что тест на rockExposure стоял первым.

**Вывод.** Условие G1 выполнено: `rockExposure` содержит член `(|volcanicRelief| - 4.0)/10.0`, поэтому рост термального сигнала насыщает rockExposure и термальная земля читалась как голая порода.

---

## G1. ПРАВКА roleAt

**Применена** — G0c показал перекрытие (1667 колонок, все → MOUNTAIN, ни одна не дошла до GEOTHERMAL).

Один блок перенесён в `SurfaceMaterialField.roleAt`: тест `|volcanicRelief| > 8.0 || volcanicIntensity > GEOTHERMAL_INTENSITY` → GEOTHERMAL поднят **выше** `rockExposure(c) >= 1.0` → MOUNTAIN.

Это **сужение**, а не ослабление: геотермальный предикат строже каменного (нужен relief > 8 ИЛИ intensity > 0.35, тогда как rockExposure насыщается уже при relief ≥ 14), поэтому каждая колонка, которую он забирает, ранее читалась как MOUNTAIN.

### Роли до / после — 2 мира каждой family

| Мир | family | было | стало |
|---|---|---|---|
| system_0000_planet_00 | ROCKY | PRIMARY_SURFACE 45.7%, SEDIMENT 37.5%, CRYSTAL 8.7%, MOUNTAIN 8.1%, GEOTHERMAL 0.1% | PRIMARY_SURFACE 45.8%, SEDIMENT 37.5%, CRYSTAL 8.7%, MOUNTAIN 7.9%, GEOTHERMAL 0.2% |
| system_0001_planet_00 | ROCKY | PRIMARY_SURFACE 73.9%, SEDIMENT 23.7%, MOUNTAIN 2.4%, GEOTHERMAL 0.1% | PRIMARY_SURFACE 74.1%, SEDIMENT 23.7%, MOUNTAIN 2.2%, GEOTHERMAL 0.1% |
| system_0002_planet_01 | DESERT | SEDIMENT 99.8%, GEOTHERMAL 0.1%, MOUNTAIN 0.1% | SEDIMENT 99.8%, GEOTHERMAL 0.2%, MOUNTAIN 0.1% |
| system_0005_planet_00 | DESERT | PRIMARY_SURFACE 78.7%, SEDIMENT 21.3%, GEOTHERMAL 0.0% | **идентично** |
| system_0000_planet_01 | ICE | PRIMARY_SURFACE 83.3%, CRYSTAL 16.7%, MOUNTAIN 0.0% | **идентично** |
| system_0000_planet_02 | ICE | PRIMARY_SURFACE 88.2%, CRYSTAL 11.1%, MOUNTAIN 0.6%, GEOTHERMAL 0.1% | **идентично** |
| system_0012_planet_00 | OCEANIC | SOIL 97.4%, SEDIMENT 1.9%, MOUNTAIN 0.4%, GEOTHERMAL 0.3% | SOIL 97.4%, SEDIMENT 1.9%, GEOTHERMAL 0.4%, MOUNTAIN 0.3% |
| system_0015_planet_00 | OCEANIC | PRIMARY_SURFACE 89.4%, CRYSTAL 10.1%, MOUNTAIN 0.4%, GEOTHERMAL 0.2% | PRIMARY_SURFACE 89.4%, CRYSTAL 10.1%, MOUNTAIN 0.3%, GEOTHERMAL 0.3% |

**Сдвиги > 3 п.п.: НИ ОДНОГО.** Максимальный сдвиг — GEOTHERMAL 0.3% → 0.4% на OCEANIC system_0012_p00 (0.1 п.п.) и MOUNTAIN 8.1% → 7.9% на ROCKY system_0000_p00 (0.2 п.п.). Роли на ICE-мирах и на DESERT system_0005_p00 не сдвинулись вовсе.

### Sulfur (риск G1) — доля и разреженность

| Мир | sulfurCols было → стало | было → стало (доля) | компонент | крупнейшая компонента | компонент ≥20 клеток |
|---|---|---|---|---|---|
| system_0004_planet_00 | 122 → 156 | 1.22% → **1.56%** | 126 | 3 клетки (**1.92%** всех sulfur) | **0** |
| system_0014_planet_02 | 227 → 246 | 2.27% → **2.46%** | 183 | 5 клеток (**2.03%** всех sulfur) | **0** |
| system_0002_p00 | 0 → 0 | 0% | — | — | — |
| system_0006_p01 | 0 → 0 | 0% | — | — | — |
| system_0011_p02 | 0 → 0 | 0% | — | — | — |

**Оба допуска выполнены.** Доля ≤ 3% на обоих мирах (1.56% и 2.46%), и sulfur **пространственно разрежен**: 126 и 183 отдельных компоненты, крупнейшая — 3 и 5 клеток (1.9% и 2.0% от всех вхождений), ни одной компоненты ≥ 20 клеток. Весь sulfur проходит через роль **GEOTHERMAL** (`us.sulfurstone@GEOTHERMAL`), как и до правки.
`VolcanicSulfurstoneAccentTest.sulfurstoneCannotDominateTheGeothermalSubstrate()` — **PASSED**.

---

## G2. Rocky system_0001_p00 — решение: ветка ЛЕГИТИМНА, оставлена

**Факт (G0b).** Вся SEDIMENT-роль (2371 колонок) приходит из ветки **дюнного ТЕЛА** `|duneRelief| > 3.0`. Этот мир — `SOLID_ROCKY`, `type=BARREN`, `duneWeight=0.6365`, и на нём `|duneRelief| > 3.0` держится на 24.21% колонок (замер ACT-F).

**Вывод — решение: оставить.** Ветка обоснована идентично тому, что уже записано в проде: `mayLeadSediment` для `SOLID_ROCKY` (MaterialSemantics стр. 251–253) разрешает семейство `SEDIMENT` сознательно, с комментарием *«a rocky world has no erg. Its loose material is WEATHERED ROCK — talus, scree, grit»*. Terracotta и sandstone — это и есть выветрелый камень (rock-flavored clastic deposit), а не дюнный песок.

**Факт, подтверждающий легитимность:** блоки SANDY-колонок этого мира — `van.terracotta 63.1%` и `van.sandstone 36.9%` (ACT-F п.6). `van.sand` (SAND family, настоящий эрг) на мире **0.0%**.

**Поэтому идентичностный гейт F1 здесь НЕ применяется.** Закрытие ветки дюнного тела на rocky означало бы запретить talus/grit — то есть ровно то, что `mayLeadSediment` разрешает по назначению. Запись в отчёте: ветка легитимна (talus/grit), оставлена как есть; SANDY-лейбл 7.28% на rocky — это маркировка rock-flavored deposit, а не утечка эрга.

---

## G3. familyLevelCorrelationsHold

**Не ослаблялся.** Результат — в разделе Guards/Lines.

### Результат прогона после G1 — low/high по всем мирам (тест НЕ ослаблялся)

| Мир | low | high | вердикт теста |
|---|---|---|---|
| desert-1 … desert-5 | 0.0 | 0.956 / 0.999 / 0.997 / 0.992 / 0.943 | PASS |
| volcanic-1 | 1.0 | 1.0 | PASS |
| **volcanic-2** | **0.942** | **0.982** | **PASS — было 0.942/0.933 (FAIL), стало 0.942/0.982** |
| volcanic-3 | 0.998 | 1.0 | PASS |
| volcanic-4 | 0.983 | 0.999 | PASS |
| volcanic-5 | 0.977 | 1.0 | PASS |
| ice-1 snowAccumulation | 0.998 | 1.0 | PASS |
| ice-1 rockExposure | 0.004 | 0.054 | PASS |
| … | | | |
| **rocky-2 rockExposure** | **0.874** | **0.789** | **FAIL** |

**Факт. G1 починил volcanic-2:** high поднялся 0.933 → 0.982 при неизменном low 0.942, и тест впервые прошёл весь VOLCANIC-блок (все 5 миров).

**Факт. Падение ПЕРЕМЕСТИЛОСЬ на rocky-2** (`rockExposure -> rock-family`, low 0.874 / high 0.789). Раньше оно было скрыто: тест абортился на volcanic-2 и до ROCKY-блока не доходил.

**Прямая проверка «регресс ли это».** Мир `rocky-2` (seed 0x3902ef, ROLLING) измерен harness'ом дважды — с G1 и на откаченной к `5fea6a7` ревизии `SurfaceMaterialField`:

| | low | high | HIGH > LOW |
|---|---|---|---|
| с G1 | 0.8739 | **0.7893** | false |
| без G1 | 0.8739 | **0.7909** | false |

**Факт. rocky-2 красный в обоих случаях**, разница 0.0016. Это **предсуществующий дефект**, а не регресс G1, и G1 его не ухудшил в сколько-нибудь значимой степени.

**Материал и ветка rocky-2 (high-половина).** `LOW blockShare`: van.stone[ROCK] 28.6%, van.basalt[VOLCANIC_DARK] 22.4%, van.terracotta[ROCK] 17.4%, van.sandstone[ROCK] 17.1%. `HIGH`: van.stone[ROCK] 27.5%, van.basalt[VOLCANIC_DARK] 19.4%, van.sandstone[ROCK] 18.6%.
`HIGH roleShare`: PRIMARY_SURFACE 42.3%, SEDIMENT 30.5%, SOIL 20.8%, MOUNTAIN 6.1%, GEOTHERMAL 0.4% против LOW PRIMARY_SURFACE 52.9%, SEDIMENT 34.5%, SOIL 12.6%.

**Вывод по rocky-2.** Рост rockExposure увеличивает долю FROZEN (`van.snow` 6.5% → 13.4%), а не rock-family: этот мир — `SOLID_ROCKY` при temperature01 0.45, и холодный материал приходит через роль **SOIL/PRIMARY_SURFACE**, а rock-роль (`MOUNTAIN` 6.1%) слишком мала, чтобы переломить долю. То есть здесь family-корреляция инвертирована не из-за порядка ролей G1, а из-за того, что на этом профиле каменная доля и так почти насыщена (0.87 в low-половине) — места для роста нет. Тест не ослаблялся.

---

## Guards (числа обязательны)

| Guard | База | После G1 | Лимит | Вердикт |
|---|---|---|---|---|
| `longestRun`, seed 0xc100 | 32 | **32** | <= 60 | PASS |
| `longestRun`, seed 0xc101 | 55 | **55** | <= 60 | PASS (запас 5) |
| `longestRun`, seed 0xc102 | 37 | **37** | <= 60 | PASS |
| `aggregate turnsGain` | 0.041 | **0.041** | > 0.02 | PASS (запас 0.021) |

**Факт.** Оба числа равны базе. **Откат G1 не потребовался.**

## Линии

| Lane | tests | failures | verdict |
|---|---|---|---|
| targeted (VolcanicSulfurstoneAccentTest, ActFDuneIdentityScopeTest, ActCRealWorldIdentityTest, HydrologyColumnGateTest) | 10 | 0 | **passed** |
| `fastTest` | 598 | 0 | **passed** |
| `worldgenTest` | 997 | 0 | **passed** |
| `auditTest` | 224 | 1 | 1 known failure |

**Единственный провал:** `MaterialSemanticDistributionTest.familyLevelCorrelationsHold` на **rocky-2** (`low=0.874 high=0.789`) — см. G3. До G1 этот тест падал на volcanic-2; после G1 volcanic-2 проходит и падение переместилось на rocky-2, который красен и без G1.

---

## ФАКТ / ВЫВОД / НЕ ИЗМЕРЕНО

### Факт
1. **G0c (решающее):** перекрытие `rockExposure >= 1.0` и геотермального гейта измерено на 4 мирах из 5 — 752 / 84 / 350 / 481 колонок, суммарно **1667**, и **ни одна не достигла GEOTHERMAL** (все → MOUNTAIN).
2. **G0a:** компонента 0.6104 на volcanic 0002_p00 — это `us.cinderstone` 95.3% под ролью **PRIMARY_SURFACE**, макрогеология CRATER 37.4% / MOUNTAIN 23.8% / CANYON 17.1%, биом dune_sea 50.3%. GEOTHERMAL 0.0%.
3. **G0b:** вся SEDIMENT-роль rocky 0001_p00 (2371 колонок) — из ветки дюнного ТЕЛА `|duneRelief| > 3.0`; ветка `erg+dry` = 0.
4. **G1 применена:** GEOTHERMAL поднят выше `rockExposure >= 1.0`. Сдвигов ролей **> 3 п.п. нет ни на одном** из 8 миров (2 мира × ROCKY/DESERT/ICE/OCEANIC); максимум 0.2 п.п.
5. **Sulfur:** 1.22% → 1.56% и 2.27% → 2.46% (допуск ≤ 3% соблюдён); 126 и 183 компоненты, крупнейшая 3 и 5 клеток, ни одной ≥ 20 — **пространственно разрежен**. `VolcanicSulfurstoneAccentTest` PASSED.
6. **Guards:** longestRun 32/55/37, turnsGain 0.041 — равны базе.
7. **G3:** volcanic-2 **починен** (0.933 → 0.982 при low 0.942); падение переместилось на rocky-2 (0.874/0.789), который красен и с G1, и без него (0.8739/0.7909).

### Вывод
- Порядок тестов в `roleAt` был реальным дефектом: 1667 колонок термальной земли читались как голая порода. G1 это устранила, и корреляция volcanicIntensity → тёмная/пепельная масса на volcanic-2 стала строгой (0.942 < 0.982).
- Компонента 0.61 на volcanic 0002_p00 — **не** дефект порядка ролей и не утечка: это вулканическая пемза под PRIMARY_SURFACE в связном регионе. Критерий ACT-F «largestComponentShare ≤ 0.5» на этом мире правкой порядка ролей **не достигается** и не должен был: он про связность материала, а не про роль.
- Rocky SANDY 7.28% — легитимный rock-flavored deposit (terracotta + sandstone, `van.sand` = 0.0%), и `mayLeadSediment` для `SOLID_ROCKY` разрешает его сознательно («talus, scree, grit»). Идентичностный гейт F1 здесь не применялся.
- rocky-2 — отдельный, предсуществующий дефект: rock-семейство почти насыщено (0.874) в low-половине, и рост rockExposure на этом профиле приносит FROZEN, а не rock.

### Не измерено (с причиной)
- **Почему rocky-2 инвертирован**, до уровня отдельного механизма: измерены доли ролей и блоков по половинам, но разложение по каналам (`slope` / `elevation01` / `glacialRelief`) в дереве отсутствует — в ACT-G это не измерялось.
- **ICE и ROCKY половины `familyLevelCorrelationsHold` целиком**, кроме rocky-2: тест падает на rocky-2 и до оставшихся миров не доходит.
- **Поведение ночных прогонов (`fastTest`/`worldgenTest`/`auditTest` по отдельности)**: `auditTest` содержит вложенные вызовы, отдельный прогон не делался.
