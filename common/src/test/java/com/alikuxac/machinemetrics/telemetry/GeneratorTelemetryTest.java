package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.client.TelemetryHudRenderer;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;

public final class GeneratorTelemetryTest {
    public static void main(String[] args) throws Exception {
        Class<?> generatorType;
        try {
            generatorType = Class.forName("com.alikuxac.machinemetrics.telemetry.GeneratorData");
        } catch (ClassNotFoundException missing) {
            throw new AssertionError("generator telemetry needs its own model with truthful joule and kelvin units", missing);
        }
        Class<?> kindType = Class.forName(generatorType.getName() + "$Kind");
        Constructor<?> constructor = generatorType.getConstructor(kindType, boolean.class, double.class,
                long.class, long.class, long.class);
        Method withGenerator = TelemetryData.class.getMethod("withGeneratorData", generatorType);
        Object fusion = generator(constructor, kindType, "FUSION", true, 1200, 1000, 10_000, 5000);
        TelemetryData data = attach(withGenerator, fusion);
        check(!data.isEmpty(), "generator telemetry alone must keep the HUD visible");
        check(!data.hasEnergy(), "joule telemetry must not imply an FE capability");
        check(fusion.equals(TelemetryData.class.getMethod("generatorData").invoke(data)),
                "attaching generator telemetry must preserve its complete data");
        check(data.hasSignificantDelta(TelemetryData.empty()), "adding generator data must trigger synchronization");
        check(!data.hasSignificantDelta(attach(withGenerator, fusion)), "unchanged generator data must not trigger synchronization");
        boolean fingerprintChanged = false;
        for (int production = 0; production < 256; production++) {
            TelemetryData changed = attach(withGenerator,
                    generator(constructor, kindType, "FUSION", true, 1200, 1000, 10_000, production));
            check(changed.hasSignificantDelta(data), "production changes must trigger synchronization");
            fingerprintChanged |= changed.stateHash() != data.stateHash();
        }
        check(fingerprintChanged, "generator data must contribute to the synchronization fingerprint");
        check(attach(withGenerator, null).isEmpty(), "removing generator data must restore the empty telemetry state");

        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Config.setFactory(() -> mock(Config.Builder.class, call -> {
            if (call.getMethod().getName().startsWith("define")) {
                return new Config.Value<Object>() {
                    private Object value = call.getArgument(1);
                    public Object get() { return value; }
                    public void set(Object value) { this.value = value; }
                };
            }
            if (call.getMethod().getName().equals("build")) return mock(Config.Spec.class);
            return call.getMock();
        }));
        ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.set(false);
        ClientConfig.COMPACT_NUMBERS.set(false);
        ClientConfig.COMPACT_MODE.set(false);
        String detailed = text(data);
        check(detailed.contains("5,000 J/t") && detailed.contains("1,200 K")
                        && detailed.contains("1,000 / 10,000 J") && !detailed.contains("FE"),
                "detailed generators must display production, heat and buffer using their real units: " + detailed);
        TelemetryData fission = attach(withGenerator,
                generator(constructor, kindType, "FISSION", false, 900, -1, -1, -1));
        check(text(fission).contains("900 K") && !text(fission).contains("J/t") && !text(fission).contains("FE"),
                "heat-only fission reactors must not invent electrical generation");
        ClientConfig.COMPACT_MODE.set(true);
        check(text(data).contains("5,000 J/t") && text(data).contains("1,200 K") && !text(data).contains("FE"),
                "compact generators must select the same truthful metric family");
        TelemetryData turbine = attach(withGenerator,
                generator(constructor, kindType, "TURBINE", true, -1, 1000, 10_000, 5000));
        check(text(turbine).contains("5,000 J/t") && text(turbine).contains("1,000 / 10,000 J")
                        && !text(turbine).contains(" K"),
                "turbines must omit unavailable temperature and retain their joule buffer");
        ClientConfig.SHOW_ENERGY_FE.set(false);
        check(text(data).equals("Machine"), "the energy display toggle must hide generator metrics");
        System.out.println("Generator telemetry checks passed");
    }

    private static Object generator(Constructor<?> constructor, Class<?> kindType, String kind, boolean active,
                                    double temperature, long stored, long capacity, long production) throws Exception {
        Object value = kindType.getMethod("valueOf", String.class).invoke(null, kind);
        return constructor.newInstance(value, active, temperature, stored, capacity, production);
    }

    private static TelemetryData attach(Method withGenerator, Object generator) throws Exception {
        return (TelemetryData) withGenerator.invoke(TelemetryData.empty(), generator);
    }

    private static String text(TelemetryData data) {
        return String.join("\n", TelemetryHudRenderer.buildHudLines("Machine", data).stream()
                .map(line -> line.text().getString()).toList());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
