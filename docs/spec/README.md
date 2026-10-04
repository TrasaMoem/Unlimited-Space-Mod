# СПЕКСЫ СЕМЕЙСТВ БИОМОВ — общие определения

**Режим:** только docs/ + src/test. Production worldgen не меняется.
**Назначение:** каждый спек фиксирует визуально-числовой эталон семейства (по референсам
`References/`) и 5–8 приёмочных критериев, по которым инструмент из `src/test` меряет
реально сгенерированные миры. Отчёты по замерам — формат **факт / вывод / не измерено**,
без немотивированных суждений (конвенция `docs/diag/REFERENCE-GAP.md`).

## Источники (в порядке приоритета)

1. `run/final-worldgen/reference-matrix.txt` — синтез визуального чтения всех референсов
   (materials с процентами, forms, feature density, transition, visual scale, HARD RULE).
   Единственная копия матрицы в дереве (путь `References/reference-matrix.txt` не существует).
2. `References/<Family>/…` — сами картинки (перечень в `REFERENCE-GAP.md` K0a).
3. `docs/diag/REFERENCE-GAP.md` — статусы «признак → прокси → значение» с тегами `[FINAL]`,
   `[ACT-x]`.
4. `run/final-worldgen/material-audit.txt`, `feature-audit.txt` — текущие числа (тег `[FINAL]`).

## Общие допущения

- Высота мира: `worldFloor=-63`, `worldCeil=382` (факт из `docs/diag/actf-F2-columns-to-blocks.txt`).
- Sea level **варьируется по планете** (измеренные примеры: 41 и 74 там же); в оценках
  «на глаз» используется ~64 как средний ориентир.
- 1 блок = 1 м ⇒ 1 км² = 1 000 000 блоков².
- Метрики блок-стадии (`setBlockState`) в JUnit недоступны (`NoClassDefFoundError:
  LevelHeightAccessor`) — блок-уровень мерится по pre-write решениям (см. M1
  `docs/diag/COLUMN-TO-BLOCK.md`).

## Определения метрик (используются во всех спеках)

| метрика | определение |
|---|---|
| `H_P90P10` | P90−P10 высоты поверхности колонки, бл. Сетка 256×256 бл., шаг 4 бл. (4096 сэмплов) на окно; по миру — медиана по окнам. |
| `H_DELTA_MAX` | max−min высоты внутри одного окна 256×256 бл., бл. (максимум по окнам мира). |
| `SLOPE30` | доля пар соседних сэмплов (шаг 4 бл.), для которых `atan(|Δh| / 4бл) > 30°`. |
| `FEATURES_KM2` | число локальных максимумов высоты (радиус 32 бл., строгий максимум, ничья = не максимум) на км². Диагностический компаньон `FEATURES_KM2_R8` — то же с радиусом 8 бл. (гребневой масштаб: дюнные гребни, рябь), т.к. радиус 32 бл. в гладком рельефе почти не находит изолированных пиков. |
| `familyShare` | доля семантического семейства (`MaterialSemanticFamily`) среди 10 000 колонок (сетка 100×100, шаг 160) — та же процедура, что `FinalWorldgenPackage`. |
| `largestVariantComponentShare`, `distinctVariants`, `components` | как в `FinalWorldgenPackage` (связные компоненты вариантов материала). |
| `duneReliefShare`, `glacialReliefShare`, `volcanicReliefShare`, `spireSignalShare`, `lavaMaskShare`, `riverMaskShare`, `lakeMaskShare` | из `feature-audit.txt` (определения на production-каналах, гейт гляциального рельефа исправлен в ACT-L: `abs(glacialRelief) > 0.35`). |
| `landShare` | доля колонок с высотой ≥ sea level (для OCEANIC: суша = меньшинство). |

## Пометки в критериях

- `[матрица]` — требование прямо записано в `reference-matrix.txt` (строка указана).
- `[оценка]` — число выведено из референс-картинки «на глаз»; погрешность большая,
  порог может уточняться.
- `[код]` — требование следует из существующего кода/констант.
- Статус критерия: **СООТВЕТСТВУЕТ / НАСТРОЙКА / НОВЫЙ КОД / НЕ ИЗМЕРЕНО** — проставляется
  в отчёте M2 (`docs/diag/MEASUREMENT-REPORT.md`), в спеке — только цель и источник.

## Запреты на формат

- Разрезы (cross-sections) — CSV + PNG **линейные графики**, не карты сверху.
- Никаких утверждений без ссылки на источник (файл-референс, строка матрицы, тег `[FINAL]`).

## Соответствие имён

- Спек `ICED.md` соответствует меткам инструментов `ICE` (`familyFor` возвращает `"ICE"`,
  каталог референсов `References/Iced/`). Спеки прочих семейств совпадают с метками 1:1.
- Инструмент M2: `src/test/java/com/modscreating/unlimitedspace/tools/TransectMetrics.java`
  (тест-обёртка `TransectMetricsTest`, lane `audit`); пайплайн-оговорки —
  `docs/diag/COLUMN-TO-BLOCK.md`; результаты — `docs/diag/MEASUREMENT-REPORT.md`.
