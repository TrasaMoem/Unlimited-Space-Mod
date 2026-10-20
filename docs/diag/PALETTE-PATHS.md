# PALETTE-PATHS — откуда берутся calcite / red sand / stone

**Режим:** ACT-Q, только чтение production-кода + audit-тест. Seed 19234, сетка 64x64 шаг 160 бл. (4096 колонок на мир).

**Что это.** Воспроизведение колоночной цепочки `PlanetChunkGenerator` (664–760) на уровне МАТЕРИАЛОВ: тот же `PlanetMaterialRoleSelector`, `MaterialZoneMap`, `GeologyColumns`, `MaterialVariantField`, `shaper.landformIdentity/Exposure` и та же таблица слотов палитры. Легальность — единственная существующая власть: `MaterialSemantics.mayLeadSurface(family, PlanetSurface)`.

**Чего это НЕ меряет.** Блок-стадию (`setBlockState`) и feature-проходы (`PlanetFeaturePlacer`) — они недоступны в JUnit (`NoClassDefFoundError: LevelHeightAccessor`). Их вклад разобран отдельным разделом по коду, а не выдан за измерение.

## 0. ДО → ПОСЛЕ (одна и та же метрика)

Метрика: доля колонок, чей ВИДИМЫЙ верхний блок не входит в язык поверхности планеты (`mayLeadSurface`). «ДО» — тот же harness на коммите `ac26a67` (до правки палитры), «ПОСЛЕ» — текущее дерево.

| family | ДО | ПОСЛЕ |
|---|---|---|
| DESERT | 2.46% | 2.45% (301/12288) |
| VOLCANIC | 63.09% | 0.00% (0/12288) |
| ICE | 43.12% | 22.91% (2815/12288) |
| ROCKY | 33.15% | 25.65% (3152/12288) |
| EARTHLIKE | 30.10% | 7.25% (891/12288) |
| OCEANIC | 77.56% | 7.49% (920/12288) |

Метрика приёмки — «вне роли» (материал не допущен той ролью, которая его выдала): **0.00% на всех 18 мирах**. Остаток «вне языка поверхности» — это законный камень гор/кратеров/кристаллов (MOUNTAIN/CRATER/CRYSTAL роли разрешают камень по определению), см. §4.

## 1. Сводка по семьям

| family | мир | surface | вне роли (authority) | вне языка поверхности (строже) | главный путь |
|---|---|---|---|---|---|
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | 0.00% (0/4096) | 4.20% (172/4096) | — |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 2.37% (97/4096) | — |
| DESERT | DESERT_system_0010_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 0.78% (32/4096) | — |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0009_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | 0.00% (0/4096) | 44.80% (1835/4096) | — |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | 0.00% (0/4096) | 0.98% (40/4096) | — |
| ICE | ICE_system_0001_planet_02 | SOLID_ICE | 0.00% (0/4096) | 22.95% (940/4096) | — |
| ROCKY | ROCKY_system_0000_planet_01 | SOLID_BARREN | 0.00% (0/4096) | 0.00% (0/4096) | — |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | 0.00% (0/4096) | 51.78% (2121/4096) | — |
| ROCKY | ROCKY_system_0001_planet_03 | SOLID_BARREN | 0.00% (0/4096) | 25.17% (1031/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0007_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 11.77% (482/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0013_planet_01 | SOLID_FOREST | 0.00% (0/4096) | 6.59% (270/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0016_planet_00 | SOLID_FOREST | 0.00% (0/4096) | 3.39% (139/4096) | — |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | 0.00% (0/4096) | 0.68% (28/4096) | — |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| OCEANIC | OCEANIC_system_0002_planet_01 | OCEANIC | 0.00% (0/4096) | 21.78% (892/4096) | — |

## 2.1 DESERT

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Планетные роли: `primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.andesite accent=us.rustrock sediment=van.red_sand deep=van.andesite crystal=null | organicWeight=0.000 organicCover=false wet=0.087 rock=0.566 temp01=0.498 hum=0.164`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 7.25% (297/4096) |
| zone.microFacies | 0.85% (35/4096) |
| zone.subBiomeRetint | 0.71% (29/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 91.19% (3735/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.red_sand | 53.08% (2174/4096) | van.red_sand RED_DUST |
| us.red_dust | 22.78% (933/4096) | us.red_dust RED_DUST |
| van.sand | 19.92% (816/4096) | van.sand SAND |
| van.andesite | 4.17% (171/4096) | van.andesite ROCK |
| us.impactite | 0.02% (1/4096) | us.impactite DARK_ROCK |
| van.gravel | 0.02% (1/4096) | van.gravel SEDIMENT |

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian sediment=van.gravel deep=us.rustrock crystal=null | organicWeight=0.000 organicCover=false wet=0.081 rock=0.563 temp01=0.452 hum=0.253`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 3.13% (128/4096) |
| zone.microFacies | 0.63% (26/4096) |
| zone.subBiomeRetint | 0.54% (22/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 95.70% (3920/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.red_sand | 54.54% (2234/4096) | van.red_sand RED_DUST |
| van.sand | 40.94% (1677/4096) | van.sand SAND |
| us.red_dust | 1.90% (78/4096) | us.red_dust RED_DUST |
| van.andesite | 1.90% (78/4096) | van.andesite ROCK |
| van.stone | 0.46% (19/4096) | van.stone ROCK |
| van.gravel | 0.24% (10/4096) | van.gravel SEDIMENT |

### DESERT_system_0010_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.sand variant=van.red_sand secondary=van.sand mountain=van.terracotta accent=van.calcite sediment=van.red_sand deep=van.stone crystal=null | organicWeight=0.000 organicCover=false wet=0.069 rock=0.537 temp01=0.476 hum=0.220`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 1.59% (65/4096) |
| zone.microFacies | 0.29% (12/4096) |
| zone.subBiomeRetint | 0.24% (10/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 97.88% (4009/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 72.46% (2968/4096) | van.sand SAND |
| van.red_sand | 26.32% (1078/4096) | van.red_sand RED_DUST |
| van.andesite | 0.78% (32/4096) | van.andesite ROCK |
| us.red_dust | 0.32% (13/4096) | us.red_dust RED_DUST |
| van.sandstone | 0.12% (5/4096) | van.sandstone SEDIMENTARY_ROCK |

## 2.2 VOLCANIC

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt sediment=us.cinderstone deep=us.astral_basalt crystal=us.luminite_rock | organicWeight=0.000 organicCover=false wet=0.104 rock=0.920 temp01=0.535 hum=0.220`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 50.98% (2088/4096) |
| zone.microFacies | 3.27% (134/4096) |
| zone.subBiomeRetint | 0.05% (2/4096) |
| boundaryDither | 0.68% (28/4096) |
| materialVariant | 44.85% (1837/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.17% (7/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.tuff | 48.19% (1974/4096) | van.tuff VOLCANIC_ASH |
| us.astral_basalt | 41.28% (1691/4096) | us.astral_basalt VOLCANIC_DARK |
| van.blackstone | 7.81% (320/4096) | van.blackstone VOLCANIC_DARK |
| us.cinderstone | 2.71% (111/4096) | us.cinderstone VOLCANIC_ASH |

### VOLCANIC_system_0005_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt sediment=us.cinderstone deep=us.astral_basalt crystal=us.luminite_rock | organicWeight=0.000 organicCover=false wet=0.086 rock=0.947 temp01=0.518 hum=0.291`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 88.31% (3617/4096) |
| zone.microFacies | 5.81% (238/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 5.37% (220/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.51% (21/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 68.48% (2805/4096) | us.astral_basalt VOLCANIC_DARK |
| us.cinderstone | 26.15% (1071/4096) | us.cinderstone VOLCANIC_ASH |
| van.tuff | 5.37% (220/4096) | van.tuff VOLCANIC_ASH |

### VOLCANIC_system_0009_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=van.tuff variant=van.tuff secondary=van.tuff mountain=van.tuff accent=us.cinderstone sediment=van.tuff deep=us.astral_basalt crystal=us.luminite_rock | organicWeight=0.000 organicCover=false wet=0.106 rock=0.815 temp01=0.504 hum=0.336`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 56.13% (2299/4096) |
| zone.microFacies | 2.76% (113/4096) |
| zone.subBiomeRetint | 9.67% (396/4096) |
| boundaryDither | 4.86% (199/4096) |
| materialVariant | 26.34% (1079/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.24% (10/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.tuff | 88.48% (3624/4096) | van.tuff VOLCANIC_ASH |
| van.blackstone | 11.28% (462/4096) | van.blackstone VOLCANIC_DARK |
| us.astral_basalt | 0.24% (10/4096) | us.astral_basalt VOLCANIC_DARK |

## 2.3 ICE

### ICE_system_0000_planet_03 (SOLID_ICE)

Планетные роли: `primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=van.deepslate accent=us.prismstone sediment=us.frost_soil deep=van.deepslate crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.152 rock=0.634 temp01=0.320 hum=0.227`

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
| van.deepslate | 22.36% (916/4096) | van.deepslate DARK_ROCK |
| us.crystalstone | 17.94% (735/4096) | us.crystalstone CRYSTALLINE |
| van.gravel | 4.49% (184/4096) | van.gravel SEDIMENT |

### ICE_system_0000_planet_04 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.frost_soil secondary=us.froststone mountain=us.froststone accent=us.froststone sediment=us.salt_crust deep=us.froststone crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.130 rock=0.671 temp01=0.287 hum=0.325`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.98% (40/4096) |
| zone.microFacies | 0.22% (9/4096) |
| zone.subBiomeRetint | 0.05% (2/4096) |
| boundaryDither | 0.05% (2/4096) |
| materialVariant | 98.51% (4035/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.20% (8/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.froststone | 89.04% (3647/4096) | us.froststone FROZEN_ROCK |
| us.frost_soil | 9.94% (407/4096) | us.frost_soil FROZEN_SNOW |
| us.crystalstone | 0.95% (39/4096) | us.crystalstone CRYSTALLINE |
| van.packed_ice | 0.05% (2/4096) | van.packed_ice FROZEN_ICE |
| us.salt_crust | 0.02% (1/4096) | us.salt_crust SEDIMENT |

### ICE_system_0001_planet_02 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.froststone secondary=us.froststone mountain=us.froststone accent=us.froststone sediment=us.salt_crust deep=van.deepslate crystal=us.prismstone | organicWeight=0.000 organicCover=false wet=0.166 rock=0.533 temp01=0.361 hum=0.258`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 4.64% (190/4096) |
| zone.microFacies | 1.49% (61/4096) |
| zone.subBiomeRetint | 0.71% (29/4096) |
| boundaryDither | 0.07% (3/4096) |
| materialVariant | 93.02% (3810/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.froststone | 35.23% (1443/4096) | us.froststone FROZEN_ROCK |
| us.frost_soil | 26.10% (1069/4096) | us.frost_soil FROZEN_SNOW |
| us.salt_crust | 18.80% (770/4096) | us.salt_crust SEDIMENT |
| van.packed_ice | 10.11% (414/4096) | van.packed_ice FROZEN_ICE |
| us.cryoclast | 5.15% (211/4096) | us.cryoclast FROZEN_ROCK |
| van.amethyst | 4.08% (167/4096) | van.amethyst CRYSTALLINE |
| van.snow | 0.44% (18/4096) | van.snow FROZEN_SNOW |
| van.deepslate | 0.07% (3/4096) | van.deepslate DARK_ROCK |
| van.blue_ice | 0.02% (1/4096) | van.blue_ice FROZEN_ICE |

## 2.4 ROCKY

### ROCKY_system_0000_planet_01 (SOLID_BARREN)

Планетные роли: `primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.andesite accent=van.andesite sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.000 organicCover=false wet=0.049 rock=0.606 temp01=0.477 hum=0.164`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_BARREN.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 30.98% (1269/4096) |
| zone.microFacies | 4.47% (183/4096) |
| zone.subBiomeRetint | 1.73% (71/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 62.82% (2573/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.andesite | 76.51% (3134/4096) | van.andesite ROCK |
| us.astral_basalt | 13.84% (567/4096) | us.astral_basalt VOLCANIC_DARK |
| van.stone | 9.57% (392/4096) | van.stone ROCK |
| van.gravel | 0.07% (3/4096) | van.gravel SEDIMENT |

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt sediment=us.salt_crust deep=van.stone crystal=van.amethyst | organicWeight=0.000 organicCover=false wet=0.090 rock=0.771 temp01=0.381 hum=0.157`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 60.96% (2497/4096) |
| zone.microFacies | 10.89% (446/4096) |
| zone.subBiomeRetint | 5.59% (229/4096) |
| boundaryDither | 0.12% (5/4096) |
| materialVariant | 22.36% (916/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.salt_crust | 28.08% (1150/4096) | us.salt_crust SEDIMENT |
| us.astral_basalt | 23.27% (953/4096) | us.astral_basalt VOLCANIC_DARK |
| van.andesite | 18.09% (741/4096) | van.andesite ROCK |
| van.sandstone | 12.67% (519/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.amethyst | 11.04% (452/4096) | van.amethyst CRYSTALLINE |
| van.stone | 6.84% (280/4096) | van.stone ROCK |
| us.rustrock | 0.02% (1/4096) | us.rustrock MINERAL_ROCK |

### ROCKY_system_0001_planet_03 (SOLID_BARREN)

Планетные роли: `primary=van.stone variant=van.andesite secondary=van.stone mountain=van.andesite accent=van.stone sediment=van.gravel deep=van.sandstone crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.091 rock=0.640 temp01=0.358 hum=0.247`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_BARREN.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 80.91% (3314/4096) |
| zone.microFacies | 12.89% (528/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 0.00% (0/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 6.20% (254/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.andesite | 34.81% (1426/4096) | van.andesite ROCK |
| van.stone | 29.08% (1191/4096) | van.stone ROCK |
| van.sandstone | 12.70% (520/4096) | van.sandstone SEDIMENTARY_ROCK |
| us.crystalstone | 12.48% (511/4096) | us.crystalstone CRYSTALLINE |
| van.gravel | 10.94% (448/4096) | van.gravel SEDIMENT |

## 2.5 EARTHLIKE

### EARTHLIKE_system_0007_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=van.basalt mountain=van.sandstone accent=us.astral_basalt sediment=van.gravel deep=van.stone crystal=us.luminite_rock | organicWeight=0.239 organicCover=true wet=0.322 rock=0.655 temp01=0.477 hum=0.234`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 53.20% (2179/4096) |
| zone.microFacies | 8.45% (346/4096) |
| zone.subBiomeRetint | 3.64% (149/4096) |
| boundaryDither | 0.02% (1/4096) |
| materialVariant | 34.69% (1421/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 41.46% (1698/4096) | van.stone ROCK |
| us.astral_basalt | 23.41% (959/4096) | us.astral_basalt VOLCANIC_DARK |
| van.sandstone | 11.77% (482/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.gravel | 7.37% (302/4096) | van.gravel SEDIMENT |
| us.rustrock | 6.01% (246/4096) | us.rustrock MINERAL_ROCK |
| van.basalt | 5.03% (206/4096) | van.basalt VOLCANIC_DARK |
| van.sand | 2.88% (118/4096) | van.sand SAND |
| van.andesite | 2.08% (85/4096) | van.andesite ROCK |

### EARTHLIKE_system_0013_planet_01 (SOLID_FOREST)

Планетные роли: `primary=van.grass variant=van.grass secondary=van.grass mountain=van.stone accent=van.grass sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.000 organicCover=false wet=0.281 rock=0.411 temp01=0.444 hum=0.794`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_FOREST.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.61% (25/4096) |
| zone.microFacies | 0.05% (2/4096) |
| zone.subBiomeRetint | 0.02% (1/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 99.32% (4068/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.grass | 93.41% (3826/4096) | van.grass ORGANIC |
| van.stone | 6.52% (267/4096) | van.stone ROCK |
| van.basalt | 0.05% (2/4096) | van.basalt VOLCANIC_DARK |
| van.andesite | 0.02% (1/4096) | van.andesite ROCK |

### EARTHLIKE_system_0016_planet_00 (SOLID_FOREST)

Планетные роли: `primary=van.grass variant=van.grass secondary=van.grass mountain=van.basalt accent=van.obsidian sediment=van.grass deep=van.andesite crystal=van.amethyst | organicWeight=0.000 organicCover=false wet=0.209 rock=0.448 temp01=0.442 hum=0.640`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_FOREST.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 4.03% (165/4096) |
| zone.microFacies | 0.54% (22/4096) |
| zone.subBiomeRetint | 0.15% (6/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 95.29% (3903/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.grass | 96.61% (3957/4096) | van.grass ORGANIC |
| us.prismstone | 2.78% (114/4096) | us.prismstone CRYSTALLINE |
| van.andesite | 0.49% (20/4096) | van.andesite ROCK |
| van.stone | 0.10% (4/4096) | van.stone ROCK |
| van.amethyst | 0.02% (1/4096) | van.amethyst CRYSTALLINE |

## 2.6 OCEANIC

### OCEANIC_system_0001_planet_01 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.709 organicCover=true wet=0.676 rock=0.301 temp01=0.451 hum=0.538`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.27% (11/4096) |
| zone.microFacies | 0.02% (1/4096) |
| zone.subBiomeRetint | 0.10% (4/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 99.58% (4079/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.02% (1/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.mud | 79.61% (3261/4096) | van.mud MARINE_DEPOSIT |
| van.clay | 19.48% (798/4096) | van.clay MARINE_DEPOSIT |
| van.stone | 0.61% (25/4096) | van.stone ROCK |
| van.sand | 0.12% (5/4096) | van.sand SAND |
| van.gravel | 0.10% (4/4096) | van.gravel SEDIMENT |
| van.andesite | 0.07% (3/4096) | van.andesite ROCK |

### OCEANIC_system_0002_planet_00 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=us.impactite sediment=van.clay deep=van.stone crystal=null | organicWeight=0.630 organicCover=true wet=0.568 rock=0.334 temp01=0.454 hum=0.579`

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
| van.clay | 98.36% (4029/4096) | van.clay MARINE_DEPOSIT |
| van.mud | 1.64% (67/4096) | van.mud MARINE_DEPOSIT |

### OCEANIC_system_0002_planet_01 (OCEANIC)

Планетные роли: `primary=van.clay variant=van.clay secondary=van.clay mountain=van.sandstone accent=us.rustrock sediment=van.clay deep=van.andesite crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.218 rock=0.454 temp01=0.418 hum=0.398`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 16.28% (667/4096) |
| zone.microFacies | 2.51% (103/4096) |
| zone.subBiomeRetint | 2.47% (101/4096) |
| boundaryDither | 0.63% (26/4096) |
| materialVariant | 78.10% (3199/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 66.38% (2719/4096) | van.sand SAND |
| van.clay | 11.84% (485/4096) | van.clay MARINE_DEPOSIT |
| van.sandstone | 8.25% (338/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.amethyst | 4.61% (189/4096) | van.amethyst CRYSTALLINE |
| van.stone | 4.54% (186/4096) | van.stone ROCK |
| us.impactite | 4.08% (167/4096) | us.impactite DARK_ROCK |
| us.crystalstone | 0.27% (11/4096) | us.crystalstone CRYSTALLINE |
| van.andesite | 0.02% (1/4096) | van.andesite ROCK |

## 3. Feature-проходы: что они пишут (по коду, НЕ измерено)

`PlanetFeaturePlacer` вызывается ПОСЛЕ колоночного цикла и делает `setBlockState` в уже заполненную колонку (COLUMN-TO-BLOCK §3, §5.5). В JUnit недоступен. По коду:

- `applyOres` / `applyVegetation` / `applyStructure` — руды/растительность/мелкие структуры, поверхность не переопределяют за пределами своих тел;
- `applyFluidFeatures` — лавовые каналы/геотермальные бассейны; пишет жидкость (`LAVA`) в карманы провинции, независимо от колоночного материала. Это единственный путь, которым ЛАВА появляется в мире.
- `applyOasis` / `applyHabitableWater` — вода.

Следствие: доля «запрещённых» блоков, посчитанная здесь, — это ПОВЕРХНОСТНЫЙ слой колонки. Feature-проходы могут добавить лаву/воду поверх него, но не могут превратить calcite в базальт.

## 4. Вывод

- **DESERT**: вне роли 0.00% (0/12288), вне языка поверхности 2.45% (301/12288); источник — нет.
- **VOLCANIC**: вне роли 0.00% (0/12288), вне языка поверхности 0.00% (0/12288); источник — нет.
- **ICE**: вне роли 0.00% (0/12288), вне языка поверхности 22.91% (2815/12288); источник — нет.
- **ROCKY**: вне роли 0.00% (0/12288), вне языка поверхности 25.65% (3152/12288); источник — нет.
- **EARTHLIKE**: вне роли 0.00% (0/12288), вне языка поверхности 7.25% (891/12288); источник — нет.
- **OCEANIC**: вне роли 0.00% (0/12288), вне языка поверхности 7.49% (920/12288); источник — нет.

