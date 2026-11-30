package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.network.RequestPinnedTelemetryPayload;
import com.alikuxac.machinemetrics.compat.kubejs.KubeJsBridge;
import com.alikuxac.machinemetrics.platform.network.NetworkPlatform;
import com.alikuxac.machinemetrics.telemetry.Watchlist;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class PinnedTargetManager {
    public record PinnedTarget(BlockPos pos, Direction face, ResourceKey<Level> dimension,
                               Block block, String machineName) {}

    private static final Watchlist<BlockPos, PinnedTarget> TARGETS = new Watchlist<>(4);
    private static long lastPollTimeMs;
    private static boolean serverLimitKnown;
    private static final long POLL_INTERVAL_MS = 250L;

    private PinnedTargetManager() {}

    public static List<PinnedTarget> getTargets() { return TARGETS.values(); }
    public static boolean isPinned() { return !getTargets().isEmpty(); }
    public static boolean isPinned(BlockPos pos) { return pos != null && TARGETS.contains(pos); }
    public static BlockPos getPinnedPos() { return isPinned() ? getTargets().getFirst().pos() : null; }
    public static Direction getPinnedFace() { return isPinned() ? getTargets().getFirst().face() : null; }
    public static String getPinnedMachineName() { return isPinned() ? getTargets().getFirst().machineName() : null; }

    public static void setServerLimit(int limit) {
        serverLimitKnown = true;
        List<PinnedTarget> previous = getTargets();
        TARGETS.setLimit(limit);
        previous.stream().filter(target -> !isPinned(target.pos())).forEach(target -> ClientTelemetryCache.remove(target.pos()));
    }

    public static boolean pin(BlockPos pos, Direction face, Level level, String machineName) {
        if (pos == null || level == null || !level.hasChunkAt(pos)) return false;
        boolean added = TARGETS.put(pos.immutable(), new PinnedTarget(pos.immutable(), face != null ? face : Direction.UP,
                level.dimension(), level.getBlockState(pos).getBlock(), machineName != null
                ? machineName : MetricResolver.getBlockOrMachineName(level, pos)));
        if (added) lastPollTimeMs = 0L;
        return added;
    }

    public static void unpin(BlockPos pos) {
        TARGETS.remove(pos);
        ClientTelemetryCache.remove(pos);
    }

    public static void unpin() {
        List<PinnedTarget> previous = getTargets();
        TARGETS.clear();
        previous.forEach(target -> ClientTelemetryCache.remove(target.pos()));
        lastPollTimeMs = 0L;
    }

    public static void reset() {
        unpin();
        TARGETS.setLimit(4);
        serverLimitKnown = false;
        TelemetryHudRenderer.invalidateLineCache();
    }

    public static void showLimitMessage(Minecraft mc) {
        if (mc.player != null) mc.player.displayClientMessage(
                Component.translatable("machinemetrics.pin.limit", TARGETS.limit()).withStyle(ChatFormatting.RED), true);
    }

    public static void togglePinCurrentTarget(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) return;
        HitResult hit = InspectionGate.performRaycast(mc);
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            if (isPinned(pos)) {
                unpin(pos);
                mc.player.displayClientMessage(Component.translatable("machinemetrics.pin.unpinned")
                        .withStyle(ChatFormatting.YELLOW), true);
            } else if (InspectionGate.canInspect(mc.player)
                    && KubeJsBridge.shouldInspect(mc.player, pos)) {
                String name = MetricResolver.getBlockOrMachineName(mc.level, pos);
                if (pin(pos, blockHit.getDirection(), mc.level, name)) {
                    mc.player.displayClientMessage(Component.translatable("machinemetrics.pin.pinned", name)
                            .withStyle(ChatFormatting.GOLD), true);
                } else showLimitMessage(mc);
            }
        } else if (isPinned()) {
            unpin();
            mc.player.displayClientMessage(Component.translatable("machinemetrics.pin.unpinned")
                    .withStyle(ChatFormatting.YELLOW), true);
        } else {
            mc.player.displayClientMessage(Component.translatable("machinemetrics.pin.no_target")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    public static void tick(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) return;
        double maxDist = mc.options.renderDistance().get() * 16.0;
        for (PinnedTarget target : getTargets()) {
            String reason = null;
            if (!mc.level.dimension().equals(target.dimension())) reason = "lost_dimension";
            else if (!mc.level.hasChunkAt(target.pos())
                    || mc.player.distanceToSqr(Vec3.atCenterOf(target.pos())) > maxDist * maxDist) reason = "lost_out_of_range";
            else if (mc.level.getBlockState(target.pos()).isAir()
                    || !mc.level.getBlockState(target.pos()).is(target.block())) reason = "lost_destroyed";
            if (reason != null) {
                unpin(target.pos());
                mc.player.displayClientMessage(Component.translatable("machinemetrics.pin." + reason)
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }

    public static void pollIfDue(Minecraft mc) {
        if (mc == null || mc.player == null || mc.getConnection() == null || !InspectionGate.canInspect(mc.player)) return;
        if (!isPinned() && serverLimitKnown) return;
        long now = System.currentTimeMillis();
        long interval = isPinned() ? POLL_INTERVAL_MS : 1000L;
        if (now - lastPollTimeMs < interval) return;
        lastPollTimeMs = now;
        var targets = getTargets().stream()
                .filter(target -> KubeJsBridge.shouldInspect(mc.player, target.pos()))
                .map(target -> new RequestPinnedTelemetryPayload.Target(target.pos(), target.face())).toList();
        if (targets.isEmpty() && serverLimitKnown) return;
        try {
            NetworkPlatform.sendToServer(new RequestPinnedTelemetryPayload(targets));
        } catch (Exception ignored) {}
    }
}
