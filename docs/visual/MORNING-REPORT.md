# MORNING REPORT — Ночной прогон ACT-Q (ветка `act-o`)

Коммиты: `d1ca869` (палитра), `022dd18` (вулкан. фон), `03cac6c` (фон ICE/ROCKY/DESERT).
Детальный ход работы: `docs/visual/NIGHT-LOG.md`. Аудит палитры: `docs/diag/PALETTE-PATHS.md`.

## 1. Family / мир / рубрика (0–2; приёмка ≥ 8 и ни одного 0)

| family | мир (19234) | до | после | статус |
|---|---|---|---|---|
| VOLCANIC | system_0000_planet_00 | 4/10 | 7/10 | частично |
| ICE | system_0000_planet_03 | 3/10 | 7/10 | частично |
| ROCKY | system_0000_planet_01 | 4/10 | 8/10 | **принято** |
| DESERT | system_0001_planet_00 | 3/10 | 6/10 | не принято |
| EARTHLIKE | system_0007_planet_01 | 5/10 | 7/10 | частично |
| OCEANIC | system_0002_planet_01 | 8/10 | 8/10 | без изменений (регресс) |

Критерии: форма рельефа, масштаб, материалы и цвета, вода/лава, разнообразие.

## 2. Панели «игра / референс»

- До: `docs/visual/shots/q0/VOLCANIC_19234_0000_p00_*.png` (белый кальцитовый мир — совпадает с жалобой «калцит»).
- После: `docs/visual/shots/it1/VOLCANIC_19234_0000_p00_{1_ground,2_aerial,3_top,5_f3}.png`,
  `it1/ICE_19234_0000_p03_{1_ground,2_aerial}.png`, `it1/ROCKY_19234_0000_p01_1_ground.png`,
  `it1/DESERT_19234_0001_p00_{1_ground,2_aerial}.png`, `it1/EARTHLIKE_19234_0007_p01_1_ground.png`.
- Референсы: `References/{Volcanic,Iced,Rocky,Desert,Earthlike,Oceanic}/*.jpg`.

## 3. Что изменено

| файл | причина по коду | результат |
|---|---|---|
| `PlanetGeologyPalette.java` | палитра резолвилась по физической допустимости, семантика (`MaterialSemantics`) не вызывалась вовсе | каждый роль-материал и каждый провинциальный бланкет проходят `mayLead(...)`; отказ → легальный материал роли → каталог (строгий, затем climate-relaxed) → deep stone |
| `MaterialSemantics.java` | класс поверхности слишком груб: `ORGANIC` запрещён на OCEANIC (море ила = ложное срабатывание) и на SOLID_ROCKY (обитаемый мир = камень); MOUNTAIN разрешал любой камень (вулкан из песчаника); GEOTHERMAL отказывал жерлу ледяного мира | OCEANIC допускает органику морского дна; SOLID_ROCKY допускает organic/sand там, где есть органический покров (`PlanetCharacterWeights.organicWeight() > 0`, существующий authority); MOUNTAIN/GEOTHERMAL стали surface-aware |
| `MaterialVariantField.java` | вариант читал 3-арг `mayLead` без профиля | тот же gate, что и у палитры |
| `ElevationField.java` | между образованиями не было рельефа семьи | `surfaceBackgroundField`: ridge + sheet + рёбра, фоновый рельеф ICE/ROCKY/DESERT/VOLCANIC |
| `TerrainShaper.java` | band-clamp съедал новый фон на низкоамплитудных мирах; террасирование мез доступно на любом классе | crest выше полосы (как edifice по ACT-P), trough — внутри полосы; PLATEAU-бенчи запрещены на VOLCANIC/ICE/OCEANIC |

Метрики `H_P90P10` (256-окно, медиана 3 окон, seed 19234): VOLCANIC 20/9/2 → 30/30/29;
ICE 18/8/14 → 24/37/27; ROCKY 12/14/5 → 25/21/21; DESERT 10/3/16 → 17/19/22;
EARTHLIKE 10/5/5 без изменений; OCEANIC без изменений (контроль).
Гварды: `longestRun` ≤ 60 и `turnsGain` > 0.02 — V3/V4 boundary-тесты PASSED (числа не двигались).
`SLOPE30` ≤ 0.136 (в коридоре спеки V7), `STEP6` ≤ 0.015 — стен и террасирования нет.

## 4. PALETTE-PATHS: откуда брались calcite / red sand / stone

`docs/diag/PALETTE-PATHS.md`. Факт: `palette().surfaceFor(province)` (PlanetChunkGenerator ~306,
`PlanetGeologyPalette.surfaceFor`) — единственный путь доминирующего слоя, и он не проходил
через `MaterialSemantics`. Сделано: см. §3 (один authority). После правки «вне роли» = 0.00 %
на 18 мирах; «вне языка поверхности» остаётся только там, где камень законен по роли
(MOUNTAIN/CRATER/CRYSTAL).

## 5. Ветки NEEDS-DECISION

Нет. Все правки в `act-o`.

## 6. Находки «метрики против игры»

- Метрика `H_P90P10` на 256-окне не видит конусы, если они не попали в окно (VOLCANIC_0009).
  В игре с высоты 100 бл. конус виден; в метрике окно без конуса даёт 8. Зафиксировано, не сглажено.
- Палитра меняет видимый блок мгновенно, а высота — нет: «метрики хорошие, в игре плохо»
  на ICED (H_P90P10 37 в одном мире, а на экране меловой лёд). Это разные слои, оба задеты.
- Запоздалое открытие: `ElevationScratch.delta()`, а не полная высота, — то, что шейпер
  добавляет к скелету. Первая версия фонового члена молча не действовала (найдено по коду).

## 7. Статус тестов

`fastTest` — PASS. Targeted: `HierarchicalTerrainTest`, `V3BoundaryIrregularityTest`,
`V4BoundaryTransitionTest`, `ActPEdificeContractTest`, `PaletteSemanticsContractTest`,
`TransectMetricsTest`, `PalettePathAuditTest` — PASS.
Полный `./gradlew test` запущен в фоне уже после сессии; его результат считать при повторе.

## 8. Топ-3 остающихся разрыва

1. **Лава не связана с конусами** (`lavaNearEdifice` 0.169–0.290 против фона 0.268–0.277);
   в кадре лавовых озёр/каналов нет. Факт: `FeaturePlacementField.lavaMask` считается от
   провинции, не от рельефа. Вывод: нужен читатель `nearestEdificeDistance` в лавовой
   провинции. Не измерено: форма каналов в игре.
2. **ROCKY/DESERT не добирают H_P90P10** (21/22 против цели 40/28). Факт: фоновый рельеф
   добавлен, но амплитуды мира малы. Вывод: либо поднимать профиль рельефа семьи, либо
   увеличивать площадь оснований образований.
3. **ICED: меловой лёд вместо льда/гряд.** Факт: в игре доминирует светлый фон, материковые
   пятна есть. Вывод: проверить ледяные провинции отдельно от биомных меток.
