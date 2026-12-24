package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import com.alikuxac.machinemetrics.telemetry.RecipeData;
import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientTelemetryCache {

    public record RenderRow(Component labelComp, Component valueComp, int color, int valueWidth) {}

    public record CachedHudRenderData(
            TelemetryData rawData,
            Component compactTitleComp,
            Component compactMainMetricComp,
            int compactMetricColor,
            int compactWidth,
            int compactHeight,
            int compactBadgeColor,
            Component detailedTitleComp,
            Component detailedStateComp,
            int detailedStateColor,
            List<RenderRow> detailedRows,
            int detailedWidth,
            int detailedHeight,
            int headerColor
    ) {}

    public record Entry(
            TelemetryData data,
            CachedHudRenderData renderData,
            long receivedTimeMs,
            float smoothedNetRate,
            MetricResolver.EtaResult etaResult
    ) {}

    private static final Map<BlockPos, Entry> CACHE = new ConcurrentHashMap<>();
    public record LiveRates(Float itemsPerSecond, Float fluidPerTick, Float energyPerTick) {
        public static final LiveRates EMPTY = new LiveRates(null, null, null);

        public boolean isEmpty() {
            return itemsPerSecond == null && fluidPerTick == null && energyPerTick == null;
        }
    }
    private record RateKey(BlockPos pos, Direction face, boolean synced) {}
    private record RateSample(TelemetryData data, long timeMs, LiveRates rates) {}
    private static final Map<RateKey, RateSample> RATE_CACHE = new ConcurrentHashMap<>();
    private record RecipeSample(RecipeData data, long timeMs, long etaSeconds, boolean synced) {}
    private static final Map<BlockPos, RecipeSample> RECIPE_CACHE = new ConcurrentHashMap<>();
    private static final long EXPIRE_MS = 2000L;
    private static final long SWEEP_INTERVAL_MS = 5000L;
    private static volatile long lastSweepMs = 0L;

    private static void sweepIfDue() {
        long now = System.currentTimeMillis();
        if (now - lastSweepMs < SWEEP_INTERVAL_MS) {
            return;
        }
        lastSweepMs = now;
        RECIPE_CACHE.entrySet().removeIf(entry -> now - entry.getValue().timeMs() > EXPIRE_MS);
        RATE_CACHE.entrySet().removeIf(entry -> now - entry.getValue().timeMs() > EXPIRE_MS);
        CACHE.entrySet().removeIf(entry -> {
            if (PinnedTargetManager.isPinned(entry.getKey())) {
                return false;
            }
            return now - entry.getValue().receivedTimeMs > EXPIRE_MS;
        });
    }

    public static void putSynced(BlockPos pos, TelemetryData data) {
        if (pos != null && data != null) {
            sweepIfDue();
            updateLiveRates(pos, data, true, System.currentTimeMillis());
            Entry existing = CACHE.get(pos);
            boolean hasExisting = existing != null && (System.currentTimeMillis() - existing.receivedTimeMs < EXPIRE_MS);
            float smoothedRate = MetricResolver.smoothRate(
                    data.netRate(),
                    hasExisting ? existing.smoothedNetRate : 0.0f,
                    MetricResolver.DEFAULT_SMOOTHING_ALPHA,
                    !hasExisting
            );

            MetricResolver.EtaResult eta = MetricResolver.calculateEta(
                    data.storageCurrent(),
                    data.storageMax(),
                    smoothedRate,
                    data.isStorageInfinite(),
                    data.isStorageDraining()
            );

            CachedHudRenderData renderData = buildRenderData(data, updateRecipeEta(pos, data, true, System.currentTimeMillis()));
            CACHE.put(pos, new Entry(data, renderData, System.currentTimeMillis(), smoothedRate, eta));
        }
    }

    public static void put(BlockPos pos, TelemetryData data) {
        if (pos != null && data != null) {
            Entry existing = CACHE.get(pos);
            if (existing != null && (System.currentTimeMillis() - existing.receivedTimeMs < EXPIRE_MS)) {
                return;
            }
            float smoothedRate = MetricResolver.smoothRate(
                    data.netRate(),
                    0.0f,
                    MetricResolver.DEFAULT_SMOOTHING_ALPHA,
                    true
            );

            MetricResolver.EtaResult eta = MetricResolver.calculateEta(
                    data.storageCurrent(),
                    data.storageMax(),
                    smoothedRate,
                    data.isStorageInfinite(),
                    data.isStorageDraining()
            );

            CachedHudRenderData renderData = buildRenderData(data);
            CACHE.put(pos, new Entry(data, renderData, System.currentTimeMillis(), smoothedRate, eta));
        }
    }

    public static void touch(BlockPos pos, Direction face) {
        if (pos == null) {
            return;
        }
        Entry entry = CACHE.get(pos);
        long now = System.currentTimeMillis();
        if (entry != null && entry.data().sampledFace() == face && now - entry.receivedTimeMs() <= EXPIRE_MS) {
            CACHE.put(pos, new Entry(entry.data(), entry.renderData(), now,
                    entry.smoothedNetRate(), entry.etaResult()));
        }

        RateSample sample = RATE_CACHE.get(new RateKey(pos, face, true));
        if (sample != null && now - sample.timeMs() <= EXPIRE_MS) {
            updateLiveRates(pos, sample.data(), true, now);
        }
    }

    public static TelemetryData get(BlockPos pos) {
        Entry entry = getEntry(pos);
        return entry != null ? entry.data : TelemetryData.empty();
    }

    public static float getSmoothedNetRate(BlockPos pos) {
        Entry entry = getEntry(pos);
        return entry != null ? entry.smoothedNetRate : 0.0f;
    }

    public static MetricResolver.EtaResult getEta(BlockPos pos) {
        Entry entry = getEntry(pos);
        if (entry != null && entry.etaResult != null) {
            return entry.etaResult;
        }
        return new MetricResolver.EtaResult(MetricResolver.EtaType.STATIONARY, -1);
    }

    public static CachedHudRenderData getRenderData(BlockPos pos, TelemetryData rawDataFallback) {
        Entry entry = getEntry(pos);
        if (entry != null && entry.renderData != null) {
            return entry.renderData;
        }
        return buildRenderData(rawDataFallback != null ? rawDataFallback : TelemetryData.empty());
    }

    public static Entry getCacheEntry(BlockPos pos) {
        return getEntry(pos);
    }

    private static Entry getEntry(BlockPos pos) {
        if (pos == null) {
            return null;
        }
        Entry entry = CACHE.get(pos);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() - entry.receivedTimeMs > EXPIRE_MS) {
            CACHE.remove(pos);
            return null;
        }
        return entry;
    }

    public static void remove(BlockPos pos) {
        if (pos != null && !PinnedTargetManager.isPinned(pos)) {
            CACHE.remove(pos);
            RECIPE_CACHE.remove(pos);
            RATE_CACHE.keySet().removeIf(key -> key.pos().equals(pos));
        }
    }

    public static void clear() {
        CACHE.clear();
        RECIPE_CACHE.clear();
        RATE_CACHE.clear();
    }

    public static LiveRates calculateLiveRates(TelemetryData current, TelemetryData previous, long elapsedMs) {
        if (current == null || previous == null || elapsedMs <= 0 || elapsedMs > EXPIRE_MS
                || current.sampledFace() != previous.sampledFace()) return LiveRates.EMPTY;
        var now = current.resourceSnapshot();
        var before = previous.resourceSnapshot();
        Float items = current.hasItems() && previous.hasItems() && !current.isItemsDisabledByServer()
                && now != null && before != null && now.items() >= 0 && before.items() >= 0
                ? (now.items() - before.items()) * (1000f / elapsedMs) : null;
        Float fluid = current.hasFluids() && previous.hasFluids() && !current.isFluidsDisabledByServer()
                && current.fluidCapacity() > 0 && current.fluidCapacity() == previous.fluidCapacity()
                && (current.fluidAmount() == 0 || previous.fluidAmount() == 0
                    || java.util.Objects.equals(current.fluidName(), previous.fluidName()))
                ? (current.fluidAmount() - previous.fluidAmount()) * (50f / elapsedMs) : null;
        Float energy = current.hasEnergy() && previous.hasEnergy() && !current.isEnergyDisabledByServer()
                && now != null && before != null && now.energy() >= 0 && before.energy() >= 0
                ? (now.energy() - before.energy()) * (50f / elapsedMs) : null;
        return new LiveRates(items, fluid, energy);
    }

    public static LiveRates getLiveRates(BlockPos pos, TelemetryData data) {
        if (pos == null || data == null) return LiveRates.EMPTY;
        sweepIfDue();
        long now = System.currentTimeMillis();
        Entry entry = CACHE.get(pos);
        boolean synced = entry != null && entry.data() == data && now - entry.receivedTimeMs() <= EXPIRE_MS;
        RateSample sample = RATE_CACHE.get(new RateKey(pos, data.sampledFace(), synced));
        if (sample != null && sample.data() == data) {
            return now - sample.timeMs() <= EXPIRE_MS ? sample.rates() : LiveRates.EMPTY;
        }
        return updateLiveRates(pos, data, synced, now);
    }

    private static LiveRates updateLiveRates(BlockPos pos, TelemetryData data, boolean synced, long now) {
        RateKey key = new RateKey(pos.immutable(), data.sampledFace(), synced);
        RateSample previous = RATE_CACHE.get(key);
        LiveRates rates = calculateLiveRates(data, previous != null ? previous.data() : null,
                previous != null ? now - previous.timeMs() : 0);
        RATE_CACHE.put(key, new RateSample(data, now, rates));
        return rates;
    }

    public static long calculateRecipeEta(RecipeData current, RecipeData previous, long elapsedMs) {
        if (current == null || !current.hasProgress() || !current.active() || current.isStalled()) return -1;
        if (current.progress() == current.maxProgress()) return 0;
        if (previous == null || !previous.active() || previous.isStalled() || elapsedMs <= 0 || elapsedMs > EXPIRE_MS
                || current.maxProgress() != previous.maxProgress() || current.progress() <= previous.progress()) return -1;
        return (long) Math.ceil((current.maxProgress() - current.progress()) * (double) elapsedMs
                / (current.progress() - previous.progress()) / 1000.0);
    }

    public static long getRecipeEta(BlockPos pos, TelemetryData data) {
        if (pos == null) return -1;
        sweepIfDue();
        Entry entry = CACHE.get(pos);
        boolean synced = entry != null && entry.data() == data && System.currentTimeMillis() - entry.receivedTimeMs() <= EXPIRE_MS;
        return updateRecipeEta(pos, data, synced, System.currentTimeMillis());
    }

    private static long updateRecipeEta(BlockPos pos, TelemetryData data, boolean synced, long now) {
        RecipeData recipe = data != null ? data.recipeData() : null;
        if (recipe == null) {
            RECIPE_CACHE.remove(pos);
            return -1;
        }
        RecipeSample previous = RECIPE_CACHE.get(pos);
        if (previous != null && previous.synced() != synced) previous = null;
        if (previous != null && recipe.equals(previous.data())) {
            return now - previous.timeMs() <= EXPIRE_MS ? previous.etaSeconds() : -1;
        }
        long eta = calculateRecipeEta(recipe, previous != null ? previous.data() : null,
                previous != null ? now - previous.timeMs() : 0);
        RECIPE_CACHE.put(pos.immutable(), new RecipeSample(recipe, now, eta, synced));
        return eta;
    }

    public static CachedHudRenderData buildRenderData(TelemetryData data) {
        return buildRenderData(data, -1);
    }

    private static CachedHudRenderData buildRenderData(TelemetryData data, long recipeEta) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        int itemsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ITEMS, 0xFFD54F);
        int fluidsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_FLUIDS, 0x4FC3F7);
        int chemicalsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_CHEMICALS, 0xAEEA00);
        int kineticColor = ClientConfig.parseHexColor(ClientConfig.COLOR_KINETIC, 0xFF9E59);
        int positiveEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE);
        int negativeEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_NEGATIVE, 0xFF5252);
        int neutralEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_NEUTRAL, 0xE040FB);
        int detailedPositiveEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE);
        int sideColor = ClientConfig.parseHexColor(ClientConfig.COLOR_SIDES, 0x69F0AE);
        int idleColor = ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_IDLE, 0xAAAAAA);
        int headerColor = ClientConfig.parseHexColor(ClientConfig.COLOR_HEADER, 0x00FFCC);

        String compactMetricStr;
        int compactMetricColor = 0xFFFFFF;

        if (data.hasKinetic() || Math.abs(data.kineticSpeed()) > 0f) {
            String dirSuffix = (data.kineticDirection() != null && data.kineticDirection() != CreateKineticInspector.RotationDirection.STATIONARY)
                    ? " " + data.kineticDirection().getLabel()
                    : "";
            compactMetricStr = String.format("%.0f RPM%s", Math.abs(data.kineticSpeed()), dirSuffix);
            compactMetricColor = kineticColor;
        } else if (data.itemThroughput() > 0f || (data.hasItems() && !data.hasFluids() && !data.hasChemicals() && !data.hasEnergy())) {
            compactMetricStr = formatItemRate(data.itemThroughput());
            compactMetricColor = itemsColor;
        } else if (data.fluidThroughput() > 0f || (data.hasFluids() && !data.hasChemicals() && !data.hasEnergy())) {
            compactMetricStr = formatFluidRate(data.fluidThroughput());
            compactMetricColor = fluidsColor;
        } else if (data.chemicalThroughput() > 0f || (data.hasChemicals() && !data.hasEnergy())) {
            if (data.chemicalThroughput() > 0.001f) {
                compactMetricStr = formatChemicalRate(data.chemicalThroughput());
            } else if (data.chemicalCapacity() > 0) {
                compactMetricStr = "🧪 " + MetricResolver.formatVolumeWithCapacity(data.chemicalAmount(), data.chemicalCapacity());
            } else {
                compactMetricStr = formatChemicalRate(data.chemicalThroughput());
            }
            compactMetricColor = chemicalsColor;
        } else if (data.hasEnergy() || data.energyDelta() != 0f) {
            compactMetricStr = formatEnergyRate(data.energyDelta());
            compactMetricColor = data.energyDelta() > 0 ? positiveEnergyColor : (data.energyDelta() < 0 ? negativeEnergyColor : neutralEnergyColor);
        } else if (data.hasStorage()) {
            compactMetricStr = MetricResolver.formatCompactStorageSummary(
                    data.storageCurrent(),
                    data.storageMax(),
                    data.isStorageInfinite(),
                    MetricResolver.calculateEta(data.storageCurrent(), data.storageMax(), data.netRate(), data.isStorageInfinite(), data.isStorageDraining())
            );
            compactMetricColor = MetricResolver.getStorageBarColor(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
        } else {
            compactMetricStr = Component.translatable("machinemetrics.state.idle").getString();
            compactMetricColor = idleColor;
        }

        if (data.recipeData() != null && data.recipeData().hasProgress()) {
            compactMetricStr = MetricResolver.formatRecipeProgress(data.recipeData(), recipeEta);
            compactMetricColor = MetricResolver.getRecipeColor(data);
        }
        Component compactTitleComp = Component.translatable("machinemetrics.hud.title");
        Component compactMetricComp = Component.literal(compactMetricStr);

        int compactTitleWidth = font != null ? font.width(compactTitleComp) : 80;
        int compactMetricWidth = font != null ? font.width(compactMetricStr) : 80;
        int compactWidth = Math.max(110, Math.max(compactTitleWidth, compactMetricWidth) + 30);
        int compactHeight = 30;
        int compactBadgeColor = getStatusColor(data.bottleneckState());
        if (data.recipeData() != null && data.recipeData().isStalled()) compactBadgeColor = MetricResolver.getRecipeColor(data);

        Component detailedTitleComp = Component.translatable("machinemetrics.hud.detailed_title");
        Component detailedStateComp = MetricResolver.getMachineStateComponent(data);
        int detailedStateColor = getStatusColor(data.bottleneckState());
        if (data.recipeData() != null && data.recipeData().isStalled()) detailedStateColor = MetricResolver.getRecipeColor(data);

        List<RenderRow> detailedRows = new ArrayList<>();
        if (data.recipeData() != null && data.recipeData().hasProgress()) {
            String value = MetricResolver.formatRecipeProgress(data.recipeData(), recipeEta);
            detailedRows.add(new RenderRow(Component.translatable("machinemetrics.metrics.recipe_progress"),
                    Component.literal(value), MetricResolver.getRecipeColor(data), font != null ? font.width(value) : 0));
        }

        if (data.hasKinetic() || Math.abs(data.kineticSpeed()) > 0f || data.kineticCapacity() > 0f) {
            String dirSuffix = (data.kineticDirection() != null && data.kineticDirection() != CreateKineticInspector.RotationDirection.STATIONARY)
                    ? " " + data.kineticDirection().getLabel()
                    : "";
            String speedLabel = Component.translatable("machinemetrics.metrics.speed").getString() + ":";
            String speedVal = String.format("%.0f RPM%s", Math.abs(data.kineticSpeed()), dirSuffix);
            detailedRows.add(new RenderRow(
                    Component.literal(speedLabel),
                    Component.literal(speedVal),
                    kineticColor,
                    font != null ? font.width(speedVal) : 0
            ));

            float actualCapacity = data.kineticCapacity();
            float actualStress = data.kineticStress();

            String stressLabel = Component.translatable("machinemetrics.metrics.stress").getString() + ":";
            String stressVal;
            if (actualCapacity > 0f) {
                float stressPct = (actualStress / actualCapacity) * 100f;
                stressVal = String.format("%.0f / %.0f SU (%.0f%%)", actualStress, actualCapacity, stressPct);
            } else if (actualStress > 0f) {
                stressVal = String.format("%.0f SU", actualStress);
            } else {
                stressVal = "0 SU";
            }
            int stressColor = data.bottleneckState() == TelemetryData.BottleneckState.OVERLOADED ?
                    ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_OVERLOADED, 0xFF3333) : kineticColor;
            detailedRows.add(new RenderRow(
                    Component.literal(stressLabel),
                    Component.literal(stressVal),
                    stressColor,
                    font != null ? font.width(stressVal) : 0
            ));

            if (data.kineticBlockStress() > 0.001f) {
                String impactLabel = Component.translatable("machinemetrics.metrics.stress_impact").getString() + ":";
                String impactVal = String.format("%.0f SU", data.kineticBlockStress());
                detailedRows.add(new RenderRow(
                        Component.literal(impactLabel),
                        Component.literal(impactVal),
                        kineticColor,
                        font != null ? font.width(impactVal) : 0
                ));
            }
        }

        if (data.bottleneckState() != TelemetryData.BottleneckState.IDLE) {
            if (data.hasItems() || data.itemThroughput() > 0f) {
                String labelStr = Component.translatable("machinemetrics.metrics.items").getString() + ":";
                String valStr = formatItemRate(data.itemThroughput());
                detailedRows.add(new RenderRow(
                        Component.literal(labelStr),
                        Component.literal(valStr),
                        itemsColor,
                        font != null ? font.width(valStr) : 0
                ));
            }

            if (data.hasFluids() || data.fluidThroughput() > 0f) {
                String labelStr = Component.translatable("machinemetrics.metrics.fluids").getString() + ":";
                String valStr;
                if (data.fluidCapacity() > 0) {
                    String vol = MetricResolver.formatVolumeWithCapacity(data.fluidAmount(), data.fluidCapacity());
                    String namePart = (data.fluidName() != null && !data.fluidName().isEmpty())
                            ? data.fluidName() + " " : "";
                    valStr = data.fluidThroughput() > 0.001f
                            ? namePart + vol + " | " + formatFluidRate(data.fluidThroughput())
                            : namePart + vol;
                } else {
                    valStr = formatFluidRate(data.fluidThroughput());
                }
                detailedRows.add(new RenderRow(
                        Component.literal(labelStr),
                        Component.literal(valStr),
                        fluidsColor,
                        font != null ? font.width(valStr) : 0
                ));
            }

            if (data.hasChemicals() || data.chemicalThroughput() > 0f) {
                String labelStr = Component.translatable("machinemetrics.metrics.chemicals").getString() + ":";
                String valStr;
                if (data.chemicalCapacity() > 0) {
                    String vol = MetricResolver.formatVolumeWithCapacity(data.chemicalAmount(), data.chemicalCapacity());
                    valStr = data.chemicalThroughput() > 0.001f
                            ? vol + " | " + formatChemicalRate(data.chemicalThroughput())
                            : vol;
                } else {
                    valStr = formatChemicalRate(data.chemicalThroughput());
                }
                detailedRows.add(new RenderRow(
                        Component.literal(labelStr),
                        Component.literal(valStr),
                        chemicalsColor,
                        font != null ? font.width(valStr) : 0
                ));
            }

            if (data.hasEnergy() || data.energyDelta() != 0f) {
                String labelStr = Component.translatable("machinemetrics.metrics.energy").getString() + ":";
                String valStr = formatEnergyRate(data.energyDelta());
                int energyColor = data.energyDelta() > 0 ? detailedPositiveEnergyColor : (data.energyDelta() < 0 ? negativeEnergyColor : neutralEnergyColor);
                detailedRows.add(new RenderRow(
                        Component.literal(labelStr),
                        Component.literal(valStr),
                        energyColor,
                        font != null ? font.width(valStr) : 0
                ));
            }
        }

        if (data.hasStorage()) {
            boolean showStorage = ClientConfig.SHOW_STORAGE_CAPACITY == null || ClientConfig.SHOW_STORAGE_CAPACITY.get();
            if (showStorage) {
                String progressBar = MetricResolver.buildStorageProgressBar(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
                int barColor = MetricResolver.getStorageBarColor(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
                detailedRows.add(new RenderRow(
                        Component.literal(progressBar),
                        Component.literal(""),
                        barColor,
                        0
                ));
            }

            boolean showTimeToFull = ClientConfig.SHOW_TIME_TO_FULL == null || ClientConfig.SHOW_TIME_TO_FULL.get();
            if (showTimeToFull) {
                MetricResolver.EtaResult eta = MetricResolver.calculateEta(
                        data.storageCurrent(),
                        data.storageMax(),
                        data.netRate(),
                        data.isStorageInfinite(),
                        data.isStorageDraining()
                );
                if (eta.hasEta()) {
                    Component etaComp = (eta.type() == MetricResolver.EtaType.FULL_IN)
                            ? Component.translatable("machinemetrics.hud.storage.full_in", eta.formatted())
                            : Component.translatable("machinemetrics.hud.storage.empty_in", eta.formatted());
                    int etaColor = MetricResolver.getEtaColor(eta.seconds());
                    detailedRows.add(new RenderRow(
                            etaComp,
                            Component.literal(""),
                            etaColor,
                            0
                    ));
                }
            }
        }

        if (data.targetedFace() != null && data.targetedIo() != null && data.targetedIo() != com.alikuxac.machinemetrics.telemetry.DirectionalIo.NONE) {
            int ioColor = switch (data.targetedIo()) {
                case INPUT -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_INPUT, 0x4FC3F7);
                case OUTPUT -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_OUTPUT, 0xFFA726);
                case BIDIRECTIONAL -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_BIDIRECTIONAL, 0xCE93D8);
                default -> 0xFFFFFF;
            };

            MutableComponent faceLabel = Component.literal("▶ [")
                    .append(Component.literal(data.targetedFace().getName().toUpperCase()).withStyle(ChatFormatting.BOLD))
                    .append(Component.literal("] ["))
                    .append(MetricResolver.getDirectionalIoComponent(data.targetedIo()))
                    .append(Component.literal("]"));

            StringBuilder valSb = new StringBuilder();
            if (data.targetedThroughput() > 0.001f) {
                valSb.append(String.format("%.1f/s ", data.targetedThroughput()));
            }
            if (data.targetedState() != null
                    && data.targetedState() != TelemetryData.BottleneckState.IDLE
                    && data.targetedState() != TelemetryData.BottleneckState.OPTIMAL) {
                valSb.append("[").append(MetricResolver.getStateComponent(data.targetedState()).getString()).append("]");
            }
            String valStr = valSb.toString().trim();

            detailedRows.add(new RenderRow(
                    faceLabel,
                    Component.literal(valStr),
                    ioColor,
                    font != null ? font.width(valStr) : 0
            ));
        }

        if (data.hasActiveSides()) {
            Direction[] directions = Direction.values();
            List<Direction> activeItemSides = new ArrayList<>();
            List<Direction> activeFluidSides = new ArrayList<>();
            List<Direction> activeChemicalSides = new ArrayList<>();
            Float firstItemRate = null;
            Float firstFluidRate = null;
            Float firstChemicalRate = null;
            boolean allItemRatesEqual = true;
            boolean allFluidRatesEqual = true;
            boolean allChemicalRatesEqual = true;

            for (Direction dir : directions) {
                float itemVal = data.getItemSideRate(dir);
                float fluidVal = data.getFluidSideRate(dir);
                float chemVal = data.getChemicalSideRate(dir);

                if (itemVal > 0.01f) {
                    activeItemSides.add(dir);
                    if (firstItemRate == null) {
                        firstItemRate = itemVal;
                    } else if (Math.abs(firstItemRate - itemVal) > 0.01f) {
                        allItemRatesEqual = false;
                    }
                }

                if (fluidVal > 0.01f) {
                    activeFluidSides.add(dir);
                    if (firstFluidRate == null) {
                        firstFluidRate = fluidVal;
                    } else if (Math.abs(firstFluidRate - fluidVal) > 0.01f) {
                        allFluidRatesEqual = false;
                    }
                }

                if (chemVal > 0.01f) {
                    activeChemicalSides.add(dir);
                    if (firstChemicalRate == null) {
                        firstChemicalRate = chemVal;
                    } else if (Math.abs(firstChemicalRate - chemVal) > 0.01f) {
                        allChemicalRatesEqual = false;
                    }
                }
            }

            boolean canGroupAll = (activeItemSides.isEmpty() || (activeItemSides.size() == 6 && allItemRatesEqual)) &&
                                   (activeFluidSides.isEmpty() || (activeFluidSides.size() == 6 && allFluidRatesEqual)) &&
                                   (activeChemicalSides.isEmpty() || (activeChemicalSides.size() == 6 && allChemicalRatesEqual)) &&
                                   (!activeItemSides.isEmpty() || !activeFluidSides.isEmpty() || !activeChemicalSides.isEmpty());

            if (canGroupAll) {
                String allSidesLabel = Component.translatable("machinemetrics.metrics.all_sides").getString();
                StringBuilder summaryText = new StringBuilder("  └ [").append(allSidesLabel).append("] ");
                if (firstItemRate != null) {
                    summaryText.append(String.format("📦 %s ", formatItemRate(firstItemRate)));
                }
                if (firstFluidRate != null) {
                    summaryText.append(String.format("💧 %s ", formatFluidRate(firstFluidRate)));
                }
                if (firstChemicalRate != null) {
                    summaryText.append(String.format("🧪 %s", formatChemicalRate(firstChemicalRate)));
                }
                String labelStr = summaryText.toString().trim() + ":";
                detailedRows.add(new RenderRow(
                        Component.literal(labelStr),
                        Component.literal(""),
                        sideColor,
                        0
                ));
            } else {
                for (Direction dir : directions) {
                    float itemVal = data.getItemSideRate(dir);
                    float fluidVal = data.getFluidSideRate(dir);
                    float chemVal = data.getChemicalSideRate(dir);

                    boolean isTargetedFace = data.targetedFace() != null && dir == data.targetedFace();
                    boolean hasTargetedIo = isTargetedFace && (data.targetedThroughput() > 0.001f
                            || itemVal > 0.01f || fluidVal > 0.01f || chemVal > 0.01f);
                    if (hasTargetedIo) {
                        continue;
                    }

                    if (itemVal > 0.01f || fluidVal > 0.01f || chemVal > 0.01f) {
                        StringBuilder sideText = new StringBuilder();
                        sideText.append("  └ [").append(dir.getName().toUpperCase()).append("] ");
                        
                        if (itemVal > 0.01f) {
                            sideText.append(String.format("📦 %s ", formatItemRate(itemVal)));
                        }
                        if (fluidVal > 0.01f) {
                            sideText.append(String.format("💧 %s ", formatFluidRate(fluidVal)));
                        }
                        if (chemVal > 0.01f) {
                            sideText.append(String.format("🧪 %s", formatChemicalRate(chemVal)));
                        }
                        String labelStr = sideText.toString().trim() + ":";
                        detailedRows.add(new RenderRow(
                                Component.literal(labelStr),
                                Component.literal(""),
                                sideColor,
                                0
                        ));
                    }
                }
            }
        }

        int headerLineWidth = (font != null ? font.width(detailedTitleComp) + font.width(detailedStateComp) : 100) + 20;

        int maxRowWidth = 0;
        for (RenderRow row : detailedRows) {
            int labelW = font != null ? font.width(row.labelComp()) : 0;
            int rowW = labelW + row.valueWidth() + 20;
            if (rowW > maxRowWidth) {
                maxRowWidth = rowW;
            }
        }

        int detailedWidth = Math.max(140, Math.max(headerLineWidth, maxRowWidth));
        int lineHeight = 12;
        int detailedHeight = detailedRows.isEmpty() ? 22 : 24 + (detailedRows.size() * lineHeight);

        return new CachedHudRenderData(
                data,
                compactTitleComp,
                compactMetricComp,
                compactMetricColor,
                compactWidth,
                compactHeight,
                compactBadgeColor,
                detailedTitleComp,
                detailedStateComp,
                detailedStateColor,
                detailedRows,
                detailedWidth,
                detailedHeight,
                headerColor
        );
    }

    private static Component getStateComponent(TelemetryData.BottleneckState state) {
        return switch (state) {
            case OPTIMAL -> Component.translatable("machinemetrics.state.optimal");
            case STARVED -> Component.translatable("machinemetrics.state.starved");
            case CLOGGED -> Component.translatable("machinemetrics.state.clogged");
            case OVERLOADED -> Component.translatable("machinemetrics.state.overloaded");
            case IDLE -> Component.translatable("machinemetrics.state.idle");
        };
    }

    private static int getStatusColor(TelemetryData.BottleneckState state) {
        return switch (state) {
            case OPTIMAL -> ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_OPTIMAL, 0x55FF55);
            case STARVED -> ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_STARVED, 0xFFFF55);
            case CLOGGED -> ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_CLOGGED, 0xFF5555);
            case OVERLOADED -> ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_OVERLOADED, 0xFF3333);
            case IDLE -> ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_IDLE, 0xAAAAAA);
        };
    }

    private static String formatItemRate(float rate) {
        if (rate <= 0.001f) return Component.translatable("machinemetrics.metrics.none").getString();
        boolean compact = ClientConfig.COMPACT_NUMBERS == null || ClientConfig.COMPACT_NUMBERS.get();
        return MetricResolver.formatItemRate(rate, compact);
    }

    private static String formatEnergyRate(float rate) {
        return MetricResolver.formatEnergyRate(rate);
    }

    private static String formatFluidRate(float rate) {
        if (rate <= 0.001f) return Component.translatable("machinemetrics.metrics.none").getString();
        boolean compact = ClientConfig.COMPACT_NUMBERS == null || ClientConfig.COMPACT_NUMBERS.get();
        return MetricResolver.formatFluidRate(rate, compact);
    }

    private static String formatChemicalRate(float rate) {
        if (rate <= 0.001f) return Component.translatable("machinemetrics.metrics.none").getString();
        boolean compact = ClientConfig.COMPACT_NUMBERS == null || ClientConfig.COMPACT_NUMBERS.get();
        return MetricResolver.formatFluidRate(rate, compact);
    }
}

