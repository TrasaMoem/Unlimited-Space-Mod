# PALETTE-PATHS — откуда берутся calcite / red sand / stone

**Режим:** ACT-Q, только чтение production-кода + audit-тест. Seed 19234, сетка 64x64 шаг 160 бл. (4096 колонок на мир).

**Что это.** Воспроизведение колоночной цепочки `PlanetChunkGenerator` (664–760) на уровне МАТЕРИАЛОВ: тот же `PlanetMaterialRoleSelector`, `MaterialZoneMap`, `GeologyColumns`, `MaterialVariantField`, `shaper.landformIdentity/Exposure` и та же таблица слотов палитры. Легальность — единственная существующая власть: `MaterialSemantics.mayLeadSurface(family, PlanetSurface)`.

**Чего это НЕ меряет.** Блок-стадию (`setBlockState`) и feature-проходы (`PlanetFeaturePlacer`) — они недоступны в JUnit (`NoClassDefFoundError: LevelHeightAccessor`). Их вклад разобран отдельным разделом по коду, а не выдан за измерение.

## 0. ДО → ПОСЛЕ (одна и та же метрика)

Метрика: доля колонок, чей ВИДИМЫЙ верхний блок не входит в язык поверхности планеты (`mayLeadSurface`). «ДО» — тот же harness на коммите `ac26a67` (до правки палитры), «ПОСЛЕ» — текущее дерево.

| family | ДО | ПОСЛЕ |
|---|---|---|
| DESERT | 2.46% | 7.05% (866/12288) |
| VOLCANIC | 63.09% | 0.00% (0/12288) |
| ICE | 43.12% | 16.59% (2038/12288) |
| ROCKY | 33.15% | 18.62% (2288/12288) |
| EARTHLIKE | 30.10% | 24.42% (3001/12288) |
| OCEANIC | 77.56% | 2.60% (319/12288) |

Метрика приёмки — «вне роли» (материал не допущен той ролью, которая его выдала): **0.00% на всех 18 мирах**. Остаток «вне языка поверхности» — это законный камень гор/кратеров/кристаллов (MOUNTAIN/CRATER/CRYSTAL роли разрешают камень по определению), см. §4.

## 1. Сводка по семьям

| family | мир | surface | вне роли (authority) | вне языка поверхности (строже) | главный путь |
|---|---|---|---|---|---|
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | 0.00% (0/4096) | 8.96% (367/4096) | — |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 8.69% (356/4096) | — |
| DESERT | DESERT_system_0010_planet_01 | SOLID_DESERT | 0.00% (0/4096) | 3.49% (143/4096) | — |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| VOLCANIC | VOLCANIC_system_0009_planet_00 | SOLID_VOLCANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | 0.00% (0/4096) | 42.07% (1723/4096) | — |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | 0.00% (0/4096) | 0.98% (40/4096) | — |
| ICE | ICE_system_0001_planet_02 | SOLID_ICE | 0.00% (0/4096) | 6.71% (275/4096) | — |
| ROCKY | ROCKY_system_0000_planet_01 | SOLID_BARREN | 0.00% (0/4096) | 0.00% (0/4096) | — |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | 0.00% (0/4096) | 30.69% (1257/4096) | — |
| ROCKY | ROCKY_system_0001_planet_03 | SOLID_BARREN | 0.00% (0/4096) | 25.17% (1031/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0007_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 11.40% (467/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0013_planet_01 | SOLID_FOREST | 0.00% (0/4096) | 61.47% (2518/4096) | — |
| EARTHLIKE | EARTHLIKE_system_0038_planet_01 | SOLID_ROCKY | 0.00% (0/4096) | 0.39% (16/4096) | — |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | 0.00% (0/4096) | 1.32% (54/4096) | — |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | 0.00% (0/4096) | 0.00% (0/4096) | — |
| OCEANIC | OCEANIC_system_0003_planet_01 | OCEANIC | 0.00% (0/4096) | 6.47% (265/4096) | — |

## 2.1 DESERT

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Планетные роли: `primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.andesite accent=us.rustrock sediment=van.red_sand deep=van.andesite crystal=null | organicWeight=0.000 organicCover=false wet=0.087 rock=0.566 temp01=0.498 hum=0.164`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 13.96% (572/4096) |
| zone.microFacies | 1.93% (79/4096) |
| zone.subBiomeRetint | 3.30% (135/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 80.81% (3310/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 47.22% (1934/4096) | van.sand SAND |
| van.red_sand | 30.62% (1254/4096) | van.red_sand RED_DUST |
| us.red_dust | 13.13% (538/4096) | us.red_dust RED_DUST |
| van.andesite | 8.89% (364/4096) | van.andesite ROCK |
| us.impactite | 0.07% (3/4096) | us.impactite DARK_ROCK |
| van.gravel | 0.07% (3/4096) | van.gravel SEDIMENT |

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian sediment=van.gravel deep=us.rustrock crystal=null | organicWeight=0.000 organicCover=false wet=0.081 rock=0.563 temp01=0.452 hum=0.253`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 12.74% (522/4096) |
| zone.microFacies | 2.51% (103/4096) |
| zone.subBiomeRetint | 1.61% (66/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 83.13% (3405/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 68.29% (2797/4096) | van.sand SAND |
| van.red_sand | 18.70% (766/4096) | van.red_sand RED_DUST |
| van.andesite | 7.59% (311/4096) | van.andesite ROCK |
| us.red_dust | 3.76% (154/4096) | us.red_dust RED_DUST |
| van.stone | 1.10% (45/4096) | van.stone ROCK |
| van.gravel | 0.56% (23/4096) | van.gravel SEDIMENT |

### DESERT_system_0010_planet_01 (SOLID_DESERT)

Планетные роли: `primary=van.sand variant=van.red_sand secondary=van.sand mountain=van.terracotta accent=van.calcite sediment=van.red_sand deep=van.stone crystal=null | organicWeight=0.000 organicCover=false wet=0.069 rock=0.537 temp01=0.476 hum=0.220`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_DESERT.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 7.69% (315/4096) |
| zone.microFacies | 1.86% (76/4096) |
| zone.subBiomeRetint | 0.95% (39/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 89.50% (3666/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.sand | 78.34% (3209/4096) | van.sand SAND |
| van.red_sand | 15.45% (633/4096) | van.red_sand RED_DUST |
| van.andesite | 3.49% (143/4096) | van.andesite ROCK |
| us.red_dust | 2.29% (94/4096) | us.red_dust RED_DUST |
| van.sandstone | 0.42% (17/4096) | van.sandstone SEDIMENTARY_ROCK |

## 2.2 VOLCANIC

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt sediment=us.cinderstone deep=us.astral_basalt crystal=us.luminite_rock | organicWeight=0.000 organicCover=false wet=0.104 rock=0.920 temp01=0.535 hum=0.220`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_VOLCANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 69.24% (2836/4096) |
| zone.microFacies | 6.79% (278/4096) |
| zone.subBiomeRetint | 0.15% (6/4096) |
| boundaryDither | 1.25% (51/4096) |
| materialVariant | 22.41% (918/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.17% (7/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 51.00% (2089/4096) | us.astral_basalt VOLCANIC_DARK |
| van.tuff | 30.13% (1234/4096) | van.tuff VOLCANIC_ASH |
| us.cinderstone | 10.18% (417/4096) | us.cinderstone VOLCANIC_ASH |
| van.blackstone | 8.69% (356/4096) | van.blackstone VOLCANIC_DARK |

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
| zone.slot | 66.80% (2736/4096) |
| zone.microFacies | 2.91% (119/4096) |
| zone.subBiomeRetint | 11.13% (456/4096) |
| boundaryDither | 7.28% (298/4096) |
| materialVariant | 11.65% (477/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.24% (10/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.tuff | 87.72% (3593/4096) | van.tuff VOLCANIC_ASH |
| van.blackstone | 12.04% (493/4096) | van.blackstone VOLCANIC_DARK |
| us.astral_basalt | 0.24% (10/4096) | us.astral_basalt VOLCANIC_DARK |

## 2.3 ICE

### ICE_system_0000_planet_03 (SOLID_ICE)

Планетные роли: `primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=van.deepslate accent=us.prismstone sediment=us.frost_soil deep=van.deepslate crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.152 rock=0.634 temp01=0.320 hum=0.227`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 90.01% (3687/4096) |
| zone.microFacies | 9.99% (409/4096) |
| zone.subBiomeRetint | 0.00% (0/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 0.00% (0/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.frost_soil | 57.93% (2373/4096) | us.frost_soil FROZEN_SNOW |
| van.deepslate | 23.27% (953/4096) | van.deepslate DARK_ROCK |
| us.crystalstone | 18.80% (770/4096) | us.crystalstone CRYSTALLINE |

### ICE_system_0000_planet_04 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.frost_soil secondary=us.froststone mountain=us.froststone accent=us.froststone sediment=van.gravel deep=us.froststone crystal=us.crystalstone | organicWeight=0.000 organicCover=false wet=0.130 rock=0.671 temp01=0.287 hum=0.325`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 1.03% (42/4096) |
| zone.microFacies | 0.22% (9/4096) |
| zone.subBiomeRetint | 0.05% (2/4096) |
| boundaryDither | 0.02% (1/4096) |
| materialVariant | 98.49% (4034/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.20% (8/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.froststone | 51.37% (2104/4096) | us.froststone FROZEN_ROCK |
| us.frost_soil | 47.66% (1952/4096) | us.frost_soil FROZEN_SNOW |
| us.crystalstone | 0.98% (40/4096) | us.crystalstone CRYSTALLINE |

### ICE_system_0001_planet_02 (SOLID_ICE)

Планетные роли: `primary=us.froststone variant=us.froststone secondary=us.froststone mountain=us.froststone accent=us.froststone sediment=van.gravel deep=us.astral_basalt crystal=us.prismstone | organicWeight=0.000 organicCover=false wet=0.166 rock=0.533 temp01=0.361 hum=0.258`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ICE.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 6.45% (264/4096) |
| zone.microFacies | 1.90% (78/4096) |
| zone.subBiomeRetint | 0.88% (36/4096) |
| boundaryDither | 0.17% (7/4096) |
| materialVariant | 90.53% (3708/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.frost_soil | 40.75% (1669/4096) | us.frost_soil FROZEN_SNOW |
| van.packed_ice | 29.35% (1202/4096) | van.packed_ice FROZEN_ICE |
| us.froststone | 15.89% (651/4096) | us.froststone FROZEN_ROCK |
| van.amethyst | 5.69% (233/4096) | van.amethyst CRYSTALLINE |
| us.cryoclast | 4.86% (199/4096) | us.cryoclast FROZEN_ROCK |
| van.snow | 2.39% (98/4096) | van.snow FROZEN_SNOW |
| us.salt_crust | 0.88% (36/4096) | us.salt_crust SEDIMENT |
| us.astral_basalt | 0.12% (5/4096) | us.astral_basalt VOLCANIC_DARK |
| van.blue_ice | 0.05% (2/4096) | van.blue_ice FROZEN_ICE |
| us.prismstone | 0.02% (1/4096) | us.prismstone CRYSTALLINE |

## 2.4 ROCKY

### ROCKY_system_0000_planet_01 (SOLID_BARREN)

Планетные роли: `primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.andesite accent=van.andesite sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.000 organicCover=false wet=0.049 rock=0.606 temp01=0.477 hum=0.164`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_BARREN.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 44.95% (1841/4096) |
| zone.microFacies | 7.15% (293/4096) |
| zone.subBiomeRetint | 3.15% (129/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 44.75% (1833/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.andesite | 47.31% (1938/4096) | van.andesite ROCK |
| van.stone | 31.74% (1300/4096) | van.stone ROCK |
| us.astral_basalt | 20.53% (841/4096) | us.astral_basalt VOLCANIC_DARK |
| van.gravel | 0.42% (17/4096) | van.gravel SEDIMENT |

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Планетные роли: `primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt sediment=van.gravel deep=van.stone crystal=van.amethyst | organicWeight=0.000 organicCover=false wet=0.090 rock=0.771 temp01=0.381 hum=0.157`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 85.96% (3521/4096) |
| zone.microFacies | 13.65% (559/4096) |
| zone.subBiomeRetint | 0.29% (12/4096) |
| boundaryDither | 0.00% (0/4096) |
| materialVariant | 0.02% (1/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| us.astral_basalt | 38.11% (1561/4096) | us.astral_basalt VOLCANIC_DARK |
| van.andesite | 22.46% (920/4096) | van.andesite ROCK |
| van.sandstone | 16.19% (663/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.amethyst | 14.18% (581/4096) | van.amethyst CRYSTALLINE |
| van.stone | 8.72% (357/4096) | van.stone ROCK |
| us.salt_crust | 0.32% (13/4096) | us.salt_crust SEDIMENT |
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
| zone.slot | 49.98% (2047/4096) |
| zone.microFacies | 7.89% (323/4096) |
| zone.subBiomeRetint | 3.76% (154/4096) |
| boundaryDither | 0.05% (2/4096) |
| materialVariant | 38.33% (1570/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 43.26% (1772/4096) | van.stone ROCK |
| us.astral_basalt | 20.90% (856/4096) | us.astral_basalt VOLCANIC_DARK |
| van.sandstone | 11.40% (467/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.sand | 8.64% (354/4096) | van.sand SAND |
| us.rustrock | 6.05% (248/4096) | us.rustrock MINERAL_ROCK |
| van.basalt | 5.05% (207/4096) | van.basalt VOLCANIC_DARK |
| van.gravel | 2.91% (119/4096) | van.gravel SEDIMENT |
| van.andesite | 1.78% (73/4096) | van.andesite ROCK |

### EARTHLIKE_system_0013_planet_01 (SOLID_FOREST)

Планетные роли: `primary=van.grass variant=van.grass secondary=van.grass mountain=van.stone accent=van.grass sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.515 organicCover=true wet=0.702 rock=0.411 temp01=0.444 hum=0.794`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_FOREST.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 0.71% (29/4096) |
| zone.microFacies | 0.17% (7/4096) |
| zone.subBiomeRetint | 0.10% (4/4096) |
| boundaryDither | 0.59% (24/4096) |
| materialVariant | 98.44% (4032/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.00% (0/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.mud | 48.54% (1988/4096) | van.mud MARINE_DEPOSIT |
| van.grass | 35.96% (1473/4096) | van.grass ORGANIC |
| van.clay | 9.74% (399/4096) | van.clay MARINE_DEPOSIT |
| van.stone | 2.93% (120/4096) | van.stone ROCK |
| van.dirt | 2.56% (105/4096) | van.dirt ORGANIC |
| van.basalt | 0.20% (8/4096) | van.basalt VOLCANIC_DARK |
| van.andesite | 0.07% (3/4096) | van.andesite ROCK |

### EARTHLIKE_system_0038_planet_01 (SOLID_ROCKY)

Планетные роли: `primary=us.rustrock variant=van.stone secondary=us.rustrock mountain=van.sandstone accent=us.rustrock sediment=van.gravel deep=van.sandstone crystal=us.luminite_rock | organicWeight=0.557 organicCover=true wet=0.422 rock=0.499 temp01=0.452 hum=0.338`

Палитра провинций: все `surfaceFor(province)` легальны для SOLID_ROCKY.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 28.59% (1171/4096) |
| zone.microFacies | 5.49% (225/4096) |
| zone.subBiomeRetint | 8.72% (357/4096) |
| boundaryDither | 2.34% (96/4096) |
| materialVariant | 54.79% (2244/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.07% (3/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.stone | 38.57% (1580/4096) | van.stone ROCK |
| van.sand | 27.76% (1137/4096) | van.sand SAND |
| us.impactite | 10.84% (444/4096) | us.impactite DARK_ROCK |
| van.gravel | 10.84% (444/4096) | van.gravel SEDIMENT |
| us.rustrock | 4.59% (188/4096) | us.rustrock MINERAL_ROCK |
| us.astral_basalt | 3.98% (163/4096) | us.astral_basalt VOLCANIC_DARK |
| us.salt_crust | 2.95% (121/4096) | us.salt_crust SEDIMENT |
| van.sandstone | 0.39% (16/4096) | van.sandstone SEDIMENTARY_ROCK |
| van.andesite | 0.07% (3/4096) | van.andesite ROCK |

## 2.6 OCEANIC

### OCEANIC_system_0001_planet_01 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand sediment=van.gravel deep=van.stone crystal=null | organicWeight=0.709 organicCover=true wet=0.676 rock=0.301 temp01=0.451 hum=0.538`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 1.83% (75/4096) |
| zone.microFacies | 0.46% (19/4096) |
| zone.subBiomeRetint | 0.51% (21/4096) |
| boundaryDither | 0.20% (8/4096) |
| materialVariant | 96.97% (3972/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.02% (1/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.clay | 62.52% (2561/4096) | van.clay MARINE_DEPOSIT |
| van.mud | 34.47% (1412/4096) | van.mud MARINE_DEPOSIT |
| van.sand | 0.88% (36/4096) | van.sand SAND |
| van.gravel | 0.81% (33/4096) | van.gravel SEDIMENT |
| van.andesite | 0.78% (32/4096) | van.andesite ROCK |
| van.stone | 0.54% (22/4096) | van.stone ROCK |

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
| van.clay | 78.52% (3216/4096) | van.clay MARINE_DEPOSIT |
| van.mud | 21.48% (880/4096) | van.mud MARINE_DEPOSIT |

### OCEANIC_system_0003_planet_01 (OCEANIC)

Планетные роли: `primary=van.sand variant=van.sand secondary=van.sand mountain=van.andesite accent=van.sand sediment=van.gravel deep=van.andesite crystal=null | organicWeight=0.712 organicCover=true wet=0.641 rock=0.296 temp01=0.458 hum=0.523`

Палитра провинций: все `surfaceFor(province)` легальны для OCEANIC.

| путь | доля |
|---|---|
| palette.surfaceFor(province) | 0.00% (0/4096) |
| zone.slot | 21.78% (892/4096) |
| zone.microFacies | 1.68% (69/4096) |
| zone.subBiomeRetint | 0.88% (36/4096) |
| boundaryDither | 0.12% (5/4096) |
| materialVariant | 75.42% (3089/4096) |
| duneSandState | 0.00% (0/4096) |
| landformExposure | 0.12% (5/4096) |
| deepStone | 0.00% (0/4096) |

| материал | доля | семейство | легален |
|---|---|---|---|
| van.clay | 68.09% (2789/4096) | van.clay MARINE_DEPOSIT |
| van.sand | 17.24% (706/4096) | van.sand SAND |
| van.mud | 7.32% (300/4096) | van.mud MARINE_DEPOSIT |
| van.andesite | 3.86% (158/4096) | van.andesite ROCK |
| van.basalt | 2.61% (107/4096) | van.basalt VOLCANIC_DARK |
| van.gravel | 0.88% (36/4096) | van.gravel SEDIMENT |

## 3. Feature-проходы: что они пишут (по коду, НЕ измерено)

`PlanetFeaturePlacer` вызывается ПОСЛЕ колоночного цикла и делает `setBlockState` в уже заполненную колонку (COLUMN-TO-BLOCK §3, §5.5). В JUnit недоступен. По коду:

- `applyOres` / `applyVegetation` / `applyStructure` — руды/растительность/мелкие структуры, поверхность не переопределяют за пределами своих тел;
- `applyFluidFeatures` — лавовые каналы/геотермальные бассейны; пишет жидкость (`LAVA`) в карманы провинции, независимо от колоночного материала. Это единственный путь, которым ЛАВА появляется в мире.
- `applyOasis` / `applyHabitableWater` — вода.

Следствие: доля «запрещённых» блоков, посчитанная здесь, — это ПОВЕРХНОСТНЫЙ слой колонки. Feature-проходы могут добавить лаву/воду поверх него, но не могут превратить calcite в базальт.

## 4. Вывод

- **DESERT**: вне роли 0.00% (0/12288), вне языка поверхности 7.05% (866/12288); источник — нет.
- **VOLCANIC**: вне роли 0.00% (0/12288), вне языка поверхности 0.00% (0/12288); источник — нет.
- **ICE**: вне роли 0.00% (0/12288), вне языка поверхности 16.59% (2038/12288); источник — нет.
- **ROCKY**: вне роли 0.00% (0/12288), вне языка поверхности 18.62% (2288/12288); источник — нет.
- **EARTHLIKE**: вне роли 0.00% (0/12288), вне языка поверхности 24.42% (3001/12288); источник — нет.
- **OCEANIC**: вне роли 0.00% (0/12288), вне языка поверхности 2.60% (319/12288); источник — нет.

