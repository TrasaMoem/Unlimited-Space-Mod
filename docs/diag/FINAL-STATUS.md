# FINAL STATUS — 2026-12-26 (act-o, uncommitted working tree)

All work below is in the working tree (branch `act-o`), `compileJava` / `compileTestJava` pass,
full `fastTest` passes (BUILD SUCCESSFUL), `worldgenTest` subsets for the touched contracts pass.

## 1. `/usp typetest <type>` + gas giant gate
- `command/TypeTestCommands.java`, `core/nav/PlanetTypeLocator.java`; `/unlimitedspace typetest` alias.
- Case-insensitive, ignores `_`/`-`; tab completion lists all `PlanetType` values dynamically.
- Random unvisited planet per type per session (lazy scan, visited set resets when exhausted),
  landing spot search (<=40 probes, <=1170 blocks), `ServerPlayer.teleportTo` into the planet
  `ServerLevel`; reply `[usp] Teleported to <TYPE> <id> (system S, object O) at x y z`.
- Gas giants: `AdminNav.isGasGiantSurface` + `NavStatus.GAS_GIANT_SURFACE`; `/usp typetest gas_giant`,
  `/unlimitedspace nav` and CS watchdog/materializer refuse with `Cannot land on a gas giant.`
- Verified in game: rocky / barren / crystal / volcanic / ice / desert / forest / gas_giant refusal.

## 2. New blocks
- `unlimitedspace:quicksand` — `block/QuicksandBlock.java` + `QuicksandClientInput.java`
  (+ `QuicksandEvents`, `QuicksandClientEvents`). Sinks only while moving, holds when motionless,
  escape = Shift+Space (climb via direct position step), no fall damage, no suffocation, soft
  landing on top. Collision is empty for living entities so the block never becomes a solid floor;
  per-tick physics runs from `entityInside` (vanilla hook) — verified in game: sink 72 -> 68.6,
  hold while still, climb 68.6 -> 71 on the escape combo. Synthetic key posting cannot press
  Shift, so the Shift half was verified by temporarily mapping the combo to Space and reverting.
- `pale_sand`, `amber_sand`, `rust_sand`, `dark_sand` (+ textures, models, blockstates, lang, loot,
  tags `mineable/shovel`, `sand`, `smelts_to_glass`). Wired into the catalog by the Desert pass.

## 3. Worldgen pass A (Crystal, Volcanic, Barren)
- CRYSTAL: `PlanetType.CRYSTAL` (weight 0.06), `CrystalZones`, crystal palette, crystal feature pass
  (spire clusters, hex columns, terraced pools, cliff glow), audit `docs/diag/R1-CRYSTAL.txt`.
  Polish: ground = per-zone crystal mosaic, no smooth_quartz blanket; clusters 174-185/km2,
  15-50 block shards; no plateau benches.
- VOLCANIC: supported lava + per-chunk `settleLava`, pits randomized (17 morphologies, outflow 0/1/2-3),
  stratovolcano (65%) / shield-caldera (35%) with open crater, lava lake, magma conduit, flank flows;
  15 landforms (`VolcanicLandforms`), magma integrated, lava seas ~14% below sea; audit `docs/diag/R2-VOLCANIC.txt`.
- BARREN: rebuilt as badlands — terracotta/clay/gravel/sand/sandstone, `BADLANDS_THEME`,
  `badlandsField`, rare deep oases; stone and astral_basalt 0.0% on audited worlds (`docs/diag/R2-BARREN.txt`).

## 4. Worldgen pass B (Rocky, Iced, Desert, Forest)
- FOREST: 100% water fixed — `PlanetWaterProfile.effectiveSea` quantile for FOREST/ICE;
  water 43/37/40%, land 57/63/60%; verified in game (green land, trees, lake).
- ICED: flat ice sheet 68/46/99% -> 7/7/6%; blue ice 27/31/14%, snow 10/9/8%, crevasse field;
  verified in game (rugged blue-ice relief).
- DESERT: 4 new sand shades + quicksand wired, 7 shades present 7-18% each, domain-warped facies
  (no circles, circularity 0.15-0.28), `dune_plain` biome ~36%, quicksand ~2% patches;
  verified in game (amber + pale + dark sand, quicksand patch).
- ROCKY: `rockyField` mesas/yardangs/canyons/craters, strata bands, colour provinces,
  plain stone 0.0/0.4/0.0% in audit (`docs/diag/WG-PASS-B.txt`).

## 5. Client / UI bugs
- Sky: `SurfaceSkyRenderer` — bottom ring `yBot = -cos`, 4-vertex quads, inward winding, cull,
  gradient fixed. Verified in game: top sky clean (no oval), looking down from altitude shows the
  lower dome with no radial fan.
- Fuel after teleport: `RocketFlightPlanner` + `R15Packets` — `alreadyHereRequirements` sent in the
  "YOU ARE HERE" branch (real tank fuel, dry mass, thrust, zero trip cost).

## 6. Habitability
- `HabitabilityProfile`/`HabitabilityValidator`: CRYSTAL excluded from habitable; `Act6HabitabilityContentTest`
  and `HabitabilityValidatorTest` pass.

## Known / remaining
- Crystal in game still reads monochrome at some landing spots (selenite zone: crystalstone/quartz,
  grey-white); colour contrast between zones could be pushed further (more amethyst/pink/cyan on spires).
- Rocky at one fresh landing spot (system_0021_planet_00, grey province) still reads as a uniform
  grey hill in game although the audit reports 0% plain stone and 31/50/15% rust/ochre/grey provinces;
  needs another look from the air (likely the grey province palette: tuff/andesite/gravel are grey).
- `PaletteSemanticsContractTest` and `ProvinceCoherenceTest` fixed (SOIL rock rule on SOLID_ROCKY;
  spire-intensity test now scans several planets because planet 0,0 can be a CRYSTAL world).
- Worldgen audits are pure-domain / probe based; no live ChunkAccess level test.
