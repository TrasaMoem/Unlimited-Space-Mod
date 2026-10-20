# PLANET-TYPES — что игрок реально видит и чем типы отличаются

Составлено по коду (не по памяти), ветка `act-o`, после правок ACT-2.

Цепочка одна и та же для всех:

```
PlanetType (меню / генератор)
  -> PlanetProperties.surface()            PlanetPropertyGenerator.surfaceFor(type)
  -> PlanetSurface                          геологическая ИДЕНТИЧНОСТЬ (авторитет)
  -> PlanetSurfaceMode                      лицо worldgen + подпись в HUD
     PlanetSurfaceMode.forProfile(profile)  единственная функция отображения
  -> PlanetGeologyProfile / палитра / провинции / биомы / фичи
```

Ключевое правило (записано в `PlanetSurfaceMode`): **геология — идентичность, климат только
усиливает**. Поэтому `PlanetSurface` решает, что это за мир, а температура/влажность лишь
меняют материалы и рельеф внутри него.

## 1. Таблица типов

| `PlanetType` | подпись в меню/HUD | `PlanetSurface` | `PlanetSurfaceMode` | спека | референсы |
|---|---|---|---|---|---|
| `ROCKY` | Rocky | `SOLID_ROCKY` | `SOLID_ROCKY` (или `CRYSTAL` при `crystalAbundance >= 0.60`) | `docs/spec/ROCKY.md` | `References/Rocky/*.jpg` |
| `FOREST` | **Forest** | `SOLID_FOREST` *(новое в ACT-2)* | `FOREST` | `docs/spec/EARTHLIKE.md` | `References/Earthlike/*.jpg` |
| `BARREN` | **Barren** | `SOLID_BARREN` *(новое в ACT-2)* | `BARREN` | `docs/spec/BARREN.md` | **нет папки** — см. §5 |
| `DESERT` | Desert | `SOLID_DESERT` | `DUNE_ARID` | `docs/spec/DESERT.md` | `References/Desert/*.jpg` |
| `OCEAN` | Oceanic | `OCEANIC` | `OCEANIC` | `docs/spec/OCEANIC.md` | `References/Oceanic/*.jpg` |
| `ICE` | Iced | `SOLID_ICE` | `GLACIAL` | `docs/spec/ICED.md` | `References/Iced/*.jpg` |
| `VOLCANIC` | Volcanic | `SOLID_VOLCANIC` | `VOLCANIC` | `docs/spec/VOLCANIC.md` | `References/Volcanic/*.jpg` |
| `GAS_GIANT` | Gas Giant | `GASEOUS` | `GAS_GIANT` | — (нет твёрдой поверхности) | — |
| — (нет в меню) | **Crystal** | `SOLID_ROCKY` + `crystalAbundance >= 0.60` | `CRYSTAL` | `docs/spec/CRYSTAL.md` | **нет папки** — см. §5 |

Примечания, которые нужны игроку:

- **Earthlike в меню нет.** `EARTHLIKE` — это метка аудита (`docs/diag/*`), а тип в меню
  называется **Forest**. После ACT-2 это ещё и отдельная идентичность `SOLID_FOREST`, а не
  « rocky, у которого много органики».
- **Crystal нельзя выбрать типом**: это `PlanetSurfaceMode`, который получается из
  `SOLID_ROCKY` при `crystalAbundance >= 0.60` (`PlanetSurfaceMode.of`). В меню он подписан
  «Crystal».
- **Barren раньше не существовал как отдельный мир**: `ROCKY`, `FOREST` и `BARREN` все
  отображались в `SOLID_ROCKY`, поэтому единственная власть материалов не могла их различить и
  на все три отвечала «камень». Это и было причиной «лес из белого кальцита».

## 2. Как отличить типы в игре (по видимым признакам)

| тип | что видно в кадре | чего не бывает |
|---|---|---|
| **Forest** | трава/почва как одеяло, лиственные и хвойные деревья, кусты и папоротник, холмы, реки и озёра, каменные обнажения только на склонах и обрывах | белого кальцита как основы; голой каменной равнины на 70% мира |
| **Barren** | серый реголит (stone / andesite / gravel / tuff / deepslate), кратеры с кольцевым валом и выбросом, тёмные лавовые «моря» в бассейнах, длинные уступы-скарпы, лёд только на дне глубоких полярных кратеров | травы, воды, песка, красной пыли, кристаллических полей как основы |
| **Rocky** | охра / ржаво-коричневый / серо-коричневый реголит, тёмные базальтовые пятна, каньоны со слоистыми стенами, мезы, ярданги, кратеры | органики, эрга как основы, белого кальцита как основы |
| **Desert** | песок нескольких тонов (светлый, красный, тёмный), гипс/соль, terracotta-слои, камень ярдангов, барханы | воды на поверхности, травы, льда |
| **Oceanic** | вода от уровня моря, дно из ила/глины/гравия/песка/камня, глубина от 15 блоков | травы и земли под водой, мелководья «по колено» |
| **Iced** | снежные равнины, голубой плотный лёд, тёмные каменные выходы, ледяные пики и обрывы, трещины | песка, травы |
| **Volcanic** | пепловые поля, базальтовые плато, склоны, кальдеры, лавовые озёра и каналы у жерл | кальцита, травы, снега |
| **Crystal** | кристаллическая порода (amethyst / calcite / quartz / tuff / smooth_basalt), кластеры вытянутых кристаллов, колонны, террасы | песка, красной пыли, льда как основы, растительности |

## 3. Где это в коде

| вопрос | файл |
|---|---|
| тип -> поверхность | `core/planets/PlanetPropertyGenerator.surfaceFor` |
| поверхность -> режим + подпись | `core/worldgen/profile/PlanetSurfaceMode.of / forProfile / displayLabel` |
| какая семья материалов может быть одеялом | `core/worldgen/materials/MaterialSemantics.mayLead*` |
| палитра ролей на мир | `core/worldgen/geology/PlanetGeologyPalette` |
| провинции (900 бл) и их оверрайды | `core/worldgen/geology/{GeologicalProvinceMap,ProvinceField}` |
| зоны/варианты материалов | `core/worldgen/materials/{PlanetMaterialRoleSelector,MaterialVariantField,MaterialZoneMap}` |
| рельеф семьи | `core/worldgen/terrain/ElevationField`, `relief/PlanetReliefProfile` |
| фичи (руда, деревья, лава, оазис) | `worldgen/planet/PlanetFeaturePlacer` |

## 4. Что изменено в ACT-2 (кратко)

1. `SOLID_FOREST` и `SOLID_BARREN` — две новые идентичности; `FOREST`/`BARREN` больше не
   притворяются `ROCKY`.
2. `MaterialSemanticFamily.SEDIMENTARY_ROCK` — цементированный осадок (calcite, terracotta,
   sandstone, dripstone) отделён от «коренной породы». Раньше он был `ROCK`, поэтому белый
   кальцит считался законной основой любого каменистого мира.
3. `MaterialSemanticFamily.MARINE_DEPOSIT` + `MaterialTag.MARINE` — ил и глина объявляют, что
   оседают в воде; трава и земля этого не делают. Откат допуска органики на дне океана.
4. Провинциальные слоты `ACCENT / GEOTHERMAL / CRATER` и `DEEP_STONE` теперь проходят ту же
   семантическую проверку, что и остальные роли (раньше четыре слота её пропускали — оттуда
   шли 13-16% кальцита на вулкане и ледяном мире).

## 5. Чего нет

- `References/Crystal` — папки нет. Панель «кадр/референс» для Crystal не строилась, спека
  написана по описанию пользователя (`docs/spec/CRYSTAL.md`).
- `References/Barren` — папки нет. То же для Barren (`docs/spec/BARREN.md`).
  Обе записи продублированы в `docs/visual/NIGHT-LOG.md`.
