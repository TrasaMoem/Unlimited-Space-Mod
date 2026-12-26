# CRYSTAL — кристаллический мир

Статус (R1): **полноценный `PlanetType.CRYSTAL`** (вес появления 0.06). Геологическая
идентичность — `PlanetSurface.SOLID_ROCKY` с принудительной `crystalAbundance` в `[0.72, 0.92]`
(`PlanetPhysicalProfileFactory`) и влажностью `>= 0.42`; `PlanetSurfaceMode.of` поднимает такой
мир до режима `CRYSTAL` (порог 0.60). `MaterialSemantics.crystalWorld` (abundance >= 0.65)
делает кристаллический язык единственным допустимым одеялом.

**Референсов-папки нет; образ — из `References/Crystal/Crystal_description.txt`.**

## 1. Образ (из описания)

- Гигантские друзы, геометрические осколки под углами, стеклянные хребты и пики из
  призматических обелисков без сглаженных склонов.
- Террасы минеральных ванн с соле-кристаллическими кромками (Памуккале).
- Светящиеся кристаллические гроты/друзы, свечение на гранях утёсов (изумруд, сапфир, аметист).
- Цветовые **регионы**: белый селенит, аметистовый фиолетовый, голубой/циан, розовый.
- Свет проходит сквозь полупрозрачные массивы (стеклянные блоки).

Запрещено как ведущая поверхность: песок, красная пыль, лёд, растительность/почва, кальцит.

## 2. Как это сделано в коде

| слой | где | что делает |
|---|---|---|
| тип | `PlanetType.CRYSTAL` | вес 0.06 (ROCKY/BARREN 0.18→0.15, сумма 1.00) |
| свойства | `PlanetPropertyGenerator` | `humidity >= 0.42`, `habitability = 0`; `surfaceFor -> SOLID_ROCKY` |
| физпрофиль | `PlanetPhysicalProfileFactory` | `crystal = max(crystal, 0.72 + 0.20·draw)` |
| термика | `StellarThermalModel` | `albedo 0.30`; `CRYSTAL` в `compatibleTypes` для 230..365 K |
| семантика | `MaterialSemantics.crystalWorld / mayLeadSurface / mayLeadSediment / mayLeadMountain` | одеяло/осадок/гора — только `CRYSTALLINE`/`SPIRE_ROCK` (+ `ROCK`/`DARK_ROCK` в горе); никакого песка/кальцита/органики/льда |
| каталог | `VanillaMaterials`/`CustomMaterials*` | роли `PRIMARY/SECONDARY/MOUNTAIN` у `us.crystalstone`, `us.prismstone`, `van.amethyst`; новые `van.quartz`, `van.smooth_quartz`, `van.budding_amethyst`, `van.cyan_glass` (light_blue_stained_glass), `van.pink_glass`, `van.tinted_glass`, `van.smooth_basalt` |
| тема | `PlanetGeologyProfile` | для `PlanetType.CRYSTAL` принудительно `ALIEN_CRYSTAL_THEME` |
| цветовые регионы | `core/worldgen/features/CrystalZones` + `PlanetChunkGenerator.fillFromNoise` | Voronoi-решётка 320 бл, 4 зоны: selenite=`van.smooth_quartz`, amethyst=`van.amethyst`, azure=`us.prismstone`, rose=`van.pink_glass`; зона заменяет одеяло колонки |
| пики/хребты | `TerrainShaper`/`ElevationField` | существующие `crystalRidgeField`/`spireField` при `crystalAbundance > 0.6`; + rock-edifice SOLID_ROCKY |
| фичи | `PlanetFeaturePlacer.applyCrystalFeatures` | 1) призматические шпили/друзы под углом (3–6 осколков, 10–37 бл, наклон, алмазное сечение) — lattice 96; 2) гексагональные колонны — lattice 128, patch r=4..8; 3) террасы-ванны (кварц/кальцит-кромка + вода) — lattice 160, гейт ровности; 4) светящиеся акценты на уступах (slope>=2) |
| HUD/меню | `PlanetSurfaceMode.displayLabel` | `CRYSTAL -> "Crystal"` (уже было); подпись меню наследует `PlanetType.CRYSTAL` в списках типов |

## 3. Измерено

См. `docs/diag/R1-CRYSTAL.txt` (генерируется `tools/CrystalAuditTest`, seed 19234):
число найденных `PlanetType.CRYSTAL`, палитра ролей (все `CRYSTALLINE`), доли 4 зон на сетке
48×48×160, длины регионов на трансектах 4×1600, плотность фич на км², доля не-кристаллического
одеяла (= 0%).

## 4. Открыто

- Визуальных кадров/референсов нет — визуальная приёмка не заявлена.
- Пещерные гроты как подземные полости (3D-каверны) не вырезаются: `applyCarvers` пуст;
  светящиеся друзы сделаны как поверхностные/утёсные акценты и шпили.
- Кристаллические шпили — ступенчатые (блочная аппроксимация наклона), не произвольная геометрия.
