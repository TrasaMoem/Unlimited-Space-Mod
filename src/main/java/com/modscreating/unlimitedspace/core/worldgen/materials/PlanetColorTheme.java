package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateArchetype;
import com.modscreating.unlimitedspace.core.worldgen.profile.TemperatureBand;

import java.util.List;

/**
 * PLANETARY COLOR THEME (R21) — the planet's global visual palette.
 *
 * <p>This is the key to "one planet = one look". A theme is a weighted visual hierarchy over
 * {@link MaterialVisualRole}s:
 *
 * <pre>
 * dominant  (70–85% of the surface) — the planet's common rock
 * secondary (10–25%)                — regional geology
 * accent    (1–5%)                  — rare formations
 * rare      (&lt;1–2%)                 — controlled exceptions
 * </pre>
 *
 * <p>Vanilla blocks are never banned — ice worlds use ice/calcite/pale stone, hot worlds use
 * basalt/blackstone/terracotta — they are simply CHOSEN BY THEME through the weights.
 *
 * <p>Pure domain: no Minecraft types. Theme selection is deterministic from the climate.
 */
public enum PlanetColorTheme {

    /**
     * Pale blue / cyan / blue-gray / white world.
     *
     * <p>PROG RUN 4 — THE SUPPORTING ROLES. The vector was dominated by {@code FROZEN 4.0} against a
     * {@code 1.6} admission threshold, so it admitted exactly two roles (FROZEN and PALE_STONE) and
     * an ice world could therefore paint at most two kinds of block through the gated paths. The
     * measured consequence was a flat white-grey shell of 3 materials.
     *
     * <p>Physically, an ice world is not one colour: it is snow and firn, blue glacial ice, DARK ROCK
     * where the ice is scoured away, pale evaporite / carbonate flats, and crystalline ice. The
     * reference frame for this family shows precisely that - a snow-covered range with dark rock
     * bands and blue-ice water. So {@code DARK_STONE 1.7}, {@code CRYSTALLINE 1.7} and
     * {@code STONE 1.8} are raised above the threshold and {@code ORGANIC} / {@code GRANULAR} are
     * LOWERED below it (a cryosphere has no soil and no sand). FROZEN stays the dominant role, so the
     * language is still unmistakably an ice language.
     */
    ICE_THEME(1.8, 2.2, 1.7, 0.15, 0.35, 0.55, 1.7, 4.0, 0.7, 0.55, 0.2, 0.3),
    /**
     * Charcoal / red-orange / brown-red volcanic world.
     *
     * <p>PROG RUN 4: {@code CHEMICAL 1.1 -> 1.5} and {@code LUMINOUS 0.7 -> 1.5}. A hot world's own
     * surface language includes its fumarole precipitate and its glow; at the old weights both sat
     * below the {@code 1.36} admission threshold, so a volcanic planet could not paint sulfur or
     * luminite at all and read as plain basalt.
     */
    // PROG RUN 4: `STONE 1.4 -> 1.28`, i.e. just UNDER the 1.36 admission threshold. Measured in
    // game on VOLCANIC_system_0000_planet_00 at (2592,-3936): the column census read
    //   minecraft:tuff 83.7%  minecraft:basalt 16.3%
    // - a pale grey TUFF plateau, because `van.tuff` carries the STONE visual role and 1.4 >= 1.36
    // admitted it, while the basalt that the planet is actually made of took the remainder. A
    // volcanic crust is dark; `van.tuff` stays fully legal through the province and zone paths
    // (where a tuff plain is real geology), it simply may not outvote basalt in the variant layer.
    HOT_THEME(1.28, 0.4, 3.4, 2.6, 0.5, 0.6, 0.4, 0.05, 1.3, 0.05, 1.5, 1.5),
    /**
     * Tan / pale-orange / cream desert world.
     *
     * <p>PROG RUN 4: {@code PALE_STONE 1.4 -> 1.15}. With the surface constraint in place this theme
     * finally reaches the desert worlds, and at 1.4 it admitted calcite - which the palette had
     * already resolved as the SECONDARY surface - and the measured desert became <b>33.5%
     * van.calcite</b>: a third of the erg painted flat pale grey, i.e. exactly the "large grey areas
     * with hard colour boundaries" the run asks to remove. A limestone bench belongs on a desert as a
     * regional outcrop, not as a third of the ground, so it is placed just under the 1.28 admission
     * threshold and stays available through the province/zone path where it is geologically earned.
     * {@code RED_ROCK 2.4} and {@code STONE 1.6} are what give the desert its ochre bands and its
     * grey rock, which is the pair the reference frames actually show.
     */
    DESERT_THEME(1.6, 1.15, 0.8, 2.4, 0.4, 0.3, 0.3, 0.05, 3.2, 0.4, 0.2, 0.6),
    /** Blue / teal / cyan water world. */
    OCEANIC_THEME(3.0, 1.2, 1.0, 0.5, 0.4, 0.4, 0.5, 0.4, 2.2, 2.0, 0.2, 0.4),
    /** Violet / cyan / deep-blue exotic crystal world. */
    ALIEN_CRYSTAL_THEME(2.0, 1.0, 1.6, 0.3, 0.5, 1.4, 3.2, 0.3, 0.8, 0.3, 1.2, 0.5),
    /** White / cream / pale-gray salt & evaporite world. */
    SALT_THEME(1.5, 3.6, 0.5, 0.2, 0.3, 0.3, 0.6, 0.4, 2.4, 0.8, 0.2, 1.0),
    /** Balanced temperate world: mixed stone / soil / sediment. */
    TEMPERATE_THEME(3.0, 1.2, 1.0, 0.8, 0.5, 0.3, 0.4, 0.3, 1.8, 2.2, 0.2, 0.4),
    /**
     * Ash / soot / cinder volcanic world.
     *
     * <p>PROG RUN 4: {@code GRANULAR 1.6 -> 0.5} and {@code STONE 1.4 -> 1.8}. Measured defect: at the
     * old weights this theme ADMITTED {@code GRANULAR} (1.6 against a 1.44 threshold) on an ash world
     * and REJECTED {@code STONE} (1.4), i.e. it welcomed sand onto a volcanic crust and refused
     * competent tuff. The granular language belongs to the desert and the ocean, never to an ash
     * field; {@code METALLIC} and {@code GLASSY} are raised because an ash world really does carry
     * obsidian, impact glass and mineral rock.
     */
    ASHEN_THEME(1.8, 0.4, 3.6, 0.8, 1.5, 1.5, 0.4, 0.05, 0.5, 0.05, 1.5, 1.8),
    /**
     * R2 BARREN BADLANDS: muted dusty ochre / terracotta / grey / brown / faded sand.
     *
     * <p>Weight order = STONE, PALE_STONE, DARK_STONE, RED_ROCK, METALLIC, GLASSY, CRYSTALLINE,
     * FROZEN, GRANULAR, ORGANIC, LUMINOUS, CHEMICAL. RED_ROCK (terracotta + coloured terracotta)
     * and GRANULAR (sandstone, sand, red sand, gravel) dominate; PALE_STONE (salt crust, pale
     * terracotta) is admitted as the grey tone; STONE (1.0) and DARK_STONE (0.15) sit BELOW the
     * 0.40 * 3.6 = 1.44 admission threshold, so plain stone and astral basalt can no longer be
     * painted as the Barren blanket through the variant layer.
     */
    // WG PASS C (R2 BARREN): repurposed from the old striped-badlands theme into the muted
    // HARDPAN theme. Packed clay / salt crust / sandstone / packed mud (GRANULAR 3.4, PALE_STONE
    // 3.2) lead; muted flat terracotta / rustrock (RED_ROCK 1.9) and impactite (GLASSY 1.45) are
    // admitted as flat hardpan shades; plain STONE (0.30) and DARK_STONE (0.05) sit far below the
    // 1.36 admission threshold so stone / astral basalt can never be the open surface.
    BADLANDS_THEME(0.30, 3.2, 0.05, 1.9, 0.30, 1.45, 0.05, 0.05, 3.4, 0.05, 0.10, 0.40);

    public static final PlanetColorTheme[] VALUES = values();

    // weight order = MaterialVisualRole ordinal order:
    // STONE, PALE_STONE, DARK_STONE, RED_ROCK, METALLIC, GLASSY,
    // CRYSTALLINE, FROZEN, GRANULAR, ORGANIC, LUMINOUS, CHEMICAL
    private final double[] weights;

    PlanetColorTheme(double... weights) {
        if (weights.length != MaterialVisualRole.values().length) {
            throw new IllegalArgumentException(
                    "theme weight vector must cover every MaterialVisualRole");
        }
        this.weights = weights.clone();
    }

    /** Theme weight for a visual role in [0, 4+] (higher = more on-theme). */
    public double weightFor(MaterialVisualRole role) {
        if (role == null) return 0.5;
        return weights[role.ordinal()];
    }

    /** The dominant (highest-weight) visual role of the theme. */
    public MaterialVisualRole dominantRole() {
        int best = 0;
        for (int i = 1; i < weights.length; i++) {
            if (weights[i] > weights[best]) best = i;
        }
        return MaterialVisualRole.values()[best];
    }

    /**
     * LEGACY (pre-R23): archetype-only ranking, kept for reference and for old call sites.
     *
     * <p>R23/T-3 replaced the authority: use {@link #rankedFor(TemperatureBand)} — the canonical
     * thermal band — as the filter. This method is NOT consulted by the pipeline any more.
     */
    public static List<PlanetColorTheme> rankedFor(ClimateArchetype climate) {
        return switch (climate) {
            case FROZEN, EXTREME_COLD -> List.of(ICE_THEME, SALT_THEME, ALIEN_CRYSTAL_THEME);
            case COLD -> List.of(ICE_THEME, TEMPERATE_THEME, SALT_THEME);
            case TEMPERATE, VARIABLE, STORMY -> List.of(
                    TEMPERATE_THEME, OCEANIC_THEME, ALIEN_CRYSTAL_THEME);
            case OCEANIC -> List.of(OCEANIC_THEME, TEMPERATE_THEME, SALT_THEME);
            case TROPICAL -> List.of(TEMPERATE_THEME, OCEANIC_THEME, ALIEN_CRYSTAL_THEME);
            case ARID, HYPERARID -> List.of(DESERT_THEME, SALT_THEME, HOT_THEME);
            case HOT -> List.of(HOT_THEME, DESERT_THEME, ASHEN_THEME);
            case EXTREME_HOT -> List.of(ASHEN_THEME, HOT_THEME, DESERT_THEME);
        };
    }

    /** Debug label, e.g. {@code ICE_THEME[frozen]}. */
    public String label() {
        return name() + "[" + dominantRole().name().toLowerCase(java.util.Locale.ROOT) + "]";
    }

    /**
     * R23 (E-1): may this visual role appear as a LOCAL ecology variation of the theme?
     * A role at least 40% as weighted as the dominant one stays inside the planet's color
     * language; weaker roles must not retint the surface from the sub-biome layer.
     *
     * <p>PROG RUN 4 — THE EPSILON. The comparison is a ratio between two catalogue constants, and
     * {@code 0.40 * 3.00} evaluates to {@code 1.2000000000000002} in binary floating point. A theme
     * that weights a role at exactly {@code 0.40 * dominant} was therefore REJECTED by a rounding
     * artefact: measured on the real world {@code ROCKY_system_0002_planet_01}, {@code
     * TEMPERATE_THEME} refused {@link MaterialVisualRole#PALE_STONE} at {@code 1.20} against a
     * {@code 1.20} threshold, so limestone / calcite could never be painted on the very worlds whose
     * reference is a layered pale canyon. The tolerance is one part in a billion - far below any
     * weight difference that carries meaning - so it changes exactly the boundary case it names and
     * nothing else.
     */
    public boolean admits(MaterialVisualRole role) {
        if (role == null) return false;
        return weightFor(role) + ADMIT_EPSILON >= ADMIT_RATIO * weightFor(dominantRole());
    }

    /** The share of the dominant weight a role must reach to stay in the planet's language. */
    public static final double ADMIT_RATIO = 0.40;
    /** Floating-point tolerance of the {@link #admits} ratio, see the method comment. */
    private static final double ADMIT_EPSILON = 1.0e-9;

    // ------------------------------------------------------- PROG RUN 4: the SURFACE identity

    /**
     * PROG RUN 4 — THE SURFACE CLASS IS THE PLANET'S COLOUR IDENTITY.
     *
     * <h2>The defect this method exists to remove</h2>
     * Before this pass the theme was selected from {@code (temperature band, climate archetype,
     * seed)} alone, and {@link PlanetSurface} was never consulted. The band and the climate are both
     * DERIVED quantities, so the visual language could contradict the identity the planet had
     * already declared. Measured on the six panel worlds at seed 19234:
     *
     * <pre>
     *   ICE      system_0000_planet_03  SOLID_ICE   band=COLD     -> TEMPERATE_THEME
     *           FROZEN weight 0.30 vs threshold 1.20  =>  EVERY frozen material REJECTED.
     *           The world's PRIMARY/SECONDARY/MOUNTAIN variant tables hold 13 frozen candidates
     *           (snow, packed ice, blue ice, froststone, cryoclast, frost soil) and not one of
     *           them could be painted; the panel showed a flat grey-white shell.
     *
     *   VOLCANIC system_0000_planet_00  SOLID_VOLCANIC band=HOT    -> DESERT_THEME
     *           DARK_STONE 0.80 vs 1.28  =>  EVERY basaltic material REJECTED (astral basalt,
     *           basalt, blackstone, cinderstone, tuff). The only roles DESERT_THEME admitted were
     *           GRANULAR, RED_ROCK and PALE_STONE, i.e. sand, rust rock and salt crust - on a
     *           volcanic planet. That is precisely the "material in the wrong geological role"
     *           failure the run forbids, and it is where the missing materials went.
     *
     *   DESERT   system_0005_planet_01  SOLID_DESERT band=TEMPERATE -> TEMPERATE_THEME
     *           ORGANIC 2.20 ADMITTED on an arid world (grass / dirt could be painted) while
     *           RED_ROCK 0.80 and PALE_STONE 1.20 were REJECTED (terracotta, rust rock, calcite),
     *           which is why the desert measured as a single flat sand colour.
     * </pre>
     *
     * <h2>The rule</h2>
     * The surface class names the language; the thermal band and the climate archetype choose the
     * VARIETY inside it. This method is that ordered language, and it is a constant of the build, so
     * the result is still a pure function of the world seed.
     */
    public static List<PlanetColorTheme> rankedForSurface(PlanetSurface surface) {
        if (surface == null) return List.of(VALUES);
        return switch (surface) {
            // A cryosphere speaks ice: white, pale stone, blue ice.
            case SOLID_ICE -> List.of(ICE_THEME, SALT_THEME, ALIEN_CRYSTAL_THEME);
            // A volcanic crust speaks dark basalt and fumarole precipitate.
            case SOLID_VOLCANIC -> List.of(HOT_THEME, ASHEN_THEME, ALIEN_CRYSTAL_THEME);
            // An erg speaks sand, ferruginous rock and evaporite.
            case SOLID_DESERT -> List.of(DESERT_THEME, SALT_THEME, HOT_THEME);
            // A biosphere speaks soil and stone.
            case SOLID_FOREST -> List.of(TEMPERATE_THEME, OCEANIC_THEME, SALT_THEME);
            // A water world speaks carbonate platform, sediment and stone.
            case OCEANIC -> List.of(OCEANIC_THEME, TEMPERATE_THEME, SALT_THEME);
            // A bare rocky shell speaks stone, with crystal and evaporite as regional geology.
            //
            // PROG RUN 4: DESERT_THEME belongs here too. Measured regression: a hot, arid, IRON-RICH
            // rocky world (`MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext`, temp
            // 0.70, humidity 0.08, metallicity 0.80) lost every red material, because the surface
            // list offered only stone-dominant themes and `RED_ROCK 0.80` is below TEMPERATE's 1.20
            // admission threshold. A ferruginous regolith on an arid rocky world is real geology and
            // the catalogue's own `redDustContext` gate already decides when it is allowed; the theme
            // must not veto it a second time.
            case SOLID_ROCKY -> List.of(TEMPERATE_THEME, DESERT_THEME, ALIEN_CRYSTAL_THEME,
                    SALT_THEME);
            // R2 BARREN BADLANDS: the badlands theme leads; the desert (dune patches) and the
            // hot (dry volcanic-field) themes stay as climate variants of the same language.
            case SOLID_BARREN -> List.of(BADLANDS_THEME, DESERT_THEME, HOT_THEME);
            case GASEOUS -> List.of(VALUES);
        };
    }

    /**
     * PROG RUN 4 — the ONE visual role the surface class cannot exist without.
     *
     * <p>This is the hard half of the constraint above: a theme that cannot even admit this role is
     * not a candidate for this planet, whatever the band or the climate say. It is deliberately a
     * single role per surface - the identity's minimum, not a full palette - so the themes inside a
     * language still differ substantially from one another.
     */
    public static MaterialVisualRole requiredRole(PlanetSurface surface) {
        if (surface == null) return null;
        return switch (surface) {
            case SOLID_ICE -> MaterialVisualRole.FROZEN;
            case SOLID_VOLCANIC -> MaterialVisualRole.DARK_STONE;
            case SOLID_DESERT -> MaterialVisualRole.GRANULAR;
            case SOLID_FOREST -> MaterialVisualRole.ORGANIC;
            case OCEANIC -> MaterialVisualRole.GRANULAR;
            case SOLID_ROCKY -> MaterialVisualRole.STONE;
            // WG PASS C (R2 BARREN): packed clay / sandstone / mud (GRANULAR) is the hardpan
            // identity's minimum colour language (cracked clay is GRANULAR).
            case SOLID_BARREN -> MaterialVisualRole.GRANULAR;
            case GASEOUS -> null;
        };
    }


    // ------------------------------------------------------------------ R23 (T-3) authority

    /**
     * R23 (T-3): themes whose DOMINANT visual role is thermally legitimate for a thermal band.
     *
     * <p>The band of the planet's CANONICAL temperature is a HARD filter: a cryogenic world can
     * never dominate with {@code RED_ROCK} or {@code LUMINOUS}, an inferno world can never
     * dominate with {@code FROZEN} ice. Within the allowed set the planet keeps real variety.
     */
    public static List<PlanetColorTheme> rankedFor(TemperatureBand band) {
        if (band == null) return List.of(TEMPERATE_THEME, OCEANIC_THEME, ALIEN_CRYSTAL_THEME);
        return switch (band) {
            case FROZEN -> List.of(ICE_THEME, SALT_THEME, ALIEN_CRYSTAL_THEME);
            case COLD -> List.of(ICE_THEME, TEMPERATE_THEME, SALT_THEME);
            case TEMPERATE -> List.of(TEMPERATE_THEME, OCEANIC_THEME, ALIEN_CRYSTAL_THEME);
            case WARM -> List.of(TEMPERATE_THEME, DESERT_THEME, OCEANIC_THEME);
            case HOT -> List.of(DESERT_THEME, ASHEN_THEME, ALIEN_CRYSTAL_THEME);
            case INFERNO -> List.of(HOT_THEME, ASHEN_THEME, DESERT_THEME);
        };
    }

    /** R23: the climate archetype's favourite theme — only used as a tie-break INSIDE the band. */
    private static PlanetColorTheme climatePreference(ClimateArchetype climate) {
        if (climate == null) return null;
        return switch (climate) {
            case FROZEN, EXTREME_COLD -> ICE_THEME;
            case COLD -> ICE_THEME;
            case OCEANIC, TROPICAL, STORMY -> OCEANIC_THEME;
            case ARID, HYPERARID -> DESERT_THEME;
            case HOT, EXTREME_HOT -> ASHEN_THEME;
            case VARIABLE -> ALIEN_CRYSTAL_THEME;
            case TEMPERATE -> TEMPERATE_THEME;
        };
    }

    /**
     * R23 (T-3) CANONICAL selection: {@code TemperatureBand -> allowed themes} (hard filter),
     * {@code ClimateArchetype -> flavour} (promotes one allowed theme), {@code seed -> variant}.
     */
    /**
     * V3.2: the PHYSICS admissibility of a theme, independent of the thermal band ranking.
     *
     * <p>{@link #rankedFor(TemperatureBand)} answers "which themes fit this band"; this answers
     * "can this planet physically carry this visual language at all". The selection below
     * intersects the two, so a forbidden combination can never be drawn - not even by the 15%
     * "variety" branch, which is drawn from the SAME admissible set.
     */
    public static boolean physicallyAdmissible(PlanetColorTheme theme, TemperatureBand band,
                                               PlanetAdmissibility adm, double humidity) {
        if (theme == null || adm == null) return false;
        if (adm.isGaseous()) return false;
        return switch (theme) {
            // Violet crystal world: a cold-to-mild, crystal-rich crust. NOT on a cryosphere
            // (that is the ice language) and NOT on a hot or inferno world (molten, not crystalline).
            case ALIEN_CRYSTAL_THEME -> (band == TemperatureBand.TEMPERATE
                    || band == TemperatureBand.WARM || band == TemperatureBand.COLD)
                    && adm.crystalFieldsPossible();
            // Sand language: an arid, not-molten surface.
            case DESERT_THEME -> adm.aridCompatible() && band != TemperatureBand.INFERNO;
            // Ash / soot / cinder: requires a real volcanic or geothermal drive.
            case ASHEN_THEME -> adm.volcanicTerrainPossible();
            // Molten language: the hot half of the spectrum with a real volcanic drive.
            case HOT_THEME -> band != null && band.isHot() && adm.volcanicTerrainPossible();
            // Ice language: needs a genuinely frozen surface.
            case ICE_THEME -> adm.glacialTerrainPossible();
            // Evaporite language: needs a real water history.
            case SALT_THEME -> adm.saltPossible();
            // Water world: needs a liquid phase and a genuinely moist atmosphere.
            case OCEANIC_THEME -> adm.liquidWaterPossible() && humidity >= 0.35;
            // Balanced temperate language: any solid, non-molten surface.
            case TEMPERATE_THEME -> band != TemperatureBand.INFERNO;
            // R2 BARREN BADLANDS: a dry, dusty badlands surface - any solid, non-inferno world
            // that is not an ocean (the Barren identity itself gates the surface class).
            case BADLANDS_THEME -> band != TemperatureBand.INFERNO
                    && !(adm.liquidWaterPossible() && humidity >= 0.35);
        };
    }

    /**
     * V3.2 CANONICAL selection: {@code TemperatureBand -> allowed themes} intersected with
     * {@code PlanetAdmissibility + humidity -> physically admissible themes}, then
     * {@code ClimateArchetype} promotes one of the survivors and the seed picks between them.
     *
     * <p>The climate-preferred theme is taken with {@link #CLIMATE_PREFERENCE_WEIGHT} probability
     * and the remainder is drawn from the SAME admissible set, so a forbidden theme is never
     * returned - there is no random escape hatch.
     */
    public static PlanetColorTheme select(TemperatureBand band, ClimateArchetype climate,
                                          long planetSeed, PlanetAdmissibility adm, double humidity) {
        return select(band, climate, planetSeed, adm, humidity, null);
    }

    /**
     * PROG RUN 4 — THE SURFACE-AWARE SELECTION. The production entry point.
     *
     * <p>It differs from the band-only overload in exactly three places, each of them a measured
     * defect (see {@link #rankedForSurface}):
     * <ol>
     *   <li><b>the candidate list</b> comes from the planet's {@link PlanetSurface} language instead
     *       of from {@code rankedFor(band)}. The band is a derived quantity; the surface class is the
     *       identity. {@code physicallyAdmissible} is still applied unchanged, so no theme that the
     *       planet's physics forbids can be returned;</li>
     *   <li><b>the required role</b> of the identity ({@link #requiredRole}) narrows the survivors to
     *       the themes that can actually admit it;</li>
     *   <li><b>the preferred theme</b> is the surface language's canonical first theme, so a
     *       cryosphere is an ice world and a volcanic crust is a dark world; the climate archetype
     *       only decides when the surface has no canonical theme left.</li>
     * </ol>
     *
     * <p>Nothing about the determinism changes: the candidate order is a constant of the build, the
     * preference is a constant, and the draw is the same {@code Seeds.derive(planetSeed, ...)} slot.
     * The same {@code (seed, id)} still produces the same theme.
     */
    public static PlanetColorTheme select(TemperatureBand band, ClimateArchetype climate,
                                          long planetSeed, PlanetAdmissibility adm, double humidity,
                                          PlanetSurface surface) {
        List<PlanetColorTheme> candidates = surface == null ? rankedFor(band) : rankedForSurface(surface);
        List<PlanetColorTheme> allowed = new java.util.ArrayList<>();
        for (PlanetColorTheme t : candidates) {
            if (surface == null ? physicallyAdmissible(t, band, adm, humidity)
                    : physicallyAdmissibleIgnoringBandRank(t, band, adm, humidity)) {
                allowed.add(t);
            }
        }
        // ---- the identity's REQUIRED role: a theme that cannot admit it is not a candidate ----
        MaterialVisualRole required = requiredRole(surface);
        if (required != null) {
            List<PlanetColorTheme> speaking = new java.util.ArrayList<>();
            for (PlanetColorTheme t : allowed) {
                if (t.admits(required)) speaking.add(t);
            }
            if (!speaking.isEmpty()) allowed = speaking;
        }
        // A deterministic, documented fallback: never empty, never a forbidden theme.
        if (allowed.isEmpty()) {
            for (PlanetColorTheme t : candidates) {
                if (adm == null || !adm.isGaseous()) {
                    allowed.add(t);
                    break;
                }
            }
            if (allowed.isEmpty()) allowed.add(TEMPERATE_THEME);
        }
        // ---- the PREFERRED theme: the surface language's canonical first choice ----
        // The surface's CANONICAL theme is its first ranked entry - except for the two surfaces that
        // genuinely have no single colour language. A rocky or barren shell can be grey, ochre or
        // crystalline, so there the CLIMATE decides which of its admissible themes leads; the
        // surface constraint is still enforced above by `requiredRole`, so the choice can never
        // leave the surface's language.
        // R2 BARREN BADLANDS: Barren now has its own canonical badlands theme, so it is no longer
        // excluded from the canonical first-theme preference (only SOLID_ROCKY stays climate-led).
        boolean canonical = surface != null && surface != PlanetSurface.SOLID_ROCKY;
        PlanetColorTheme preferred = canonical && allowed.contains(rankedForSurface(surface).get(0))
                ? rankedForSurface(surface).get(0)
                : climatePreference(climate);
        if (preferred != null && allowed.remove(preferred)) allowed.add(0, preferred);
        if (allowed.size() == 1) return allowed.get(0);
        double pick = Seeds.fraction(Seeds.derive(planetSeed, "us.material.theme"), 99501L);
        if (pick < CLIMATE_PREFERENCE_WEIGHT) return allowed.get(0);
        int idx = 1 + (int) Math.min(allowed.size() - 2L,
                (long) Math.floor((pick - CLIMATE_PREFERENCE_WEIGHT)
                        / (1.0 - CLIMATE_PREFERENCE_WEIGHT) * (allowed.size() - 1)));
        return allowed.get(idx);
    }

    /**
     * PROG RUN 4 — {@link #physicallyAdmissible} WITHOUT the band-ranking veto.
     *
     * <p>{@code rankedFor(TemperatureBand)} is a heuristic ordering that was written before the
     * surface class was consulted, and it omits legitimate combinations. Measured case: {@code
     * DESERT_THEME} is ranked only for WARM and HOT, yet a {@code SOLID_DESERT} world at the
     * TEMPERATE band is a perfectly ordinary arid planet ({@code DESERT_system_0005_planet_01}:
     * 0.4522, humidity 0.25) - and it was being denied the one theme that speaks sand, ferruginous
     * rock and evaporite, receiving {@code TEMPERATE_THEME} instead, which admitted grass and
     * refused every red rock on an erg.
     *
     * <p>So this variant applies every physics rule of {@link #physicallyAdmissible} and drops ONLY
     * the band-membership clause. The theme still cannot be one the planet physically cannot carry:
     * an ice language still requires {@code glacialTerrainPossible}, a molten one still requires a
     * volcanic drive and a hot band, a water world still requires a liquid phase.
     */
    public static boolean physicallyAdmissibleIgnoringBandRank(PlanetColorTheme theme,
                                                              TemperatureBand band,
                                                              PlanetAdmissibility adm,
                                                              double humidity) {
        if (theme == null || adm == null) return false;
        if (adm.isGaseous()) return false;
        return switch (theme) {
            case ALIEN_CRYSTAL_THEME -> adm.crystalFieldsPossible();
            case DESERT_THEME -> adm.aridCompatible() && band != TemperatureBand.INFERNO;
            case ASHEN_THEME -> adm.volcanicTerrainPossible();
            case HOT_THEME -> band != null && band.isHot() && adm.volcanicTerrainPossible();
            case ICE_THEME -> adm.glacialTerrainPossible();
            case SALT_THEME -> adm.saltPossible();
            case OCEANIC_THEME -> adm.liquidWaterPossible() && humidity >= 0.35;
            case TEMPERATE_THEME -> band != TemperatureBand.INFERNO;
            case BADLANDS_THEME -> band != TemperatureBand.INFERNO;
        };
    }

    /**
     * V3.2: probability that the climate-preferred (admissible) theme wins. The remaining share is
     * still drawn exclusively from admissible themes, so variety is preserved without ever
     * allowing an incoherent palette.
     */
    public static final double CLIMATE_PREFERENCE_WEIGHT = 0.85;

    /** R23 (T-3) CANONICAL selection (band-only, no admissibility available). */
    public static PlanetColorTheme select(TemperatureBand band, ClimateArchetype climate,
                                          long planetSeed) {
        return select(band, climate, planetSeed, PlanetAdmissibility.PERMISSIVE, 1.0);
    }

    /**
     * R23: whether this theme can dominate a planet of the given thermal band — the invariant the
     * diagnostics and tests assert (a frozen planet never dominates with a hot palette).
     */
    public boolean fitsBand(TemperatureBand band) {
        return rankedFor(band).contains(this);
    }

    /**
     * LEGACY (pre-R23) selection by climate archetype only.
     *
     * @deprecated R23/T-3: the archetype is no longer the authority — the canonical thermal band
     *     is. Delegates to {@link #select(TemperatureBand, ClimateArchetype, long)} with the band
     *     of the archetype's own baseline so old call sites stay deterministic.
     */
    @Deprecated
    public static PlanetColorTheme select(ClimateArchetype climate, long planetSeed) {
        TemperatureBand band = TemperatureBand.of(
                climate == null ? 0.5 : climate.baseTemperature());
        return select(band, climate, planetSeed);
    }
}
