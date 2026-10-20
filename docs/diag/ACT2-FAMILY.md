# ACT-2 FAMILY AUDIT — число под каждым утверждением

Seed 19234, сетка 48x48 шаг 160 бл.; трансекты 600 бл. по 1 бл. (4 шт. на мир).

Колоночная цепочка воспроизведена как в `PlanetChunkGenerator.fillFromNoise`: палитра провинции → zone.slot → microFacies → subBiome retint → boundary dither → materialVariant → dune → exposure. Легальность — `MaterialSemantics`. Блок-стадия и features не измеряются (нет реестра).

## 1. Сводка

| family | мир | surface | top | органика | кальцит | ваниль.песок | материалов | run медиана |
|---|---|---|---|---|---|---|---|---|
| FOREST | FOREST_system_0013_planet_01 | SOLID_FOREST | van.grass | 94.6% | 0.0% | 0.0% | 3 | 600 бл |
| BARREN | BARREN_system_0000_planet_01 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 3 | 80 бл |
| BARREN | BARREN_system_0001_planet_03 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 5 | 230 бл |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | us.salt_crust | 0.0% | 0.0% | 0.0% | 7 | 95 бл |
| ROCKY | ROCKY_system_0004_planet_00 | SOLID_ROCKY | van.stone | 0.0% | 0.0% | 0.0% | 6 | 193 бл |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | van.mud | 0.0% | 0.0% | 0.0% | 6 | 62 бл |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | van.clay | 0.0% | 0.0% | 0.0% | 2 | 600 бл |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | van.tuff | 0.0% | 0.0% | 0.0% | 4 | 2 бл |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | us.astral_basalt | 0.0% | 0.0% | 0.0% | 3 | 244 бл |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 4 | 600 бл |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | us.froststone | 0.0% | 0.0% | 0.0% | 5 | 178 бл |
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | van.red_sand | 0.0% | 0.0% | 21.5% | 5 | 70 бл |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | van.red_sand | 0.0% | 0.0% | 38.6% | 6 | 49 бл |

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
| van.grass | 94.6% | ORGANIC |
| van.stone | 5.3% | ROCK |
| van.andesite | 0.0% | ROCK |
Провинция: run медиана 594 бл; пути {materialVariant=2295, zone.microFacies=1, zone.slot=8}


Run-длины (медиана 600 бл, P10 600, P90 600)

### BARREN_system_0000_planet_01 (SOLID_BARREN)

Палитра: primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.andesite accent=van.andesite deep=van.stone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || CRATER=[s:van.andesite,a:van.andesite] MOUNTAIN=[s:van.andesite,a:van.andesite] BASIN=[s:us.astral_basalt,a:van.andesite] PLAINS=[s:van.andesite,a:van.andesite] 

| материал | доля | семейство |
|---|---|---|
| van.andesite | 78.2% | ROCK |
| us.astral_basalt | 12.0% | VOLCANIC_DARK |
| van.stone | 9.8% | ROCK |
Провинция: run медиана 600 бл; пути {materialVariant=1501, zone.microFacies=89, zone.slot=673, zone.subBiomeRetint=41}


Run-длины (медиана 80 бл, P10 2, P90 600)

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
| us.salt_crust | 26.5% | SEDIMENT |
| us.astral_basalt | 25.0% | VOLCANIC_DARK |
| van.andesite | 18.3% | ROCK |
| van.sandstone | 13.4% | SEDIMENTARY_ROCK |
| van.amethyst | 12.4% | CRYSTALLINE |
| van.stone | 4.4% | ROCK |
| us.rustrock | 0.0% | MINERAL_ROCK |
Провинция: run медиана 406 бл; пути {boundaryDither=2, landformExposure=2, materialVariant=482, zone.microFacies=280, zone.slot=1411, zone.subBiomeRetint=127}


Run-длины (медиана 95 бл, P10 15, P90 252)

### ROCKY_system_0004_planet_00 (SOLID_ROCKY)

Палитра: primary=van.stone variant=us.astral_basalt secondary=van.stone mountain=van.stone accent=us.rustrock deep=us.rustrock sediment=van.stone | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || CRATER=[s:van.stone,a:us.rustrock] MOUNTAIN=[s:van.sandstone,a:us.rustrock] BASIN=[s:van.stone,a:us.rustrock] PLAINS=[s:van.stone,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 87.6% | ROCK |
| us.rustrock | 9.8% | MINERAL_ROCK |
| us.astral_basalt | 1.2% | VOLCANIC_DARK |
| van.sandstone | 1.0% | SEDIMENTARY_ROCK |
| van.gravel | 0.3% | SEDIMENT |
| van.andesite | 0.1% | ROCK |
Провинция: run медиана 254 бл; пути {landformExposure=225, materialVariant=1885, zone.microFacies=28, zone.slot=144, zone.subBiomeRetint=22}


Run-длины (медиана 193 бл, P10 47, P90 539)

### OCEANIC_system_0001_planet_01 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand deep=van.stone sediment=van.gravel | physical.surface=OCEANIC props.surface=OCEANIC || CRATER=[s:van.andesite,a:van.obsidian] MOUNTAIN=[s:van.andesite,a:van.sand] BASIN=[s:van.gravel,a:van.sand] PLAINS=[s:van.sand,a:van.sand] 

| материал | доля | семейство |
|---|---|---|
| van.mud | 81.3% | MARINE_DEPOSIT |
| van.clay | 17.9% | MARINE_DEPOSIT |
| van.stone | 0.7% | ROCK |
| van.andesite | 0.0% | ROCK |
| van.gravel | 0.0% | SEDIMENT |
| van.sand | 0.0% | SAND |
Провинция: run медиана 331 бл; пути {landformExposure=1, materialVariant=2297, zone.slot=3, zone.subBiomeRetint=3}


Run-длины (медиана 62 бл, P10 27, P90 410)

### OCEANIC_system_0002_planet_00 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=us.impactite deep=van.stone sediment=van.clay | physical.surface=OCEANIC props.surface=OCEANIC || CANYON=[s:van.sand,a:us.impactite] CRATER=[s:van.calcite,a:us.impactite] MOUNTAIN=[s:us.astral_basalt,a:us.impactite] BASIN=[s:van.sand,a:us.impactite] PLAINS=[s:van.sand,a:us.impactite] 

| материал | доля | семейство |
|---|---|---|
| van.clay | 98.3% | MARINE_DEPOSIT |
| van.mud | 1.7% | MARINE_DEPOSIT |
Провинция: run медиана 393 бл; пути {materialVariant=2304}


Run-длины (медиана 600 бл, P10 600, P90 600)

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.cinderstone,a:us.rustrock] GEOTHERMAL=[s:van.tuff,a:us.rustrock] CANYON=[s:us.astral_basalt,a:us.astral_basalt] CRATER=[s:us.astral_basalt,a:us.impactite] MOUNTAIN=[s:van.blackstone,a:us.astral_basalt] BASIN=[s:us.astral_basalt,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| van.tuff | 54.2% | VOLCANIC_ASH |
| us.astral_basalt | 36.4% | VOLCANIC_DARK |
| van.blackstone | 5.8% | VOLCANIC_DARK |
| us.cinderstone | 3.6% | VOLCANIC_ASH |
Провинция: run медиана 398 бл; пути {boundaryDither=15, landformExposure=6, materialVariant=1188, zone.microFacies=63, zone.slot=1032}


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
| us.froststone | 88.7% | FROZEN_ROCK |
| us.frost_soil | 9.9% | FROZEN_SNOW |
| us.crystalstone | 1.3% | CRYSTALLINE |
| us.salt_crust | 0.0% | SEDIMENT |
| van.packed_ice | 0.0% | FROZEN_ICE |
Провинция: run медиана 362 бл; пути {boundaryDither=2, landformExposure=4, materialVariant=2260, zone.microFacies=8, zone.slot=30}


Run-длины (медиана 178 бл, P10 1, P90 600)

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Палитра: primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.andesite accent=us.rustrock deep=van.andesite sediment=van.red_sand | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.impactite] BASIN=[s:us.red_dust,a:us.rustrock] PLAINS=[s:us.red_dust,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.red_sand | 51.4% | RED_DUST |
| us.red_dust | 23.0% | RED_DUST |
| van.sand | 21.5% | SAND |
| van.andesite | 4.0% | ROCK |
| van.gravel | 0.0% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=2072, zone.microFacies=26, zone.slot=193, zone.subBiomeRetint=13}


Run-длины (медиана 70 бл, P10 7, P90 263)

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Палитра: primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian deep=us.rustrock sediment=van.gravel | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.andesite,a:van.obsidian] BASIN=[s:van.sand,a:van.obsidian] PLAINS=[s:van.red_sand,a:van.obsidian] 

| материал | доля | семейство |
|---|---|---|
| van.red_sand | 57.4% | RED_DUST |
| van.sand | 38.6% | SAND |
| van.andesite | 1.7% | ROCK |
| us.red_dust | 1.6% | RED_DUST |
| van.stone | 0.5% | ROCK |
| van.gravel | 0.2% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=2201, zone.microFacies=15, zone.slot=78, zone.subBiomeRetint=10}


Run-длины (медиана 49 бл, P10 5, P90 183)

