package com.alikuxac.machinemetrics.neoforge.client;

import com.alikuxac.machinemetrics.client.InWorldHighlightRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

@EventBusSubscriber(modid = "machinemetrics", value = Dist.CLIENT)
public final class NeoForgeHighlightHandler {
    @SubscribeEvent
    public static void onExtractHighlight(ExtractBlockOutlineRenderStateEvent event) {
        Integer color = InWorldHighlightRenderer.highlightColor(event.getBlockPos());
        if (color == null) return;
        event.addCustomRenderer((state, buffers, poses, translucentPass, levelState) -> {
            if (state.isTranslucent() == translucentPass) {
                InWorldHighlightRenderer.renderHighlight(poses, buffers, state.shape(), state.pos(),
                        levelState.cameraRenderState.pos, color);
            }
            return true;
        });
    }
}
