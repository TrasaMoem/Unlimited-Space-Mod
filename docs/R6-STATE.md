# R6 — state (Crystal / Volcanic / Barren)

Updated: 2026-12-26 ~04:55 UTC. Keep this file current; it is the recovery point if the session
is interrupted.

## R1 — CRYSTAL: DONE (verified)

- Code already in tree: `PlanetType.CRYSTAL` (weight 0.06), forced `crystalAbundance` 0.72..0.92,
  `CrystalZones` (Voronoi 320 bl, 4 zones), crystal features in `PlanetFeaturePlacer`,
  `MaterialSemantics.crystalWorld`, palette/theme changes.
- Audit written and run: `CrystalAuditTest` -> `docs/diag/R1-CRYSTAL.txt` (seed 19234).
  Result: 3 `PlanetType.CRYSTAL` worlds found; all four zone blankets CRYSTALLINE;
  non-crystalline blanket share 0.0%; zones 22-27% each; avg region 278-356 bl (longest 287-899);
  feature sites: spire 62-74 / km2, columns 25-27 / km2, terraces 22-29 / km2.
- `docs/spec/CRYSTAL.md` and `docs/spec/PLANET-TYPES.md` updated (R1).
- Build: `./gradlew compileJava --console=plain` PASS; `CrystalAuditTest` PASS.
- Note: stale build cache can hide missing test classes. If test discovery fails with
  `ClassNotFound ... V3PreviewFacts$Facts`, run:
  `rm -rf build/classes/java/test && ./gradlew compileTestJava --no-build-cache`.

## R2 — VOLCANIC: IN PROGRESS

Baseline (seed 19234, `docs/diag/ACT2-FAMILY.md`): 2 worlds, ASH+DARK 98.1% / 99.8%,
sand/red dust 0.0%. Seed 403244903253430305 (`run/transect/summary.txt`): 3 volcanic worlds,
lavaMaskShare 0.066-0.138, volcanicReliefShare 0.076-0.106, SLOPE30 0.010-0.133,
PEAKS_KM2 5-7, family ASH+DARK 100%.

Work items: R2 audit (VolcanicAuditTest -> docs/diag/R2-VOLCANIC.txt), single volcano authority
(stratified 1/km2 cone with crater), new landforms (fissures/fumaroles/cinder), magma/lava seas.

## R3 — BARREN: PENDING

New reference brief: `References/Barren/barren_description.txt` + ref1..ref5.jpg (images not
opened). Identity per brief: dry barren badlands — cracked clay, gravel, sand dunes, sharp dry
rocks, deep wind-carved canyons; muted ochre / terracotta / grey / brown / faded sand; dust haze;
no water or rare very deep mini-oases. Old BARREN.md (airless grey moon) must be rewritten.
