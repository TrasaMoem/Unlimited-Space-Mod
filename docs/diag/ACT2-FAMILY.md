# ACT-2 FAMILY AUDIT — число под каждым утверждением

Seed 19234, сетка 48x48 шаг 160 бл.; трансекты 600 бл. по 1 бл. (4 шт. на мир).

Колоночная цепочка воспроизведена как в `PlanetChunkGenerator.fillFromNoise`: палитра провинции → zone.slot → microFacies → subBiome retint → boundary dither → materialVariant → dune → exposure. Легальность — `MaterialSemantics`. Блок-стадия и features не измеряются (нет реестра).

## 1. Сводка

| family | мир | surface | top | органика | кальцит | ваниль.песок | материалов | зон/км² | run медиана | мазня (1 бл) | мазня внутри зоны | худшее окно 64 бл | P90 окна | role flip |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| FOREST | FOREST_system_0013_planet_01 | SOLID_FOREST | van.mud | 46.3% | 0.0% | 0.0% | 7 | 9 | 78 бл | 0.5% | 0.5% | 3.1% | 1.6% | 0.0% |
| BARREN | BARREN_system_0000_planet_01 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 4 | 13 | 159 бл | 0.5% | 0.5% | 3.1% | 1.6% | 0.0% |
| BARREN | BARREN_system_0001_planet_03 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 5 | 11 | 230 бл | 0.3% | 0.3% | 3.1% | 1.6% | 0.1% |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | us.astral_basalt | 0.0% | 0.0% | 0.0% | 7 | 11 | 95 бл | 0.6% | 0.7% | 3.1% | 1.6% | 0.9% |
| ROCKY | ROCKY_system_0002_planet_01 | SOLID_ROCKY | van.stone | 0.0% | 0.0% | 0.0% | 8 | 8 | 222 бл | 0.2% | 0.2% | 4.7% | 0.0% | 0.2% |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | van.clay | 0.0% | 0.0% | 0.8% | 6 | 6 | 187 бл | 0.2% | 0.2% | 4.7% | 0.0% | 0.0% |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | van.clay | 0.0% | 0.0% | 0.0% | 2 | 10 | 93 бл | 0.8% | 0.8% | 4.7% | 3.1% | 0.0% |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | us.astral_basalt | 0.0% | 0.0% | 0.0% | 4 | 5 | 31 бл | 1.3% | 1.3% | 7.8% | 3.1% | 0.3% |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | us.astral_basalt | 0.0% | 0.0% | 0.0% | 3 | 6 | 244 бл | 0.2% | 0.2% | 3.1% | 0.0% | 0.0% |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 3 | 6 | 600 бл | 0.1% | 0.1% | 1.6% | 0.0% | 0.1% |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 3 | 11 | 31 бл | 0.5% | 0.4% | 4.7% | 1.6% | 0.1% |
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | van.sand | 0.0% | 0.0% | 47.7% | 6 | 22 | 80 бл | 0.5% | 0.5% | 4.7% | 1.6% | 0.0% |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | van.sand | 0.0% | 0.0% | 67.3% | 6 | 12 | 258 бл | 0.2% | 0.2% | 3.1% | 1.6% | 0.1% |

Мазня = доля соседних колонок (шаг 1 блок) с РАЗНЫМ верхним материалом на трансектах 600 бл (4 шт. на мир). «Внутри зоны» = обе колонки дальше 16 бл от смены роли. «Худшее окно 64 бл» = максимум по окнам 64 бл (шаг 32) — именно это видит игрок, стоя в пятне. Приёмка B1: худшее окно <= 10.0%.

«Зон/км²» = число СВЯЗНЫХ пятен одного верхнего материала на площади 1000x1000 бл (сетка 16 бл, пятно >= 6 клеток). Приёмка B3: 3-12 зон на 1000x1000.

## 2. OCEANIC — вода и дно

| мир | колонок под водой | органика на дне | мин. глубина | P10 | медиана |
|---|---|---|---|---|---|
| OCEANIC_system_0001_planet_01 | 2156 | 0 | 2 | 19 | 36 |
| OCEANIC_system_0002_planet_00 | 2153 | 0 | 2 | 8 | 13 |

## 3. Материалы по мирам

### FOREST_system_0013_planet_01 (SOLID_FOREST)

Палитра: primary=van.grass variant=van.grass secondary=van.grass mountain=van.stone accent=van.grass deep=van.stone sediment=van.gravel | physical.surface=SOLID_FOREST props.surface=SOLID_FOREST || CANYON=[s:van.grass,a:van.grass] CRATER=[s:van.stone,a:us.impactite] MOUNTAIN=[s:van.basalt,a:van.grass] BASIN=[s:van.grass,a:van.grass] PLAINS=[s:van.grass,a:van.grass] 

| материал | доля | семейство |
|---|---|---|
| van.mud | 44.7% | MARINE_DEPOSIT |
| van.grass | 42.8% | ORGANIC |
| van.clay | 6.8% | MARINE_DEPOSIT |
| van.dirt | 3.5% | ORGANIC |
| van.stone | 1.9% | ROCK |
| van.basalt | 0.3% | VOLCANIC_DARK |
| van.andesite | 0.0% | ROCK |
Провинция: run медиана 594 бл; пути {boundaryDither=9, materialVariant=2281, zone.microFacies=5, zone.slot=9}


Run-длины (медиана 78 бл, P10 17, P90 543)

Худшее окно: `z=-900 x0=-236 share=3.1% seq=van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant`

### BARREN_system_0000_planet_01 (SOLID_BARREN)

Палитра: primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.andesite accent=van.andesite deep=van.stone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || CRATER=[s:van.andesite,a:van.andesite] MOUNTAIN=[s:van.andesite,a:van.andesite] BASIN=[s:us.astral_basalt,a:van.andesite] PLAINS=[s:van.andesite,a:van.andesite] 

| материал | доля | семейство |
|---|---|---|
| van.andesite | 50.5% | ROCK |
| van.stone | 30.1% | ROCK |
| us.astral_basalt | 19.1% | VOLCANIC_DARK |
| van.gravel | 0.2% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1015, zone.microFacies=170, zone.slot=1054, zone.subBiomeRetint=65}


Run-длины (медиана 159 бл, P10 36, P90 269)

Худшее окно: `z=-900 x0=-12 share=3.1% seq=van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint,van.andesite/PRIMARY_SURFACE@zone.subBiomeRetint`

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

Худшее окно: `z=900 x0=20 share=3.1% seq=van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.sandstone/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot`

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=van.stone sediment=van.gravel | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || GLACIAL=[s:van.stone,a:us.astral_basalt] CRYSTAL=[s:van.amethyst,a:us.astral_basalt] CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.sandstone,a:us.astral_basalt] BASIN=[s:van.andesite,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 39.7% | VOLCANIC_DARK |
| van.andesite | 22.2% | ROCK |
| van.sandstone | 16.4% | SEDIMENTARY_ROCK |
| van.amethyst | 16.0% | CRYSTALLINE |
| van.stone | 5.3% | ROCK |
| us.salt_crust | 0.3% | SEDIMENT |
| us.rustrock | 0.0% | MINERAL_ROCK |
Провинция: run медиана 406 бл; пути {landformExposure=2, zone.microFacies=335, zone.slot=1959, zone.subBiomeRetint=8}


Run-длины (медиана 95 бл, P10 17, P90 252)

Худшее окно: `z=-900 x0=-140 share=3.1% seq=van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@landformExposure,van.stone/MOUNTAIN@landformExposure,van.stone/MOUNTAIN@landformExposure,van.stone/MOUNTAIN@landformExposure,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.stone/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,van.amethyst/MOUNTAIN@zone.slot,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies,us.astral_basalt/MOUNTAIN@zone.microFacies`

### ROCKY_system_0002_planet_01 (SOLID_ROCKY)

Палитра: primary=van.stone variant=van.stone secondary=van.stone mountain=van.sandstone accent=us.rustrock deep=van.andesite sediment=van.gravel | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || VOLCANIC=[s:van.basalt,a:us.prismstone] GEOTHERMAL=[s:van.basalt,a:us.prismstone] GLACIAL=[s:van.stone,a:us.rustrock] CRYSTAL=[s:van.amethyst,a:van.amethyst] CRATER=[s:us.impactite,a:us.rustrock] MOUNTAIN=[s:van.stone,a:us.rustrock] BASIN=[s:van.stone,a:us.rustrock] PLAINS=[s:van.stone,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 58.0% | ROCK |
| van.basalt | 13.8% | VOLCANIC_DARK |
| us.impactite | 10.4% | DARK_ROCK |
| van.sandstone | 8.6% | SEDIMENTARY_ROCK |
| van.gravel | 4.3% | SEDIMENT |
| van.amethyst | 3.9% | CRYSTALLINE |
| us.crystalstone | 0.6% | CRYSTALLINE |
| van.andesite | 0.4% | ROCK |
Провинция: run медиана 556 бл; пути {boundaryDither=24, materialVariant=965, zone.microFacies=167, zone.slot=977, zone.subBiomeRetint=171}


Run-длины (медиана 222 бл, P10 37, P90 600)

Худшее окно: `z=-300 x0=20 share=4.7% seq=us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant`

### OCEANIC_system_0001_planet_01 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand deep=van.stone sediment=van.gravel | physical.surface=OCEANIC props.surface=OCEANIC || CRATER=[s:van.andesite,a:van.obsidian] MOUNTAIN=[s:van.andesite,a:van.sand] BASIN=[s:van.gravel,a:van.sand] PLAINS=[s:van.sand,a:van.sand] 

| материал | доля | семейство |
|---|---|---|
| van.clay | 60.2% | MARINE_DEPOSIT |
| van.mud | 37.1% | MARINE_DEPOSIT |
| van.sand | 0.8% | SAND |
| van.stone | 0.8% | ROCK |
| van.andesite | 0.6% | ROCK |
| van.gravel | 0.6% | SEDIMENT |
Провинция: run медиана 331 бл; пути {boundaryDither=5, landformExposure=1, materialVariant=2240, zone.microFacies=8, zone.slot=30, zone.subBiomeRetint=20}


Run-длины (медиана 187 бл, P10 1, P90 600)

Худшее окно: `z=300 x0=52 share=4.7% seq=van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant`

### OCEANIC_system_0002_planet_00 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=us.impactite deep=van.stone sediment=van.clay | physical.surface=OCEANIC props.surface=OCEANIC || CANYON=[s:van.sand,a:us.impactite] CRATER=[s:van.stone,a:us.impactite] MOUNTAIN=[s:us.astral_basalt,a:us.impactite] BASIN=[s:van.sand,a:us.impactite] PLAINS=[s:van.sand,a:us.impactite] 

| материал | доля | семейство |
|---|---|---|
| van.clay | 74.5% | MARINE_DEPOSIT |
| van.mud | 25.5% | MARINE_DEPOSIT |
Провинция: run медиана 393 бл; пути {materialVariant=2304}


Run-длины (медиана 93 бл, P10 11, P90 170)

Худшее окно: `z=-300 x0=-44 share=4.7% seq=van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.clay/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant,van.mud/SOIL@materialVariant`

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.cinderstone,a:us.rustrock] GEOTHERMAL=[s:van.tuff,a:us.rustrock] CANYON=[s:us.astral_basalt,a:us.astral_basalt] CRATER=[s:us.astral_basalt,a:us.impactite] MOUNTAIN=[s:van.blackstone,a:us.astral_basalt] BASIN=[s:us.astral_basalt,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 48.2% | VOLCANIC_DARK |
| van.tuff | 32.7% | VOLCANIC_ASH |
| us.cinderstone | 12.5% | VOLCANIC_ASH |
| van.blackstone | 6.6% | VOLCANIC_DARK |
Провинция: run медиана 398 бл; пути {boundaryDither=29, landformExposure=6, materialVariant=585, zone.microFacies=158, zone.slot=1525, zone.subBiomeRetint=1}


Run-длины (медиана 31 бл, P10 2, P90 179)

Худшее окно: `z=900 x0=84 share=7.8% seq=us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,van.tuff/GEOTHERMAL@boundaryDither,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,van.tuff/GEOTHERMAL@materialVariant,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot,us.astral_basalt/PRIMARY_SURFACE@zone.slot`

### VOLCANIC_system_0005_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.astral_basalt,a:us.astral_basalt] GEOTHERMAL=[s:us.cinderstone,a:us.rustrock] CANYON=[s:us.astral_basalt,a:us.astral_basalt] CRATER=[s:us.cinderstone,a:us.luminite_rock] MOUNTAIN=[s:us.astral_basalt,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| us.astral_basalt | 68.9% | VOLCANIC_DARK |
| us.cinderstone | 26.6% | VOLCANIC_ASH |
| van.tuff | 4.6% | VOLCANIC_ASH |
Провинция: run медиана 600 бл; пути {landformExposure=12, materialVariant=105, zone.microFacies=138, zone.slot=2049}


Run-длины (медиана 244 бл, P10 27, P90 600)

Худшее окно: `z=-900 x0=-300 share=3.1% seq=us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies,us.astral_basalt/GEOTHERMAL@zone.microFacies`

### ICE_system_0000_planet_03 (SOLID_ICE)

Палитра: primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=van.deepslate accent=us.prismstone deep=van.deepslate sediment=us.frost_soil | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:us.frost_soil,a:us.prismstone] CRYSTAL=[s:us.crystalstone,a:us.prismstone] CRATER=[s:van.deepslate,a:us.rustrock] MOUNTAIN=[s:van.deepslate,a:us.prismstone] BASIN=[s:us.frost_soil,a:us.prismstone] PLAINS=[s:us.frost_soil,a:us.prismstone] 

| материал | доля | семейство |
|---|---|---|
| us.frost_soil | 58.1% | FROZEN_SNOW |
| van.deepslate | 23.1% | DARK_ROCK |
| us.crystalstone | 18.8% | CRYSTALLINE |
Провинция: run медиана 352 бл; пути {zone.microFacies=223, zone.slot=2081}


Run-длины (медиана 600 бл, P10 199, P90 600)

Худшее окно: `z=-300 x0=-300 share=1.6% seq=van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,van.deepslate/PRIMARY_SURFACE@zone.slot,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/PRIMARY_SURFACE@zone.microFacies,us.frost_soil/MOUNTAIN@zone.microFacies,us.frost_soil/MOUNTAIN@zone.microFacies,us.frost_soil/MOUNTAIN@zone.microFacies,us.frost_soil/MOUNTAIN@zone.microFacies,us.frost_soil/MOUNTAIN@zone.microFacies`

### ICE_system_0000_planet_04 (SOLID_ICE)

Палитра: primary=us.froststone variant=us.frost_soil secondary=us.froststone mountain=us.froststone accent=us.froststone deep=us.froststone sediment=van.gravel | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:us.frost_soil,a:us.froststone] CRYSTAL=[s:us.crystalstone,a:us.froststone] CRATER=[s:us.froststone,a:us.froststone] MOUNTAIN=[s:us.froststone,a:us.froststone] BASIN=[s:us.froststone,a:us.froststone] PLAINS=[s:us.froststone,a:us.froststone] 

| материал | доля | семейство |
|---|---|---|
| us.frost_soil | 50.1% | FROZEN_SNOW |
| us.froststone | 48.6% | FROZEN_ROCK |
| us.crystalstone | 1.3% | CRYSTALLINE |
Провинция: run медиана 362 бл; пути {boundaryDither=1, landformExposure=4, materialVariant=2259, zone.microFacies=8, zone.slot=32}


Run-длины (медиана 31 бл, P10 3, P90 383)

Худшее окно: `z=-300 x0=-300 share=4.7% seq=us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.froststone/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant,us.frost_soil/PRIMARY_SURFACE@materialVariant`

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Палитра: primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.andesite accent=us.rustrock deep=van.andesite sediment=van.red_sand | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.impactite] BASIN=[s:us.red_dust,a:us.rustrock] PLAINS=[s:us.red_dust,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.sand | 47.7% | SAND |
| van.red_sand | 30.4% | RED_DUST |
| us.red_dust | 13.7% | RED_DUST |
| van.andesite | 8.1% | ROCK |
| us.impactite | 0.1% | DARK_ROCK |
| van.gravel | 0.1% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1844, zone.microFacies=55, zone.slot=332, zone.subBiomeRetint=73}


Run-длины (медиана 80 бл, P10 24, P90 488)

Худшее окно: `z=-900 x0=-108 share=4.7% seq=van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant`

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Палитра: primary=van.red_sand variant=van.sand secondary=van.red_sand mountain=van.stone accent=van.obsidian deep=us.rustrock sediment=van.gravel | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.andesite,a:van.obsidian] BASIN=[s:van.sand,a:van.obsidian] PLAINS=[s:van.red_sand,a:van.obsidian] 

| материал | доля | семейство |
|---|---|---|
| van.sand | 67.3% | SAND |
| van.red_sand | 21.6% | RED_DUST |
| van.andesite | 6.4% | ROCK |
| us.red_dust | 3.4% | RED_DUST |
| van.stone | 0.8% | ROCK |
| van.gravel | 0.5% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1945, zone.microFacies=47, zone.slot=284, zone.subBiomeRetint=28}


Run-длины (медиана 258 бл, P10 51, P90 600)

Худшее окно: `z=-900 x0=-12 share=3.1% seq=van.sand/PRIMARY_SURFACE@materialVariant,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@zone.slot,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant,van.sand/PRIMARY_SURFACE@materialVariant`

