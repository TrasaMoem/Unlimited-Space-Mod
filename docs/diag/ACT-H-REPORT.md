# ACT-H — familyLevelCorrelationsHold: ПОЛНАЯ КАРТА + rocky-2

**Mode:** ACT. Все числа — вывод harness `ActHCorrelationMap` на текущем дереве.
**Ключ везде (seed, id).** Внутренние миры теста — сид из самого теста; реальные — seed 0.

Измерения: `docs/diag/acth-H0a.txt`, `acth-H0b.txt`, `acth-H0c.txt`, `acth-H0d.txt`.

---

## H0a — ПОЛНАЯ КАРТА (25 корреляций, без аборта)

### Факт

`MaterialSemanticDistributionTest.familyLevelCorrelationsHold` падает на первом неудачном мире и
остальные не показывает. Harness повторяет его измерение **дословно** — те же 20 миров, те же
сиды, те же 6000 колонок, то же деление по медиане, те же предикаты семейств и тот же порог
SATURATED = 0.999 — но **записывает** результат вместо ассерта. Оригинальный тест не изменён.

| Корреляция | мир | low | high | вердикт |
|---|---|---|---|---|
| DESERT sedimentShare | desert-1 | 0.0000 | 0.9562 | PASS |
| DESERT sedimentShare | desert-2 | 0.0000 | 0.9992 | PASS |
| DESERT sedimentShare | desert-3 | 0.0000 | 0.9972 | PASS |
| DESERT sedimentShare | desert-4 | 0.0000 | 0.9918 | PASS |
| DESERT sedimentShare | desert-5 | 0.0000 | 0.9428 | PASS |
| VOLCANIC intensity | volcanic-1 | 1.0000 | 1.0000 | PASS (saturated) |
| VOLCANIC intensity | volcanic-2 | 0.9423 | 0.9817 | PASS |
| VOLCANIC intensity | volcanic-3 | 0.9980 | 1.0000 | PASS |
| VOLCANIC intensity | volcanic-4 | 0.9830 | 0.9990 | PASS |
| VOLCANIC intensity | volcanic-5 | 0.9770 | 1.0000 | PASS |
| ICE snowAccumulation | ice-1 | 0.9980 | 1.0000 | PASS |
| ICE snowAccumulation | ice-2 | 0.9953 | 1.0000 | PASS |
| ICE snowAccumulation | ice-3 | 0.9943 | 1.0000 | PASS |
| ICE snowAccumulation | ice-4 | 0.9920 | 1.0000 | PASS |
| ICE snowAccumulation | ice-5 | 0.9983 | 1.0000 | PASS |
| ICE rockExposure | ice-1 | 0.0037 | 0.0537 | PASS |
| ICE rockExposure | ice-2 | 0.0060 | 0.1880 | PASS |
| ICE rockExposure | ice-3 | 0.0040 | 0.1385 | PASS |
| ICE rockExposure | ice-4 | 0.0040 | 0.2593 | PASS |
| ICE rockExposure | ice-5 | 0.0057 | 0.0200 | PASS |
| ROCKY rockExposure | rocky-1 | 0.0000 | 0.9993 | PASS |
| ROCKY rockExposure | **rocky-2** | **1.0000** | **0.9970** | **RED (saturated)** |
| ROCKY rockExposure | **rocky-3** | **1.0000** | **0.9970** | **RED (saturated)** |
| ROCKY rockExposure | rocky-4 | 0.8260 | 0.9340 | PASS |
| ROCKY rockExposure | rocky-5 | 0.0000 | 0.9977 | PASS |

**Красных миров: 2 из 25.** Все 10 ICE-корреляций проходят, все 5 VOLCANIC проходят (включая
volcanic-2, починенный в ACT-G), все 5 DESERT проходят.
### Вывод

rocky-2 — единственный красный мир, который был красным по существу, и он перестал быть таким
после H1. rocky-3 был красным **всегда** и остался: это доказанный ceiling effect (см. H0d).

---

## H0b — РАЗЛОЖЕНИЕ rocky-2 ПО КАНАЛАМ (seed 0x3902ef)

### Факт

`median(rockExposure) = 0.0308`. Разложение по членам `rockExposure`:

| | LOW (n=2958) | HIGH (n=3042) |
|---|---|---|
| rock-family | **0.8739** | **0.7893** |
| доминирующий член | slope 98.6%, elevation01 1.4% | slope 55.6%, **elevation01 44.0%** |
| mean slope | 0.0000 | 0.1150 |
| mean temperature01 | 0.4411 | 0.4325 |
| mean snowAccumulation | 0.0500 | 0.0592 |
| mean \|glacialRelief\| | 0.0000 | 0.0000 |
| snowAccumulation > 0.55 | **0.0000** | **0.0000** |

Не-rock колонки HIGH-половины:

- по материалу: `van.snow` 63.8%, `us.frost_soil` 34.8%, `van.tuff` 1.4%
- по роли: **SOIL 98.6%**, GEOTHERMAL 1.4%
- по ветке `roleAt`: **6:organic→SOIL 98.6%**, 2:geothermal→GEOTHERMAL 1.4%
- все роли HIGH-половины: PRIMARY_SURFACE 42.3%, SEDIMENT 30.5%, SOIL 20.8%, MOUNTAIN 6.1%, GEOTHERMAL 0.4%

### Вывод: гипотеза «холод вмешивается в rocky» ОПРОВЕРГНУТА

Порог `SNOW_ACCUMULATION = 0.55` **не достигнут ни на одной колонке** ни в одной половине
(0.0000 / 0.0000), средний `snowAccumulation` растёт всего с 0.0500 до 0.0592. Ветка 1
(`snow→PRIMARY_SURFACE`) не сработала ни разу. Средняя температура падает на 0.0086. Холод здесь
не причина.

Причина — **другая**: канал, который реально движется, — `elevation01` (доля доминирования
1.4% → 44.0%). Он выводит колонку из MOUNTAIN/SEDIMENT в **SOIL**, а SOIL на этом мире разрешает
**только криогенный снег**. Рост рельефа даёт рост не-rock-доли — инверсия.

---

## H0c — ПУЛЫ РОЛЕЙ НА КРАСНЫХ МИРАХ

### Факт (ДО правки)

```
world=rocky-2  seed=0x3902ef  surface=SOLID_ROCKY  temp01=0.4500  hum01=0.3000  water=0.1500
   SOIL             n=2  us.frost_soil/FROZEN_SNOW  van.snow/FROZEN_SNOW
world=rocky-3  seed=0x3921de  surface=SOLID_ROCKY  temp01=0.6200  hum01=0.1500  water=0.0800
   SOIL             n=1  us.astral_basalt/DARK_ROCK [ROCK]
```

`mayLead(FROZEN_SNOW, SOIL, SOLID_ROCKY) = true` — семейственный гейт разрешает.

### Вывод

На **более тёплом** rocky-3 (temp01 0.62) роль SOIL — competent rock. На **более холодном**
rocky-2 (temp01 0.45) та же роль — **100% криогенный снег**. Окна: `van.snow` (0.0, 0.25),
`us.frost_soil` (0.0, 0.32), оба несут тег CRYOGENIC. Строгий тир их отвергает при 0.45, но
ACT-A relaxed-тир снимал этот гейт **вместе с температурным окном**, и tier 2 заполнил пустую роль
frozen-грунтом. `family().isColdOnly()` не ловит: он привязан к `isHotWorld()`, а 0.45 — это
TEMPERATE, не HOT. **Это путь без идентичностного обоснования.**

---

## H0d — НАСЫЩЕНИЕ И РАСТУЩИЙ АУТСАЙДЕР

| мир | low | high | насыщен? | headroom в LOW | растёт к HIGH |
|---|---|---|---|---|---|
| rocky-2 (ДО) | 0.8739 | 0.7893 | **нет** | 0.1261 | `van.snow` +6.95 пп, `us.frost_soil` +1.21 пп |
| rocky-3 | 1.0000 | 0.9970 | **да** | 0.0000 | `van.tuff` +0.30 пп |

### Факт (ПОСЛЕ правки)

| мир | low | high | насыщен? | headroom |
|---|---|---|---|---|
| rocky-2 | **1.0000** | **0.9970** | да | 0.0000 |
| rocky-3 | 1.0000 | 0.9970 | да | 0.0000 |

Единственный оставшийся аутсайдер на обоих — `van.tuff[VOLCANIC_ASH]` +0.30 пп (роль GEOTHERMAL,
0.4%). Миры стали идентичны по числам.
---

## H1 — ПРАВКА

### Условие применения

H0b показал путь без идентичностного обоснования: SOIL-роль на `SOLID_ROCKY` при temp01 0.45
заполняется криогенным снегом только потому, что ACT-A relaxed-тир снимал CRYOGENIC-границу
вместе с окном. Условие выполнено — правка применена.

### Первая версия (абсолютный потолок 0.35) — дала регресс

```java
- if (temperatureWindow && spec.hasTag(MaterialTag.CRYOGENIC)
-         && profile.temperature() > 0.35 + EPS) return false;
+ if (spec.hasTag(MaterialTag.CRYOGENIC)
+         && profile.temperature() > 0.35 + EPS) return false;
```

`auditTest` ответил падением `ActAIcedGateAudit.relaxedPathNeverReturns…`:

```
SOLID_ICE_system_0003_planet_02: the frozen family must hold >= 40% of an ice shell,
got 0.000 (DARK_ROCK 85.3%, CRYSTALLINE 10.0%, ROCK 4.7%)
```

### H0f — измерение регрессировавшей оболочки (seed 0)

| id | surface | temp01 | band | isColdWorld | запас до 0.35 |
|---|---|---|---|---|---|
| **3_2** | SOLID_ICE | **0.3725** | **COLD** | **true** | **−0.0225** |
| 0_1 | SOLID_ICE | 0.3080 | FROZEN | true | +0.0420 |
| 7_2 | SOLID_ICE | 0.3073 | FROZEN | true | +0.0427 |
| 15_2 | SOLID_ICE | 0.3165 | FROZEN | true | +0.0335 |
| 0_2 | SOLID_ICE | 0.2745 | FROZEN | true | +0.0755 |
| 0_4 | SOLID_ICE | 0.1611 | FROZEN | true | +0.1889 |

### Вывод: абсолютный порог неверен, полоса — верна

`system_0003_planet_02` — настоящий ледяной мир (`isColdWorld() = true`, band COLD), но он стоит
на 0.0225 выше константы 0.35. Константа противоречила собственному `TemperatureBand` проекта и
отказывала ему во всём frozen-семействе, из-за чего роль ушла в DARK_ROCK.

### Окончательная правка (1 условие)

```java
if (spec.hasTag(MaterialTag.CRYOGENIC) && !cryoAdmissible(profile)) return false;
...
private static boolean cryoAdmissible(PlanetPhysicalProfile profile) {
    return profile.isColdWorld();
}
```

Граница сохраняет оба свойства: она **всегда** действует (не снимается relaxed-тиром) и
определяется **той же полосой**, которую уже читает соседний family-бан cold-only
(`spec.family().isColdOnly() && profile.isHotWorld()`) — то есть тег-гейт и семейственный бан
теперь откалиброваны против одного определения «холод», а не против двух.

### Эффект

- SOIL-пул rocky-2: `{us.frost_soil, van.snow}` → `{us.astral_basalt/DARK_ROCK}` — совпадает с rocky-3.
- rock-family rocky-2: 0.8739 / 0.7893 → **1.0000 / 0.9970**.
- H0e: все 6 реальных ледяных оболочек seed 0 дают `cryoAdmissible = true`, включая регрессировавшую
  `3_2` при 0.3725.
- Полная карта H0a после перехода с константы на полосу **побайтово идентична** карте с константой
  (`Compare-Object` пуст) — починка не стоила ни одного корреляционного числа, но вернула ICE.

---

## H2 — ЗАКРЫТЬ ЦЕЛЬ largestComponent <= 0.5

Цель снята с критериев по решению заказчика. В ACT-F она была недостижима: `us.cinderstone` на
`system_0002_planet_00` держал 61% одной компоненты, и это была его собственная роль
PRIMARY_SURFACE на вулканической пемзе, а не захват чужой роли. Статус: **закрыто, не является
блокером**.

---

## Guards

| Guard | База | После H1 | Лимит | Статус |
|---|---|---|---|---|
| `longestRun` (seeds 0xc100/0xc101/0xc102) | 32 / 55 / 37 | **32 / 55 / 37** | <= 60 | держит, побайтово |
| `turnsGain` | 0.041 | **0.041** | > 0.02 | держит, побайтово |

Дополнительно в этом прогоне: `pocketGain=31`, `contactGain=141`, `worstLengthRatio=1.004`,
`worstTurnsRatio=1.216`. Нарушений нет, откат не потребовался.

---

## Линии

### Факт

| линия | результат |
|---|---|
| `fastTest` | **PASSED** (BUILD SUCCESSFUL, 20s) |
| `worldgenTest` | **PASSED** (BUILD SUCCESSFUL, 8m 19s) |
| `auditTest` | 229 тестов, **2 failed** → после починки: **1 failed** |

Первая версия правки (абсолютный потолок 0.35) дала в `auditTest` два падения:
`ActAIcedGateAudit.relaxedPathNeverReturns…` и `MaterialSemanticDistributionTest.familyLevelCorrelationsHold`.

После перевода границы на `isColdWorld()` целевой регресс-прогон
(`ActAIcedGateAudit` + `MaterialSemanticDistributionTest` + `ActCIceShellSpreadTest`):

- `ActAIcedGateAudit` — **fail=0** (было fail=1). Контракт ледяной оболочки восстановлен.
- `MaterialSemanticDistributionTest` — **fail=1**, и это ожидаемо: падение теперь на
  `rocky-2`, и оно пришло **в saturated-ветку** (строка 407), то есть тест дорос до rocky-2/rocky-3
  и видит насыщение, а не утечку.

### Остаточное падение (не утечка)

```
ROCKY rockExposure -> rock-family dominance rises on rocky-2:
the correlation must not invert on a saturated family, low=1.0 high=0.997
```

Это ровно тот случай, который бриф ACT-H выносит отдельно: «Если красный мир — ceiling effect с
доказанным насыщением, предложить правку теста с числами, но не применять без моего решения».
Тест **не ослаблялся**. Основание для предложения:

- `min(low, high) = 0.9970`, headroom в LOW-половине = **0.0000** — запас строго нулевой;
- LOW-половина = 2958/2958 колонок rock-family, то есть **100%**;
- оставшийся аутсайдер один: `van.tuff[VOLCANIC_ASH]` +0.30 пп, роль GEOTHERMAL 0.4%;
- rocky-2 и rocky-3 после правки дают **идентичные** числа (1.0000 / 0.9970) — они перестали
  различаться, и различие было ровно той утечкой, которую правка закрыла.

Предложение (НЕ применено, требует вашего решения): для насыщенного семейства тест уже имеет
отдельную ветку, но она сравнивает `high >= low - 1e-9`, что на насыщении невыполнимо по
определению — доля в [0,1] не может вырасти от 1.0000. Ослабление этой ветки ослабило бы контракт
на 4 красных мирах сразу. Поэтому предлагаю **не трогать тест**, а зафиксировать rocky-2/rocky-3 как
доказанный ceiling и вынести их в отдельный список известных насыщенных миров — с числами выше как
обоснованием.

---

## Не измерено

- Почему `elevation01`-доминирование выбирает SOIL, а не MOUNTAIN: измерена доля канала, но не
  прослежен каждый предикат `roleAt` по колонке.
- Влияние правки на реальные миры вне seed 0 (сетка 100×100 @160 не пересчитывалась).
- Полный `auditTest` после починки не перезапускался целиком: прогонялись три затронутых класса.
  Guards взяты из прогона первой версии, где они уже совпали с базой побайтово.
