# VISUAL — контрольные миры и протокол съёмки (ACT-Q)

Один и тот же мир, одна и та же точка, одни и те же настройки — иначе кадры «до/после»
несравнимы. Всё ниже проверено по коду и по запуску, а не придумано.

## 1. Как попасть в мир (проверено)

```bash
# клиент стартует сразу в нужном мире (dev-конфиг, opt-in; без -PquickPlayWorld поведение прежнее)
./gradlew runClient -PquickPlayWorld=ACTQ-19234
```

Мир создаётся один раз из клона `run/saves/Lsat 4 hours of summer/level.dat` с подменённым
тегом `Data.WorldGenSettings.seed` (и `LevelName` той же длины, чтобы NBT не поехал).
Регион-файлов нет — мир генерируется при первом входе, то есть это честный новый мир на нужном сиде.

| папка | сид | подпись в списке миров |
|---|---|---|
| `run/saves/ACTQ-19234` | 19234 | ACTQ 19234 VOLCANIC 01 |
| `run/saves/ACTQ-19251` | 19251 | ACTQ 19251 VOLCANIC 02 |
| `run/saves/ACTQ-4032` | 403244903253430305 | ACTQ 4032449 VISUAL 03 |

## 2. Команды входа на планету (проверено по коду)

`GalaxyCommands` (permission 2, в креативе есть):

```
/gamemode creative
/time set noon
/weather clear
/gamerule doDaylightCycle false
/unlimitedspace system <N>                   # список Object i: STAR / PLANET / ASTEROID_FIELD
/unlimitedspace trace <system> <object>      # печатает RL поверхности — сверить, что попали туда
/unlimitedspace nav   <system> <object> 0    # 0 = PLANET_SURFACE
```

**Порядок объектов (проверено в игре).** `canonicalCelestialObjects()` = сначала ВСЕ звёзды,
потом планеты по орбитам, потом астероидные поля. Для `system_0000` (2 звезды) вывод команды:

```
Object 0: STAR system_0000          Object 4: PLANET system_0000_planet_02
Object 1: STAR system_0000_star_01  Object 5: PLANET system_0000_planet_03
Object 2: PLANET system_0000_planet_00   Object 6: PLANET system_0000_planet_04
Object 3: PLANET system_0000_planet_01   Object 7: PLANET system_0000_planet_05
```

То есть `object = starCount + orbit`, а не `orbit + 1`. Число звёзд у систем разное — перед
каждой семьёй смотреть `system <N>`.

**Вход без ракеты.** `nav` на игроке требует ракеты Creating Space («Error: No rocket found for
this player»), но размерность при этом уже материализуется (`AdminNav.ensureSurface`). Поэтому
после `nav` заходим напрямую:

```
/execute in unlimitedspace:planet/system_0000_planet_00/surface run tp @s 0 130 0 0 20
```

RL берётся из `trace` (`RL surface:`), формат — `unlimitedspace:planet/<planetId>/surface`.

Камеру ставит только `/tp` (мышь не используется):

```
/tp @s <x> <y> <z> <yaw> <pitch>
```

`yaw`: 0 = юг (+Z), 90 = запад (-X), 180 = север (-Z), 270 = восток (+X).
`pitch`: 0 = горизонт, +45 = вниз, -20 = чуть вверх.

## 3. Кадры (5 на мир)

| # | что | как |
|---|---|---|
| 1 | земля, уровень глаз | `y = surfaceY + 2`, `pitch 0`, вдоль рельефа |
| 2 | 80–120 бл. над рельефом, силуэт | `y = surfaceY + 100`, `pitch -8` |
| 3 | сверху под 45°, формы/зоны | `y = surfaceY + 250`, `pitch 45` |
| 4 | крупный план поверхности | `y = surfaceY + 4`, `pitch 25`, 10–15 бл. от склона |
| 5 | специфический кадр family | лава/кратер (VOLCANIC), трещина (ICED), гребни (DESERT), река/лес (EARTHLIKE), шпиль (ROCKY) |

Снимок: `F2` → `run/screenshots/<дата>.png`. Копия в
`docs/visual/shots/<итерация>/<FAMILY>_<seed>_<planetId>_<n>.png`.

Настройки кадра (общие для всех): fov 70 (`fov:0.5` в options.txt), renderDistance 32,
graphicsMode 1 (fancy), guiScale 3, полдень, ясная погода, HUD скрыт `F1` (кроме кадров,
где нужен F3/координаты), шейдеров нет.

## 4. Контрольные миры (по 2 на family)

`system`/`orbit` взяты из audit-прогонов (`docs/diag/actp-after-<seed>.txt`), то есть это
те же миры, на которых считаются метрики.

| family | мир | seed | nav |
|---|---|---|---|
| VOLCANIC | system_0000_planet_00 | 19234 | `nav 0 2 0` |
| VOLCANIC | system_0005_planet_00 | 19234 | `nav 5 <stars+1> 0` |
| ROCKY | system_0000_planet_01 | 19234 | `nav 0 3 0` |
| ROCKY | system_0000_planet_02 | 19234 | `nav 0 4 0` |
| ICED | system_0000_planet_03 | 19234 | `nav 0 5 0` |
| ICED | system_0000_planet_04 | 19234 | `nav 0 6 0` |
| DESERT | system_0001_planet_00 | 19234 | `nav 1 <stars+1> 0` |
| DESERT | system_0010_planet_01 | 19234 | `nav 10 <stars+2> 0` |
| EARTHLIKE | system_0007_planet_01 | 19234 | `nav 7 <stars+2> 0` |
| EARTHLIKE | system_0017_planet_01 | 19234 | `nav 17 <stars+2> 0` |
| OCEANIC (регресс) | system_0002_planet_01 | 19234 | `nav 2 <stars+2> 0` |
| OCEANIC (регресс) | system_0002_planet_00 | 19234 | `nav 2 <stars+1> 0` |

`<stars+N>` — потому что индекс начинается со звёзд; точное число печатает `system <N>`.
Для `system_0000` это 2 звезды (проверено).

Второй сид (`ACTQ-19251`) используется как проверка воспроизводимости: те же family,
другие id (`system_0004_planet_01`, `system_0013_planet_05`, …), координаты фиксируются
после первого прохода.

## 5. Координаты камер (заполняются по факту, не меняются между итерациями)

| family / мир | x | z | y | yaw | pitch | кадр |
|---|---|---|---|---|---|---|
| VOLCANIC / 19234 / 0000_p00 | 0 | 0 | 200 | 0 | 45 | 3 (сверху) |
| VOLCANIC / 19234 / 0000_p00 | 40 | 40 | 96 | 45 | 25 | 4 (крупный план) |
| VOLCANIC / 19234 / 0000_p00 | 0 | 0 | 130 | 0 | 20 | 1 (земля, после загрузки) |

> Кадр 1 получился внутри загружающегося террейна — для следующей итерации брать
> `y = surface + 2` после того, как чанки прогрузились (проверять по F3: `XYZ` и `Block`).

