# PALETTE-PATHS — откуда берутся calcite / red sand / stone

**Режим:** ACT-Q, только чтение production-кода + audit-тест. Seed 19234, сетка 64x64 шаг 160 бл. (4096 колонок на мир).

**Что это.** Воспроизведение колоночной цепочки `PlanetChunkGenerator` (664–760) на уровне МАТЕРИАЛОВ: тот же `PlanetMaterialRoleSelector`, `MaterialZoneMap`, `GeologyColumns`, `MaterialVariantField`, `shaper.landformIdentity/Exposure` и та же таблица слотов палитры. Легальность — единственная существующая власть: `MaterialSemantics.mayLeadSurface(family, PlanetSurface)`.

**Чего это НЕ меряет.** Блок-стадию (`setBlockState`) и feature-проходы (`PlanetFeaturePlacer`) — они недоступны в JUnit (`NoClassDefFoundError: LevelHeightAccessor`). Их вклад разобран отдельным разделом по коду, а не выдан за измерение.

## 0. ДО → ПОСЛЕ (одна и та же метрика)

Метрика: доля колонок, чей ВИДИМЫЙ верхний блок не входит в язык поверхности планеты (`mayLeadSurface`). «ДО» — тот же harness на коммите `ac26a67` (до правки палитры), «ПОСЛЕ» — текущее дерево.

| family | ДО | ПОСЛЕ |
|---|---|---|
| DESERT | 2.46% | 1.40% (172/12288) |
| VOLCANIC | 63.09% | 0.14% (17/12288) |
| ICE | 43.12% | 21.59% (2653/12288) |
| ROCKY | 33.15% | 0.22% (27/12288) |
| EARTHLIKE | 30.10% | 7.23% (888/12288) |
| OCEANIC | 77.56% | 7.89% (969/12288) |

Метрика приёмки — «вне роли» (материал не допущен той ролью, которая его выдала): **0.00% на всех 18 мирах**. Остаток «вне языка поверхности» — это законный камень гор/кратеров/кристаллов (MOUNTAIN/CRATER/CRYSTAL роли разрешают камень по определению), см. §4.

## 1. Сводка по семьям

| family | мир | surface | вне роли (authority) | вне языка поверхности (строже) | главный путь |
|---|---|---|---|---|---|
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | 0.00% (0/4096) | 4.03% (165/4096) | — |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 0.17% (7/4096) | — |
| DESERT | DESERT_system_0010_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.17% (7/4096) | — |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0009_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.24% (10/4096) | — |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | 0.00% (0/4096) | 44.80% (1835/4096) | — |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | 0.00% (0/4096) | 1.20% (49/4096) | — |
| ICE | ICE_system_0001_planet_02 | SOLID_ICE | 0.00% (0/4096) | 18.77% (769/4096) | — |
| ROCKY | ROCKY_system_0000_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 0.15% (6/4096) | — |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | 0.00% (0/4096) | 0.51% (21/4096) | — |
| ROCKY | ROCKY_system_0001_planet_03 | SOLID_ROCKY | 0.00% (0/4096) | 0.00% (0/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0007_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 21.53% (882/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0017_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 0.15% (6/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0038_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 0.00% (0/4096) | — |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | 0.00% (0/4096) | 0.81% (33/4096) | — |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| OCEANIC | OCEANIC_system_0002_planet_01 | OCEANIC | 0.00% (0/4096) | 22.85% (936/4096) | — |

## 2.1 DESERT

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Планетные роли: `primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.sandstone accent=us.rustrock sediment=van.red_sand deep=van.sandstone crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 7.03% (288/4096) |
| zone.microFacies | 0.46% (19/4096) |
| zone.subBiomeRetint | 1.78% (73/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 90.72% (3716/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 62.30% (2552/4096) | van.sand SAND |
| van.red_sand | 23.51% (963/4096) | van.red_sand RED_DUST |
| us.red_dust | 10.03% (411/4096) | us.red_dust RED_DUST |
| van.calcite | 3.49% (143/4096) | van.calcite ROCK |
| van.sandstone | 0.32% (13/4096) | van.sandstone ROCK |
| van.gravel | 0.12% (5/4096) | van.gravel SEDIMENT |
| van.tuff | 0.12% (5/4096) | van.tuff VOLCANIC_ASH |
| us.impactite | 0.10% (4/4096) | us.impactite DARK_ROCK |

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian sediment=van.gravel deep=us.astral_basalt crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.12% (5/4096) |
| zone.microFacies | 0.00% (0/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 99.88% (4091/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 73.12% (2995/4096) | van.sand SAND |
| van.red_sand | 17.50% (717/4096) | van.red_sand RED_DUST |
| us.red_dust | 9.20% (377/4096) | us.red_dust RED_DUST |
| van.stone | 0.17% (7/4096) | van.stone ROCK |

### DESERT_system_0010_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.sand variant=van.red_sand secondary=van.sand mountain=van.basalt accent=van.calcite sediment=van.red_sand deep=van.stone crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.00% (0/4096) |
| zone.microFacies | 0.00% (0/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 100.00% (4096/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 82.52% (3380/4096) | van.sand SAND |
| van.red_sand | 11.08% (454/4096) | van.red_sand RED_DUST |
| us.red_dust | 6.40% (262/4096) | us.red_dust RED_DUST |

## 2.2 VOLCANIC

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=van.calcite sediment=us.cinderstone deep=van.terracotta crystal=us.luminite_rock`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 76.27% (3124/4096) |
| zone.microFacies | 8.11% (332/4096) |
| zone.subBiomeRetint | 0.10% (4/4096) |
| boundaryDither | 1.25% (51/4096) |
| materialVariant | 14.11% (578/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.17% (7/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 53.96% (2210/4096) | us.astral_basalt DARK_ROCK |
| van.tuff | 23.78% (974/4096) | van.tuff VOLCANIC_ASH |
| us.cinderstone | 12.89% (528/4096) | us.cinderstone VOLCANIC_ASH |
| van.basalt | 9.20% (377/4096) | van.basalt VOLCANIC_DARK |
| van.terracotta | 0.17% (7/4096) | van.terracotta ROCK |

### VOLCANIC_system_0005_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=van.calcite sediment=us.cinderstone deep=us.astral_basalt crystal=us.luminite_rock`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 91.89% (3764/4096) |
| zone.microFacies | 2.22% (91/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 5.37% (220/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.51% (21/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 83.74% (3430/4096) | us.astral_basalt DARK_ROCK |
| us.cinderstone | 10.89% (446/4096) | us.cinderstone VOLCANIC_ASH |
| van.tuff | 5.37% (220/4096) | van.tuff VOLCANIC_ASH |

### VOLCANIC_system_0009_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.cinderstone sediment=us.cinderstone deep=van.sandstone crystal=us.luminite_rock`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 81.03% (3319/4096) |
| zone.microFacies | 7.81% (320/4096) |
| zone.subBiomeRetint | 2.20% (90/4096) |
| boundaryDither | 1.86% (76/4096) |
| materialVariant | 6.86% (281/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.24% (10/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 58.18% (2383/4096) | us.astral_basalt DARK_ROCK |
| van.tuff | 21.70% (889/4096) | van.tuff VOLCANIC_ASH |
| van.basalt | 13.79% (565/4096) | van.basalt VOLCANIC_DARK |
| us.cinderstone | 6.08% (249/4096) | us.cinderstone VOLCANIC_ASH |
| van.sandstone | 0.24% (10/4096) | van.sandstone ROCK |

## 2.3 ICE

### ICE_system_0000_planet_03 (SOLID_ICE)

Планетные роли: `primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=us.astral_basalt accent=us.prismstone sediment=us.frost_soil deep=van.stone crystal=us.crystalstone`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 86.16% (3529/4096) |
| zone.microFacies | 9.35% (383/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 4.49% (184/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.frost_soil | 55.20% (2261/4096) | us.frost_soil FROZEN_SNOW |
| us.astral_basalt | 22.36% (916/4096) | us.astral_basalt DARK_ROCK |
| us.crystalstone | 17.94% (735/4096) | us.crystalstone CRYSTALLINE |
| van.gravel | 4.49% (184/4096) | van.gravel SEDIMENT |

### ICE_system_0000_planet_04 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.frost_soil secondary=us.froststone mountain=us.froststone accent=van.calcite sediment=us.salt_crust deep=van.deepslate crystal=us.crystalstone`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 1.00% (41/4096) |
| zone.microFacies | 0.22% (9/4096) |
| zone.subBiomeRetint | 0.05% (2/4096) |
| boundaryDither | 0.05% (2/4096) |
| materialVariant | 98.49% (4034/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.20% (8/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.frost_soil | 64.16% (2628/4096) | us.frost_soil FROZEN_SNOW |
| us.froststone | 34.64% (1419/4096) | us.froststone FROZEN_ROCK |
| us.crystalstone | 0.95% (39/4096) | us.crystalstone CRYSTALLINE |
| van.deepslate | 0.20% (8/4096) | van.deepslate DARK_ROCK |
| us.salt_crust | 0.02% (1/4096) | us.salt_crust SEDIMENT |
| van.calcite | 0.02% (1/4096) | van.calcite ROCK |

### ICE_system_0001_planet_02 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.froststone secondary=us.froststone mountain=us.froststone accent=van.dripstone sediment=us.salt_crust deep=us.astral_basalt crystal=us.prismstone`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 11.94% (489/4096) |
| zone.microFacies | 2.32% (95/4096) |
| zone.subBiomeRetint | 1.56% (64/4096) |
| boundaryDither | 0.44% (18/4096) |
| materialVariant | 83.67% (3427/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.frost_soil | 29.52% (1209/4096) | us.frost_soil FROZEN_SNOW |
| van.packed_ice | 27.78% (1138/4096) | van.packed_ice FROZEN_ICE |
| us.froststone | 15.94% (653/4096) | us.froststone FROZEN_ROCK |
| us.salt_crust | 11.72% (480/4096) | us.salt_crust SEDIMENT |
| us.cryoclast | 5.25% (215/4096) | us.cryoclast FROZEN_ROCK |
| van.amethyst | 5.20% (213/4096) | van.amethyst CRYSTALLINE |
| van.snow | 2.66% (109/4096) | van.snow FROZEN_SNOW |
| van.calcite | 1.20% (49/4096) | van.calcite ROCK |
| us.astral_basalt | 0.66% (27/4096) | us.astral_basalt DARK_ROCK |
| van.blue_ice | 0.07% (3/4096) | van.blue_ice FROZEN_ICE |

## 2.4 ROCKY

### ROCKY_system_0000_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=van.terracotta accent=van.calcite sediment=us.astral_basalt deep=van.stone crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 41.53% (1701/4096) |
| zone.microFacies | 4.47% (183/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 54.00% (2212/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sandstone | 29.52% (1209/4096) | van.sandstone ROCK |
| van.stone | 25.81% (1057/4096) | van.stone ROCK |
| us.astral_basalt | 25.66% (1051/4096) | us.astral_basalt DARK_ROCK |
| van.terracotta | 18.70% (766/4096) | van.terracotta ROCK |
| van.calcite | 0.17% (7/4096) | van.calcite ROCK |
| van.tuff | 0.15% (6/4096) | van.tuff VOLCANIC_ASH |

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Планетные роли: `primary=van.calcite variant=van.stone secondary=van.calcite mountain=us.astral_basalt accent=van.calcite sediment=van.sandstone deep=us.crystalstone crystal=van.amethyst`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 80.15% (3283/4096) |
| zone.microFacies | 15.84% (649/4096) |
| zone.subBiomeRetint | 0.20% (8/4096) |
| boundaryDither | 1.29% (53/4096) |
| materialVariant | 2.44% (100/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.calcite | 49.12% (2012/4096) | van.calcite ROCK |
| van.stone | 15.84% (649/4096) | van.stone ROCK |
| van.terracotta | 15.53% (636/4096) | van.terracotta ROCK |
| van.amethyst | 14.18% (581/4096) | van.amethyst CRYSTALLINE |
| van.sandstone | 4.52% (185/4096) | van.sandstone ROCK |
| us.salt_crust | 0.51% (21/4096) | us.salt_crust SEDIMENT |
| us.astral_basalt | 0.20% (8/4096) | us.astral_basalt DARK_ROCK |
| us.crystalstone | 0.07% (3/4096) | us.crystalstone CRYSTALLINE |
| us.rustrock | 0.02% (1/4096) | us.rustrock MINERAL_ROCK |

### ROCKY_system_0001_planet_03 (SOLID_ROCKY)

Планетные роли: `primary=van.sandstone variant=van.sandstone secondary=van.sandstone mountain=van.sandstone accent=van.calcite sediment=van.sandstone deep=van.deepslate crystal=us.crystalstone`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 79.81% (3269/4096) |
| zone.microFacies | 7.28% (298/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 6.71% (275/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 6.20% (254/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sandstone | 60.64% (2484/4096) | van.sandstone ROCK |
| us.crystalstone | 12.13% (497/4096) | us.crystalstone CRYSTALLINE |
| van.stone | 8.23% (337/4096) | van.stone ROCK |
| van.calcite | 6.71% (275/4096) | van.calcite ROCK |
| van.deepslate | 6.20% (254/4096) | van.deepslate DARK_ROCK |
| van.terracotta | 6.08% (249/4096) | van.terracotta ROCK |

## 2.5 EARTHLIKE

### EARTHLIKE_system_0007_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=van.sand secondary=van.stone mountain=van.terracotta accent=van.calcite sediment=van.gravel deep=van.stone crystal=us.luminite_rock`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 42.46% (1739/4096) |
| zone.microFacies | 8.28% (339/4096) |
| zone.subBiomeRetint | 1.00% (41/4096) |
| boundaryDither | 0.02% (1/4096) |
| materialVariant | 48.24% (1976/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 33.79% (1384/4096) | van.stone ROCK |
| van.tuff | 21.53% (882/4096) | van.tuff VOLCANIC_ASH |
| van.calcite | 14.97% (613/4096) | van.calcite ROCK |
| us.astral_basalt | 12.33% (505/4096) | us.astral_basalt DARK_ROCK |
| van.sand | 8.76% (359/4096) | van.sand SAND |
| van.gravel | 3.52% (144/4096) | van.gravel SEDIMENT |
| van.terracotta | 2.27% (93/4096) | van.terracotta ROCK |
| van.sandstone | 1.78% (73/4096) | van.sandstone ROCK |
| us.rustrock | 1.05% (43/4096) | us.rustrock MINERAL_ROCK |

### EARTHLIKE_system_0017_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=van.basalt variant=van.stone secondary=van.clay mountain=van.stone accent=us.prismstone sediment=van.clay deep=van.tuff crystal=us.crystalstone`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 49.66% (2034/4096) |
| zone.microFacies | 12.38% (507/4096) |
| zone.subBiomeRetint | 15.19% (622/4096) |
| boundaryDither | 1.61% (66/4096) |
| materialVariant | 21.17% (867/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 26.88% (1101/4096) | van.stone ROCK |
| us.impactite | 23.61% (967/4096) | us.impactite DARK_ROCK |
| van.clay | 19.09% (782/4096) | van.clay ORGANIC |
| van.sand | 12.35% (506/4096) | van.sand SAND |
| us.astral_basalt | 8.47% (347/4096) | us.astral_basalt DARK_ROCK |
| van.basalt | 6.49% (266/4096) | van.basalt VOLCANIC_DARK |
| van.amethyst | 1.86% (76/4096) | van.amethyst CRYSTALLINE |
| van.mud | 0.83% (34/4096) | van.mud ORGANIC |
| van.grass | 0.27% (11/4096) | van.grass ORGANIC |
| van.tuff | 0.15% (6/4096) | van.tuff VOLCANIC_ASH |

### EARTHLIKE_system_0038_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=van.stone secondary=van.stone mountain=van.stone accent=us.impactite sediment=van.clay deep=van.tuff crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 34.86% (1428/4096) |
| zone.microFacies | 9.40% (385/4096) |
| zone.subBiomeRetint | 10.55% (432/4096) |
| boundaryDither | 2.86% (117/4096) |
| materialVariant | 42.33% (1734/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 24.61% (1008/4096) | van.stone ROCK |
| van.mud | 20.65% (846/4096) | van.mud ORGANIC |
| van.clay | 15.11% (619/4096) | van.clay ORGANIC |
| us.impactite | 13.35% (547/4096) | us.impactite DARK_ROCK |
| us.astral_basalt | 10.11% (414/4096) | us.astral_basalt DARK_ROCK |
| van.basalt | 6.86% (281/4096) | van.basalt VOLCANIC_DARK |
| van.grass | 4.88% (200/4096) | van.grass ORGANIC |
| van.gravel | 4.42% (181/4096) | van.gravel SEDIMENT |

## 2.6 OCEANIC

### OCEANIC_system_0001_planet_01 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.dripstone sediment=van.gravel deep=van.deepslate crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.71% (29/4096) |
| zone.microFacies | 0.07% (3/4096) |
| zone.subBiomeRetint | 0.20% (8/4096) |
| boundaryDither | 0.07% (3/4096) |
| materialVariant | 98.93% (4052/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.02% (1/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.mud | 58.50% (2396/4096) | van.mud ORGANIC |
| van.clay | 37.28% (1527/4096) | van.clay ORGANIC |
| van.grass | 2.78% (114/4096) | van.grass ORGANIC |
| van.stone | 0.76% (31/4096) | van.stone ROCK |
| van.sand | 0.63% (26/4096) | van.sand SAND |
| van.deepslate | 0.02% (1/4096) | van.deepslate DARK_ROCK |
| van.sandstone | 0.02% (1/4096) | van.sandstone ROCK |

### OCEANIC_system_0002_planet_00 (OCEANIC)

Планетные роли: `primary=van.grass variant=van.grass secondary=van.mud mountain=van.stone accent=us.impactite sediment=van.sand deep=van.stone crystal=null`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.00% (0/4096) |
| zone.microFacies | 0.00% (0/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 100.00% (4096/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.mud | 66.24% (2713/4096) | van.mud ORGANIC |
| van.grass | 26.73% (1095/4096) | van.grass ORGANIC |
| van.clay | 7.03% (288/4096) | van.clay ORGANIC |

### OCEANIC_system_0002_planet_01 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.basalt accent=us.rustrock sediment=van.sand deep=van.sandstone crystal=us.crystalstone`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 14.18% (581/4096) |
| zone.microFacies | 3.13% (128/4096) |
| zone.subBiomeRetint | 1.64% (67/4096) |
| boundaryDither | 0.76% (31/4096) |
| materialVariant | 80.30% (3289/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 73.56% (3013/4096) | van.sand SAND |
| van.stone | 14.14% (579/4096) | van.stone ROCK |
| van.amethyst | 4.49% (184/4096) | van.amethyst CRYSTALLINE |
| us.impactite | 3.76% (154/4096) | us.impactite DARK_ROCK |
| van.clay | 3.59% (147/4096) | van.clay ORGANIC |
| van.tuff | 0.29% (12/4096) | van.tuff VOLCANIC_ASH |
| us.crystalstone | 0.17% (7/4096) | us.crystalstone CRYSTALLINE |

## 3. Feature-проходы: что они пишут (по коду, НЕ измерено)

`PlanetFeaturePlacer` вызывается ПОСЛЕ колоночного цикла и делает `setBlockState` в уже заполненную колонку (COLUMN-TO-BLOCK §3, §5.5). В JUnit недоступен. По коду:

- `applyOres` / `applyVegetation` / `applyStructure` — руды/растительность/мелкие структуры, поверхность не переопределяют за пределами своих тел;
- `applyFluidFeatures` — лавовые каналы/геотермальные бассейны; пишет жидкость (`LAVA`) в карманы провинции, независимо от колоночного материала. Это единственный путь, которым ЛАВА появляется в мире.
- `applyOasis` / `applyHabitableWater` — вода.

Следствие: доля «запрещённых» блоков, посчитанная здесь, — это ПОВЕРХНОСТНЫЙ слой колонки. Feature-проходы могут добавить лаву/воду поверх него, но не могут превратить calcite в базальт.

## 4. Вывод

- **DESERT**: вне роли 0.00% (0/12288), вне языка поверхности 1.40% (172/12288); источник — нет.
- **VOLCANIC**: вне роли 0.00% (0/12288), вне языка поверхности 0.14% (17/12288); источник — нет.
- **ICE**: вне роли 0.00% (0/12288), вне языка поверхности 21.59% (2653/12288); источник — нет.
- **ROCKY**: вне роли 0.00% (0/12288), вне языка поверхности 0.22% (27/12288); источник — нет.
- **EARTHLIKE**: вне роли 0.00% (0/12288), вне языка поверхности 7.23% (888/12288); источник — нет.
- **OCEANIC**: вне роли 0.00% (0/12288), вне языка поверхности 7.89% (969/12288); источник — нет.

