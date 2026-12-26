# ACT-2 FAMILY AUDIT — число под каждым утверждением

Seed 19234, сетка 48x48 шаг 160 бл.; трансекты 600 бл. по 1 бл. (4 шт. на мир).

Колоночная цепочка воспроизведена как в `PlanetChunkGenerator.fillFromNoise`: палитра провинции → zone.slot → microFacies → subBiome retint → boundary dither → materialVariant → dune → exposure. Легальность — `MaterialSemantics`. Блок-стадия и features не измеряются (нет реестра).

## 1. Сводка

| family | мир | surface | top | органика | кальцит | ваниль.песок | материалов | зон/км² | run медиана | мазня (1 бл) | мазня внутри зоны | худшее окно 64 бл | P90 окна | role flip |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| FOREST | FOREST_system_0013_planet_01 | SOLID_FOREST | van.grass | 100.0% | 0.0% | 0.0% | 3 | 7 | 294 бл | 0.1% | 0.1% | 3.1% | 0.0% | 0.0% |
| BARREN | BARREN_system_0000_planet_01 | SOLID_BARREN | van.andesite | 0.0% | 0.0% | 0.0% | 5 | 17 | 87 бл | 0.5% | 0.5% | 3.1% | 1.6% | 0.0% |
| BARREN | BARREN_system_0001_planet_03 | SOLID_BARREN | van.stone | 0.0% | 0.0% | 0.0% | 5 | 10 | 272 бл | 0.3% | 0.1% | 3.1% | 1.6% | 0.2% |
| ROCKY | ROCKY_system_0000_planet_02 | SOLID_ROCKY | van.stone | 0.0% | 0.0% | 0.0% | 8 | 23 | 9 бл | 1.5% | 0.6% | 28.1% | 4.7% | 0.9% |
| ROCKY | ROCKY_system_0002_planet_01 | SOLID_ROCKY | van.stone | 0.0% | 0.0% | 0.0% | 8 | 20 | 39 бл | 0.9% | 0.8% | 4.7% | 3.1% | 0.2% |
| OCEANIC | OCEANIC_system_0001_planet_01 | OCEANIC | van.gravel | 0.0% | 0.0% | 48.7% | 6 | 8 | 265 бл | 0.2% | 0.2% | 3.1% | 1.6% | 0.0% |
| OCEANIC | OCEANIC_system_0002_planet_00 | OCEANIC | van.sand | 0.0% | 0.0% | 57.5% | 3 | 9 | 66 бл | 0.5% | 0.5% | 6.3% | 1.6% | 0.0% |
| VOLCANIC | VOLCANIC_system_0000_planet_00 | SOLID_VOLCANIC | van.basalt | 0.0% | 0.0% | 0.0% | 6 | 12 | 94 бл | 0.7% | 0.5% | 6.3% | 1.6% | 0.3% |
| VOLCANIC | VOLCANIC_system_0005_planet_00 | SOLID_VOLCANIC | us.cinderstone | 0.0% | 0.0% | 0.0% | 6 | 17 | 27 бл | 1.0% | 1.0% | 6.3% | 3.1% | 0.0% |
| ICE | ICE_system_0000_planet_03 | SOLID_ICE | us.frost_soil | 0.0% | 0.0% | 0.0% | 10 | 21 | 97 бл | 0.4% | 0.2% | 3.1% | 1.6% | 0.2% |
| ICE | ICE_system_0000_planet_04 | SOLID_ICE | van.packed_ice | 0.0% | 0.0% | 0.0% | 9 | 15 | 36 бл | 0.6% | 0.6% | 7.8% | 1.6% | 0.0% |
| DESERT | DESERT_system_0001_planet_00 | SOLID_DESERT | van.red_sand | 0.0% | 0.0% | 0.0% | 4 | 6 | 67 бл | 0.3% | 0.3% | 6.3% | 0.0% | 0.0% |
| DESERT | DESERT_system_0005_planet_01 | SOLID_DESERT | van.red_sand | 0.0% | 0.0% | 0.5% | 6 | 5 | 39 бл | 0.4% | 0.4% | 6.3% | 1.6% | 0.3% |

Мазня = доля соседних колонок (шаг 1 блок) с РАЗНЫМ верхним материалом на трансектах 600 бл (4 шт. на мир). «Внутри зоны» = обе колонки дальше 16 бл от смены роли. «Худшее окно 64 бл» = максимум по окнам 64 бл (шаг 32) — именно это видит игрок, стоя в пятне. Приёмка B1: худшее окно <= 10.0%.

«Зон/км²» = число СВЯЗНЫХ пятен одного верхнего материала на площади 1000x1000 бл (сетка 16 бл, пятно >= 6 клеток). Приёмка B3: 3-12 зон на 1000x1000.

## 2. OCEANIC — вода и дно

| мир | колонок под водой | органика на дне | мин. глубина | P10 | медиана |
|---|---|---|---|---|---|
| OCEANIC_system_0001_planet_01 | 2246 | 0 | 2 | 17 | 28 |
| OCEANIC_system_0002_planet_00 | 2151 | 0 | 2 | 11 | 19 |

## 3. Материалы по мирам

### FOREST_system_0013_planet_01 (SOLID_FOREST)

Палитра: primary=van.grass variant=van.grass secondary=van.grass mountain=van.deepslate accent=van.grass deep=van.deepslate sediment=van.grass | physical.surface=SOLID_FOREST props.surface=SOLID_FOREST || CANYON=[s:van.grass,a:van.grass] CRATER=[s:van.deepslate,a:us.impactite] MOUNTAIN=[s:van.basalt,a:van.grass] BASIN=[s:van.grass,a:van.grass] PLAINS=[s:van.grass,a:van.grass] 

| материал | доля | семейство |
|---|---|---|
| van.grass | 83.1% | ORGANIC |
| van.podzol | 16.7% | ORGANIC |
| van.dirt | 0.2% | ORGANIC |
Провинция: run медиана 594 бл; пути {materialVariant=2302, zone.microFacies=1, zone.slot=1}


Run-длины (медиана 294 бл, P10 50, P90 600)

Худшее окно: `z=-900 x0=-44 share=3.1% seq=van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.podzol/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant,van.grass/SOIL@materialVariant`

### BARREN_system_0000_planet_01 (SOLID_BARREN)

Палитра: primary=van.andesite variant=us.astral_basalt secondary=us.astral_basalt mountain=van.sandstone accent=van.andesite deep=van.stone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || CRATER=[s:van.andesite,a:van.andesite] MOUNTAIN=[s:van.andesite,a:van.andesite] BASIN=[s:us.astral_basalt,a:van.andesite] PLAINS=[s:van.andesite,a:van.andesite] 

| материал | доля | семейство |
|---|---|---|
| van.andesite | 47.9% | ROCK |
| van.stone | 30.1% | ROCK |
| us.astral_basalt | 19.1% | VOLCANIC_DARK |
| van.sandstone | 2.8% | SEDIMENTARY_ROCK |
| van.gravel | 0.1% | SEDIMENT |
Провинция: run медиана 600 бл; пути {materialVariant=1015, zone.microFacies=170, zone.slot=1052, zone.subBiomeRetint=67}


Run-длины (медиана 87 бл, P10 36, P90 268)

Худшее окно: `z=-900 x0=-12 share=3.1% seq=van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint,van.sandstone/PRIMARY_SURFACE@zone.subBiomeRetint`

### BARREN_system_0001_planet_03 (SOLID_BARREN)

Палитра: primary=van.stone variant=van.andesite secondary=van.stone mountain=van.andesite accent=van.stone deep=van.sandstone sediment=van.gravel | physical.surface=SOLID_BARREN props.surface=SOLID_BARREN || GLACIAL=[s:van.stone,a:van.stone] CRYSTAL=[s:us.crystalstone,a:us.impactite] CRATER=[s:van.andesite,a:van.stone] MOUNTAIN=[s:van.sandstone,a:van.stone] BASIN=[s:van.gravel,a:van.stone] PLAINS=[s:van.stone,a:van.stone] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 76.3% | ROCK |
| us.crystalstone | 8.6% | CRYSTALLINE |
| van.andesite | 7.6% | ROCK |
| van.sandstone | 7.1% | SEDIMENTARY_ROCK |
| van.gravel | 0.3% | SEDIMENT |
Провинция: run медиана 313 бл; пути {boundaryDither=34, landformExposure=146, materialVariant=1735, zone.microFacies=79, zone.slot=310}


Run-длины (медиана 272 бл, P10 24, P90 392)

Худшее окно: `z=-900 x0=-12 share=3.1% seq=van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,us.crystalstone/PRIMARY_SURFACE@zone.slot,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@boundaryDither,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant`

### ROCKY_system_0000_planet_02 (SOLID_ROCKY)

Палитра: primary=us.astral_basalt variant=us.astral_basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.astral_basalt deep=us.crystalstone sediment=van.gravel | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || GLACIAL=[s:van.stone,a:us.astral_basalt] CRYSTAL=[s:van.amethyst,a:van.amethyst] CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.terracotta,a:us.astral_basalt] BASIN=[s:van.andesite,a:us.astral_basalt] PLAINS=[s:us.astral_basalt,a:us.astral_basalt] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 43.2% | ROCK |
| van.deepslate | 25.7% | DARK_ROCK |
| us.astral_basalt | 18.4% | VOLCANIC_DARK |
| van.andesite | 5.3% | ROCK |
| us.crystalstone | 3.5% | CRYSTALLINE |
| van.amethyst | 3.3% | CRYSTALLINE |
| van.terracotta | 0.6% | SEDIMENTARY_ROCK |
| us.prismstone | 0.2% | CRYSTALLINE |
Провинция: run медиана 406 бл; пути {boundaryDither=4, landformExposure=2, materialVariant=2125, zone.microFacies=18, zone.slot=152, zone.subBiomeRetint=3}


Run-длины (медиана 9 бл, P10 1, P90 171)

Худшее окно: `z=-900 x0=180 share=28.1% seq=van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant`

### ROCKY_system_0002_planet_01 (SOLID_ROCKY)

Палитра: primary=van.andesite variant=van.andesite secondary=van.andesite mountain=van.terracotta accent=us.rustrock deep=van.andesite sediment=van.gravel | physical.surface=SOLID_ROCKY props.surface=SOLID_ROCKY || VOLCANIC=[s:van.basalt,a:us.rustrock] GEOTHERMAL=[s:van.basalt,a:us.rustrock] GLACIAL=[s:van.stone,a:us.rustrock] CRYSTAL=[s:van.amethyst,a:us.rustrock] CRATER=[s:us.impactite,a:us.rustrock] MOUNTAIN=[s:van.basalt,a:us.rustrock] BASIN=[s:van.andesite,a:us.rustrock] PLAINS=[s:van.andesite,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.stone | 26.6% | ROCK |
| van.andesite | 22.0% | ROCK |
| van.basalt | 20.0% | VOLCANIC_DARK |
| us.impactite | 14.3% | DARK_ROCK |
| van.terracotta | 6.7% | SEDIMENTARY_ROCK |
| van.gravel | 5.0% | SEDIMENT |
| van.amethyst | 4.8% | CRYSTALLINE |
| us.crystalstone | 0.6% | CRYSTALLINE |
Провинция: run медиана 556 бл; пути {boundaryDither=35, materialVariant=672, zone.microFacies=246, zone.slot=1141, zone.subBiomeRetint=210}


Run-длины (медиана 39 бл, P10 2, P90 234)

Худшее окно: `z=-900 x0=-300 share=4.7% seq=van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.andesite/PRIMARY_SURFACE@zone.microFacies,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,van.basalt/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,us.impactite/PRIMARY_SURFACE@zone.slot,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant,van.stone/PRIMARY_SURFACE@materialVariant`

### OCEANIC_system_0001_planet_01 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=van.sand deep=van.stone sediment=van.gravel | physical.surface=OCEANIC props.surface=OCEANIC || CRATER=[s:van.andesite,a:van.obsidian] MOUNTAIN=[s:van.andesite,a:van.sand] BASIN=[s:van.gravel,a:van.sand] PLAINS=[s:van.sand,a:van.sand] 

| материал | доля | семейство |
|---|---|---|
| van.gravel | 50.2% | SEDIMENT |
| van.sand | 48.7% | SAND |
| van.clay | 0.7% | MARINE_DEPOSIT |
| van.stone | 0.2% | ROCK |
| us.salt_crust | 0.1% | SEDIMENT |
| van.andesite | 0.0% | ROCK |
Провинция: run медиана 331 бл; пути {landformExposure=1, materialVariant=2300, zone.microFacies=1, zone.slot=1, zone.subBiomeRetint=1}


Run-длины (медиана 265 бл, P10 34, P90 543)

Худшее окно: `z=-300 x0=-300 share=3.1% seq=van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant`

### OCEANIC_system_0002_planet_00 (OCEANIC)

Палитра: primary=van.sand variant=van.sand secondary=van.sand mountain=van.stone accent=us.impactite deep=van.stone sediment=van.sand | physical.surface=OCEANIC props.surface=OCEANIC || CANYON=[s:van.sand,a:us.impactite] CRATER=[s:van.stone,a:us.impactite] MOUNTAIN=[s:van.stone,a:us.impactite] BASIN=[s:van.sand,a:us.impactite] PLAINS=[s:van.sand,a:us.impactite] 

| материал | доля | семейство |
|---|---|---|
| van.sand | 57.5% | SAND |
| van.gravel | 41.3% | SEDIMENT |
| van.clay | 1.2% | MARINE_DEPOSIT |
Провинция: run медиана 393 бл; пути {materialVariant=2304}


Run-длины (медиана 66 бл, P10 19, P90 505)

Худшее окно: `z=900 x0=-268 share=6.3% seq=van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.gravel/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant,van.sand/SEDIMENT@materialVariant`

### VOLCANIC_system_0000_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.astral_basalt variant=van.basalt secondary=us.astral_basalt mountain=us.astral_basalt accent=us.cinderstone deep=van.tuff sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.astral_basalt,a:us.rustrock] GEOTHERMAL=[s:van.basalt,a:us.rustrock] CANYON=[s:van.basalt,a:us.cinderstone] CRATER=[s:us.cinderstone,a:us.cinderstone] MOUNTAIN=[s:van.deepslate,a:us.cinderstone] BASIN=[s:us.astral_basalt,a:us.cinderstone] PLAINS=[s:us.astral_basalt,a:us.cinderstone] 

| материал | доля | семейство |
|---|---|---|
| van.basalt | 62.6% | VOLCANIC_DARK |
| us.cinderstone | 25.8% | VOLCANIC_ASH |
| us.astral_basalt | 9.7% | VOLCANIC_DARK |
| van.deepslate | 1.6% | DARK_ROCK |
| van.tuff | 0.3% | VOLCANIC_ASH |
| van.blackstone | 0.0% | VOLCANIC_DARK |
Провинция: run медиана 398 бл; пути {boundaryDither=2, landformExposure=6, materialVariant=2216, zone.microFacies=12, zone.slot=62, zone.subBiomeRetint=6}


Run-длины (медиана 94 бл, P10 5, P90 282)

Худшее окно: `z=300 x0=212 share=6.3% seq=us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,van.basalt/MOUNTAIN@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant,us.cinderstone/PRIMARY_SURFACE@materialVariant`

### VOLCANIC_system_0005_planet_00 (SOLID_VOLCANIC)

Палитра: primary=us.cinderstone variant=van.basalt secondary=van.tuff mountain=van.blackstone accent=us.impactite deep=us.astral_basalt sediment=us.cinderstone | physical.surface=SOLID_VOLCANIC props.surface=SOLID_VOLCANIC || VOLCANIC=[s:us.cinderstone,a:us.impactite] GEOTHERMAL=[s:us.cinderstone,a:us.cinderstone] CANYON=[s:van.tuff,a:us.impactite] CRATER=[s:us.cinderstone,a:us.cinderstone] MOUNTAIN=[s:van.blackstone,a:us.impactite] PLAINS=[s:us.cinderstone,a:us.impactite] 

| материал | доля | семейство |
|---|---|---|
| us.cinderstone | 62.4% | VOLCANIC_ASH |
| van.basalt | 33.2% | VOLCANIC_DARK |
| us.astral_basalt | 2.5% | VOLCANIC_DARK |
| van.blackstone | 1.7% | VOLCANIC_DARK |
| van.tuff | 0.1% | VOLCANIC_ASH |
| van.deepslate | 0.0% | DARK_ROCK |
Провинция: run медиана 600 бл; пути {boundaryDither=38, landformExposure=12, materialVariant=1966, zone.microFacies=53, zone.slot=218, zone.subBiomeRetint=17}


Run-длины (медиана 27 бл, P10 8, P90 202)

Худшее окно: `z=-900 x0=-172 share=6.3% seq=van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,us.astral_basalt/GEOTHERMAL@landformExposure,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@materialVariant,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,van.basalt/GEOTHERMAL@zone.microFacies,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,us.cinderstone/GEOTHERMAL@zone.slot,van.basalt/GEOTHERMAL@materialVariant`

### ICE_system_0000_planet_03 (SOLID_ICE)

Палитра: primary=us.frost_soil variant=us.froststone secondary=us.frost_soil mountain=us.froststone accent=us.frost_soil deep=us.frost_soil sediment=us.frost_soil | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:van.packed_ice,a:us.frost_soil] CRYSTAL=[s:us.crystalstone,a:us.frost_soil] CRATER=[s:us.froststone,a:us.rustrock] MOUNTAIN=[s:van.blue_ice,a:us.frost_soil] BASIN=[s:us.frost_soil,a:us.frost_soil] PLAINS=[s:us.frost_soil,a:us.frost_soil] 

| материал | доля | семейство |
|---|---|---|
| us.frost_soil | 32.2% | FROZEN_SNOW |
| van.packed_ice | 27.1% | FROZEN_ICE |
| van.deepslate | 20.4% | DARK_ROCK |
| us.crystalstone | 10.4% | CRYSTALLINE |
| us.cryoclast | 5.5% | FROZEN_ROCK |
| us.froststone | 1.6% | FROZEN_ROCK |
| van.amethyst | 1.1% | CRYSTALLINE |
| van.snow | 1.1% | FROZEN_SNOW |
| us.prismstone | 0.4% | CRYSTALLINE |
| van.blue_ice | 0.2% | FROZEN_ICE |
Провинция: run медиана 352 бл; пути {materialVariant=2304}


Run-длины (медиана 97 бл, P10 40, P90 445)

Худшее окно: `z=900 x0=-204 share=3.1% seq=van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,us.cryoclast/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant`

### ICE_system_0000_planet_04 (SOLID_ICE)

Палитра: primary=us.frost_soil variant=us.frost_soil secondary=us.frost_soil mountain=van.blue_ice accent=us.prismstone deep=van.blue_ice sediment=van.snow | physical.surface=SOLID_ICE props.surface=SOLID_ICE || GLACIAL=[s:van.packed_ice,a:us.prismstone] CRYSTAL=[s:us.crystalstone,a:us.prismstone] CRATER=[s:van.blue_ice,a:us.prismstone] MOUNTAIN=[s:us.froststone,a:us.prismstone] BASIN=[s:us.froststone,a:us.prismstone] PLAINS=[s:us.frost_soil,a:us.prismstone] 

| материал | доля | семейство |
|---|---|---|
| van.packed_ice | 49.6% | FROZEN_ICE |
| us.frost_soil | 37.7% | FROZEN_SNOW |
| van.deepslate | 6.9% | DARK_ROCK |
| van.snow | 2.3% | FROZEN_SNOW |
| van.blue_ice | 1.6% | FROZEN_ICE |
| us.cryoclast | 1.1% | FROZEN_ROCK |
| us.crystalstone | 0.4% | CRYSTALLINE |
| us.froststone | 0.3% | FROZEN_ROCK |
| van.amethyst | 0.1% | CRYSTALLINE |
Провинция: run медиана 362 бл; пути {landformExposure=4, materialVariant=2300}


Run-длины (медиана 36 бл, P10 1, P90 383)

Худшее окно: `z=300 x0=212 share=7.8% seq=van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.deepslate/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant,van.packed_ice/MOUNTAIN@materialVariant`

### DESERT_system_0001_planet_00 (SOLID_DESERT)

Палитра: primary=us.red_dust variant=us.red_dust secondary=us.red_dust mountain=van.sandstone accent=us.rustrock deep=van.sandstone sediment=van.red_sand | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:us.impactite,a:us.rustrock] BASIN=[s:us.red_dust,a:us.rustrock] PLAINS=[s:us.red_dust,a:us.rustrock] 

| материал | доля | семейство |
|---|---|---|
| van.red_sand | 94.8% | RED_DUST |
| us.red_dust | 3.3% | RED_DUST |
| us.impactite | 1.7% | DARK_ROCK |
| van.sandstone | 0.2% | SEDIMENTARY_ROCK |
Провинция: run медиана 600 бл; пути {duneSandState=1999, materialVariant=219, zone.microFacies=9, zone.slot=68, zone.subBiomeRetint=9}


Run-длины (медиана 67 бл, P10 7, P90 600)

Худшее окно: `z=300 x0=-268 share=6.3% seq=van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,van.red_sand/SEDIMENT@materialVariant,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,us.impactite/SEDIMENT@zone.slot,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState,van.red_sand/SEDIMENT@duneSandState`

### DESERT_system_0005_planet_01 (SOLID_DESERT)

Палитра: primary=van.red_sand variant=van.sand secondary=van.calcite mountain=van.stone accent=van.obsidian deep=us.rustrock sediment=van.red_sand | physical.surface=SOLID_DESERT props.surface=SOLID_DESERT || CRATER=[s:van.andesite,a:us.rustrock] MOUNTAIN=[s:van.sandstone,a:van.obsidian] BASIN=[s:van.sand,a:van.obsidian] PLAINS=[s:van.red_sand,a:van.obsidian] 

| материал | доля | семейство |
|---|---|---|
| van.red_sand | 95.9% | RED_DUST |
| us.red_dust | 3.0% | RED_DUST |
| van.andesite | 0.5% | ROCK |
| van.sand | 0.5% | SAND |
| van.sandstone | 0.1% | SEDIMENTARY_ROCK |
| van.stone | 0.1% | ROCK |
Провинция: run медиана 600 бл; пути {duneSandState=1947, materialVariant=325, zone.microFacies=4, zone.slot=26, zone.subBiomeRetint=2}


Run-длины (медиана 39 бл, P10 6, P90 600)

Худшее окно: `z=900 x0=-44 share=6.3% seq=van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.andesite/PRIMARY_SURFACE@zone.slot,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState,van.red_sand/PRIMARY_SURFACE@duneSandState`

