package snownee.jade.overlay;

import net.minecraft.client.renderer.Rect2i;

public class OverlayRenderer {
    public static boolean shown;
    public static final TooltipRect rect = new TooltipRect();

    public static class TooltipRect {
        public final Rect2i rect = new Rect2i(0, 0, 150, 50);
    }
}
