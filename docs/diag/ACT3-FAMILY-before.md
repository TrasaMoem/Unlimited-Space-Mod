# ACT-2 FAMILY AUDIT — число под каждым утверждением

Seed 19234, сетка 48x48 шаг 160 бл.; трансекты 600 бл. по 1 бл. (4 шт. на мир).

Колоночная цепочка воспроизведена как в `PlanetChunkGenerator.fillFromNoise`: палитра провинции → zone.slot → microFacies → subBiome retint → boundary dither → materialVariant → dune → exposure. Легальность — `MaterialSemantics`. Блок-стадия и features не измеряются (нет реестра).

## 1. Сводка

| family | мир | surface | top | органика | кальцит | ваниль.песок | материалов | run медиана | мазня (1 бл) | мазня внутри зоны | role flip |
|---|---|---|---|---|---|---|---|---|---|---|---|
| FOREST | FOREST_system_0013_planet_01 | SOLID_FOREST | van.grass | 95.0% | 0.0% | 0.0% | 4 | 600 бл | 0.0% | 0.0% | 0.0% |
| BARREN | BARREN_system_0000_planet_01 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 4 | 159 бл | 0.5% | 0.5% | 0.0% |
| BARREN | BARREN_system_0001_planet_03 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 5 | 230 бл | 0.3% | 0.3% | 0.1% |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | us.astral_basalt | 0.0% | 0.0% | 0.0% | 7 | 95 бл | 0.7% | 0.7% | 0.9% |
| ROCKY | ROCKY_system_0004_planet_00 | SOLID_ROCKY | van.stone | 0.0% | 0.0% | 0.0% | 6 | 119 бл | 0.4% | 0.4% | 0.3% |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | van.clay | 0.0% | 0.0% | 0.8% | 6 | 18 бл | 0.6% | 0.6% | 0.0% |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | van.clay | 0.0% | 0.0% | 0.0% | 2 | 93 бл | 0.8% | 0.8% | 0.0% |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | us.astral_basalt | 0.0% | 0.0% | 0.0% | 4 | 2 бл | 4.3% | 4.3% | 0.3% |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | us.astral_basalt | 0.0% | 0.0% | 0.0% | 3 | 244 бл | 0.2% | 0.2% | 0.0% |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 4 | 600 бл | 0.1% | 0.1% | 0.1% |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 4 | 31 бл | 0.6% | 0.5% | 0.1% |
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | van.sand | 0.0% | 0.0% | 47.7% | 6 | 29 бл | 0.8% | 0.8% | 0.0% |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | van.sand | 0.0% | 0.0% | 67.1% | 6 | 69 бл | 0.3% | 0.3% | 0.1% |

Мазня = доля соседних колонок (шаг 1 блок) с РАЗНЫМ верхним материалом на трансектах 600 бл (4 шт. на мир). «Внутри зоны» = обе колонки дальше 16 бл от смены роли. Цель: <= 10.0%.

## 2. OCEANIC — вода и дно

| мир | колонок под водой | органика на дне | мин. глубина | P10 | медиана |
|---|---|---|---|---|---|
| OCEANIC_system_0001_planet_01 | 2156 | 0 | 15 | 32 | 49 |
| OCEANIC_system_0002_planet_00 | 2153 | 0 | 15 | 21 | 26 |

## 3. Материалы по мирам

### FOREST_system_0013_planet_01 (SOLID_FOREST)

Палитра: primary=van.grass variant=van.grass secondary=van.grass mountain=van.stone accent=van.grass deep=van.stone sediment=van.gravel | physical.surface=SOLID_FOREST props.surface=SOLID_FOREST || CRATER=[s:van.stone,a:us.impactite] MOUNTAIN=[s:van.basalt,a:van.grass] BASIN=[s:van.grass,a:van.grass] PLAINS=[s:van.grass,a:van.grass] 

| материал | доля | семейство |
|---|---|---|
| van.grass | 95.0% | ORGANIC |
| van.stone | 4.6% | ROCK |
| van.basalt | 0.3% | VOLCANIC_DARK |
| van.andesite | 0.1% | ROCK |
Провинция: run медиана 594 бл; пути {materialVariant=2262, zone.microFacies=10, zone.slot=32}


Run-длины (медиана 600 бл, P10 600, P90 600)

### BARREN_system_0000_planet_01 (SOLID_BARREN)

Палитра: primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.andesite accent=van.andesite deep=van.stone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || CRATER=[s:van.andesite,a:van.andesite] MOUNTAIN=[s:van.andesite,a:van.andesite] BASIN=[s:us.astral_basalt,a:van.andesite] PLAINS=[s:van.andesite,a:van.andesite] 

| материал | доля | семейство |
|---|---|---|
| van.andesite | 50.4% | ROCK |
| van.stone | 30.1% | ROCK |
| us.astral_basalt | 19.1% | VOLCANIC_DARK |
| van.gravel | 0.4% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1016, zone.microFacies=170, zone.slot=1053, zone.subBiomeRetint=65}


Run-длины (медиана 159 бл, P10 36, P90 269)

### BARREN_system_0001_planet_03 (SOLID_BARREN)

Палитра: primary=van.stone variant=van.andesite secondary=van.stone mountain=van.andesite accent=van.stone deep=van.sandstone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || GLACIAL=[s:van.stone,a:van.stone] CRYSTAL=[s:us.crystalstone,a:van.stone] CRATER=[s:van.andesite,a:van.stone] MOUNTAIN=[s:van.sandstone,a:van.stone] BASIN=[s:van.gravel,a:van.stone] PLAINS=[s:van.stone,a:van.stone] 

| материал | доля | семейство |
|---|---|---|
| van.andesite | 36.0% | ROCK |
| van.stone | 27.2% | ROCK |
| van.sandstone | 13.8% | SEDIMENTARY_ROCK |
| us.crystalstone | 12.2% | CRYSTALLINE |
| van.gravel | 10.8% | SEDIMENT |
Провинция: run медиана 313 бл; пути {landformExposure=146, zone.microFacies=304, zone.slot=1854}


Run-длины (медиана 230 бл, P10 39, P90 386)

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=van.stone sediment=us.salt_crust | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || GLACIAL=[s:van.stone,a:us.astral_basalt] CRYSTAL=[s:van.amethyst,a:us.astral_basalt] CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.sandstone,a:us.astral_basalt] BASIN=[s:van.andesite,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 26.6% | VOLCANIC_DARK |
| us.salt_crust | 21.6% | SEDIMENT |
| van.andesite | 19.9% | ROCK |
| van.sandstone | 13.9% | SEDIMENTARY_ROCK |
| van.amethyst | 13.3% | CRYSTALLINE |
| van.stone | 4.6% | ROCK |
| us.rustrock | 0.0% | MINERAL_ROCK |
Провинция: run медиана 406 бл; пути {boundaryDither=2, landformExposure=2, materialVariant=350, zone.microFacies=301, zone.slot=1504, zone.subBiomeRetint=145}


Run-длины (медиана 95 бл, P10 15, P90 252)

### ROCKY_system_0004_planet_00 (SOLID_ROCKY)

Палитра: primary=van.stone variant=us.astral_basalt secondary=van.stone mountain=van.stone accent=us.rustrock deep=us.rustrock sediment=van.stone | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || CRATER=[s:van.stone,a:us.rustrock] MOUNTAIN=[s:van.sandstone,a:us.rustrock] BASIN=[s:van.stone,a:us.rustrock] PLAINS=[s:van.stone,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 79.5% | ROCK |
| us.rustrock | 9.8% | MINERAL_ROCK |
| van.sandstone | 5.2% | SEDIMENTARY_ROCK |
| us.astral_basalt | 4.4% | VOLCANIC_DARK |
| van.andesite | 0.7% | ROCK |
| van.gravel | 0.3% | SEDIMENT |
Провинция: run медиана 254 бл; пути {landformExposure=225, materialVariant=1404, zone.microFacies=102, zone.slot=516, zone.subBiomeRetint=57}


Run-длины (медиана 119 бл, P10 2, P90 539)

### OCEANIC_system_0001_planet_01 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand deep=van.stone sediment=van.gravel | physical.surface=OCEANIC props.surface=OCEANIC || CRATER=[s:van.andesite,a:van.obsidian] MOUNTAIN=[s:van.andesite,a:van.sand] BASIN=[s:van.gravel,a:van.sand] PLAINS=[s:van.sand,a:van.sand] 

| материал | доля | семейство |
|---|---|---|
| van.clay | 60.0% | MARINE_DEPOSIT |
| van.mud | 37.2% | MARINE_DEPOSIT |
| van.sand | 0.8% | SAND |
| van.stone | 0.7% | ROCK |
| van.andesite | 0.7% | ROCK |
| van.gravel | 0.6% | SEDIMENT |
Провинция: run медиана 331 бл; пути {boundaryDither=7, landformExposure=1, materialVariant=2235, zone.microFacies=8, zone.slot=31, zone.subBiomeRetint=22}


Run-длины (медиана 18 бл, P10 2, P90 418)

### OCEANIC_system_0002_planet_00 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=us.impactite deep=van.stone sediment=van.clay | physical.surface=OCEANIC props.surface=OCEANIC || CANYON=[s:van.sand,a:us.impactite] CRATER=[s:van.calcite,a:us.impactite] MOUNTAIN=[s:us.astral_basalt,a:us.impactite] BASIN=[s:van.sand,a:us.impactite] PLAINS=[s:van.sand,a:us.impactite] 

| материал | доля | семейство |
|---|---|---|
| van.clay | 74.5% | MARINE_DEPOSIT |
| van.mud | 25.5% | MARINE_DEPOSIT |
Провинция: run медиана 393 бл; пути {materialVariant=2304}


Run-длины (медиана 93 бл, P10 11, P90 170)

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.cinderstone,a:us.rustrock] GEOTHERMAL=[s:van.tuff,a:us.rustrock] CANYON=[s:us.astral_basalt,a:us.astral_basalt] CRATER=[s:us.astral_basalt,a:us.impactite] MOUNTAIN=[s:van.blackstone,a:us.astral_basalt] BASIN=[s:us.astral_basalt,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 48.1% | VOLCANIC_DARK |
| van.tuff | 32.6% | VOLCANIC_ASH |
| us.cinderstone | 12.6% | VOLCANIC_ASH |
| van.blackstone | 6.8% | VOLCANIC_DARK |
Провинция: run медиана 398 бл; пути {boundaryDither=25, landformExposure=6, materialVariant=585, zone.microFacies=157, zone.slot=1530, zone.subBiomeRetint=1}


Run-длины (медиана 2 бл, P10 1, P90 38)

### VOLCANIC_system_0005_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.astral_basalt,a:us.astral_basalt] GEOTHERMAL=[s:us.cinderstone,a:us.rustrock] CANYON=[s:us.astral_basalt,a:us.astral_basalt] CRATER=[s:us.cinderstone,a:us.luminite_rock] MOUNTAIN=[s:us.astral_basalt,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 68.9% | VOLCANIC_DARK |
| us.cinderstone | 26.6% | VOLCANIC_ASH |
| van.tuff | 4.6% | VOLCANIC_ASH |
Провинция: run медиана 600 бл; пути {landformExposure=12, materialVariant=105, zone.microFacies=138, zone.slot=2049}


Run-длины (медиана 244 бл, P10 27, P90 600)

### ICE_system_0000_planet_03 (SOLID_ICE)

Палитра: primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=van.deepslate accent=us.prismstone deep=van.deepslate sediment=us.frost_soil | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:us.frost_soil,a:us.prismstone] CRYSTAL=[s:us.crystalstone,a:us.prismstone] CRATER=[s:van.deepslate,a:us.rustrock] MOUNTAIN=[s:van.deepslate,a:us.prismstone] BASIN=[s:us.frost_soil,a:us.prismstone] PLAINS=[s:us.frost_soil,a:us.prismstone] 

| материал | доля | семейство |
|---|---|---|
| us.frost_soil | 55.5% | FROZEN_SNOW |
| van.deepslate | 22.4% | DARK_ROCK |
| us.crystalstone | 18.1% | CRYSTALLINE |
| van.gravel | 4.0% | SEDIMENT |
Провинция: run медиана 352 бл; пути {materialVariant=92, zone.microFacies=210, zone.slot=2002}


Run-длины (медиана 600 бл, P10 199, P90 600)

### ICE_system_0000_planet_04 (SOLID_ICE)

Палитра: primary=us.froststone variant=us.frost_soil secondary=us.froststone mountain=us.froststone accent=us.froststone deep=us.froststone sediment=us.salt_crust | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:us.frost_soil,a:us.froststone] CRYSTAL=[s:us.crystalstone,a:us.froststone] CRATER=[s:us.froststone,a:us.froststone] MOUNTAIN=[s:us.froststone,a:us.froststone] BASIN=[s:us.froststone,a:us.froststone] PLAINS=[s:us.froststone,a:us.froststone] 

| материал | доля | семейство |
|---|---|---|
| us.frost_soil | 50.1% | FROZEN_SNOW |
| us.froststone | 48.6% | FROZEN_ROCK |
| us.crystalstone | 1.3% | CRYSTALLINE |
| us.salt_crust | 0.0% | SEDIMENT |
Провинция: run медиана 362 бл; пути {boundaryDither=2, landformExposure=4, materialVariant=2259, zone.microFacies=8, zone.slot=31}


Run-длины (медиана 31 бл, P10 1, P90 383)

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Палитра: primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.andesite accent=us.rustrock deep=van.andesite sediment=van.red_sand | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.impactite] BASIN=[s:us.red_dust,a:us.rustrock] PLAINS=[s:us.red_dust,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.sand | 47.7% | SAND |
| van.red_sand | 30.3% | RED_DUST |
| us.red_dust | 13.8% | RED_DUST |
| van.andesite | 8.0% | ROCK |
| us.impactite | 0.1% | DARK_ROCK |
| van.gravel | 0.1% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1842, zone.microFacies=55, zone.slot=334, zone.subBiomeRetint=73}


Run-длины (медиана 29 бл, P10 2, P90 317)

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Палитра: primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian deep=us.rustrock sediment=van.gravel | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.andesite,a:van.obsidian] BASIN=[s:van.sand,a:van.obsidian] PLAINS=[s:van.red_sand,a:van.obsidian] 

| материал | доля | семейство |
|---|---|---|
| van.sand | 67.1% | SAND |
| van.red_sand | 21.6% | RED_DUST |
| van.andesite | 6.5% | ROCK |
| us.red_dust | 3.4% | RED_DUST |
| van.stone | 0.8% | ROCK |
| van.gravel | 0.5% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1939, zone.microFacies=48, zone.slot=289, zone.subBiomeRetint=28}


Run-длины (медиана 69 бл, P10 7, P90 600)

