package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.compat.ae2.AE2NetworkInspector;
import com.alikuxac.machinemetrics.compat.infohud.InfoHudDetector;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.telemetry.RedstoneData;
import com.alikuxac.machinemetrics.telemetry.GeneratorData;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class CompactHudSummary {
    private CompactHudSummary() {}

    static Component build(TelemetryData data, MetricResolver.EtaResult eta) {
        if (data == null) return Component.empty();
        List<Component> slots = new ArrayList<>();
        if (data.generatorData() != null && !data.isEnergyDisabledByServer() && enabled(ClientConfig.SHOW_ENERGY_FE)) {
            generator(slots, data.generatorData());
        } else if (data.hasKinetic() && !data.isKineticDisabledByServer()) {
            kinetic(slots, data);
        } else if (data.hasAe2Network() && !data.isAe2DisabledByServer()) {
            ae2(slots, data);
        } else if (data.hasRedstone() && !data.isRedstoneDisabledByServer() && enabled(ClientConfig.SHOW_REDSTONE)) {
            redstone(slots, data.redstoneData());
        }
        if (slots.isEmpty()) resources(slots, data, eta);
        MutableComponent summary = Component.empty();

        for (Component metric : slots.subList(0, Math.min(2, slots.size()))) append(summary, metric);
        append(summary, warning(data));
        return summary;
    }

    private static void generator(List<Component> slots, GeneratorData generator) {
        int color = color(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE);
        if (generator.productionJoulesPerTick() >= 0) {
            slots.add(generator.productionJoulesPerTick() > 0
                    ? value(MetricResolver.formatCompactNumber(generator.productionJoulesPerTick()) + " J/t", color)
                    : Component.empty());
        }
        if (generator.temperatureKelvin() >= 0) {
            slots.add(value(MetricResolver.formatCompactNumber((float) generator.temperatureKelvin()) + " K", color));
        }
        if (generator.energyStoredJoules() >= 0 && generator.energyCapacityJoules() > 0) {
            slots.add(value(MetricResolver.formatCompactNumber(generator.energyStoredJoules())
                    + " / " + MetricResolver.formatCompactNumber(generator.energyCapacityJoules()) + " J", color));
        }
    }

    private static void kinetic(List<Component> slots, TelemetryData d) {
        int color = color(ClientConfig.COLOR_KINETIC, 0xFF9E59);
        if (enabled(ClientConfig.SHOW_SPEED)) {
            String direction = enabled(ClientConfig.SHOW_ROTATION_DIRECTION)
                    ? " " + MetricResolver.resolveRotationDirection(d.kineticDirection(), d.kineticSpeed()) : "";
            slots.add(active(d.kineticSpeed()) ? value(String.format(Locale.ROOT, "%.1f RPM%s", Math.abs(d.kineticSpeed()), direction), color) : Component.empty());
        }
        boolean knownNetwork = Float.isFinite(d.kineticCapacity()) && d.kineticCapacity() > 0.001f
                && Float.isFinite(d.kineticStress()) && d.kineticStress() >= 0;
        if (enabled(ClientConfig.SHOW_NETWORK_STRESS)) {
            int stressColor = d.bottleneckState() == TelemetryData.BottleneckState.OVERLOADED
                    ? color(ClientConfig.COLOR_STATE_OVERLOADED, 0xFF3333) : color;
            slots.add(knownNetwork ? value(String.format(Locale.ROOT, "%s/%s SU (%.0f%%)",
                    MetricResolver.formatCompactNumber(d.kineticStress()), MetricResolver.formatCompactNumber(d.kineticCapacity()),
                    d.kineticStress() / d.kineticCapacity() * 100), stressColor) : Component.empty());
        }
        if (enabled(ClientConfig.SHOW_HEADROOM)) {
            slots.add(knownNetwork ? labeled("machinemetrics.metrics.headroom",
                    MetricResolver.formatHeadroom(Math.max(0, d.kineticCapacity() - d.kineticStress())) + " SU", color) : Component.empty());
        }
        if (enabled(ClientConfig.SHOW_LOCAL_IMPACT)) {
            slots.add(active(d.kineticBlockStress()) ? labeled("machinemetrics.metrics.local_stress",
                    MetricResolver.formatCompactNumber(d.kineticBlockStress()) + " SU", color) : Component.empty());
        }
    }

    private static void ae2(List<Component> slots, TelemetryData d) {
        int color = color(ClientConfig.COLOR_AE2_POWER, 0xA259FF);
        if (enabled(ClientConfig.SHOW_AE2_POWER)) {
            String unit = ClientConfig.AE2_POWER_UNIT != null ? ClientConfig.AE2_POWER_UNIT.get() : "AUTO";
            boolean fe = "FE".equalsIgnoreCase("AUTO".equalsIgnoreCase(unit) ? AE2NetworkInspector.getClientSelectedPowerUnit() : unit);
            float drain = d.aePowerDrain() * (fe ? 2 : 1);
            slots.add(active(drain) ? value(MetricResolver.formatCompactNumber(drain) + (fe ? " FE/t" : " AE/t"), color) : Component.empty());
            boolean infinite = d.aeIsCreative() || Double.isInfinite(d.aeStoredPower()) || Double.isInfinite(d.aeMaxPower());
            boolean known = Double.isFinite(d.aeStoredPower()) && d.aeStoredPower() >= 0 && Double.isFinite(d.aeMaxPower()) && d.aeMaxPower() > 0;
            slots.add(infinite ? labeled("machinemetrics.ae2.buffer", "∞", color) : known
                    ? labeled("machinemetrics.ae2.buffer", String.format(Locale.ROOT, "%.0f%%", d.aeStoredPower() / d.aeMaxPower() * 100), color)
                    : Component.empty());
        }
        if (enabled(ClientConfig.SHOW_AE2_CHANNELS)
                && !(enabled(ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD) && InfoHudDetector.isInfoHudPresent())) {
            slots.add(d.aeMaxChannels() > 0 ? labeled("machinemetrics.metrics.ae_channels", d.aeUsedChannels() + " / " + d.aeMaxChannels(), color) : Component.empty());
        }
    }

    private static void resources(List<Component> slots, TelemetryData d, MetricResolver.EtaResult cachedEta) {
        if (d.hasEnergy() && !d.isEnergyDisabledByServer() && enabled(ClientConfig.SHOW_ENERGY_FE)) {
            int color = d.energyDelta() > 0 ? color(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE) : color(ClientConfig.COLOR_ENERGY_NEGATIVE, 0xFF5252);
            slots.add(active(d.energyDelta()) ? value(MetricResolver.formatEnergyRate(d.energyDelta()), color) : Component.empty());
        }
        if (d.hasStorage()) {
            boolean known = d.isStorageInfinite() || d.storageMax() >= TelemetryData.INFINITE_CAPACITY || d.storageMax() > 0;
            if (enabled(ClientConfig.SHOW_STORAGE_CAPACITY)) {
                slots.add(known && d.storageCurrent() >= 0 ? value(MetricResolver.formatCompactStorage(d.storageCurrent(), d.storageMax(), d.isStorageInfinite()),
                        MetricResolver.getStorageBarColor(d.storageCurrent(), d.storageMax(), d.isStorageInfinite())) : Component.empty());
            }
            if (enabled(ClientConfig.SHOW_TIME_TO_FULL)) {
                var eta = cachedEta != null ? cachedEta : MetricResolver.calculateEta(d.storageCurrent(), d.storageMax(), d.netRate(), d.isStorageInfinite(), d.isStorageDraining());
                slots.add(known && !d.isStorageInfinite() && d.storageMax() < TelemetryData.INFINITE_CAPACITY && eta.hasEta() && eta.seconds() >= 0
                        ? value(MetricResolver.formatCompactEta(eta), MetricResolver.getEtaColor(eta.seconds())) : Component.empty());
            }
        }
        if (d.hasChemicals() && !d.isChemicalsDisabledByServer() && enabled(ClientConfig.SHOW_CHEMICALS_THROUGHPUT)) {
            slots.add(active(d.chemicalThroughput()) && d.chemicalThroughput() > 0
                    ? value(resourceName(d.chemicalName()) + MetricResolver.formatChemicalRate(d.chemicalThroughput()), color(ClientConfig.COLOR_CHEMICALS, 0xAEEA00)) : Component.empty());
        }
        if (d.hasFluids() && !d.isFluidsDisabledByServer() && enabled(ClientConfig.SHOW_FLUIDS_THROUGHPUT)) {
            slots.add(active(d.fluidThroughput()) && d.fluidThroughput() > 0
                    ? value(resourceName(d.fluidName()) + MetricResolver.formatFluidRate(d.fluidThroughput()), color(ClientConfig.COLOR_FLUIDS, 0x4FC3F7)) : Component.empty());
        }
        if (d.hasItems() && !d.isItemsDisabledByServer() && enabled(ClientConfig.SHOW_ITEMS_THROUGHPUT)) {
            slots.add(active(d.itemThroughput()) && d.itemThroughput() > 0
                    ? value(MetricResolver.formatItemRate(d.itemThroughput()), color(ClientConfig.COLOR_ITEMS, 0xFFD54F)) : Component.empty());
        }
    }

    private static void redstone(List<Component> slots, RedstoneData rs) {
        int color = rs.power() > 0 || rs.powered() ? color(ClientConfig.COLOR_REDSTONE_ACTIVE, 0xFF2222) : color(ClientConfig.COLOR_REDSTONE_IDLE, 0x882222);
        switch (rs.type()) {
            case WIRE -> slots.add(labeled("machinemetrics.metrics.redstone.power", rs.power() + " / 15", color));
            case REPEATER -> {
                slots.add(labeled("machinemetrics.metrics.redstone.delay", rs.delay() + " ticks (" + rs.delay() * 2 + " gt)", color));
                if (rs.locked()) slots.add(Component.translatable("machinemetrics.metrics.redstone.locked")
                        .withColor(color(ClientConfig.COLOR_REDSTONE_LOCKED, 0xFFAA00)));
            }
            case COMPARATOR -> {
                slots.add(labeled("machinemetrics.metrics.redstone.mode", rs.comparatorMode() == RedstoneData.MODE_SUBTRACT ? "SUBTRACT" : "COMPARE", color));
                slots.add(labeled("machinemetrics.metrics.redstone.output", rs.power() + " / 15", color));
            }
            case CRAFTER -> {
                if (rs.craftingTicksRemaining() > 0) {
                    slots.add(Component.translatable("machinemetrics.metrics.crafter.cooldown",
                            rs.craftingProgressPercent(), rs.craftingTicksRemaining(), RedstoneData.CRAFTER_COOLDOWN_TICKS)
                            .withColor(color));
                } else if (rs.crafting() || rs.powered()) {
                    slots.add(labeled("machinemetrics.metrics.crafter.status", rs.crafting() ? "Crafting" : "Triggered", color));
                }
                slots.add(labeled("machinemetrics.metrics.crafter.slots", rs.countOccupiedSlots() + " / " + (9 - rs.countDisabledSlots()), color));
            }
            case COPPER_BULB -> slots.add(labeled("machinemetrics.metrics.copper_bulb.state", rs.lit() ? "LIT (ON)" : "UNLIT (OFF)", color));
        }
    }

    private static Component warning(TelemetryData d) {
        if (!enabled(ClientConfig.SHOW_STATUS_BADGE)) return Component.empty();
        if (d.recipeData() != null && d.recipeData().isStalled()) return MetricResolver.getMachineStateComponent(d);
        if (d.hasAe2Network() && !d.isAe2DisabledByServer() && enabled(ClientConfig.SHOW_AE2_STABILITY)) {
            var state = AE2NetworkInspector.AE2StabilityState.fromOrdinal(d.aeStabilityState());
            return switch (state) {
                case BROWNOUT -> Component.translatable("machinemetrics.ae2.state.brownout").withStyle(ChatFormatting.BOLD)
                        .withColor(color(ClientConfig.COLOR_AE2_BROWNOUT, 0xFF3333));
                case BOOTING -> Component.translatable("machinemetrics.ae2.state.booting").withStyle(ChatFormatting.YELLOW);
                case DISCHARGING -> Component.translatable("machinemetrics.ae2.state.discharging").withStyle(ChatFormatting.GOLD);
                case STABLE, CREATIVE -> Component.empty();
            };
        }
        if (d.bottleneckState() == null) return Component.empty();
        return switch (d.bottleneckState()) {
            case STARVED -> MetricResolver.getStateComponent(d.bottleneckState()).withColor(color(ClientConfig.COLOR_STATE_STARVED, 0xFFFF55));
            case CLOGGED -> MetricResolver.getStateComponent(d.bottleneckState()).withColor(color(ClientConfig.COLOR_STATE_CLOGGED, 0xFF5555));
            case OVERLOADED -> MetricResolver.getStateComponent(d.bottleneckState()).withColor(color(ClientConfig.COLOR_STATE_OVERLOADED, 0xFF3333));
            case IDLE, OPTIMAL -> Component.empty();
        };
    }

    private static boolean enabled(Config.Value<Boolean> setting) { return setting == null || setting.get(); }
    private static boolean active(float value) { return Float.isFinite(value) && Math.abs(value) > 0.001f; }
    private static int color(Config.Value<String> setting, int fallback) { return ClientConfig.parseHexColor(setting, fallback); }
    private static Component value(String text, int color) { return Component.literal(text).withColor(color); }
    private static Component labeled(String key, String value, int color) { return Component.translatable(key).append(": " + value).withColor(color); }
    private static String resourceName(String name) { return name == null || name.isBlank() ? "" : name + " "; }
    static void append(MutableComponent result, Component part) {
        if (part.getString().isEmpty()) return;
        if (!result.getString().isEmpty()) result.append(" | ");
        result.append(part);
    }
}
