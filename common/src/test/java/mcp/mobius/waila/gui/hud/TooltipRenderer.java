package mcp.mobius.waila.gui.hud;

import java.awt.Rectangle;
import java.util.function.Supplier;

public class TooltipRenderer {
    public static State state;
    private static final Supplier<Rectangle> RENDER_RECT = () -> new Rectangle(0, 0, 75, 25);

    public record State(boolean render, float getScale) {}
}
