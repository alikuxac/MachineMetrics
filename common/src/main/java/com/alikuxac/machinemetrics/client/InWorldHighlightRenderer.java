package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class InWorldHighlightRenderer {
    private InWorldHighlightRenderer() {}

    /** Read world telemetry during extraction, before the rendering phase. */
    public static Integer highlightColor(BlockPos pos) {
        if (ClientConfig.ENABLE_IN_WORLD_BOUNDING_BOX == null || !ClientConfig.ENABLE_IN_WORLD_BOUNDING_BOX.get()) {
            return null;
        }
        ClientTelemetryCache.Entry entry = ClientTelemetryCache.getCacheEntry(pos);
        if (entry == null || entry.data() == null || entry.data().isEmpty()) return null;
        return 0x66000000 | colorFor(entry.data().bottleneckState());
    }

    public static void renderHighlight(PoseStack poses, MultiBufferSource buffers, VoxelShape shape,
                                       BlockPos pos, Vec3 cameraPos, int color) {
        ShapeRenderer.renderShape(poses, buffers.getBuffer(RenderTypes.lines()), shape,
                pos.getX() - cameraPos.x, pos.getY() - cameraPos.y, pos.getZ() - cameraPos.z, color, 2.0F);
    }

    private static int colorFor(TelemetryData.BottleneckState state) {
        if (state == null) return 0xFFFF55;
        return switch (state) {
            case OPTIMAL -> 0x55FF55;
            case STARVED -> 0xFFAA00;
            case CLOGGED -> 0xFF5555;
            case OVERLOADED -> 0xFF3333;
            case IDLE -> 0xFFFF55;
        };
    }
}
