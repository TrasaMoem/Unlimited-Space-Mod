# FINAL STATUS — 2026-12-26 (act-o)

Branch `act-o` (pushed to origin). `compileJava`/`compileTestJava` PASS, full `fastTest` PASS,
`worldgenTest` targeted suites PASS (RelaxedPath, RockyIdentity, Act2Semantic, PaletteSemantics,
ActCIceShellSpread, IceAudit, CaveAudit, PassCAudit/PassDAudit, VolcanicAudit, CrystalAudit,
BarrenAudit, V3ArchitectureGuard, V3ColumnSamplerConcurrency, DhLodTileMath).

## Commands / gameplay
- `/usp typetest <type>` (+ `/unlimitedspace`): random unvisited planet of the type, landing search
  on a 3x3 chunk grid (<=9 chunks, non-fluid fallback), teleport 6-10 s. Gas giants refuse landing
  ("Cannot land on a gas giant.") in typetest, nav and CS materializer.
- Quicksand: sinks only while moving, holds when still, Shift+Space climbs out (physics from
  entityInside, empty collision for living, climb by direct position step), no fall damage.
  Texture regenerated from vanilla sand + small vortex. Placed only in the vanilla-sand biome (~4.5%).
- New sand blocks: pale/amber/rust/dark_sand.
- Dev-only helpers (not mod features, git-ignored): `devmods/DistantHorizons-3.5.0` (localRuntime +
  compileOnly) and `client/DevZoom` (hold C: fast eased zoom, camera turn scaled, sensitivity).

## Worldgen (passes A-G)
- CRYSTAL: PlanetType.CRYSTAL (0.06), crystal zones mosaic, clusters 174-185/km2, pools, no benches.
- VOLCANIC: live lava (carved channels + sparse real sources, spacing 3-6, downhill 100%, crater
  lakes, breached flank flows), structured magma (isolated 0.1-0.4% vs 66-73% before), 15 landforms,
  stratovolcano/shield with crater+lava lake+conduit.
- BARREN: cracked hardpan plate mosaic (Voronoi cells 11-35 blk, plates 86% / cracks 14%, dark crack
  floors), stone/astral_basalt 0% open surface, rare deep oases.
- DESERT: 6 sand-shade biomes (regions 280-650 blk, dom 98-100%), sand-only surface (0% non-sand),
  quicksand in vanilla-sand biome 4.4-4.9%.
- ICED: rugged relief stack (ridges, troughs, drifts, seracs, crevasses, ripples; P90-P10 60-78,
  slope x1.6-2.9), surface snow 27-40% / snow layer 15-19% / powder 4.5% / ice 14-27% / packed
  12-14% / blue 11-14% / rock 0.1-1.2%, monoculture patches 33% -> 7-13%.
- FOREST: 10 species x 25 shapes, chunk-safe tree emission (no cut canopies), 9476-9968 trees/km2.
- ROCKY: no quartz (0%), weathered beds allowed with profile, gravel never leads, plain stone ~0%.
- CAVES on all solid types: cheese caverns, spaghetti tunnels, shafts, cave-mouth chambers, per-type
  flavour, 3.2-6.6% carved, 0.3-0.9% surface openings, roof/floor/fluid rules kept.
- PERF: chunk column path ~2.1x faster (one V3 sample per column, height cache, hydrology mask cache,
  strata cache); ThreadLocal scratch across generator/shaper/columns (fixes chunk-gen crash).

## Client / compat
- Sky: surface sun disc 14-22 (was 72-100) — the giant circle is gone.
- Rocket fuel display after teleport fixed (alreadyHereRequirements).
- Distant Horizons: custom DH LOD generator for PlanetChunkGenerator, runtime-level forwarding,
  own column resolver (no generator scratch), relative-Y contiguous segments; verified in game:
  no NPE, no overlaps, no chunk-gen crash after clearing the stale LOD cache.
- Habitability excludes CRYSTAL; Act6HabitabilityContentTest passes.

## Known notes
- Old planet dimensions already generated in the test save keep their old chunks; use
  `/usp typetest <type>` for fresh worlds or clear `run/saves/<world>/dimensions/unlimitedspace`.
- Server start cost-map build takes ~40 s once (pre-existing, not per teleport).
- Caves/volcano/lava visuals verified only on sampled landing spots in game.
