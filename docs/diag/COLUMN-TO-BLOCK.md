# M1 — ПАЙПЛАЙН «КОЛОНКА → БЛОК»: трассировка и точки переопределения

**Режим:** ACT, только чтение production-кода + создание `docs/` и `src/test`.
`git diff HEAD -- src/main` пуст (проверяется при валидации).
**Область:** `src/main/java/com/modscreating/unlimitedspace/worldgen/planet/PlanetChunkGenerator.java`
(63 411 Б), `PlanetFeaturePlacer.java`, потребители `V3ColumnSampler`.
**Номера строк — по текущему дереву.**

---

## 1. Точка входа и общий поток

| стадия | где | что происходит |
|---|---|---|
| гейт газового гиганта | `fillFromNoise` 642–649 | без поверхности: обе heightmap на world floor, возврат. Ни шейпер, ни гидрология, ни материалы не опрашиваются |
| инициализация мира | `ensureProfile` 240+; `v3Sampler` создаётся на 277 | один сэмплер на мир, буферы аллоцируются один раз |
| **solid-стадия** | `fillFromNoise` 660–793 | ВСЕ твёрдые блоки колонки пишутся здесь (цикл 16×16 чанка) |
| feature-проходы | `fillFromNoise` 796–806 | 6 вызовов `PlanetFeaturePlacer.*` после колоночного цикла |
| liquid-стадия | `fillFromNoise` 779–791 | вода: `h+1 … min(sea, maxY)` |
| `buildSurface` | 812–813 | **no-op**: комментарий «Surface layer is already produced in fillFromNoise» — стандартный MC-путь surface/steps не выполняется |
| `getBaseHeight`/`getBaseColumn` | 600–633 | запросы heightmap/колонки снаружи; высота та же (`shaper.surfaceHeight`), но материал — **голые** `surface`/`subsurface` без вариантов, dither и дюнного оффрайда (см. §5.7) |

## 2. Решающая цепочка на колонку (660–777)

```
h = surfaceHeight(bx,bz)                     664 → 575-577: shaper.surfaceHeight(x,z),
                                                   фоллбэк terrain.height(x,z)
macroSampleAt / columnContext                671–672: макро-география + вторичная провинция
zoneSurface = PlanetMaterialRoleSelector.zoneAt(...)   680–686: THEME × провинция × surfaceCategory
  + micro-facies (zone==0, порог 0.35)        688–692
  + sub-biome retint (zone==1)                693–705
  + фоллбэк палитры провинции                 707
zoneSurface = applyBoundaryDither(...)        716 (тело 971–1001; читает v3Column → sampler 1005)
zoneSurface = applyMaterialVariant(...)       726 (тело 918–970; MaterialVariantField × columnSample)
★ DUNE ОФФРАЙД                              737–745 (см. §5.1)
★ EXPOSURE ОФФРАЙД                           749–751 (см. §5.2)
strata: surfDepth 1–4, coverDepth 4–12       753–755 (PHASE 8, климат-зависимые)
запись y = minY..h: depth<surfDepth→topState, <coverDepth→underState, иначе deep  757–777
  (setBlockState + обе heightmap)            774–776
water: hasWater → columnFluid по провинции   779–791
```

**Потребители `V3ColumnSampler.sampleColumn` в генераторе** (точки, где колонка попадает в
block-решения): 887 (`surfaceCategoryAt`), 920 (`applyMaterialVariant`), 975
(`applyBoundaryDither`), 1005 (`v3Column` — общий хелпер).

**Порядок, зафиксированный кодом (718–726):** логический биом → локальная роль → вариант →
dither → «dune и landform-exposure exceptions» — позже варианта, чтобы его не перекрыть.

## 3. Feature-проходы после колоночного цикла (796–806)

| вызов | строка объявления в `PlanetFeaturePlacer` | что пишет |
|---|---|---|
| `applyOres` | 47 | руды по провинции |
| `applyVegetation` | 77 | растительность (sparse, biome-gated) |
| `applyStructure` | 127 | мелкие геологические структуры |
| `applyFluidFeatures` | 255 | лавовые каналы / геотермальные бассейны (R19) |
| `applyHabitableWater` | 476 | гарантированная жидкая вода на обитаемом мире (ACT 6 §8) |
| `applyOasis` | 557 | оазис — редкое тело жидкости (ACT V4) |

Все шесть делают `setBlockState` в **уже заполненной** колонке, т.е. могут перекрыть и
колоночное решение, и liquid-стадию. Это production-слой, **недоступный в plain-JUnit**
(`NoClassDefFoundError: LevelHeightAccessor`, `docs/diag/SUMMARY.md` стр. 116).

## 4. Вода и лава: pre-write решение

- `hasWater` 409, выключатели: `waterPhase.isDry()` 413; глобальный `FluidFamily.NONE` /
  отсутствие `OceanEcology.hasLiquid()` 424–429; геотермальные карманы по провинциям 431+.
- `effectiveSeaLevel` 262: `(int)` из waterCoverage + amplitude (не статичный JSON).
- **Pre-write таблица для JUnit:** `HydrologyColumnGate.columnFor(riverMask, lakeMask, height,
  sea, WORLD_FLOOR=-63, WORLD_CEIL=382)` (`core/worldgen/hydrology/HydrologyColumnGate.java`
  81–83, гейт `HYDROLOGY_BLOCK_MASK`). Ровно эта функция дала таблицу
  `docs/diag/actf-F2-columns-to-blocks.txt`.

## 5. Точки переопределения (обход `V3ColumnSampler`/`MaterialSemantics`)

### 5.1 ★ `duneSandState` (737–745) — главный оффрайд

Условие: `duneSandAllowed && duneSandState != null && shaper.landformIdentity == DUNE
&& shaper.landformStrength >= DUNE_MATERIAL_STRENGTH (=0.22, стр. 179)`.
Присваивает `zoneSurface = columnSubsurface = duneSandState`.

- Применяется **после** `applyMaterialVariant` и `applyBoundaryDither` (726 → 737), т.е.
  **перекрывает** и вариант, и dither.
- Сам материал `duneSandState` выбирается в `ensureProfile` 373–381: палитра
  `geology.palette().sediment()` с `superFamily == GRANULAR`.
- Гейт легальности — **через** `MaterialSemantics`: 369–372
  `duneSandAllowed = MaterialSemantics.mayLeadSurface(SAND, surface)` (семантический гейт ACT:
  вулкан → отказ, лёд → отказ, rocky → rock).
- Источник идентичности — `TerrainShaper` (`landformIdentity`/`landformStrength`), **не**
  `V3ColumnSampler`: о дюнном теле решает шейпер.

### 5.2 ★ `landformExposure` (749–751)

`exposure = shaper.landformExposure`; `> 0.60` → верхним блоком становится `columnDeep`,
`> 0.80` → и подложка тоже. Обнажение дна/фиссур: чисто шейперный канал, мимо
`SurfaceMaterialField`/вариантов.

### 5.3 Micro-facies (688–692) и sub-biome retint (693–705)

`MaterialZoneMap.microFacies01 < 0.35` меняет доминантный слот на `zoneStates[4]`;
sub-biome retint меняет вторичный слот на `palette.materialFor(preferredRole)` при
`colorTheme.admits(...)`. Оба — геологическая/биомная власть **до** V3-вариантов; вариант
их не откатывает (он применяется к уже перекрашенному `zoneSurface`).

### 5.4 ★ Boundary dither (716, тело 918–1001)

`applyBoundaryDither` подмешивает палитру runner-up биома по `boundaryWeight`/`edgeDetail` —
по определению **меняет материал** относительно чистого решения сэмплера (это контракт
V3.4, но для аудита «материал колонки ≠ материал authority-палитры» в зоне контакта).

### 5.5 Feature-проходы (796–806)

`applyFluidFeatures`/`applyOasis`/`applyHabitableWater` ставят жидкость там, где колоночное
решение жидкости не давало (оазис — единственный источник жидкости на мире с `hasWater=false`;
лава — вообще вне колоночного `fluid`). **Ни одна колоночная метрика их не видит.**

### 5.6 Провинциональная жидкость (783)

`columnFluid = planetFluidStates.getOrDefault(province, this.fluid)` — тело жидкости следует
за провинцией, а не за глобальным `fluid` (R19).

### 5.7 `getBaseColumn` (609–633)

Внешние запросы колонки получают `surface`/`subsurface` (голая палитра провинции) — без
zone-слоя, dither, вариантов и дюнного оффрайда. Высота (`shaper.surfaceHeight`) при этом
**совпадает** с `fillFromNoise`. Для инструмента: расхождение только в материале.

## 6. Что из этого меряет инструмент M2 (`src/test/.../tools/TransectMetrics.java`)

| слой | доступ в JUnit | как меряем |
|---|---|---|
| высота поверхности | ✅ `V3ColumnSampler.sampleColumn(...).height` = та же `shaper.surfaceHeight` (§2) | профили, P90-P10, склоны, локальные максимумы |
| материал (семейство, варианты) | ✅ `MaterialVariantField.index(col,x,z)` — тот же индекс, что читает `applyMaterialVariant` (920) | `familyShare`, компоненты вариантов |
| стоячая вода/лава (pre-write) | ✅ `HydrologyColumnGate.columnFor(...)` — ровно решение до `setBlockState` | `standingWaterShare`, `lavaMaskShare` |
| feature-проходы (§3) | ❌ `setBlockState`/`ChunkAccess` недоступны | только в игре; в отчёте — «не измерено» |
| дюнный оффрайд §5.1 | ⚠️ правило воспроизводимо (шейпер + палитра), но инструмент мерит **V3-вариант** | расхождение фиксируется в отчёте явно |
| micro-facies / retint / dither §5.3–5.4 | ⚠️ не входят в `MaterialVariantField.index` | то же: расхождение документируется |

**Следствие для отчётов:** все числа инструмента — «pre-write решения колонки». Блочный
итог (`setBlockState`) не измеряется нигде, кроме живой игры; это фиксируется как
НЕ ИЗМЕРЕНО по правилам `REFERENCE-GAP.md`.

