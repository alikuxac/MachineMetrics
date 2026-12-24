package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.compat.infohud.InfoHudDetector;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.network.SyncTelemetryPayload;
import com.alikuxac.machinemetrics.network.TelemetryHeartbeatPayload;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.ArgumentMatchers.*;

public class LiveHudTest {
    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        com.alikuxac.machinemetrics.TestBootstrap.installClient(mock(net.minecraft.client.Minecraft.class));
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
        var previous = snapshot(100, 5000, 10000);
        var current = snapshot(112, 4800, 12000);
        var rates = ClientTelemetryCache.calculateLiveRates(current, previous, 200);
        check(rates.itemsPerSecond() == 60f, "12 items in 200 ms must be +60 items/s");
        check(rates.fluidPerTick() == -50f, "200 mB in four ticks must be -50 mB/t");
        check(rates.energyPerTick() == 500f, "2000 FE in four ticks must be +500 FE/t");
        check(ClientTelemetryCache.calculateLiveRates(current, null, 200).isEmpty(), "first snapshot has no rate");
        check(ClientTelemetryCache.calculateLiveRates(current, previous, 0).isEmpty(), "zero elapsed time has no rate");
        check(ClientTelemetryCache.calculateLiveRates(current, previous, 2001).isEmpty(), "stale snapshots cannot produce rates");
        check(current.hasSignificantDelta(previous), "resource totals must trigger a sync even with unchanged gross throughput");
        var unchanged = ClientTelemetryCache.calculateLiveRates(current, current, 200);
        check(unchanged.energyPerTick() == 0f && unchanged.fluidPerTick() == 0f, "unchanged amounts must settle to zero");
        var emptyTank = snapshot(0, 0, 0);
        var filledTank = snapshot(0, 200, 0);
        check(ClientTelemetryCache.calculateLiveRates(filledTank, emptyTank, 200).fluidPerTick() == 50f,
                "filling an empty tank must report +50 mB/t when its fluid name appears");
        check(ClientTelemetryCache.calculateLiveRates(emptyTank, filledTank, 200).fluidPerTick() == -50f,
                "draining a tank to empty must report -50 mB/t when its fluid name disappears");
        var lines = TelemetryHudRenderer.buildHudLines("Machine", current, null, -1, rates);
        check(lines.stream().anyMatch(line -> line.text().getString().contains("+60 items/s")
                && line.text().getString().contains("-50 mB/t") && line.text().getString().contains("+500 FE/t")),
                "HUD must show signed net rates with their time units");
        ClientConfig.COMPACT_MODE.set(true);
        check(TelemetryHudRenderer.buildHudLines("Machine", current, null, -1, rates).stream()
                .anyMatch(line -> line.text().getString().contains("-50 mB/t")), "compact HUD must retain net rates");
        ClientConfig.COMPACT_MODE.set(false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, current));
            var decoded = SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData();
            check(decoded.resourceSnapshot().equals(current.resourceSnapshot()), "sync must preserve item and energy totals");
            check(!buf.isReadable(), "snapshot decoding must consume the packet");
            buf.clear();
            SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, current,
                    (short) (TelemetryData.MASK_ITEMS | TelemetryData.MASK_ENERGY)));
            var disabled = SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData();
            check(disabled.resourceSnapshot().items() == -1 && disabled.resourceSnapshot().energy() == -1,
                    "disabled metrics must not send resource totals");
            var disabledRates = ClientTelemetryCache.calculateLiveRates(disabled, previous, 200);
            check(disabledRates.itemsPerSecond() == null && disabledRates.energyPerTick() == null,
                    "server-disabled metrics must not produce live rates");
            buf.clear();
            TelemetryHeartbeatPayload.STREAM_CODEC.encode(buf, new TelemetryHeartbeatPayload(BlockPos.ZERO, net.minecraft.core.Direction.NORTH));
            check(TelemetryHeartbeatPayload.STREAM_CODEC.decode(buf).targetedFace() == net.minecraft.core.Direction.NORTH && !buf.isReadable(),
                    "heartbeat packets must preserve the sampled face");
        } finally {
            buf.release();
        }
        checkPosition(10, 10, 100, 60, 400, 240, new InfoHudDetector.Bounds(0, 0, 150, 50), 10, 56);
        checkPosition(10, 180, 100, 60, 400, 240, new InfoHudDetector.Bounds(0, 150, 150, 90), 156, 180);
        checkPosition(250, 10, 100, 60, 400, 240, new InfoHudDetector.Bounds(0, 0, 150, 50), 250, 10);
        checkPosition(10, 10, 100, 60, 400, 240, null, 10, 10);
        check(InfoHudDetector.applySmartOffset(10, 10, 100, 60, 400, 240)[1] == 10,
                "installed but hidden overlays must not move the HUD");
        snownee.jade.overlay.OverlayRenderer.shown = true;
        check(InfoHudDetector.applySmartOffset(10, 10, 100, 60, 400, 240)[1] == 56,
                "active Jade bounds must move the HUD below its tooltip");
        snownee.jade.overlay.OverlayRenderer.shown = false;
        mcp.mobius.waila.gui.hud.TooltipRenderer.state = new mcp.mobius.waila.gui.hud.TooltipRenderer.State(true, 2);
        check(InfoHudDetector.applySmartOffset(10, 10, 100, 60, 400, 240)[1] == 56,
                "WTHIT bounds must include its configured scale");
        mcp.mobius.waila.gui.hud.TooltipRenderer.state = null;
        mcjty.theoneprobe.rendering.OverlayRenderer.lastRenderedTime = System.currentTimeMillis();
        check(InfoHudDetector.applySmartOffset(10, 10, 100, 60, 400, 240)[1] == 56,
                "TOP bounds must include its border and margin");
        mcjty.theoneprobe.rendering.OverlayRenderer.lastRenderedTime = -1;
        checkCacheTransitions(previous, current);
        checkLocalPolls(previous, current);
        checkPreview();
        checkPreviewRenderOrder();
        checkSmallHudPlacement();
        System.out.println("Live HUD checks passed");
    }

    private static void checkSmallHudPlacement() {
        var minecraft = mock(net.minecraft.client.Minecraft.class);
        try {
            var field = net.minecraft.client.Minecraft.class.getDeclaredField("font");
            field.setAccessible(true);
            field.set(minecraft, mock(net.minecraft.client.gui.Font.class));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        var window = mock(com.mojang.blaze3d.platform.Window.class);
        org.mockito.Mockito.when(minecraft.getWindow()).thenReturn(window);
        org.mockito.Mockito.when(window.getGuiScaledWidth()).thenReturn(640);
        org.mockito.Mockito.when(window.getGuiScaledHeight()).thenReturn(360);
        var graphics = mock(net.minecraft.client.gui.GuiGraphicsExtractor.class);
        org.mockito.Mockito.when(graphics.pose()).thenReturn(new org.joml.Matrix3x2fStack(16));
        var lines = List.of(new TelemetryHudRenderer.HudLine(net.minecraft.network.chat.Component.literal("Machine"), 0xFFFFFF));
        var jade = snownee.jade.overlay.OverlayRenderer.rect.rect;
        jade.setX(245);
        jade.setWidth(150);
        jade.setHeight(44);
        snownee.jade.overlay.OverlayRenderer.shown = true;
        ClientConfig.HUD_ANCHOR.set(ClientConfig.HudAnchor.TOP_LEFT);
        ClientConfig.HUD_X_OFFSET.set(10);
        ClientConfig.HUD_Y_OFFSET.set(37);
        ClientConfig.HUD_SCALE.set(0.5);
        ClientConfig.SMART_INFOHUD_OFFSET.set(true);
        try {
            org.mockito.Mockito.when(minecraft.font.width(any(net.minecraft.network.chat.FormattedText.class))).thenReturn(348);
            int[] small = TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines);
            check(small[1] == 10 && small[2] == 182,
                    "a small HUD left of Jade must dock at the top using its scaled width");
            check(ClientConfig.HUD_Y_OFFSET.get() == 37, "automatic docking must preserve the saved drag offset");
            org.mockito.Mockito.when(minecraft.font.width(any(net.minecraft.network.chat.FormattedText.class))).thenReturn(548);
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines)[1] == 50,
                    "a wider HUD reaching Jade must still move below it");
            org.mockito.Mockito.when(minecraft.font.width(any(net.minecraft.network.chat.FormattedText.class))).thenReturn(348);
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines, 10, 80, -1)[1] == 80,
                    "a stacked pinned panel must keep its forced position");
            ClientConfig.HUD_ANCHOR.set(ClientConfig.HudAnchor.TOP_RIGHT);
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines)[1] == 10,
                    "a small HUD right of Jade must also dock at the top");
            ClientConfig.HUD_ANCHOR.set(ClientConfig.HudAnchor.BOTTOM_LEFT);
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines)[1] == 312,
                    "bottom anchors must retain their configured vertical offset");
            ClientConfig.HUD_ANCHOR.set(ClientConfig.HudAnchor.TOP_LEFT);
            ClientConfig.SMART_INFOHUD_OFFSET.set(false);
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines)[1] == 37,
                    "turning Smart Offset off must retain manual placement");
            ClientConfig.SMART_INFOHUD_OFFSET.set(true);
            minecraft.screen = new HudPositionScreen();
            check(TelemetryHudRenderer.renderAdaptiveHud(graphics, minecraft, lines)[1] == 37,
                    "the position editor must retain the saved drag offset");
        } finally {
            ClientConfig.HUD_ANCHOR.set(ClientConfig.HudAnchor.TOP_LEFT);
            ClientConfig.HUD_X_OFFSET.set(10);
            ClientConfig.HUD_Y_OFFSET.set(10);
            ClientConfig.HUD_SCALE.set(1.0);
            ClientConfig.SMART_INFOHUD_OFFSET.set(true);
            snownee.jade.overlay.OverlayRenderer.shown = false;
            jade.setX(0);
            jade.setWidth(150);
            jade.setHeight(50);
        }
    }

    private static void checkPreviewRenderOrder() {
        var passes = new java.util.ArrayList<String>();
        class PreviewScreen extends HudPositionScreen {
            void initialize() { super.init(); }

            @Override
            public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int x, int y, float tick) {
                passes.add("background blur");
            }
        }
        var screen = new PreviewScreen();
        screen.initialize();
        screen.renderables.removeIf(renderable -> renderable instanceof net.minecraft.client.gui.components.AbstractWidget);
        screen.renderables.add((graphics, x, y, tick) -> passes.add("controls"));
        var graphics = mock(net.minecraft.client.gui.GuiGraphicsExtractor.class);
        try (var renderer = mockStatic(TelemetryHudRenderer.class)) {
            renderer.when(() -> TelemetryHudRenderer.buildHudLines(anyString(), any(), isNull(), eq(-1L), any()))
                    .thenReturn(List.of(new TelemetryHudRenderer.HudLine(net.minecraft.network.chat.Component.literal("Preview"), 0xFFFFFF)));
            renderer.when(() -> TelemetryHudRenderer.renderAdaptiveHud(eq(graphics), any(), anyList(), eq(-1), eq(-1), anyInt()))
                    .thenAnswer(call -> {
                        passes.add("preview");
                        return new int[]{10, 10, 100, 50};
                    });
            screen.extractBackground(graphics, 0, 0, 0);
            screen.extractRenderState(graphics, 0, 0, 0);
        }
        check(passes.equals(List.of("background blur", "preview", "controls")),
                "background blur must finish before drawing the preview, with controls drawn last: " + passes);
    }

    private static void checkLocalPolls(TelemetryData previous, TelemetryData current) {
        try {
            var sample = TelemetryHudRenderer.class.getDeclaredMethod("sampleLocal",
                    com.alikuxac.machinemetrics.platform.Services.ClientSampler.class, BlockPos.class, net.minecraft.core.Direction.class, long.class);
            sample.setAccessible(true);
            var hover = TelemetryHudRenderer.class.getDeclaredField("currentHoverPos");
            hover.setAccessible(true);
            hover.set(null, BlockPos.ZERO);
            int[] polls = {0};
            com.alikuxac.machinemetrics.platform.Services.ClientSampler sampler = (pos, face) -> ++polls[0] == 1 ? previous : current;
            check(sample.invoke(null, sampler, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, 1000L) == previous,
                    "first local poll must sample the target");
            check(sample.invoke(null, sampler, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, 1050L) == previous && polls[0] == 1,
                    "rendering twice within 100 ms must reuse the polling snapshot");
            check(sample.invoke(null, sampler, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, 1100L) == current && polls[0] == 2,
                    "the next polling interval must read a fresh snapshot");
            sample.invoke(null, sampler, BlockPos.ZERO, net.minecraft.core.Direction.SOUTH, 1150L);
            check(polls[0] == 3, "a changed face must immediately sample its own capabilities");
            sample.invoke(null, sampler, BlockPos.ZERO, net.minecraft.core.Direction.NORTH, 1151L);
            check(polls[0] == 3, "polling another face must retain the first face's polling interval");
            hover.set(null, null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            TelemetryHudRenderer.invalidateLineCache();
        }
    }

    private static void checkPreview() {
        try {
            var preview = HudPositionScreen.class.getDeclaredMethod("getPreviewLines");
            preview.setAccessible(true);
            @SuppressWarnings("unchecked")
            var lines = (List<TelemetryHudRenderer.HudLine>) preview.invoke(new HudPositionScreen());
            check(!lines.isEmpty() && lines.stream().anyMatch(line -> line.text().getString().contains("mB/t")),
                    "opening the position editor without a world or target must supply dummy telemetry");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void checkCacheTransitions(TelemetryData previous, TelemetryData current) {
        try {
            var update = ClientTelemetryCache.class.getDeclaredMethod("updateLiveRates", BlockPos.class, TelemetryData.class, boolean.class, long.class);
            update.setAccessible(true);
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, previous, false, 1000L)).isEmpty(),
                    "first local sample must not invent rates");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, current, false, 1200L)).energyPerTick() == 500f,
                    "cache must compare successive local polls");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, current, true, 1400L)).isEmpty(),
                    "switching to server snapshots must reset rate history");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, previous, true, 1600L)).energyPerTick() == -500f,
                    "cache must calculate discharging rates from successive server snapshots");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, previous, true, 1800L)).energyPerTick() == 0f,
                    "unchanged server observations must zero the live rate");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, current, false, 1900L)).energyPerTick() == 0f,
                    "local fallback must compare local history instead of the last server amount");
            ClientTelemetryCache.clear();
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO, current, false, 2000L)).isEmpty(),
                    "disconnect cleanup must clear rate history");
            ClientTelemetryCache.clear();
            var north = net.minecraft.core.Direction.NORTH;
            var south = net.minecraft.core.Direction.SOUTH;
            update.invoke(null, BlockPos.ZERO, snapshot(100, 5000, 10000, north), true, 1000L);
            update.invoke(null, BlockPos.ZERO, snapshot(100, 5000, 10000, south), false, 1000L);
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO,
                    snapshot(112, 4800, 12000, north), true, 1200L)).energyPerTick() == 500f,
                    "hovering another face must preserve the pinned face's server history");
            check(((ClientTelemetryCache.LiveRates) update.invoke(null, BlockPos.ZERO,
                    snapshot(112, 4800, 12000, south), false, 1200L)).energyPerTick() == 500f,
                    "pinned replies must preserve the hovered face's local history");
            ClientTelemetryCache.clear();
            long now = System.currentTimeMillis();
            var northData = snapshot(100, 5000, 10000, north);
            var southData = snapshot(112, 4800, 12000, south);
            update.invoke(null, BlockPos.ZERO, northData, true, now - 500);
            update.invoke(null, BlockPos.ZERO, snapshot(100, 5000, 10000, south), true, now - 500);
            update.invoke(null, BlockPos.ZERO, southData, true, now - 300);
            var field = ClientTelemetryCache.class.getDeclaredField("CACHE");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            var cache = (java.util.Map<BlockPos, ClientTelemetryCache.Entry>) field.get(null);
            cache.put(BlockPos.ZERO, new ClientTelemetryCache.Entry(southData, null, now - 300, 0, null));
            ClientTelemetryCache.touch(BlockPos.ZERO, north);
            check(ClientTelemetryCache.getLiveRates(BlockPos.ZERO, southData).energyPerTick() == 500f,
                    "a heartbeat for the pinned face must not clear the hovered face's live rate");
            check(ClientTelemetryCache.getCacheEntry(BlockPos.ZERO).receivedTimeMs() == now - 300,
                    "a heartbeat for another face must not refresh the current full snapshot");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            ClientTelemetryCache.clear();
        }
    }

    private static TelemetryData snapshot(long items, long fluid, long energy) {
        return snapshot(items, fluid, energy, null);
    }

    private static TelemetryData snapshot(long items, long fluid, long energy, net.minecraft.core.Direction face) {
        var e = TelemetryData.empty();
        return new TelemetryData(0, true, 0, true, fluid == 0 ? "" : "Water", fluid, 10000,
                0, true, 0, false, "", 0, 0, 0, 0, 0, 0, false, e.kineticDirection(), e.bottleneckState(),
                e.allSlotCounts(), e.allTankAmounts(), e.sideMetrics(), (short) 0,
                false, 0, 0, 0, 0, 0, 0, (byte) 0, false, 0, 0,
                0, 0, 0, (byte) 0, null, e.targetedIo(), e.targetedState(), 0, null, null,
                new TelemetryData.ResourceSnapshot(items, energy, face));
    }

    private static void checkPosition(int x, int y, int w, int h, int sw, int sh, InfoHudDetector.Bounds overlay, int ex, int ey) {
        int[] pos = InfoHudDetector.avoidOverlap(x, y, w, h, sw, sh, overlay);
        check(pos[0] == ex && pos[1] == ey, "offset must avoid the overlay and stay on screen");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
