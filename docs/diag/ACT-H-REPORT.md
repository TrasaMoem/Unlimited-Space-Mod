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

### Что изменено (1 условие, 1 константа)

`MaterialRules.isCompatible`, блок tag-level cross-checks:

```java
- if (temperatureWindow && spec.hasTag(MaterialTag.CRYOGENIC)
-         && profile.temperature() > 0.35 + EPS) return false;
+ if (spec.hasTag(MaterialTag.CRYOGENIC)
+         && profile.temperature() > CRYOGENIC_TEMPERATURE_CEILING + EPS) return false;
```

`CRYOGENIC_TEMPERATURE_CEILING = 0.35` вынесен в именованную константу. Смысл: криогенный материал
не «не тёплый», а **недопустим, потому что планета не холодная** — это физический потолок, а не
климатическое окно, которое можно расширять.

Правка **сужает**: не добавляет ни одного нового механизма, не вводит новый классификатор и не
трогает семейственные баны. Она убирает то, что тиризация считала частью «окна».

Случай, ради которого написан ACT-A, **не задет**: SOLID_ICE при temperature01 = 0.33 ниже 0.35,
его frozen-корка приходит через relaxed-тир как раньше. Все 10 ICE-корреляций в H0a после правки
побайтово те же, что до.

### Эффект (побайтовое сравнение карт)

`Compare-Object` до/после: **изменилась ровно одна строка — rocky-2**. Остальные 24 корреляции
идентичны, включая все ICE, все VOLCANIC и все DESERT.

- SOIL-пул rocky-2: `{us.frost_soil, van.snow}` → `{us.astral_basalt/DARK_ROCK}` — теперь
  совпадает с rocky-3.
- rock-family rocky-2: 0.8739 / 0.7893 → **1.0000 / 0.9970**.

---

## H2 — ЗАКРЫТЬ ЦЕЛЬ largestComponent <= 0.5

Цель снята с критериев по решению заказчика. В ACT-F она была недостижима: `us.cinderstone` на
`system_0002_planet_00` держал 61% одной компоненты, и это была его собственная роль
PRIMARY_SURFACE на вулканической пемзе, а не захват чужой роли. Статус: **закрыто, не является
блокером**.

---

## Guards

| Guard | База | После H1 | Лимит |
|---|---|---|---|
| `longestRun` | 55 | (см. раздел линий) | <= 60 |
| `turnsGain` | 0.041 | (см. раздел линий) | > 0.02 |

---

## Линии

(заполняется после прогона)

---

## Не измерено

- Почему `elevation01`-доминирование выбирает SOIL, а не MOUNTAIN: измерена доля канала, но не
  прослежен каждый предикат `roleAt` по колонке.
- Влияние правки на реальные миры вне seed 0 (сетка 100×100 @160 не пересчитывалась).
