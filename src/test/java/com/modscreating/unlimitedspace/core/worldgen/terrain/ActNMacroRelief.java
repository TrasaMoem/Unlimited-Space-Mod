package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroGeography;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetaryEnvironment;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-N N2a - MACRO-RELIEF PRODUCER MAP (measured, production untouched).
 *
 * <p>ACT-L asserted a "double funding of the macro scale": the V3 LEVEL 0 term
 * ({@code ElevationScratch.continental}, measured P90-P10 16.360) anti-correlated with the legacy
 * shaper skeleton (r = -0.443) and was assumed to be added into the final height. This harness
 * PROVES or DISPROVES that on the CURRENT tree by reading the ACTUAL production height
 * ({@link TerrainShaper#sampleInto}) and re-deriving every term that is added to it.
 *
 * <p>The decisive fact it measures: {@code TerrainShaper.sampleInto} does {@code y += delta()},
 * and {@link ElevationScratch#delta()} returns {@code tectonic + landform + hydrology} - it does
 * NOT include {@code continental}. So the V3 LEVEL 0 term is computed on every column but is NOT
 * folded into the composed height; only LEVEL 1-3 are. If that holds numerically, the "two
 * producers cancelling" story of ACT-L was an artefact of the decomposition harness, not a property
 * of the runtime height - and no production change can be justified by it.
 *
 * <p>For the same columns it also decomposes the LEGACY skeleton into its NAMED members (global
 * dome, mountain core/band, valley, basin, province bias/uplift, craters, calderas, spire, lava,
 * canyon, mega-gully, slump, landforms, hills, medium, local), each with its own P90-P10 span and
 * its Pearson r with the final height. That names the REAL lever behind a flat world.
 *
 * <p>MEASUREMENT ONLY - no production file is modified. Writes docs/diag/actn-N2-macro.txt.
 */
@Tag("audit")
class ActNMacroRelief {

    private static final long[] SEEDS = {19234L, 19251L, 403244903253430305L};
    private static final int GRID = 100;
    private static final int STEP = 160;
    private static final int MAX_SYSTEMS = 64;

    private record World(PlanetId id, TerrainShaper shaper, ElevationField elevation,
                         PlanetReliefProfile relief, MacroGeography geography,
                         PlanetPhysicalProfile phys, PlanetWorldgenProfile profile,
                         TerrainArchetypeSelector.ArchetypePair pair,
                         ProvinceTerrainModifier mods, LandformField landforms,
                         long fieldSeed, long elevSeed, double A, double baseHeight) {
    }

    private static final String[] KEYS = {
            "global_dome", "province_bias", "mountain_core", "mountain_band", "valley",
            "legacy_basin", "uplift_bias", "craters", "calderas", "crystal_ridge", "spire",
            "lava", "canyon", "mega_gully", "slump", "landforms",
            "V3_tectonic", "V3_landform", "V3_hydrology", "hills", "medium", "local",
            "V3_LEVEL0_continental", "closure_error"};
    private static final int K_GLOB = 0, K_PBIAS = 1, K_CORE = 2, K_BAND = 3, K_VALLEY = 4,
            K_BASIN = 5, K_UPLIFT = 6, K_CRAT = 7, K_CALD = 8, K_CRYST = 9, K_SPIRE = 10,
            K_LAVA = 11, K_CANYON = 12, K_GULLY = 13, K_SLUMP = 14, K_LANDF = 15,
            K_TECT = 16, K_LANDFM = 17, K_HYDRO = 18, K_HILLS = 19, K_MED = 20, K_LOCAL = 21,
            K_L0 = 22, K_CLOSE = 23;

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTN] " + s);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static double p(double[] s, double q) {
        double pos = q * (s.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(s.length - 1, lo + 1);
        double fr = pos - lo;
        return s[lo] * (1.0 - fr) + s[hi] * fr;
    }

    private static double span(double[] v) {
        double[] s = v.clone();
        java.util.Arrays.sort(s);
        return p(s, 0.90) - p(s, 0.10);
    }

    private static double mean(double[] v) {
        double t = 0;
        for (double d : v) t += d;
        return t / Math.max(1, v.length);
    }

    private static double pearson(double[] a, double[] b) {
        double ma = mean(a), mb = mean(b), sab = 0, saa = 0, sbb = 0;
        for (int i = 0; i < a.length; i++) {
            double da = a[i] - ma, db = b[i] - mb;
            sab += da * db; saa += da * da; sbb += db * db;
        }
        return (saa <= 0 || sbb <= 0) ? 0.0 : sab / Math.sqrt(saa * sbb);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static double smoothstep01(double t) {
        double c = clamp01(t);
        return c * c * (3.0 - 2.0 * c);
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static double erosionOf(World w, int x, int z, double eroBias) {
        double eroField = GlobalTerrainFields.erosionField(w.fieldSeed() + 0x7L, x, z);
        double eroProfile = w.phys().erosion();
        return clamp01(0.45 * eroProfile + 0.40 * eroField + 0.35 * (eroBias - 0.5));
    }

    private static double globalDome(World w, int x, int z, double A, double contBias) {
        double cont = GlobalTerrainFields.continentalness(w.fieldSeed(), x, z);
        cont = clamp01(cont + (contBias - 0.5) * 0.7);
        double gShape = (cont - 0.5) * 2.0;
        double global = A * 1.30 * Math.signum(gShape) * Math.pow(Math.abs(gShape), 1.4);
        global -= A * 1.1 * Math.max(0.0, 0.5 - contBias);
        return global;
    }

    private static double hills(World w, int x, int z, double A, double ero, MacroSample macro) {
        double h = GlobalTerrainFields.fbm2(w.fieldSeed() + 0xEL, x, z,
                1.0 / PlanetReliefProfile.HILL_WAVELENGTH) - 0.5;
        double hillShare = w.relief().hillAmplitudeShare(ero) * macro.hillMultiplier;
        hillShare = clamp(hillShare, PlanetReliefProfile.HILL_SHARE_MIN,
                PlanetReliefProfile.HILL_SHARE_MAX);
        double hillAmp = A * hillShare;
        double hills01 = clamp01((hillShare - PlanetReliefProfile.HILL_SHARE_MIN)
                / (PlanetReliefProfile.HILL_SHARE_MAX - PlanetReliefProfile.HILL_SHARE_MIN));
        return 2.0 * hillAmp * (0.15 + 0.85 * hills01) * h;
    }

    /** Fill layer[*][i] with every named term of the production height at (x,z); sh holds result. */
    private static void decompose(World w, int x, int z, TerrainShaperScratch sh,
                                  ElevationScratch el, MacroSample macro, double[][] layer, int i) {
        w.shaper().sampleInto(x, z, sh);
        w.elevation().sampleInto(x, z, el);
        double A = w.A();
        double base = w.baseHeight();
        var grammar = w.pair().blended();
        var sig = w.shaper().signature();
        var ctx = w.shaper().provinceContext(x, z);

        double named = 0.0;
        double global = globalDome(w, x, z, A, grammar.continentalBias());
        layer[K_GLOB][i] = global; named += global;

        double ero = erosionOf(w, x, z, grammar.erosionBias());
        var climate = w.profile().geology().climate();
        double localHum = climate != null ? climate.humidityAt(x, z) : 0.5;
        double humAffinity = 1.0 + 0.20 * (localHum - 0.5);
        double aridAffinity = 1.0 + 0.25 * (0.5 - localHum);

        w.geography().sample(x, z, macro);
        double localCoverage = macro.localMountainCoverage(w.relief().mountainCoverage());
        double widthMul = w.relief().archetype().rangeWidthMul();
        double sigRidge = sig == null ? 0.5 : sig.effectiveRidgeStrength();
        double tectGate = 0.95 + 0.05 * w.phys().tectonicActivity();
        double coverage = clamp01(localCoverage * (0.95 + 0.05 * sigRidge) * tectGate);
        double[] env = new double[2];
        MountainRangeField.envelopes(w.fieldSeed(), coverage, x, z, env);
        double core = env[0], wide = env[1];
        double band = clamp01(wide - core);
        double ridge = MountainRangeField.crest(w.fieldSeed(), widthMul, x, z);
        double crestSharp = sig == null ? 1.4 : sig.crestSharpness();
        double macroCore = A * 2.45 * core * (0.45 + 0.55 * Math.pow(ridge, crestSharp));
        double macroBand = A * 0.95 * band * (0.50 + 0.50 * ridge);
        layer[K_CORE][i] = macroCore; layer[K_BAND][i] = macroBand;
        named += macroCore + macroBand;

        double valleyField = TerrainFields.valleyNetwork(w.fieldSeed(), widthMul, x, z);
        double lowland = 1.0 - 0.8 * core;
        double valleyDepth = A * 1.05 * w.relief().archetype().valleyStrength()
                * humAffinity * (0.8 + 0.4 * ero) * (0.4 + 0.6 * lowland);
        double valley = -clamp01(valleyField * 0.55) * valleyDepth;
        layer[K_VALLEY][i] = valley; named += valley;

        double basinNoise = GlobalTerrainFields.basinField(w.fieldSeed() + 0xDL, x, z);
        double basinT = smoothstep01((basinNoise - 0.58) / 0.34);
        double legacyBasin = -A * 1.25 * grammar.basinStrength() * basinT;
        layer[K_BASIN][i] = legacyBasin; named += legacyBasin;

        ProvinceTerrainModifier.Sample s = w.mods() != null
                ? w.mods().sample(x, z) : ProvinceTerrainModifier.Sample.NEUTRAL;
        double rough = s.isNeutral() ? 1.0 : s.roughness();
        double up = s.isNeutral() ? 1.0 : clamp(s.uplift(), 0.80, 1.38);
        double carveAffinity = s.isNeutral() ? 1.0 : clamp(0.80 + 0.20 * s.carve(), 0.80, 1.20);
        double vs = PlanetaryEnvironment.verticalScale(w.phys().gravityClass());
        double gravityMul = clamp(0.85, 1.15, 1.0 + (vs - 1.0) * 0.6);
        double upliftBias = sig == null ? 0.5 : sig.upliftBias();

        double provBias = s.bias() * 0.026 /* TerrainShaper.BIAS_AMPLITUDE_SHARE */ * A;
        layer[K_PBIAS][i] = provBias; named += provBias;
        double upliftTerm = (upliftBias - 0.40) * A * 0.8;
        layer[K_UPLIFT][i] = upliftTerm; named += upliftTerm;
        named += (macroCore + macroBand + valley + legacyBasin) * (up * gravityMul - 1.0);

        double rim = sig == null ? 0.28 : sig.rimStrength();
        double peakMul = sig == null ? 0.20 : sig.centralPeakMul();
        double craterDensity = sig == null ? 0.0
                : clamp01(sig.effectiveCraterDensity() * grammar.craterFrequencyMul());
        double crat = 0.0;
        if (craterDensity > 0.0) {
            crat += TerrainFields.craterDeform2(w.fieldSeed() + 0x2A, x, z, 640,
                    craterDensity, A * 1.4, rim, peakMul);
            if (craterDensity > 0.22) {
                crat += TerrainFields.craterChainDeform(w.fieldSeed() + 0x6BL, x, z, 1280,
                        craterDensity, A * 1.1, rim, peakMul);
            }
        }
        layer[K_CRAT][i] = crat; named += crat;

        double volcStrength = clamp01((sig == null ? 0.0 : sig.effectiveVolcanicStrength())
                * grammar.volcanicStrengthMul());
        volcStrength = clamp01(volcStrength + (0.5 - 0.5 * volcStrength) * ctx.volcanicIntensity());
        double cald = volcStrength > 0.0
                ? TerrainFields.volcanicCalderaDeform(w.fieldSeed() + 0x3B, x, z, 512,
                        volcStrength, A * 1.6, rim) : 0.0;
        layer[K_CALD][i] = cald; named += cald;

        double cryst = ctx.crystalIntensity();
        double cRidge = cryst > 0.02
                ? TerrainFields.crystalRidgeField(w.fieldSeed() + 0x5EL, x, z, 0.65 * cryst, A * 0.9)
                : 0.0;
        layer[K_CRYST][i] = cRidge; named += cRidge;

        double spire = TerrainFields.spireField(w.fieldSeed() + 0x5D, x, z, 192, 0.6 * cryst, A);
        layer[K_SPIRE][i] = spire; named += spire;

        double lavaI = ctx.lavaIntensity();
        double lava = lavaI > 0.0
                ? lavaI * TerrainFields.lavaChannel(w.fieldSeed() + 0x0EA, x, z,
                        ContextUtils.volcanicChannelStrength(ctx, sig), A)
                : 0.0;
        layer[K_LAVA][i] = lava; named += lava;

        double canyonS = sig == null ? 0.0 : sig.effectiveCanyonStrength();
        double canyonStrength = clamp01(canyonS * (0.4 + 0.6 * ero) * carveAffinity)
                * (1.0 - lavaI);
        double canyon = 0.0;
        if (canyonStrength > 0.0) {
            double ridgeLine = GlobalTerrainFields.ridgeField(w.fieldSeed() + 0x9FL, x, z,
                    1.0 / 900.0, 400.0);
            if (ridgeLine > 0.958) {
                double channel = Math.pow((ridgeLine - 0.958) / 0.042, 1.5);
                canyon = -canyonStrength * A * 1.25 * (0.8 + 0.3 * ero) * channel;
            }
        }
        layer[K_CANYON][i] = canyon; named += canyon;

        double gullyDrive = w.landforms() == null ? 0.0 : w.landforms().budget().gully();
        double megaGullyStrength = clamp01(gullyDrive * (0.35 + 0.65 * ero)
                * carveAffinity * (0.75 + 0.35 * aridAffinity));
        double gully = megaGullyStrength > 0.06
                ? TerrainFields.megaGullyField(w.fieldSeed() + 0x66L, x, z,
                        megaGullyStrength, A * 0.48)
                : 0.0;
        layer[K_GULLY][i] = gully; named += gully;

        double slumpDrive = vs > 1.08 ? clamp01((vs - 1.08) / 0.27) : 0.0;
        double slump = (slumpDrive > 0.0 && basinT > 0.30)
                ? TerrainFields.slumpTerraceField(w.fieldSeed() + 0x6FL, x, z,
                        slumpDrive, A * 0.30, basinT)
                : 0.0;
        layer[K_SLUMP][i] = slump; named += slump;

        double landforms = w.landforms() != null ? w.landforms().deltaAt(x, z, A) : 0.0;
        layer[K_LANDF][i] = landforms; named += landforms;

        layer[K_TECT][i] = el.tectonic; named += el.tectonic;
        layer[K_LANDFM][i] = el.landform; named += el.landform;
        layer[K_HYDRO][i] = el.hydrology; named += el.hydrology;

        double hills = hills(w, x, z, A, ero, macro);
        layer[K_HILLS][i] = hills; named += hills;

        double medium = GlobalTerrainFields.fbm2(w.fieldSeed() + 0x88L, x, z, 1.0 / 150.0) - 0.5;
        double med = rough * A * 0.35 * medium;
        layer[K_MED][i] = med; named += med;

        double localAmp = A * 0.9 * rough * grammar.localDetailFactor();
        double local = GlobalTerrainFields.fbm2(w.fieldSeed() + 0x99L, x, z, 1.0 / 26.0) - 0.5;
        double loc = 2.0 * localAmp * local;
        layer[K_LOCAL][i] = loc; named += loc;

        layer[K_L0][i] = el.continental;
        layer[K_CLOSE][i] = sh.height - base - named;
    }

    @Test
    void macroProducerMap() throws IOException {
        LINES.clear();
        out("### ACT-N N2a - MACRO-RELIEF PRODUCER MAP (measured, production untouched)");
        out("grid " + GRID + "x" + GRID + " step " + STEP + "; V3 delta()=tectonic+landform+hydrology");
        out("");

        out("== DELTA IDENTITY CHECK (does V3 LEVEL 0 enter the height?) ==");
        boolean anyL0InDelta = false;
        for (long seed : SEEDS) {
            for (World w : families(seed, PlanetSurface.SOLID_DESERT)) {
                ElevationScratch el = new ElevationScratch();
                for (int px : new int[]{0, 1234, -777}) {
                    w.elevation().sampleInto(px, 4321, el);
                    boolean deltaHasL0 = Math.abs(el.delta()
                            - (el.tectonic + el.landform + el.hydrology)) > 1e-9;
                    out(String.format(Locale.ROOT,
                            "  %s x=%d continental(L0)=%s delta()=%s (tect=%s lf=%s hyd=%s) delta==L1+L2+L3:%s",
                            w.id().code(), px, f(el.continental), f(el.delta()),
                            f(el.tectonic), f(el.landform), f(el.hydrology), !deltaHasL0));
                    if (deltaHasL0) anyL0InDelta = true;
                }
            }
        }
        out("  => V3 LEVEL 0 (continental) is NOT inside delta() on any probe: " + (!anyL0InDelta));
        out("");

        double[] spanSum = new double[KEYS.length];
        double[] rSum = new double[KEYS.length];
        double[] meanSum = new double[KEYS.length];
        int worlds = 0;
        double desertSpanSum = 0;
        int desertWorlds = 0;

        for (PlanetSurface fam : new PlanetSurface[]{PlanetSurface.SOLID_DESERT,
                PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ROCKY}) {
            out("== FAMILY " + fam + " ==");
            for (long seed : SEEDS) {
                for (World w : families(seed, fam)) {
                    worlds++;
                    int n = GRID * GRID;
                    double[][] layer = new double[KEYS.length][n];
                    double[] height = new double[n];
                    TerrainShaperScratch sh = new TerrainShaperScratch();
                    ElevationScratch el = new ElevationScratch();
                    MacroSample macro = new MacroSample();
                    int half = GRID / 2;
                    int i = 0;
                    for (int iz = 0; iz < GRID; iz++) {
                        for (int ix = 0; ix < GRID; ix++) {
                            decompose(w, (ix - half) * STEP, (iz - half) * STEP, sh, el, macro, layer, i);
                            height[i] = sh.height;
                            i++;
                        }
                    }
                    out("  " + w.id().code() + " (seed " + seed + ", A=" + f(w.A())
                            + ") final P90-P10=" + f(span(height)));
                    for (int k = 0; k < KEYS.length; k++) {
                        spanSum[k] += span(layer[k]);
                        rSum[k] += pearson(layer[k], height);
                        meanSum[k] += mean(layer[k]);
                    }
                    if (fam == PlanetSurface.SOLID_DESERT) {
                        desertSpanSum += span(height);
                        desertWorlds++;
                    }
                }
            }
            out("");
        }

        out("== DESERT aggregate (the ACT-L P90-P10 = 28.8 baseline) ==");
        out(String.format(Locale.ROOT, "   worlds=%d MEAN final P90-P10 = %s",
                desertWorlds, f(desertSpanSum / Math.max(1, desertWorlds))));
        out("");
        out("== AGGREGATE member contribution (mean over ALL " + worlds + " measured worlds) ==");
        out(String.format(Locale.ROOT, "   %-22s %10s %10s %12s",
                "member", "mean span", "mean r", "mean blocks"));
        for (int k = 0; k < KEYS.length; k++) {
            out(String.format(Locale.ROOT, "   %-22s %10s %10.4f %12s",
                    KEYS[k], f(spanSum[k] / Math.max(1, worlds)),
                    rSum[k] / Math.max(1, worlds), f(meanSum[k] / Math.max(1, worlds))));
        }
        out("");
        out("MEASUREMENT ONLY. Production unchanged. Lever chosen from these rows; see report.");

        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "actn-N2-macro.txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTN] WRITTEN " + file.getAbsolutePath());
        assertTrue(file.isFile() && file.length() > 0, "actn-N2-macro.txt must be written");
    }

    private List<World> families(long seed, PlanetSurface wanted) {
        List<World> out = new ArrayList<>();
        Galaxy galaxy = Galaxy.from(seed);
        for (int system = 0; system < MAX_SYSTEMS && out.size() < 3; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || out.size() >= 3) continue;
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(obj.planet().id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                if (profile.properties().surface() != wanted) continue;
                TerrainShaper shaper = TerrainShaper.create(null, profile.planetSeed(),
                        profile.geology().physical(), profile.geology().provinces(),
                        profile.geology().terrainSignature(), profile.baseHeight(),
                        profile.amplitude(), profile.geology().relief(),
                        profile.geology().geography(), profile.geology().climate());
                if (shaper == null) continue;
                ProvinceTerrainModifier mods = ProvinceTerrainModifier.create(profile.planetSeed(),
                        profile.geology().provinces(), profile.geology().terrainSignature());
                LandformField landforms = LandformField.create(profile.planetSeed(),
                        profile.geology().physical());
                out.add(new World(obj.planet().id(), shaper, shaper.elevationField(),
                        profile.geology().relief(), profile.geology().geography(),
                        profile.geology().physical(), profile, shaper.archetype(), mods, landforms,
                        Seeds.derive(profile.planetSeed(), "us.terrain.fields"),
                        Seeds.derive(profile.planetSeed(), "us.elevation.field"),
                        shaper.amplitudeBound(), profile.baseHeight()));
            }
        }
        return out;
    }
}
