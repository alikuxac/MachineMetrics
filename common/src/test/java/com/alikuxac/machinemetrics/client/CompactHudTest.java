package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector.RotationDirection;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.telemetry.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

public final class CompactHudTest {
    private static final String LEGACY = "{name} | {speed} RPM {dir} | {stress}/{cap} SU ({load_pct}%) | {state}";

    public static void main(String[] args) throws Exception {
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
        ClientConfig.COMPACT_MODE.set(true);
        ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.set(false);
        familiesAndStableSlots();
        templatesAndQuietStates();
        togglesAndUnavailableValues();
        ae2AndRedstone();
        extraLinesAndDetailedView();
        cacheRefreshes();
        System.out.println("Compact HUD checks passed");
    }

    private static void familiesAndStableSlots() {
        var s = new Sample();
        s.energy = true; s.energyRate = -2400;
        String energy = text(s);
        check(energy.contains("-2.4") && energy.contains("FE/t") && !energy.contains("RPM") && !energy.contains("SU"),
                "energy targets must not inherit Create placeholders: " + energy);
        s.items = true; s.itemRate = 12;
        s.fluids = true; s.fluidRate = 500;
        check(text(s).contains("mB/s") && !text(s).contains("12.0 /s"), "select only two slots in fixed priority order");
        s.energyRate = 0;
        check(!text(s).contains("FE/t") && !text(s).contains("12.0 /s"), "zeroing energy must not promote items into its slot");
        s.energyRate = 500;
        check(text(s).indexOf("FE/t") < text(s).indexOf("mB/s"), "rates must not reorder the selected metrics");

        s = new Sample(); s.items = true; s.itemRate = 12;
        check(text(s).contains("12.0 /s"), "item-only target must show item throughput");
        s = new Sample(); s.chemicals = true; s.chemicalRate = 80;
        check(text(s).contains("Hydrogen") && text(s).contains("80.0 mB/s"), "chemicals must retain resource name and units");
        s = new Sample(); s.fluids = true; s.fluidRate = 500;
        check(text(s).contains("Water") && text(s).contains("500.0 mB/s"), "fluids must retain resource name and units");
        s = new Sample(); s.storage = true; s.current = 0; s.max = 1000;
        check(text(s).contains("0.0%") && !text(s).contains("⏳"), "empty known storage is informative, unavailable ETA is omitted");
        s.current = 400; s.netRate = 10;
        check(text(s).contains("40.0%") && text(s).contains("1m"), "storage must show fill and existing ETA");
        s.infinite = true;
        check(text(s).contains("∞") && !text(s).contains("⏳"), "infinite storage must not invent an ETA");

        s = new Sample(); s.kinetic = true; s.speed = -128; s.stress = 2000; s.capacity = 8000;
        check(text(s).contains("128.0 RPM CCW") && text(s).contains("25%"), "Create must show speed, direction and network load");
        s.speed = 0; s.stress = 0;
        check(!text(s).contains("RPM") && text(s).contains("0%"), "stationary speed is omitted but known zero network load remains");
        s.capacity = 0;
        check(text(s).equals("Machine"), "unknown capacity must not render 0/0 SU or direction placeholders");
    }

    private static void templatesAndQuietStates() {
        var s = new Sample(); s.energy = true; s.energyRate = 2400;
        ClientConfig.COMPACT_TEMPLATE.set(LEGACY);
        check(!text(s).contains("RPM") && ClientConfig.COMPACT_TEMPLATE.get().equals(LEGACY), "legacy default upgrades only during rendering");
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {summary}");
        check(!text(s).contains("OPTIMAL") && !text(s).contains("IDLE"), "normal states must be quiet");
        s.state = TelemetryData.BottleneckState.CLOGGED;
        String warning = net.minecraft.network.chat.Component.translatable("machinemetrics.state.clogged").getString();
        check(text(s).contains(warning), "existing bottleneck warnings must remain visible");
        ClientConfig.SHOW_STATUS_BADGE.set(false);
        check(!text(s).contains(warning), "badge toggle must hide summary warnings");
        ClientConfig.SHOW_STATUS_BADGE.set(true);
        ClientConfig.COMPACT_TEMPLATE.set("Custom {name}: {speed} RPM / {state}");
        check(text(s).contains("Custom Machine: 0.0 RPM /"), "custom templates retain their old substitutions");
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {summary}");
        ClientConfig.SHOW_MACHINE_TITLE.set(false);
        check(!text(s).contains("Machine") && !text(s).startsWith("|"), "title toggle must leave a clean summary");
        s = new Sample();
        check(lines(s).isEmpty(), "all unavailable metrics with a hidden title must not produce an empty line");
        ClientConfig.SHOW_MACHINE_TITLE.set(true);
        ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.set(true);
        try (var infoHud = mockStatic(com.alikuxac.machinemetrics.compat.infohud.InfoHudDetector.class)) {
            infoHud.when(com.alikuxac.machinemetrics.compat.infohud.InfoHudDetector::isInfoHudPresent).thenReturn(true);
            check(lines(new Sample()).isEmpty(), "InfoHUD title hiding applies to the adaptive template");
        }
        ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.set(false);
        s.energy = true; s.energyRate = 2400;
        ClientConfig.COMPACT_NUMBERS.set(false);
        check(text(s).contains("2,400"), "summary must honor full number formatting");
        ClientConfig.COMPACT_NUMBERS.set(true);
        ClientConfig.COLOR_ENERGY_POSITIVE.set("#123456");
        check(hasColor(lines(s).getFirst().text(), 0x123456), "summary must preserve the configured metric color");
        ClientConfig.COLOR_ENERGY_POSITIVE.set("#69F0AE");
        String direct = MetricResolver.resolveTemplate("{summary}", "Machine", s.data());
        check(direct.contains("FE/t") && !direct.contains("{summary}"), "summary placeholder must work through MetricResolver");
        s = new Sample(); s.storage = true; s.current = 400; s.max = 1000; s.netRate = 10;
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {eta}");
        check(TelemetryHudRenderer.buildHudLines("Machine", s.data(),
                        new MetricResolver.EtaResult(MetricResolver.EtaType.STATIONARY, -1)).getFirst().text().getString().contains("1m"),
                "existing custom ETA placeholders must retain their instantaneous fallback");
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {summary}");
    }

    private static void togglesAndUnavailableValues() {
        var s = new Sample(); s.energy = true; s.energyRate = Float.NaN;
        check(text(s).equals("Machine"), "NaN rates are unavailable");
        s.energyRate = Float.POSITIVE_INFINITY;
        check(text(s).equals("Machine"), "infinite rates are unavailable");
        s.energyRate = 400; s.mask = TelemetryData.MASK_ENERGY;
        check(text(s).equals("Machine"), "server-disabled energy must be omitted");
        s.mask = 0; ClientConfig.SHOW_ENERGY_FE.set(false);
        check(text(s).equals("Machine"), "energy toggle must be honored");
        ClientConfig.SHOW_ENERGY_FE.set(true);
        s = new Sample(); s.storage = true; s.max = 0; s.netRate = 100;
        check(text(s).equals("Machine"), "unknown storage capacity must not produce fill or ETA placeholders");
        s = new Sample(); s.kinetic = true; s.speed = 128; s.capacity = 8000; s.stress = 2000; s.impact = 400;
        ClientConfig.SHOW_SPEED.set(false); ClientConfig.SHOW_NETWORK_STRESS.set(false); ClientConfig.SHOW_LOCAL_IMPACT.set(true);
        check(text(s).contains("+6.0k") && text(s).contains("400"), "Create fallbacks use headroom then local impact");
        ClientConfig.SHOW_SPEED.set(true); ClientConfig.SHOW_NETWORK_STRESS.set(true); ClientConfig.SHOW_LOCAL_IMPACT.set(false);
        s.mask = TelemetryData.MASK_KINETIC;
        check(text(s).equals("Machine"), "server-disabled Create must not leak metrics");
        for (short mask : new short[]{TelemetryData.MASK_ITEMS, TelemetryData.MASK_FLUIDS, TelemetryData.MASK_CHEMICALS}) {
            s = new Sample(); s.mask = mask;
            s.items = mask == TelemetryData.MASK_ITEMS; s.itemRate = 50;
            s.fluids = mask == TelemetryData.MASK_FLUIDS; s.fluidRate = 50;
            s.chemicals = mask == TelemetryData.MASK_CHEMICALS; s.chemicalRate = 50;
            check(text(s).equals("Machine"), "disabled resource family must not leave a metric for mask " + mask);
        }
        s = new Sample(); s.storage = true; s.max = 1000; s.current = 100; s.netRate = 10;
        ClientConfig.SHOW_STORAGE_CAPACITY.set(false); ClientConfig.SHOW_TIME_TO_FULL.set(false);
        check(text(s).equals("Machine"), "storage toggles must hide fill and ETA");
        ClientConfig.SHOW_STORAGE_CAPACITY.set(true); ClientConfig.SHOW_TIME_TO_FULL.set(true);
        s = new Sample(); s.kinetic = true; s.energy = true; s.energyRate = 500;
        ClientConfig.SHOW_SPEED.set(false); ClientConfig.SHOW_NETWORK_STRESS.set(false); ClientConfig.SHOW_HEADROOM.set(false);
        check(text(s).contains("500 FE/t"), "turning off all kinetic metrics must allow enabled resource metrics");
        ClientConfig.SHOW_SPEED.set(true); ClientConfig.SHOW_NETWORK_STRESS.set(true); ClientConfig.SHOW_HEADROOM.set(true);
        s.kinetic = false; s.ae = true;
        ClientConfig.SHOW_AE2_POWER.set(false); ClientConfig.SHOW_AE2_CHANNELS.set(false);
        check(text(s).contains("500 FE/t"), "turning off all AE2 metrics must allow enabled resource metrics");
        ClientConfig.SHOW_AE2_POWER.set(true); ClientConfig.SHOW_AE2_CHANNELS.set(true);
    }

    private static void ae2AndRedstone() {
        var s = new Sample(); s.ae = true; s.aeDrain = 180; s.aeStored = 500; s.aeMax = 1000;
        ClientConfig.AE2_POWER_UNIT.set("AE");
        check(text(s).contains("180 AE/t") && text(s).contains("50%") && !text(s).contains("STABLE"), "AE2 uses drain and buffer with a quiet normal state");
        ClientConfig.AE2_POWER_UNIT.set("FE");
        check(text(s).contains("360 FE/t"), "AE2 FE conversion must match existing behavior");
        ClientConfig.SHOW_AE2_POWER.set(false); ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD.set(false);
        check(text(s).contains("2 / 8"), "AE2 channels are the fallback when power is disabled");
        ClientConfig.SHOW_AE2_POWER.set(true); ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD.set(true);
        s.aeState = 4; s.infinite = true;
        check(text(s).contains("∞") && !text(s).contains("CREATIVE"), "creative AE2 buffer remains useful without a normal-state badge");
        s.infinite = false;
        s.aeState = 2;
        check(text(s).contains(net.minecraft.network.chat.Component.translatable("machinemetrics.ae2.state.brownout").getString()), "AE2 brownout remains visible");
        s.mask = TelemetryData.MASK_AE2;
        check(text(s).equals("Machine"), "server-disabled AE2 must be omitted");
        for (var type : RedstoneData.RedstoneType.values()) {
            s = new Sample();
            s.redstone = new RedstoneData(type, 0, 2, false, false, false, false, RedstoneData.MODE_COMPARE, 0, 0, 0, 0, 3);
            check(!text(s).equals("Machine") && !text(s).contains("RPM"), "redstone must have a summary for " + type);
        }
    }

    private static void extraLinesAndDetailedView() {
        var s = new Sample(); s.energy = true;
        var zero = new ClientTelemetryCache.LiveRates(0f, 0f, 0f);
        check(TelemetryHudRenderer.buildHudLines("Machine", s.data(), null, -1, zero).size() == 1, "compact net change omits zero rates");
        var rates = new ClientTelemetryCache.LiveRates(null, null, -500f);
        check(TelemetryHudRenderer.buildHudLines("Machine", s.data(), null, -1, rates).stream().anyMatch(l -> l.text().getString().contains("-500 FE/t")), "signed net change remains separate");
        s.recipe = new RecipeData(40, 200, true, RecipeData.StallReason.NONE);
        check(lines(s).stream().anyMatch(l -> l.text().getString().contains("20% (40 / 200)")), "recipe line remains available");
        s.recipe = new RecipeData(40, 200, false, RecipeData.StallReason.LOW_POWER);
        check(text(s).contains(MetricResolver.getMachineStateComponent(s.data()).getString()), "existing recipe stall overrides normal state");
        ClientConfig.COMPACT_MODE.set(false);
        check(TelemetryHudRenderer.buildHudLines("Machine", s.data(), null, -1, zero).stream().anyMatch(l -> l.text().getString().contains("0 FE/t")), "detailed zero net change remains unchanged");
        ClientConfig.COMPACT_MODE.set(true);
    }

    private static void cacheRefreshes() throws Exception {
        var cached = TelemetryHudRenderer.class.getDeclaredMethod("getCachedLines", String.class, TelemetryData.class,
                MetricResolver.EtaResult.class, BlockPos.class, Direction.class);
        cached.setAccessible(true);
        var s = new Sample(); s.kinetic = true; s.speed = 128; s.capacity = 8000; s.stress = 2000;
        java.util.function.Function<MetricResolver.EtaResult, String> read = eta -> {
            try {
                @SuppressWarnings("unchecked") var result = (List<TelemetryHudRenderer.HudLine>) cached.invoke(null, "Machine", s.data(), eta, BlockPos.ZERO, null);
                return result.stream().map(l -> l.text().getString()).collect(java.util.stream.Collectors.joining("\n"));
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        };
        check(read.apply(null).contains("25%"), "initial cached kinetic summary");
        s.stress = 4000;
        check(read.apply(null).contains("50%"), "stress alone must invalidate summary cache");
        ClientConfig.SHOW_NETWORK_STRESS.set(false);
        check(!read.apply(null).contains("50%"), "metric toggle must invalidate summary cache");
        ClientConfig.SHOW_NETWORK_STRESS.set(true);
        s.kinetic = false; s.speed = 0; s.storage = true; s.current = 100; s.max = 1000;
        check(read.apply(new MetricResolver.EtaResult(MetricResolver.EtaType.FULL_IN, 30)).contains("30s"), "cached storage ETA");
        check(read.apply(new MetricResolver.EtaResult(MetricResolver.EtaType.FULL_IN, 20)).contains("20s"), "ETA alone must invalidate summary cache");
        s.storage = false; s.ae = true; s.aeDrain = 180; s.aeStored = 500; s.aeMax = 1000;
        read.apply(null); s.aeStored = 750;
        check(read.apply(null).contains("75%"), "AE2 buffer alone must invalidate summary cache");
        s.aeDrain = 300;
        check(read.apply(null).contains("600 FE/t"), "AE2 drain alone must invalidate summary cache");
        ClientConfig.COMPACT_TEMPLATE.set("{fluid_name} | {fluid_pct}");
        s.ae = false; s.fluids = true; s.fluidAmount = 100; s.fluidCapacity = 1000;
        check(read.apply(null).contains("10.0"), "custom fluid fill in cache");
        s.fluidAmount = 250;
        check(read.apply(null).contains("25.0"), "fluid level alone must invalidate line cache");
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {summary}");
        TelemetryHudRenderer.invalidateLineCache();
    }

    private static List<TelemetryHudRenderer.HudLine> lines(Sample s) {
        return TelemetryHudRenderer.buildHudLines("Machine", s.data(), null);
    }
    private static String text(Sample s) {
        var lines = lines(s);
        String text = lines.isEmpty() ? "" : lines.getFirst().text().getString();
        check(!text.contains("—") && !text.contains("{summary}") && !text.endsWith("|") && !text.contains("|  |"), "summary must not leave placeholders or dangling separators: " + text);
        return text;
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private static boolean hasColor(net.minecraft.network.chat.Component text, int color) {
        return text.getStyle().getColor() != null && text.getStyle().getColor().getValue() == color
                || text.getSiblings().stream().anyMatch(part -> hasColor(part, color));
    }

    private static final class Sample {
        boolean energy, items, fluids, chemicals, kinetic, storage, infinite, ae;
        float energyRate, itemRate, fluidRate, chemicalRate, speed, stress, capacity, impact, netRate, aeDrain;
        double aeStored, aeMax;
        long current, max, fluidAmount, fluidCapacity;
        short mask;
        byte aeState;
        TelemetryData.BottleneckState state = TelemetryData.BottleneckState.OPTIMAL;
        RecipeData recipe;
        RedstoneData redstone;

        TelemetryData data() {
            var e = TelemetryData.EMPTY;
            return new TelemetryData(itemRate, items, fluidRate, fluids, "Water", fluidAmount, fluidCapacity,
                    energyRate, energy, chemicalRate, chemicals, "Hydrogen", 0, 0,
                    speed, stress, capacity, impact, kinetic, RotationDirection.fromSpeed(speed), state,
                    e.allSlotCounts(), e.allTankAmounts(), e.sideMetrics(), mask,
                    ae, 0, aeDrain, 0, 0, aeStored, aeMax, aeState, infinite, 2, 8,
                    current, max, netRate, (byte) ((storage ? TelemetryData.HAS_STORAGE : 0) | (infinite ? TelemetryData.IS_INFINITE : 0)),
                    null, DirectionalIo.NONE, TelemetryData.BottleneckState.IDLE, 0, redstone, recipe);
        }
    }
}
