# M3 — КРАСНЫЙ ПЕСОК НА ROCKY: трассировка путей и замеры долей

**Режим:** ACT, только чтение production + `docs/`/`src/test`. `src/main` не менялся.
**Вопрос ТЗ:** где в коде красный песок/пыль может появиться на `SOLID_ROCKY`-мире и
какова его доля на реальных rocky-мирах.

---

## 1. Трассировка путей (по коду, номера строк текущего дерева)

Красный песок = `MaterialSemanticFamily.RED_DUST` (`van.red_sand`, `us.red_dust`) и
песок `SAND` (`van.sand`). Пути до блока:

### Путь A — роль SEDIMENT (единственный легальный путь на rocky)

1. **Электор роли:** `V3ColumnSampler.sampleColumn` → `materialField.roleAt(out)`
   (стр. 226) → роль `SEDIMENT` electится по дюнному/озёрному/речным сигналам.
2. **Кандидаты варианта:** `MaterialVariantField` (тело ~стр. 306–330):
   - `contextExcluded(s, redDust, sorted, role)` (стр. 313): материал семейства RED_DUST
     **исключён**, если `!MaterialSemantics.redDustContext(profile)` — т.е. **контекст-гейт**:
     `humidity ≤ 0.35` **и** `temperature ≥ 0.45` **и** (`metallicity ≥ 0.35` **или**
     `mineralAbundance ≥ 0.55`, **или** `surface == SOLID_DESERT`)
     (`MaterialSemantics.redDustContext`, стр. 407–418).
   - `MaterialSemantics.mayLead(family, SEDIMENT, surface)` (стр. 314) →
     `mayLeadSediment` (стр. 223): строка **230–232** —
     `RED_DUST && surface != SOLID_VOLCANIC → true`. На **SOLID_ROCKY разрешено**.
     Для сравнения ветка `SOLID_ROCKY` (стр. 251–253): сама роль SEDIMENT ведут
     `ROCK`/`DARK_ROCK` («talus, scree, grit»), но RED_DUST допущен явным исключением выше.
3. **Вывод по пути A:** на rocky красный песок легален **в роли SEDIMENT** и только при
   выполненном `redDustContext` (аридный + тёплый + железистый мир). Это контекстное
   условие, а не дефолт.

### Путь B — роль PRIMARY_SURFACE (закрыт)

`mayLeadSurface` для `SOLID_ROCKY` (стр. 286–288): `isRockFamily || CRYSTALLINE ||
VOLCANIC_DARK`. `RED_DUST`/`SAND` сюда **не проходят** — главным слоем rocky-мира
красный песок быть не может.

### Путь C — дюнный оффрайд `duneSandState` (закрыт на rocky)

`PlanetChunkGenerator.ensureProfile` стр. 369–372:
`duneSandAllowed = MaterialSemantics.mayLeadSurface(SAND, surface)`; для `SOLID_ROCKY`
`mayLeadSurface(SAND, …)` = false (путь B) ⇒ оффрайд `fillFromNoise` 737–745 на rocky
**не срабатывает вовсе** (и материал оффрайда — GRANULAR-седимент палитры, см. 373–381).

### Путь D — роли вне поверхности (вторичный/глубинный)

`mayLead` для `DEEP_STONE, CAVE, ORE_HOST, ACCENT, RARE` возвращает `true` без ограничений
(стр. 208, комментарий 205–207: подповерхностная геология не подчиняется поверхностному
вето). Красный песок может встретиться **под поверхностью** — наружных долей это не даёт.
Проверить долю подповерхности блочно в JUnit нельзя (`setBlockState` недоступен) —
НЕ ИЗМЕРЕНО.

### Сводка путей

| путь | роль | гейт | статус на SOLID_ROCKY |
|---|---|---|---|
| A | SEDIMENT | `redDustContext` (арид+тепло+железо) ∧ `mayLeadSediment≠VOLCANIC` | **легален условно** |
| B | PRIMARY_SURFACE | `mayLeadSurface(ROCKY)` | закрыт |
| C | дюнный оффрайд | `mayLeadSurface(SAND)` = false | закрыт |
| D | подповерхность | без ограничений | вне наружных долей |

## 2. Замеры долей

`RED_DUST` в `familyShare` (сетка 100×100, шаг 160, 10 000 колонок — та же процедура, что
`material-audit.txt`):

### 2.1 Прогон с тремя сидами (факт)

`TransectMetricsTest` (lane `audit`) прогнан на трёх world-seed; в каждом — по 3 rocky-мира,
итого **10 миров с `surface=SOLID_ROCKY`**, сетка 100×100 шаг 160 (10 000 колонок) — та же
процедура, что `material-audit.txt`. Значения `familyShare[RED_DUST]`:

| сид | мир | `RED_DUST` | прочее по миру |
|---|---|---|---|
| `[FINAL]` 403244903253430305 | `ROCKY_system_0004_planet_01` | **0.0%** | ROCK 43.9 / VOLCANIC_DARK 54.6 |
| | `ROCKY_system_0008_planet_00` | **0.0%** | VOLCANIC_DARK 44.9 / ROCK 44.0 |
| | `ROCKY_system_0009_planet_00` | **0.0%** | ROCK 57.3 / VOLCANIC_DARK 29.1 |
| 19251 | `ROCKY_system_0000_planet_00` | **0.0%** | ROCK 52.8 / VOLCANIC_DARK 44.8 |
| | `ROCKY_system_0001_planet_00` | **0.0%** | ROCK 56.0 / VOLCANIC_DARK 27.0 / SEDIMENT 9.7 |
| | `ROCKY_system_0002_planet_00` | **0.0%** | ROCK 85.9 / CRYSTALLINE 7.6 |
| 19234 | **`ROCKY_system_0000_planet_01`** | **40.3%** | ROCK 38.6 / VOLCANIC_DARK 10.6 / MINERAL_ROCK 10.0 |
| | `ROCKY_system_0000_planet_02` | **0.0%** | ROCK 70.7 / SEDIMENT 10.2 |
| | `ROCKY_system_0001_planet_03` | **0.0%** | ROCK 79.0 / CRYSTALLINE 9.6 |
| 19234 | `EARTHLIKE_system_0007_planet_01` (тоже SOLID_ROCKY) | **1.9%** | ROCK 41.2 / VOLCANIC_DARK 22.7 / MINERAL_ROCK 18.3 |

**Итог: 8 из 10 миров — 0.0%, один — 1.9%, один — 40.3%.** Прежнее утверждение «`RED_DUST`
0.0% везде» (`[FINAL]`, 5 миров) **не универсально**: на выборке из 10 миров появился мир, где
красная пыль — **доминантный** материал.

### 2.2 Разбор выброса `ROCKY_system_0000_planet_01` (сид 19234)

Блочный итог (`material-facts.txt`, 9216 колонок):
`van.red_sand=3610`, `us.red_dust=672`, `van.stone=1944`, `van.terracotta=1239`, `van.tuff*`/… —
то есть **46.5% блоков — красные**, из них `van.red_sand` (семейство `RED_DUST`) доминирует над
`us.red_dust` (то же семейство, другой оттенок) в 5.4 раза.

Профиль мира (`facts.txt`):

| признак | значение | комментарий |
|---|---|---|
| `surfaceMode` | **`DUNE_ARID`** | при `surface=SOLID_ROCKY` — уход в пустынный режим |
| `worldgenDominantCategory` | **`SANDY`** | 56.2% поверхности категоризировано как SANDY, не ROCKY |
| `uiSurface` / label | `Desert` | UI показывает «пустыню» для rocky-планеты |
| `surfaceCategoryShare` | ROCKY 35.9 / SANDY 56.2 / FROZEN 7.9 | камень minority |
| `materialShare[SEDIMENT]` | **0.6025** | роль седимента доминирует (путь A §1) |
| `biomeShare[steppe]` | 0.8158, `DRY_GRASSLAND` 0.8682 | не `rocky_highland` |
| `duneShare` | 0.7191 | |
| `humidity`/`temperature` | аридный + тёплый профиль | выполняет первые две половины `redDustContext` |

**Причина (прослеживается по коду §1):** это **путь A** — роль `SEDIMENT`. На
`SOLID_ROCKY` `mayLeadSediment` для `RED_DUST` возвращает `true` безусловно
(`MaterialSemantics` стр. 230–232, единственное исключение — `SOLID_VOLCANIC`), а контекст-гейт
`redDustContext` (стр. 407–418) на этом мире выполнен: `arid && warm && (ironRich || desert)`.
Поэтому в седиментной роли **не осталось ни одного конкурента**: `SAND` на rocky не проходит
(путь C закрыт — дюнный оффрайд не включается), гравий/сортировка отсечены
(`sortedDepositContext` = false на аридном мире), и весь `SEDIMENT`-домен (60.2% колонок)
забрал `RED_DUST`.

### 2.3 Вывод по M3

1. **Путь A подтверждён как единственный легальный источник** красного песка на rocky — и он
   **достигает доминантной доли 40.3%**, а не «редких пятен». Правило `mayLeadSediment` для
   `RED_DUST` на `SOLID_ROCKY` — фактически **без ограничения масштаба**: гейт проверяет
   *климат*, но не *долю*.
2. **Нарушены критерии `ROCKY.md`:** R1 (`ROCK+DARK_ROCK+MINERAL_ROCK` = 80–95%) даёт здесь
   49.1% — ниже коридора; R2 («≤ 5% если фация легальна») — **40.3%**, в 8 раз выше; запрет §5.1
   «нет ГЛОБАЛЬНОЙ красной пыли» формально соблюдён (40.3% < 50%), но визуально мир читается
   как красная пустыня, а не каменная планета.
3. **Смежная находка (важнее самого процента):** rocky-планета уехала в
   `surfaceMode=DUNE_ARID` / `dominantCategory=SANDY`. То есть проблема не столько в материале,
   сколько в том, что **режим поверхности rocky-планеты не удерживает ROCKY** при
   `duneShare≈0.72`. Красная пыль — симптом дрейфа режима, а не самостоятельный баг палитры.
4. **Что предлагается (не применено — нужна правка кода, это ACT-H типа):** ограничить
   `RED_DUST` на `SOLID_ROCKY` долей, а не только климатом — например, счётчиком роли SEDIMENT
   в профиле, чтобы при `surfaceMode != DUNE_ARID`/`dominantCategory != SANDY` красная пыль
   оставалась акцентом (≤ 5% по R2), и/или запретить `RED_DUST` как лидера `SEDIMENT`, когда у
   мира `surfaceCategoryShare[ROCKY] < 0.5`.
5. **НЕ ИЗМЕРЕНО:** подповерхностные вхождения (путь D) и блок-стадия (feature-проходы) —
   `ChunkAccess.setBlockState` недоступен в JUnit (`COLUMN-TO-BLOCK.md` §6).
