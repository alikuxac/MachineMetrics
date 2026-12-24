package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.compat.ae2.AE2NetworkInspector;
import com.alikuxac.machinemetrics.compat.ae2.AE2NetworkInspector.AE2StabilityState;
import com.alikuxac.machinemetrics.compat.kubejs.KubeJsBridge;
import com.alikuxac.machinemetrics.compat.kubejs.MetricLine;
import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector;
import com.alikuxac.machinemetrics.compat.infohud.InfoHudDetector;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismChemicalInspector;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.network.RequestTelemetryPayload;
import com.alikuxac.machinemetrics.platform.Services.ClientSampler;
import com.alikuxac.machinemetrics.telemetry.RedstoneData;
import com.alikuxac.machinemetrics.telemetry.GeneratorData;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.alikuxac.machinemetrics.platform.network.NetworkPlatform;

import java.util.ArrayList;
import java.util.List;

public class TelemetryHudRenderer {

    public record HudLine(Component text, int color) {}

    private static BlockPos currentHoverPos = null;
    private static Direction currentHoverFace = null;
    private static long hoverStartTimeMs = 0L;
    private static BlockPos lastSentPos = null;
    private static Direction lastSentFace = null;
    private static long lastRequestTimeMs = 0L;

    private static BlockPos cachedLinesPos = null;
    private static Direction cachedLinesFace = null;
    private static int cachedLinesDataSig = 0;
    private static int cachedLinesConfigSig = 0;
    private static List<HudLine> cachedLines = null;
    private static String cachedMachineName = null;

    private static BlockPos cachedPinnedLinesPos = null;
    private static Direction cachedPinnedLinesFace = null;
    private static int cachedPinnedLinesDataSig = 0;
    private static int cachedPinnedLinesConfigSig = 0;
    private static List<HudLine> cachedPinnedLines = null;
    private static String cachedPinnedMachineName = null;

    private static final long LOCAL_SAMPLE_INTERVAL_MS = 100L;
    private record LocalSampleKey(BlockPos pos, Direction face) {}
    private record LocalSample(TelemetryData data, long timeMs) {}
    private static final java.util.Map<LocalSampleKey, LocalSample> LOCAL_SAMPLES = new java.util.HashMap<>();

    private static TelemetryData sampleLocal(ClientSampler sampler, BlockPos pos, Direction face, long now) {
        LOCAL_SAMPLES.keySet().removeIf(key -> !key.pos().equals(currentHoverPos) && !PinnedTargetManager.isPinned(key.pos()));
        LocalSampleKey key = new LocalSampleKey(pos.immutable(), face);
        LocalSample local = LOCAL_SAMPLES.get(key);
        if (local == null || now - local.timeMs() >= LOCAL_SAMPLE_INTERVAL_MS) {
            local = new LocalSample(sampler.sample(pos, face), now);
            LOCAL_SAMPLES.put(key, local);
        }
        return local.data();
    }

    private static int computeConfigSignature() {
        return java.util.Objects.hash(
                ClientConfig.COMPACT_MODE != null && ClientConfig.COMPACT_MODE.get(),
                ClientConfig.COMPACT_TEMPLATE != null ? ClientConfig.COMPACT_TEMPLATE.get() : "",
                ClientConfig.SHOW_MACHINE_TITLE != null && ClientConfig.SHOW_MACHINE_TITLE.get(),
                ClientConfig.SHOW_STATUS_BADGE != null && ClientConfig.SHOW_STATUS_BADGE.get(),
                ClientConfig.SHOW_STORAGE_CAPACITY != null && ClientConfig.SHOW_STORAGE_CAPACITY.get(),
                ClientConfig.SHOW_TIME_TO_FULL != null && ClientConfig.SHOW_TIME_TO_FULL.get(),
                ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS != null && ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.get(),
                ClientConfig.AUTO_HIDE_REDUNDANT_WITH_INFOHUD != null && ClientConfig.AUTO_HIDE_REDUNDANT_WITH_INFOHUD.get(),
                ClientConfig.COLOR_HEADER != null ? ClientConfig.COLOR_HEADER.get() : "",
                ClientConfig.COLOR_ITEMS != null ? ClientConfig.COLOR_ITEMS.get() : "",
                ClientConfig.COLOR_FLUIDS != null ? ClientConfig.COLOR_FLUIDS.get() : "",
                ClientConfig.COLOR_CHEMICALS != null ? ClientConfig.COLOR_CHEMICALS.get() : "",
                ClientConfig.COLOR_KINETIC != null ? ClientConfig.COLOR_KINETIC.get() : "",
                ClientConfig.COMPACT_NUMBERS.get(),
                ClientConfig.SHOW_SPEED.get(), ClientConfig.SHOW_ROTATION_DIRECTION.get(),
                ClientConfig.SHOW_NETWORK_STRESS.get(), ClientConfig.SHOW_HEADROOM.get(), ClientConfig.SHOW_LOCAL_IMPACT.get(),
                ClientConfig.SHOW_ENERGY_FE.get(), ClientConfig.SHOW_ITEMS_THROUGHPUT.get(),
                ClientConfig.SHOW_FLUIDS_THROUGHPUT.get(), ClientConfig.SHOW_CHEMICALS_THROUGHPUT.get(),
                ClientConfig.SHOW_AE2_POWER.get(), ClientConfig.SHOW_AE2_STABILITY.get(), ClientConfig.SHOW_AE2_CHANNELS.get(),
                ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD.get(), ClientConfig.AE2_POWER_UNIT.get(),
                AE2NetworkInspector.getClientSelectedPowerUnit(), InfoHudDetector.isInfoHudPresent(),
                ClientConfig.COLOR_ENERGY_POSITIVE.get(), ClientConfig.COLOR_ENERGY_NEGATIVE.get(),
                ClientConfig.COLOR_AE2_POWER.get(), ClientConfig.COLOR_AE2_BROWNOUT.get(),
                ClientConfig.COLOR_STORAGE_NORMAL.get(), ClientConfig.COLOR_STORAGE_WARNING.get(), ClientConfig.COLOR_STORAGE_CRITICAL.get(),
                ClientConfig.COLOR_ETA_NORMAL.get(), ClientConfig.COLOR_ETA_WARNING.get(), ClientConfig.COLOR_ETA_CRITICAL.get(),
                ClientConfig.STORAGE_WARNING_THRESHOLD.get(), ClientConfig.STORAGE_CRITICAL_THRESHOLD.get(),
                ClientConfig.ETA_WARNING_THRESHOLD_SECONDS.get(), ClientConfig.ETA_CRITICAL_THRESHOLD_SECONDS.get(),
                ClientConfig.COLOR_STATE_STARVED.get(), ClientConfig.COLOR_STATE_CLOGGED.get(), ClientConfig.COLOR_STATE_OVERLOADED.get(),
                ClientConfig.COLOR_REDSTONE_ACTIVE.get(), ClientConfig.COLOR_REDSTONE_IDLE.get(), ClientConfig.COLOR_REDSTONE_LOCKED.get(),
                ClientConfig.SHOW_TARGETED_FACE_IO != null && ClientConfig.SHOW_TARGETED_FACE_IO.get(),
                ClientConfig.SHOW_REDSTONE != null && ClientConfig.SHOW_REDSTONE.get(),
                ClientConfig.REQUIRE_INSPECTION_ITEM != null && ClientConfig.REQUIRE_INSPECTION_ITEM.get()
        );
    }

    private static int computeDataSignature(TelemetryData data) {
        if (data == null) {
            return 0;
        }
        return java.util.Objects.hash(
                data.bottleneckState(),
                data.itemThroughput(),
                data.fluidThroughput(),
                data.chemicalThroughput(),
                data.kineticSpeed(),
                data.energyDelta(),
                data.storageCurrent(),
                data.storageMax(),
                data.netRate(),
                data.hasItems(),
                data.hasFluids(),
                data.hasChemicals(),
                data.hasEnergy(),
                data.hasKinetic(),
                data.hasAe2Network(),
                data.serverDisabledMask(),
                data.targetedFace(),
                data.targetedIo(),
                data.targetedState(),
                data.targetedThroughput(),
                data.redstoneData(),
                data.recipeData(),
                data.generatorData(),
                data.kineticStress(), data.kineticCapacity(), data.kineticBlockStress(), data.kineticDirection(),
                data.fluidAmount(), data.fluidCapacity(), data.fluidName(),
                data.chemicalAmount(), data.chemicalCapacity(), data.chemicalName(),
                data.aePowerRate(), data.aePowerDrain(), data.aeSubnetDrain(), data.aeSubnetCount(),
                data.aeStoredPower(), data.aeMaxPower(), data.aeStabilityState(), data.aeIsCreative(),
                data.aeUsedChannels(), data.aeMaxChannels(), data.logisticsFlags()
        );
    }

    private static List<HudLine> getCachedLines(String machineName, TelemetryData data, MetricResolver.EtaResult eta,
                                                BlockPos pos, Direction face) {
        long recipeEta = ClientTelemetryCache.getRecipeEta(pos, data);
        var rates = ClientTelemetryCache.getLiveRates(pos, data);
        int dataSig = java.util.Objects.hash(computeDataSignature(data), machineName, eta, recipeEta, rates);
        int configSig = computeConfigSignature();
        if (cachedLines != null
                && pos != null && pos.equals(cachedLinesPos)
                && face == cachedLinesFace
                && dataSig == cachedLinesDataSig
                && configSig == cachedLinesConfigSig) {
            return cachedLines;
        }
        List<HudLine> lines = buildHudLines(machineName, data, eta, recipeEta, rates);
        cachedLines = lines;
        cachedLinesPos = pos;
        cachedLinesFace = face;
        cachedLinesDataSig = dataSig;
        cachedLinesConfigSig = configSig;
        return lines;
    }

    public static void invalidateLineCache() {
        cachedLines = null;
        cachedLinesPos = null;
        cachedLinesFace = null;
        cachedMachineName = null;
        cachedPinnedLines = null;
        cachedPinnedLinesPos = null;
        cachedPinnedLinesFace = null;
        cachedPinnedMachineName = null;
        LOCAL_SAMPLES.clear();
    }

    private static List<HudLine> withCustomMetrics(List<HudLine> lines, BlockPos pos, Direction face) {
        List<MetricLine> custom = KubeJsBridge.collectMetrics(Minecraft.getInstance().level, pos, face);
        if (custom.isEmpty()) {
            return lines;
        }
        List<HudLine> result = new ArrayList<>(lines);
        for (MetricLine line : custom) {
            String text = line.value().isEmpty() ? line.label() : line.label() + ": " + line.value();
            result.add(new HudLine(Component.literal(text), line.color()));
        }
        return result;
    }

    private static List<HudLine> attachPinnedBadge(List<HudLine> lines) {
        if (lines == null || lines.isEmpty()) {
            return lines;
        }
        List<HudLine> result = new ArrayList<>(lines);
        HudLine first = result.get(0);
        Component badge = Component.literal("📌 [")
                .append(Component.translatable("machinemetrics.pin.badge").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("] "));
        Component newHeader = Component.empty().append(badge).append(first.text());
        result.set(0, new HudLine(newHeader, first.color()));
        return result;
    }

    private static List<HudLine> getCachedPinnedLines(String machineName, TelemetryData data, MetricResolver.EtaResult eta,
                                                      BlockPos pos, Direction face) {
        long recipeEta = ClientTelemetryCache.getRecipeEta(pos, data);
        var rates = ClientTelemetryCache.getLiveRates(pos, data);
        int dataSig = java.util.Objects.hash(computeDataSignature(data), machineName, eta, recipeEta, rates);
        int configSig = computeConfigSignature();
        if (cachedPinnedLines != null
                && pos != null && pos.equals(cachedPinnedLinesPos)
                && face == cachedPinnedLinesFace
                && dataSig == cachedPinnedLinesDataSig
                && configSig == cachedPinnedLinesConfigSig) {
            return cachedPinnedLines;
        }
        List<HudLine> rawLines = buildHudLines(machineName, data, eta, recipeEta, rates);
        List<HudLine> pinnedLines = attachPinnedBadge(rawLines);
        cachedPinnedLines = pinnedLines;
        cachedPinnedLinesPos = pos;
        cachedPinnedLinesFace = face;
        cachedPinnedLinesDataSig = dataSig;
        cachedPinnedLinesConfigSig = configSig;
        return pinnedLines;
    }

    private static String getCachedMachineName(Minecraft mc, BlockPos pos) {
        if (cachedMachineName != null && pos.equals(cachedLinesPos)) {
            return cachedMachineName;
        }
        String name = MetricResolver.getBlockOrMachineName(mc.level, pos);
        cachedMachineName = name;
        return name;
    }

    public static void renderHud(GuiGraphicsExtractor graphics, ClientSampler sampler) {
        if (!KeyBindings.hudEnabled) {
            return;
        }

        if (ClientConfig.HUD_ENABLED != null && !ClientConfig.HUD_ENABLED.get()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof HudPositionScreen) return;
        if (mc.player == null || mc.level == null || mc.getConnection() == null) {
            return;
        }

        PinnedTargetManager.tick(mc);
        if (!InspectionGate.canInspect(mc.player)) return;
        PinnedTargetManager.pollIfDue(mc);

        boolean isPinned = PinnedTargetManager.isPinned();
        BlockPos pinnedPos = PinnedTargetManager.getPinnedPos();
        Direction pinnedFace = PinnedTargetManager.getPinnedFace();

        BlockPos targetPos = null;
        Direction hitFace = null;
        if (InspectionGate.canInspect(mc.player)) {
            HitResult hitResult = InspectionGate.performRaycast(mc);
            if (hitResult != null && hitResult.getType() == HitResult.Type.BLOCK) {
                BlockHitResult blockHitResult = (BlockHitResult) hitResult;
                targetPos = blockHitResult.getBlockPos();
                hitFace = blockHitResult.getDirection();
            }
        }

        if (!KubeJsBridge.shouldInspect(mc.player, targetPos)) {
            targetPos = null;
            hitFace = null;
        }

        long now = System.currentTimeMillis();

        if (targetPos == null) {
            if (currentHoverPos != null) {
                if (!PinnedTargetManager.isPinned(currentHoverPos)) {
                    ClientTelemetryCache.remove(currentHoverPos);
                }
                currentHoverPos = null;
                currentHoverFace = null;
            }
        } else if (!targetPos.equals(currentHoverPos) || hitFace != currentHoverFace) {
            if (currentHoverPos != null && !PinnedTargetManager.isPinned(currentHoverPos)) {
                ClientTelemetryCache.remove(currentHoverPos);
            }
            currentHoverPos = targetPos;
            currentHoverFace = hitFace;
            hoverStartTimeMs = now;
            invalidateLineCache();
        }

        if (targetPos != null && (now - hoverStartTimeMs >= 120L)) {
            if (now - lastRequestTimeMs >= 200L || !targetPos.equals(lastSentPos) || hitFace != lastSentFace) {
                lastRequestTimeMs = now;
                lastSentPos = targetPos;
                lastSentFace = hitFace;
                try {
                    if (mc.getConnection() != null) {
                        NetworkPlatform.sendToServer(new RequestTelemetryPayload(targetPos, hitFace, PinnedTargetManager.isPinned(targetPos)));
                    }
                } catch (Exception ignored) {
                }
            }
        }

        int pinnedBorderColor = ClientConfig.parseHexColor(ClientConfig.PINNED_BORDER_COLOR, 0xFFFFD700);

        if (targetPos != null && isPinned && PinnedTargetManager.getTargets().size() == 1 && targetPos.equals(pinnedPos)) {
            TelemetryData data = ClientTelemetryCache.get(targetPos);
            if (data.isEmpty() || (data.sampledFace() != null && data.sampledFace() != hitFace)) {
                data = sampleLocal(sampler, targetPos, hitFace, now);
            }
            List<HudLine> lines = new ArrayList<>();
            if (data != null && !data.isEmpty()) {
                String machineName = getCachedMachineName(mc, targetPos);
                MetricResolver.EtaResult eta = ClientTelemetryCache.getEta(targetPos);
                lines = getCachedPinnedLines(machineName, data, eta, targetPos, hitFace);
            }
            lines = withCustomMetrics(lines, targetPos, hitFace);
            if (!lines.isEmpty()) {
                renderAdaptiveHud(graphics, mc, lines, -1, -1, pinnedBorderColor);
            }
            return;
        }

        int[] hoverBox = null;
        if (targetPos != null) {
            TelemetryData data = ClientTelemetryCache.get(targetPos);
            if (data.isEmpty() || (data.sampledFace() != null && data.sampledFace() != hitFace)) {
                data = sampleLocal(sampler, targetPos, hitFace, now);
            }

            List<HudLine> lines = new ArrayList<>();
            if (data != null && !data.isEmpty()) {
                String machineName = getCachedMachineName(mc, targetPos);
                MetricResolver.EtaResult eta = ClientTelemetryCache.getEta(targetPos);
                lines = getCachedLines(machineName, data, eta, targetPos, hitFace);
            }
            lines = withCustomMetrics(lines, targetPos, hitFace);
            if (!lines.isEmpty()) {
                hoverBox = renderAdaptiveHud(graphics, mc, lines);
            }
        }

        if (isPinned && (PinnedTargetManager.getTargets().size() > 1
                || KubeJsBridge.shouldInspect(mc.player, pinnedPos))) {
            List<HudLine> pinnedLines;
            if (PinnedTargetManager.getTargets().size() > 1) {
                pinnedLines = buildWatchlistLines(mc, sampler, now);
            } else {
                TelemetryData pinnedData = ClientTelemetryCache.get(pinnedPos);
                if (pinnedData.isEmpty() || (pinnedData.sampledFace() != null && pinnedData.sampledFace() != pinnedFace)) {
                    pinnedData = sampleLocal(sampler, pinnedPos, pinnedFace, now);
                }
                pinnedLines = new ArrayList<>();
                if (pinnedData != null && !pinnedData.isEmpty()) {
                    String pinnedName = PinnedTargetManager.getPinnedMachineName();
                    if (pinnedName == null) {
                        pinnedName = getCachedMachineName(mc, pinnedPos);
                    }
                    MetricResolver.EtaResult eta = ClientTelemetryCache.getEta(pinnedPos);
                    pinnedLines = getCachedPinnedLines(pinnedName, pinnedData, eta, pinnedPos, pinnedFace);
                }
                pinnedLines = withCustomMetrics(pinnedLines, pinnedPos, pinnedFace);
            }
            if (!pinnedLines.isEmpty()) {
                if (hoverBox != null) {
                    ClientConfig.HudAnchor anchor = ClientConfig.HUD_ANCHOR != null ? ClientConfig.HUD_ANCHOR.get() : ClientConfig.HudAnchor.TOP_LEFT;
                    int pinnedX = hoverBox[0];
                    int pinnedY;
                    if (anchor == ClientConfig.HudAnchor.BOTTOM_LEFT || anchor == ClientConfig.HudAnchor.BOTTOM_RIGHT) {
                        Font font = mc.font;
                        float scale = ClientConfig.HUD_SCALE != null ? ClientConfig.HUD_SCALE.get().floatValue() : 1.0f;
                        int pBoxHeight = Math.round(((pinnedLines.size() * (font.lineHeight + 3)) + 10) * scale);
                        pinnedY = hoverBox[1] - pBoxHeight - 6;
                    } else {
                        pinnedY = hoverBox[1] + hoverBox[3] + 6;
                    }
                    renderAdaptiveHud(graphics, mc, pinnedLines, pinnedX, pinnedY, pinnedBorderColor);
                } else {
                    renderAdaptiveHud(graphics, mc, pinnedLines, -1, -1, pinnedBorderColor);
                }
            }
        }
    }

    private static List<HudLine> buildWatchlistLines(Minecraft mc, ClientSampler sampler, long now) {
        List<HudLine> lines = new ArrayList<>();
        lines.add(new HudLine(Component.translatable("machinemetrics.pin.watchlist"),
                ClientConfig.parseHexColor(ClientConfig.COLOR_HEADER, 0x00FFCC)));
        for (var target : PinnedTargetManager.getTargets()) {
            if (!KubeJsBridge.shouldInspect(mc.player, target.pos())) continue;
            TelemetryData data = ClientTelemetryCache.get(target.pos());
            if (data.isEmpty()) {
                data = sampleLocal(sampler, target.pos(), target.face(), now);
            }
            boolean missing = data == null || data.isEmpty();
            var state = missing ? null : data.bottleneckState();
            boolean bottleneck = state == TelemetryData.BottleneckState.STARVED
                    || state == TelemetryData.BottleneckState.CLOGGED || state == TelemetryData.BottleneckState.OVERLOADED;
            Component status = missing ? Component.translatable("machinemetrics.pin.unavailable")
                    : MetricResolver.getMachineStateComponent(data);
            MutableComponent row = Component.literal(bottleneck ? "! " : "  ")
                    .append(target.machineName() + " (" + target.pos().toShortString() + ") | ")
                    .append(status);
            if (bottleneck) row.withStyle(ChatFormatting.BOLD);
            int color = !missing && data.recipeData() != null && data.recipeData().isStalled()
                    ? MetricResolver.getRecipeColor(data) : bottleneck ? 0xFFFFAA55 : 0xFFCCCCCC;
            lines.add(new HudLine(row, color));
        }
        return lines.size() > 1 ? lines : List.of();
    }

    static void addRecipeLine(List<HudLine> lines, TelemetryData data, long etaSeconds) {
        HudLine line = recipeLine(data, etaSeconds);
        if (line != null) lines.add(line);
    }

    static HudLine recipeLine(TelemetryData data, long etaSeconds) {
        if (data.recipeData() == null || !data.recipeData().hasProgress()) return null;
        Component text = Component.translatable("machinemetrics.metrics.recipe_progress")
                .append(": " + MetricResolver.formatRecipeProgress(data.recipeData(), etaSeconds));
        return new HudLine(text, MetricResolver.getRecipeColor(data));
    }

    public static List<HudLine> buildHudLines(String machineName, TelemetryData data) {
        return buildHudLines(machineName, data, null);
    }

    public static List<HudLine> buildHudLines(String machineName, TelemetryData data, MetricResolver.EtaResult cachedEta) {
        return buildHudLines(machineName, data, cachedEta, -1);
    }

    public static List<HudLine> buildHudLines(String machineName, TelemetryData data, MetricResolver.EtaResult cachedEta, long recipeEta) {
        return buildHudLines(machineName, data, cachedEta, recipeEta, ClientTelemetryCache.LiveRates.EMPTY);
    }

    public static List<HudLine> buildHudLines(String machineName, TelemetryData data, MetricResolver.EtaResult cachedEta,
                                             long recipeEta, ClientTelemetryCache.LiveRates rates) {
        boolean compact = ClientConfig.COMPACT_MODE != null && ClientConfig.COMPACT_MODE.get();
        List<HudLine> lines = new ArrayList<>(buildMetricLines(machineName, data, cachedEta, recipeEta));
        addNetChangeLine(lines, data, rates, compact);
        return lines;
    }

    static void addNetChangeLine(List<HudLine> lines, TelemetryData data, ClientTelemetryCache.LiveRates rates, boolean compact) {
        Component text = netChangeComponent(data, rates, compact);
        if (text != null) lines.add(new HudLine(text, 0xDDDDDD));
    }

    private static Component netChangeComponent(TelemetryData data, ClientTelemetryCache.LiveRates rates, boolean compact) {
        List<String> changes = new ArrayList<>();
        if (showNetRate(rates.itemsPerSecond(), compact) && !data.isItemsDisabledByServer()
                && (ClientConfig.SHOW_ITEMS_THROUGHPUT == null || ClientConfig.SHOW_ITEMS_THROUGHPUT.get())) {
            changes.add(formatSignedRate(rates.itemsPerSecond(), "items/s"));
        }
        if (showNetRate(rates.fluidPerTick(), compact) && !data.isFluidsDisabledByServer()
                && (ClientConfig.SHOW_FLUIDS_THROUGHPUT == null || ClientConfig.SHOW_FLUIDS_THROUGHPUT.get())) {
            changes.add(formatSignedRate(rates.fluidPerTick(), "mB/t"));
        }
        if (showNetRate(rates.energyPerTick(), compact) && !data.isEnergyDisabledByServer()
                && (ClientConfig.SHOW_ENERGY_FE == null || ClientConfig.SHOW_ENERGY_FE.get())) {
            changes.add(formatSignedRate(rates.energyPerTick(), "FE/t"));
        }
        return changes.isEmpty() ? null : Component.translatable("machinemetrics.metrics.net_change")
                .append(": " + String.join(" | ", changes));
    }

    private static String formatSignedRate(float rate, String unit) {
        return (rate > 0 ? "+" : "") + MetricResolver.formatCompactNumber(rate) + " " + unit;
    }

    private static boolean showNetRate(Float rate, boolean compact) {
        return rate != null && (!compact || Float.isFinite(rate) && Math.abs(rate) > 0.001f);
    }

    private static void addGeneratorLines(List<HudLine> lines, TelemetryData data) {
        GeneratorData generator = data.generatorData();
        if (generator == null || data.isEnergyDisabledByServer()
                || (ClientConfig.SHOW_ENERGY_FE != null && !ClientConfig.SHOW_ENERGY_FE.get())) return;
        int color = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE);
        if (generator.productionJoulesPerTick() >= 0) {
            lines.add(new HudLine(Component.translatable("machinemetrics.metrics.generator.production")
                    .append(": " + MetricResolver.formatCompactNumber(generator.productionJoulesPerTick()) + " J/t"), color));
        }
        if (generator.temperatureKelvin() >= 0) {
            lines.add(new HudLine(Component.translatable("machinemetrics.metrics.generator.temperature")
                    .append(": " + MetricResolver.formatCompactNumber((float) generator.temperatureKelvin()) + " K"), color));
        }
        if (generator.energyStoredJoules() >= 0 && generator.energyCapacityJoules() > 0) {
            lines.add(new HudLine(Component.translatable("machinemetrics.metrics.generator.energy")
                    .append(": " + MetricResolver.formatCompactNumber(generator.energyStoredJoules())
                            + " / " + MetricResolver.formatCompactNumber(generator.energyCapacityJoules()) + " J"), color));
        }
    }

    private static List<HudLine> buildMetricLines(String machineName, TelemetryData data, MetricResolver.EtaResult cachedEta, long recipeEta) {
        List<HudLine> lines = new ArrayList<>();

        boolean isCompact = ClientConfig.COMPACT_MODE != null && ClientConfig.COMPACT_MODE.get();
        if (isCompact) {
            String template = ClientConfig.COMPACT_TEMPLATE != null ? ClientConfig.COMPACT_TEMPLATE.get() : MetricResolver.DEFAULT_COMPACT_TEMPLATE;
            boolean adaptiveDefault = MetricResolver.DEFAULT_COMPACT_TEMPLATE.equals(template) || MetricResolver.LEGACY_COMPACT_TEMPLATE.equals(template);
            boolean adaptive = adaptiveDefault || template.contains("{summary}");
            MetricResolver.EtaResult eta = cachedEta != null && (adaptive || cachedEta.hasEta()) ? cachedEta : MetricResolver.calculateEta(
                    data.storageCurrent(),
                    data.storageMax(),
                    data.netRate(),
                    data.isStorageInfinite(),
                    data.isStorageDraining()
            );
            int headerColor = ClientConfig.parseHexColor(ClientConfig.COLOR_HEADER, 0x00FFCC);
            if (adaptive) {
                Component summary = CompactHudSummary.build(data, eta);
                MutableComponent resolved = Component.empty();
                if (adaptiveDefault) {
                    boolean showTitle = (ClientConfig.SHOW_MACHINE_TITLE == null || ClientConfig.SHOW_MACHINE_TITLE.get())
                            && !((ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS == null || ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.get()) && InfoHudDetector.isInfoHudPresent());
                    if (showTitle) resolved.append(Component.literal(machineName != null ? machineName : Component.translatable("machinemetrics.hud.title").getString()));
                    CompactHudSummary.append(resolved, summary);
                } else {
                    String[] parts = template.split(java.util.regex.Pattern.quote("{summary}"), -1);
                    for (int i = 0; i < parts.length; i++) {
                        resolved.append(MetricResolver.resolveTemplate(parts[i], machineName, data, eta));
                        if (i < parts.length - 1) resolved.append(summary);
                    }
                }
                if (!resolved.getString().isBlank()) lines.add(new HudLine(resolved, headerColor));
                addRecipeLine(lines, data, recipeEta);
                return lines;
            }
            String resolved = MetricResolver.resolveTemplate(template, machineName, data, eta);
            if (data.hasStorage() && !template.contains("{storage}")) {
                boolean showCap = ClientConfig.SHOW_STORAGE_CAPACITY == null || ClientConfig.SHOW_STORAGE_CAPACITY.get();
                boolean showEta = ClientConfig.SHOW_TIME_TO_FULL == null || ClientConfig.SHOW_TIME_TO_FULL.get();
                if (showCap && showEta) {
                    resolved = resolved + " | " + MetricResolver.formatCompactStorageSummary(data.storageCurrent(), data.storageMax(), data.isStorageInfinite(), eta);
                } else if (showCap) {
                    resolved = resolved + " | " + MetricResolver.formatCompactStorage(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
                } else if (showEta && eta.hasEta()) {
                    resolved = resolved + " | " + MetricResolver.formatCompactEta(eta);
                }
            }
            lines.add(new HudLine(Component.literal(resolved), headerColor));
            addRecipeLine(lines, data, recipeEta);
            return lines;
        }

        int headerColor = ClientConfig.parseHexColor(ClientConfig.COLOR_HEADER, 0x00FFCC);
        int itemsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ITEMS, 0xFFD54F);
        int fluidsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_FLUIDS, 0x4FC3F7);
        int chemicalsColor = ClientConfig.parseHexColor(ClientConfig.COLOR_CHEMICALS, 0xAEEA00);
        int kineticColor = ClientConfig.parseHexColor(ClientConfig.COLOR_KINETIC, 0xFF9E59);
        int positiveEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_POSITIVE, 0x69F0AE);
        int negativeEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_NEGATIVE, 0xFF5252);
        int neutralEnergyColor = ClientConfig.parseHexColor(ClientConfig.COLOR_ENERGY_NEUTRAL, 0xE040FB);

        boolean showTitleConfig = ClientConfig.SHOW_MACHINE_TITLE == null || ClientConfig.SHOW_MACHINE_TITLE.get();
        boolean autoHideTitle = ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS == null || ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.get();
        boolean autoHideRedundant = ClientConfig.AUTO_HIDE_REDUNDANT_WITH_INFOHUD == null || ClientConfig.AUTO_HIDE_REDUNDANT_WITH_INFOHUD.get();
        boolean isInfoHudPresent = InfoHudDetector.isInfoHudPresent();
        boolean showTitle = showTitleConfig && (!autoHideTitle || !isInfoHudPresent);
        boolean suppressZeroRates = isInfoHudPresent && autoHideRedundant;
        boolean showBadge = ClientConfig.SHOW_STATUS_BADGE == null || ClientConfig.SHOW_STATUS_BADGE.get();

        if (showTitle || showBadge) {
            Component headerComponent;
            Component nameComp = Component.literal(showTitle ? machineName : "");
            Component stateComp = null;

            if (showBadge) {
                if (data.hasRedstone() && !data.isRedstoneDisabledByServer()) {
                    RedstoneData rs = data.redstoneData();
                    stateComp = switch (rs.type()) {
                        case WIRE -> Component.literal("PWR: " + rs.power()).withStyle(rs.power() > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED, ChatFormatting.BOLD);
                        case REPEATER -> rs.locked()
                                ? Component.literal("🔒 LOCKED").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                : Component.literal(rs.delay() + "T " + (rs.powered() ? "ON" : "OFF")).withStyle(rs.powered() ? ChatFormatting.RED : ChatFormatting.GRAY, ChatFormatting.BOLD);
                        case COMPARATOR -> Component.literal(rs.comparatorMode() == RedstoneData.MODE_SUBTRACT ? "SUBTRACT" : "COMPARE").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
                        case CRAFTER -> rs.crafting()
                                ? Component.literal("CRAFTING").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                                : (rs.powered() ? Component.literal("TRIGGERED").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD) : Component.literal("IDLE").withStyle(ChatFormatting.GRAY));
                        case COPPER_BULB -> Component.literal(rs.lit() ? "💡 LIT" : "UNLIT").withStyle(rs.lit() ? ChatFormatting.YELLOW : ChatFormatting.GRAY, ChatFormatting.BOLD);
                    };
                } else if (data.hasAe2Network() && !data.isAe2DisabledByServer()) {
                    AE2StabilityState stab = AE2StabilityState.fromOrdinal(data.aeStabilityState());
                    stateComp = switch (stab) {
                        case BROWNOUT -> Component.translatable("machinemetrics.ae2.state.brownout").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                        case BOOTING -> Component.translatable("machinemetrics.ae2.state.booting").withStyle(ChatFormatting.YELLOW);
                        case DISCHARGING -> Component.translatable("machinemetrics.ae2.state.discharging").withStyle(ChatFormatting.GOLD);
                        case CREATIVE -> Component.translatable("machinemetrics.ae2.state.creative").withStyle(ChatFormatting.GOLD);
                        case STABLE -> Component.translatable("machinemetrics.ae2.state.stable").withStyle(ChatFormatting.GREEN);
                    };
                } else if (data.generatorData() != null && !data.isEnergyDisabledByServer()
                        && (ClientConfig.SHOW_ENERGY_FE == null || ClientConfig.SHOW_ENERGY_FE.get())) {
                    stateComp = Component.translatable(data.generatorData().active()
                            ? "machinemetrics.metrics.generator.active" : "machinemetrics.metrics.generator.inactive")
                            .withStyle(data.generatorData().active() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
                } else if (data.bottleneckState() != null) {
                    if (!suppressZeroRates || data.bottleneckState() != TelemetryData.BottleneckState.IDLE) {
                        stateComp = MetricResolver.getMachineStateComponent(data);
                    }
                }
            }

            if (stateComp != null) {
                if (showTitle) {
                    headerComponent = Component.empty()
                            .append(nameComp)
                            .append(Component.literal("  ["))
                            .append(stateComp)
                            .append(Component.literal("]"));
                } else {
                    headerComponent = Component.empty()
                            .append(Component.literal("["))
                            .append(stateComp)
                            .append(Component.literal("]"));
                }
            } else {
                headerComponent = nameComp;
            }
            if (!headerComponent.getString().isEmpty()) {
                lines.add(new HudLine(headerComponent, headerColor));
            }
        }

        Component disabledServerComp = Component.translatable("machinemetrics.metrics.disabled_by_server");
        addRecipeLine(lines, data, recipeEta);
        addGeneratorLines(lines, data);
        int disabledColor = 0xFF6666;

        boolean isCreateInstalled = CreateKineticInspector.isCreateLoaded();
        if (isCreateInstalled) {
            boolean kineticDisabledByServer = data.isKineticDisabledByServer();
            boolean hasKinetic = data.hasKinetic() || Math.abs(data.kineticSpeed()) > 0.001f || data.kineticCapacity() > 0.001f;
            if (hasKinetic && kineticDisabledByServer) {
                boolean showSpeed = ClientConfig.SHOW_SPEED == null || ClientConfig.SHOW_SPEED.get();
                if (showSpeed) {
                    Component speedComp = Component.translatable("machinemetrics.metrics.speed")
                            .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                    lines.add(new HudLine(speedComp, disabledColor));
                }
            } else if (hasKinetic) {
                boolean showSpeed = ClientConfig.SHOW_SPEED == null || ClientConfig.SHOW_SPEED.get();
                boolean showDir = ClientConfig.SHOW_ROTATION_DIRECTION == null || ClientConfig.SHOW_ROTATION_DIRECTION.get();

                if (showSpeed) {
                    String dirSuffix = "";
                    if (showDir) {
                        dirSuffix = " " + MetricResolver.resolveRotationDirection(data.kineticDirection(), data.kineticSpeed());
                    }
                    Component speedComp = Component.translatable(
                            "machinemetrics.metrics.speed"
                    ).append(Component.literal(String.format(": %.1f %s%s",
                            Math.abs(data.kineticSpeed()),
                            Component.translatable("machinemetrics.metrics.unit.rpm").getString(),
                            dirSuffix)));
                    lines.add(new HudLine(speedComp, kineticColor));
                }

                boolean showNetworkStress = ClientConfig.SHOW_NETWORK_STRESS == null || ClientConfig.SHOW_NETWORK_STRESS.get();
                if (showNetworkStress) {
                    float stress = data.kineticStress();
                    float cap = data.kineticCapacity();
                    String suUnit = Component.translatable("machinemetrics.metrics.unit.su").getString();
                    String stressStr = String.format(": %s / %s %s",
                            MetricResolver.formatCompactNumber(stress),
                            MetricResolver.formatCompactNumber(cap), suUnit);
                    if (cap > 0f) {
                        float pct = (stress / cap) * 100f;
                        stressStr += String.format(" (%.0f%%)", pct);
                    }
                    Component networkComp = Component.translatable("machinemetrics.metrics.network").append(Component.literal(stressStr));
                    int stressColor = data.bottleneckState() == TelemetryData.BottleneckState.OVERLOADED ?
                            ClientConfig.parseHexColor(ClientConfig.COLOR_STATE_OVERLOADED, 0xFF3333) : kineticColor;
                    lines.add(new HudLine(networkComp, stressColor));
                }

                boolean showHeadroom = ClientConfig.SHOW_HEADROOM == null || ClientConfig.SHOW_HEADROOM.get();
                if (showHeadroom) {
                    float headroom = Math.max(0f, data.kineticCapacity() - data.kineticStress());
                    String suUnit = Component.translatable("machinemetrics.metrics.unit.su").getString();
                    Component headroomComp = Component.translatable("machinemetrics.metrics.headroom")
                            .append(Component.literal(String.format(": %s %s", MetricResolver.formatHeadroom(headroom), suUnit)));
                    lines.add(new HudLine(headroomComp, kineticColor));
                }

                boolean showLocalImpact = ClientConfig.SHOW_LOCAL_IMPACT != null && ClientConfig.SHOW_LOCAL_IMPACT.get();
                if (showLocalImpact && data.kineticBlockStress() > 0.001f) {
                    String suUnit = Component.translatable("machinemetrics.metrics.unit.su").getString();
                    Component localStressComp = Component.translatable("machinemetrics.metrics.local_stress")
                            .append(Component.literal(String.format(": %s %s", MetricResolver.formatCompactNumber(data.kineticBlockStress()), suUnit)));
                    lines.add(new HudLine(localStressComp, kineticColor));
                }
            }
        }

        boolean showItems = ClientConfig.SHOW_ITEMS_THROUGHPUT == null || ClientConfig.SHOW_ITEMS_THROUGHPUT.get();
        boolean hasItemsPresent = data.hasItems() || data.itemThroughput() > 0.001f;
        if (showItems && hasItemsPresent) {
            if (data.isItemsDisabledByServer()) {
                Component itemComp = Component.translatable("machinemetrics.metrics.items")
                        .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                lines.add(new HudLine(itemComp, disabledColor));
            } else if (data.itemThroughput() > 0.001f || (!suppressZeroRates && !data.hasAe2Network())) {
                String itemVal = MetricResolver.formatItemRate(data.itemThroughput());
                Component itemComp = Component.translatable("machinemetrics.metrics.items")
                        .append(Component.literal(": " + itemVal));
                lines.add(new HudLine(itemComp, itemsColor));
            }
        }

        boolean showFluids = ClientConfig.SHOW_FLUIDS_THROUGHPUT == null || ClientConfig.SHOW_FLUIDS_THROUGHPUT.get();
        boolean hasFluidsPresent = data.hasFluids() || data.fluidThroughput() > 0.001f;
        if (showFluids && hasFluidsPresent) {
            if (data.isFluidsDisabledByServer()) {
                Component fluidComp = Component.translatable("machinemetrics.metrics.fluids")
                        .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                lines.add(new HudLine(fluidComp, disabledColor));
            } else if (data.fluidThroughput() > 0.001f || (!suppressZeroRates && !data.hasAe2Network())
                        || data.fluidCapacity() > 0) {
                Component fluidComp;
                if (data.fluidCapacity() > 0) {
                    String vol = MetricResolver.formatVolumeWithCapacity(data.fluidAmount(), data.fluidCapacity());
                    String rate = data.fluidThroughput() > 0.001f
                            ? " | " + MetricResolver.formatFluidRate(data.fluidThroughput())
                            : "";
                    String namePart = (data.fluidName() != null && !data.fluidName().isEmpty())
                            ? data.fluidName() + " " : "";
                    fluidComp = Component.translatable("machinemetrics.metrics.fluids")
                            .append(Component.literal(": " + namePart + vol + rate));
                } else {
                    String fluidVal = MetricResolver.formatFluidRate(data.fluidThroughput());
                    fluidComp = Component.translatable("machinemetrics.metrics.fluids")
                            .append(Component.literal(": " + fluidVal));
                }
                lines.add(new HudLine(fluidComp, fluidsColor));
            }
        }

        boolean isMekanismInstalled = MekanismChemicalInspector.isMekanismLoaded();
        if (isMekanismInstalled) {
            boolean showChemicals = ClientConfig.SHOW_CHEMICALS_THROUGHPUT == null || ClientConfig.SHOW_CHEMICALS_THROUGHPUT.get();
            boolean hasChemPresent = data.hasChemicals() || data.chemicalThroughput() > 0.001f;
            if (showChemicals && hasChemPresent) {
                if (data.isChemicalsDisabledByServer()) {
                    Component chemComp = Component.translatable("machinemetrics.metrics.chemicals")
                            .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                    lines.add(new HudLine(chemComp, disabledColor));
                } else if (data.chemicalThroughput() > 0.001f || (!suppressZeroRates && !data.hasAe2Network())
                            || data.chemicalCapacity() > 0) {
                    Component chemComp;
                    if (data.chemicalCapacity() > 0) {
                        String vol = MetricResolver.formatVolumeWithCapacity(data.chemicalAmount(), data.chemicalCapacity());
                        String rate = data.chemicalThroughput() > 0.001f
                                ? " | " + MetricResolver.formatChemicalRate(data.chemicalThroughput())
                                : "";
                        String namePart = (data.chemicalName() != null && !data.chemicalName().isEmpty())
                                ? data.chemicalName() + " " : "";
                        chemComp = Component.translatable("machinemetrics.metrics.chemicals")
                                .append(Component.literal(": " + namePart + vol + rate));
                    } else {
                        String chemVal = MetricResolver.formatChemicalRate(data.chemicalThroughput());
                        chemComp = Component.translatable("machinemetrics.metrics.chemicals")
                                .append(Component.literal(": " + chemVal));
                    }
                    lines.add(new HudLine(chemComp, chemicalsColor));
                }
            }
        }

        boolean showEnergy = ClientConfig.SHOW_ENERGY_FE == null || ClientConfig.SHOW_ENERGY_FE.get();
        boolean hasEnergyPresent = data.hasEnergy() || Math.abs(data.energyDelta()) > 0.001f;
        if (showEnergy && hasEnergyPresent) {
            if (data.isEnergyDisabledByServer()) {
                Component energyComp = Component.translatable("machinemetrics.metrics.energy")
                        .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                lines.add(new HudLine(energyComp, disabledColor));
            } else if (Math.abs(data.energyDelta()) > 0.001f || (!suppressZeroRates && !data.hasAe2Network())) {
                float delta = data.energyDelta();
                int color = delta > 0 ? positiveEnergyColor : (delta < 0 ? negativeEnergyColor : neutralEnergyColor);
                String prefix = delta > 0 ? "+" : "";
                String feUnit = Component.translatable("machinemetrics.metrics.unit.fe_per_tick").getString();
                Component energyComp = Component.translatable("machinemetrics.metrics.energy")
                        .append(Component.literal(String.format(": %s%s %s", prefix, MetricResolver.formatCompactNumber(delta), feUnit)));
                lines.add(new HudLine(energyComp, color));
            }
        }

        if (data.hasAe2Network()) {
            int ae2Color = ClientConfig.parseHexColor(ClientConfig.COLOR_AE2_POWER, 0xA259FF);
            int brownoutColor = ClientConfig.parseHexColor(ClientConfig.COLOR_AE2_BROWNOUT, 0xFF3333);

            if (data.isAe2DisabledByServer()) {
                Component aeDisabledComp = Component.translatable("machinemetrics.metrics.ae_power")
                        .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                lines.add(new HudLine(aeDisabledComp, disabledColor));
            } else {
                boolean showAePower = ClientConfig.SHOW_AE2_POWER == null || ClientConfig.SHOW_AE2_POWER.get();
                boolean showAeStability = ClientConfig.SHOW_AE2_STABILITY == null || ClientConfig.SHOW_AE2_STABILITY.get();

                String unitConfig = ClientConfig.AE2_POWER_UNIT != null ? ClientConfig.AE2_POWER_UNIT.get() : "AUTO";
                boolean isFeUnit;
                if ("AUTO".equalsIgnoreCase(unitConfig)) {
                    String clientSelectedUnit = AE2NetworkInspector.getClientSelectedPowerUnit();
                    isFeUnit = "FE".equalsIgnoreCase(clientSelectedUnit);
                } else {
                    isFeUnit = "FE".equalsIgnoreCase(unitConfig);
                }

                float multiplier = isFeUnit ? 2.0f : 1.0f;
                String unitLabel = isFeUnit ? Component.translatable("machinemetrics.metrics.unit.fe_per_tick").getString()
                        : Component.translatable("machinemetrics.metrics.unit.ae_per_tick").getString();

                float displayRate = data.aePowerRate() * multiplier;
                String ratePrefix = displayRate > 0 ? "+" : "";
                String rateFormatted = String.format("%s%s %s", ratePrefix, MetricResolver.formatCompactNumber(displayRate), unitLabel);

                if (showAePower) {
                    double maxP = data.aeMaxPower();
                    double storedP = data.aeStoredPower();
                    boolean isInfiniteOrCreative = data.aeIsCreative()
                            || Double.isInfinite(storedP)
                            || Double.isInfinite(maxP)
                            || maxP >= 1.0E12;

                    if (isInfiniteOrCreative) {
                    
                        String energyUnit = isFeUnit ? "FE" : "AE";
                        Component powerComp = Component.translatable("machinemetrics.metrics.ae_power")
                                .append(Component.literal(": ∞ " + energyUnit + " "))
                                .append(Component.literal("[").withStyle(ChatFormatting.GOLD))
                                .append(Component.translatable("machinemetrics.ae2.state.creative").withStyle(ChatFormatting.GOLD))
                                .append(Component.literal("]").withStyle(ChatFormatting.GOLD));
                        lines.add(new HudLine(powerComp, ae2Color));

                        float powerDrain = data.aePowerDrain() * multiplier;
                        float subnetDrain = data.aeSubnetDrain() * multiplier;
                        if (powerDrain > 0.001f || subnetDrain > 0.001f) {
                            String drainStr = MetricResolver.formatCompactNumber(powerDrain) + " " + unitLabel;
                            Component drainComp = Component.translatable("machinemetrics.metrics.ae_drain")
                                    .append(Component.literal(": " + drainStr));
                            if (data.aeSubnetCount() > 0) {
                                String subnetStr = String.format(" | %s (%d): +%s %s",
                                        Component.translatable("machinemetrics.ae2.subnets").getString(),
                                        data.aeSubnetCount(),
                                        MetricResolver.formatCompactNumber(subnetDrain),
                                        unitLabel);
                                drainComp = drainComp.copy().append(Component.literal(subnetStr).withStyle(ChatFormatting.AQUA));
                            }
                            lines.add(new HudLine(drainComp, ae2Color));
                        }
                    } else {
                        String bufferStr = "";
                        if (Double.isInfinite(storedP) || Double.isInfinite(maxP)) {
                            bufferStr = String.format(" | %s: ∞ %s", Component.translatable("machinemetrics.ae2.buffer").getString(), isFeUnit ? "FE" : "AE");
                        } else if (maxP > 0.001) {
                            float bufferPct = (float) ((storedP / maxP) * 100.0);
                            bufferStr = String.format(" | %s: %.0f%%", Component.translatable("machinemetrics.ae2.buffer").getString(), bufferPct);
                        }
                        Component powerComp = Component.translatable("machinemetrics.metrics.ae_power")
                                .append(Component.literal(": " + rateFormatted + bufferStr));
                        lines.add(new HudLine(powerComp, ae2Color));

                        float powerDrain = data.aePowerDrain() * multiplier;
                        float subnetDrain = data.aeSubnetDrain() * multiplier;
                        if (powerDrain > 0.001f || subnetDrain > 0.001f) {
                            String drainStr = MetricResolver.formatCompactNumber(powerDrain) + " " + unitLabel;
                            Component drainComp = Component.translatable("machinemetrics.metrics.ae_drain")
                                    .append(Component.literal(": " + drainStr));
                            if (data.aeSubnetCount() > 0) {
                                String subnetStr = String.format(" | %s (%d): +%s %s",
                                        Component.translatable("machinemetrics.ae2.subnets").getString(),
                                        data.aeSubnetCount(),
                                        MetricResolver.formatCompactNumber(subnetDrain),
                                        unitLabel);
                                drainComp = drainComp.copy().append(Component.literal(subnetStr).withStyle(ChatFormatting.AQUA));
                            }
                            lines.add(new HudLine(drainComp, ae2Color));
                        }
                    }
                }

                if (showAeStability && !showBadge) {
                    AE2StabilityState stab = AE2StabilityState.fromOrdinal(data.aeStabilityState());

                    Component stabComp;
                    int stabColor;
                    switch (stab) {
                        case BROWNOUT -> {
                            stabComp = Component.translatable("machinemetrics.ae2.state.brownout").withStyle(ChatFormatting.BOLD);
                            stabColor = brownoutColor;
                        }
                        case BOOTING -> {
                            stabComp = Component.literal("State: ").append(Component.translatable("machinemetrics.ae2.state.booting").withStyle(ChatFormatting.YELLOW));
                            stabColor = 0xFFD54F;
                        }
                        case DISCHARGING -> {
                            stabComp = Component.literal("State: ").append(Component.translatable("machinemetrics.ae2.state.discharging").withStyle(ChatFormatting.GOLD));
                            stabColor = 0xFFA726;
                        }
                        case CREATIVE -> {
                            stabComp = null;
                            stabColor = ae2Color;
                        }
                        case STABLE -> {
                            stabComp = Component.literal("State: ").append(Component.translatable("machinemetrics.ae2.state.stable").withStyle(ChatFormatting.GREEN));
                            stabColor = 0x69F0AE;
                        }
                        default -> {
                            stabComp = Component.literal("State: ").append(Component.translatable("machinemetrics.ae2.state.stable").withStyle(ChatFormatting.GREEN));
                            stabColor = 0x69F0AE;
                        }
                    }
                    if (stabComp != null) {
                        lines.add(new HudLine(stabComp, stabColor));
                    }
                }

                boolean autoHideChannels = ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD == null || ClientConfig.AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD.get();
                boolean showChannelsConfig = ClientConfig.SHOW_AE2_CHANNELS == null || ClientConfig.SHOW_AE2_CHANNELS.get();
                boolean shouldDisplayChannels = showChannelsConfig && (!autoHideChannels || !isInfoHudPresent);

                if (shouldDisplayChannels && data.aeMaxChannels() > 0) {
                    Component channelComp = Component.translatable("machinemetrics.metrics.ae_channels")
                            .append(Component.literal(String.format(": %d / %d", data.aeUsedChannels(), data.aeMaxChannels())));
                    lines.add(new HudLine(channelComp, ae2Color));
                }
            }
        }

        if (data.hasStorage()) {
            boolean showStorage = ClientConfig.SHOW_STORAGE_CAPACITY == null || ClientConfig.SHOW_STORAGE_CAPACITY.get();
            if (showStorage) {
                String progressBar = MetricResolver.buildStorageProgressBar(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
                int barColor = MetricResolver.getStorageBarColor(data.storageCurrent(), data.storageMax(), data.isStorageInfinite());
                lines.add(new HudLine(Component.literal(progressBar), barColor));
            }

            boolean showTimeToFull = ClientConfig.SHOW_TIME_TO_FULL == null || ClientConfig.SHOW_TIME_TO_FULL.get();
            if (showTimeToFull) {
                MetricResolver.EtaResult eta = cachedEta != null && cachedEta.hasEta() ? cachedEta : MetricResolver.calculateEta(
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
                    lines.add(new HudLine(etaComp, etaColor));
                }
            }
        }

        boolean showRedstone = ClientConfig.SHOW_REDSTONE == null || ClientConfig.SHOW_REDSTONE.get();
        if (showRedstone && data.hasRedstone()) {
            if (data.isRedstoneDisabledByServer()) {
                Component rsComp = Component.translatable("machinemetrics.metrics.redstone")
                        .append(Component.literal(": [")).append(disabledServerComp).append(Component.literal("]"));
                lines.add(new HudLine(rsComp, disabledColor));
            } else {
                int activeColor = ClientConfig.parseHexColor(ClientConfig.COLOR_REDSTONE_ACTIVE, 0xFF2222);
                int idleColor = ClientConfig.parseHexColor(ClientConfig.COLOR_REDSTONE_IDLE, 0x882222);
                int lockedColor = ClientConfig.parseHexColor(ClientConfig.COLOR_REDSTONE_LOCKED, 0xFFAA00);
                RedstoneData rs = data.redstoneData();

                switch (rs.type()) {
                    case WIRE -> {
                        Component powerComp = Component.translatable("machinemetrics.metrics.redstone.power")
                                .append(Component.literal(String.format(": %d / 15", rs.power())));
                        lines.add(new HudLine(powerComp, rs.power() > 0 ? activeColor : idleColor));
                    }
                    case REPEATER -> {
                        Component delayComp = Component.translatable("machinemetrics.metrics.redstone.delay")
                                .append(Component.literal(String.format(": %d ticks (%d gt)", rs.delay(), rs.delay() * 2)));
                        lines.add(new HudLine(delayComp, rs.powered() ? activeColor : idleColor));

                        if (rs.locked()) {
                            Component lockedComp = Component.literal("🔒 ")
                                    .append(Component.translatable("machinemetrics.metrics.redstone.locked"));
                            lines.add(new HudLine(lockedComp, lockedColor));
                        }
                    }
                    case COMPARATOR -> {
                        String modeStr = rs.comparatorMode() == RedstoneData.MODE_SUBTRACT ? "SUBTRACT" : "COMPARE";
                        Component modeComp = Component.translatable("machinemetrics.metrics.redstone.mode")
                                .append(Component.literal(": " + modeStr));
                        lines.add(new HudLine(modeComp, activeColor));

                        Component outComp = Component.translatable("machinemetrics.metrics.redstone.output")
                                .append(Component.literal(String.format(": %d / 15", rs.power())));
                        lines.add(new HudLine(outComp, rs.power() > 0 ? activeColor : idleColor));

                        Component expComp = Component.translatable("machinemetrics.metrics.redstone.expected")
                                .append(Component.literal(String.format(": %d / 15 (Source: %d, Side: %d)", rs.expectedOutput(), rs.signalSource(), rs.maxSideSignal())));
                        lines.add(new HudLine(expComp, 0x4FC3F7));
                    }
                    case CRAFTER -> {
                        String statusStr = rs.crafting() ? "Crafting" : (rs.powered() ? "Triggered" : "Idle");
                        Component stateLine = Component.translatable("machinemetrics.metrics.crafter.status")
                                .append(Component.literal(": " + statusStr));
                        lines.add(new HudLine(stateLine, rs.crafting() ? 0x55FF55 : (rs.powered() ? 0xFFFF55 : 0xAAAAAA)));

                        if (rs.craftingTicksRemaining() > 0) {
                            Component cooldownLine = Component.translatable("machinemetrics.metrics.crafter.cooldown",
                                    rs.craftingProgressPercent(), rs.craftingTicksRemaining(), RedstoneData.CRAFTER_COOLDOWN_TICKS);
                            lines.add(new HudLine(cooldownLine, 0x55FF55));
                        }

                        int disabled = rs.countDisabledSlots();
                        int occupied = rs.countOccupiedSlots();
                        int activeSlots = 9 - disabled;

                        Component slotLine = Component.translatable("machinemetrics.metrics.crafter.slots")
                                .append(Component.literal(String.format(": %d / %d active filled (%d disabled)", occupied, activeSlots, disabled)));
                        lines.add(new HudLine(slotLine, disabled > 0 ? 0xFFA726 : 0x4FC3F7));

                        Component signalLine = Component.translatable("machinemetrics.metrics.redstone.output")
                                .append(Component.literal(String.format(": %d / 9", rs.power())));
                        lines.add(new HudLine(signalLine, rs.power() > 0 ? activeColor : idleColor));
                    }
                    case COPPER_BULB -> {
                        Component stateLine = Component.translatable("machinemetrics.metrics.copper_bulb.state")
                                .append(Component.literal(rs.lit() ? ": LIT (ON)" : ": UNLIT (OFF)"));
                        lines.add(new HudLine(stateLine, rs.lit() ? 0xFFFF55 : 0x888888));

                        Component inputLine = Component.translatable("machinemetrics.metrics.copper_bulb.input")
                                .append(Component.literal(rs.powered() ? ": POWERED (ACTIVE)" : ": UNPOWERED (IDLE)"));
                        lines.add(new HudLine(inputLine, rs.powered() ? activeColor : idleColor));

                        Component modeLine = Component.literal("🔄 ")
                                .append(Component.translatable("machinemetrics.metrics.copper_bulb.t_flip_flop"));
                        lines.add(new HudLine(modeLine, 0xCE93D8));
                    }
                }
            }
        }

        boolean showTargetedFace = ClientConfig.SHOW_TARGETED_FACE_IO == null || ClientConfig.SHOW_TARGETED_FACE_IO.get();
        if (showTargetedFace && data.targetedFace() != null && data.targetedIo() != null && data.targetedIo() != com.alikuxac.machinemetrics.telemetry.DirectionalIo.NONE) {
            int ioColor = switch (data.targetedIo()) {
                case INPUT -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_INPUT, 0x4FC3F7);
                case OUTPUT -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_OUTPUT, 0xFFA726);
                case BIDIRECTIONAL -> ClientConfig.parseHexColor(ClientConfig.COLOR_IO_BIDIRECTIONAL, 0xCE93D8);
                default -> 0xFFFFFF;
            };

            MutableComponent faceLine = Component.literal("▶ [")
                    .append(Component.literal(data.targetedFace().getName().toUpperCase()).withStyle(ChatFormatting.BOLD))
                    .append(Component.literal("] ["))
                    .append(MetricResolver.getDirectionalIoComponent(data.targetedIo()))
                    .append(Component.literal("]"));

            if (data.targetedThroughput() > 0.001f) {
                faceLine.append(Component.literal(String.format(" • %.1f/s", data.targetedThroughput())));
            }

            if (data.targetedState() != null
                    && data.targetedState() != TelemetryData.BottleneckState.IDLE
                    && data.targetedState() != TelemetryData.BottleneckState.OPTIMAL) {
                faceLine.append(Component.literal(" [")).append(MetricResolver.getStateComponent(data.targetedState())).append(Component.literal("]"));
            }

            lines.add(new HudLine(faceLine, ioColor));
        }

        boolean showSides = ClientConfig.SHOW_SIDES == null || ClientConfig.SHOW_SIDES.get();
        if (showSides && !data.isSidesDisabledByServer() && data.hasActiveSides()) {
            int sideColor = ClientConfig.parseHexColor(ClientConfig.COLOR_SIDES, 0x69F0AE);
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
                    summaryText.append(String.format("📦 %s ", MetricResolver.formatItemRate(firstItemRate)));
                }
                if (firstFluidRate != null) {
                    summaryText.append(String.format("💧 %s ", MetricResolver.formatFluidRate(firstFluidRate)));
                }
                if (firstChemicalRate != null && isMekanismInstalled) {
                    summaryText.append(String.format("🧪 %s", MetricResolver.formatChemicalRate(firstChemicalRate)));
                }
                String labelStr = summaryText.toString().trim() + ":";
                lines.add(new HudLine(Component.literal(labelStr), sideColor));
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

                    if (itemVal > 0.01f || fluidVal > 0.01f || (chemVal > 0.01f && isMekanismInstalled)) {
                        StringBuilder sideText = new StringBuilder();
                        sideText.append("  └ [").append(dir.getName().toUpperCase()).append("] ");

                        if (itemVal > 0.01f) {
                            sideText.append(String.format("📦 %s ", MetricResolver.formatItemRate(itemVal)));
                        }
                        if (fluidVal > 0.01f) {
                            sideText.append(String.format("💧 %s ", MetricResolver.formatFluidRate(fluidVal)));
                        }
                        if (chemVal > 0.01f && isMekanismInstalled) {
                            sideText.append(String.format("🧪 %s", MetricResolver.formatChemicalRate(chemVal)));
                        }
                        String labelStr = sideText.toString().trim() + ":";
                        lines.add(new HudLine(Component.literal(labelStr), sideColor));
                    }
                }
            }
        }

        return lines;
    }

    public static int[] calculateRenderCoordinates(int boxWidth, int boxHeight, int screenWidth, int screenHeight) {
        ClientConfig.HudAnchor anchor = ClientConfig.HUD_ANCHOR != null ? ClientConfig.HUD_ANCHOR.get() : ClientConfig.HudAnchor.TOP_LEFT;
        int offsetX = ClientConfig.HUD_X_OFFSET != null ? ClientConfig.HUD_X_OFFSET.get() : 10;
        int offsetY = ClientConfig.HUD_Y_OFFSET != null ? ClientConfig.HUD_Y_OFFSET.get() : 10;

        return calculatePositionForAnchor(anchor, offsetX, offsetY, boxWidth, boxHeight, screenWidth, screenHeight);
    }

    public static int[] calculatePositionForAnchor(ClientConfig.HudAnchor anchor, int offsetX, int offsetY, int boxWidth, int boxHeight, int screenWidth, int screenHeight) {
        int x;
        int y;
        switch (anchor) {
            case TOP_LEFT -> {
                x = offsetX;
                y = offsetY;
            }
            case TOP_RIGHT -> {
                x = screenWidth - boxWidth - offsetX;
                y = offsetY;
            }
            case BOTTOM_LEFT -> {
                x = offsetX;
                y = screenHeight - boxHeight - offsetY;
            }
            case BOTTOM_RIGHT -> {
                x = screenWidth - boxWidth - offsetX;
                y = screenHeight - boxHeight - offsetY;
            }
            case CROSSHAIR -> {
                x = (screenWidth - boxWidth) / 2 + offsetX;
                y = (screenHeight - boxHeight) / 2 + offsetY;
            }
            default -> {
                x = offsetX;
                y = offsetY;
            }
        }
        return new int[]{x, y};
    }

    public static int[] renderAdaptiveHud(GuiGraphicsExtractor graphics, Minecraft mc, List<HudLine> lines) {
        return renderAdaptiveHud(graphics, mc, lines, -1, -1, -1);
    }

    public static int[] renderAdaptiveHud(GuiGraphicsExtractor graphics, Minecraft mc, List<HudLine> lines, int forcedX, int forcedY, int overrideBorderColor) {
        Font font = mc.font;
        int maxLineWidth = 0;
        for (HudLine line : lines) {
            int w = font.width(line.text());
            if (w > maxLineWidth) {
                maxLineWidth = w;
            }
        }

        int paddingX = 8;
        int paddingY = 6;
        int lineHeight = font.lineHeight + 3;

        int boxWidth = maxLineWidth + (paddingX * 2);
        int boxHeight = (lines.size() * lineHeight) + (paddingY * 2) - 2;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        float scale = ClientConfig.HUD_SCALE != null ? ClientConfig.HUD_SCALE.get().floatValue() : 1.0f;

        int renderX;
        int renderY;
        if (forcedX >= 0 && forcedY >= 0) {
            renderX = forcedX;
            renderY = forcedY;
        } else {
            int[] coords = calculateRenderCoordinates(Math.round(boxWidth * scale), Math.round(boxHeight * scale), screenWidth, screenHeight);
            renderX = coords[0];
            renderY = coords[1];
        }

        if (ClientConfig.SMART_INFOHUD_OFFSET != null && ClientConfig.SMART_INFOHUD_OFFSET.get()
                && !(mc.screen instanceof HudPositionScreen)) {
            ClientConfig.HudAnchor anchor = ClientConfig.HUD_ANCHOR != null ? ClientConfig.HUD_ANCHOR.get() : ClientConfig.HudAnchor.TOP_LEFT;
            boolean dockAtTop = scale < 1.0f && !(forcedX >= 0 && forcedY >= 0)
                    && (anchor == ClientConfig.HudAnchor.TOP_LEFT || anchor == ClientConfig.HudAnchor.TOP_RIGHT);
            int[] adjusted = InfoHudDetector.applySmartOffset(renderX, renderY,
                    Math.round(boxWidth * scale), Math.round(boxHeight * scale), screenWidth, screenHeight, dockAtTop);
            renderX = adjusted[0];
            renderY = adjusted[1];
        }

        graphics.pose().pushMatrix();
        if (scale != 1.0f) {
            graphics.pose().translate(renderX, renderY);
            graphics.pose().scale(scale, scale);
            graphics.pose().translate(-renderX, -renderY);
        }

        int bgColor = HudDisplayFormatting.applyOpacity(
                ClientConfig.parseHexColor(ClientConfig.BACKGROUND_COLOR, 0x90000000),
                ClientConfig.BACKGROUND_OPACITY != null ? ClientConfig.BACKGROUND_OPACITY.get() : 144);
        int borderColor = overrideBorderColor != -1 ? overrideBorderColor
                : ClientConfig.parseHexColor(ClientConfig.BORDER_COLOR, 0xFF00FFCC);

        graphics.fill(renderX, renderY, renderX + boxWidth, renderY + boxHeight, bgColor);
        graphics.outline(renderX, renderY, boxWidth, boxHeight, borderColor);

        int currentY = renderY + paddingY;
        for (HudLine line : lines) {
            graphics.text(font, line.text(), renderX + paddingX, currentY, line.color());
            currentY += lineHeight;
        }

        graphics.pose().popMatrix();

        return new int[]{renderX, renderY, Math.round(boxWidth * scale), Math.round(boxHeight * scale)};
    }
}
