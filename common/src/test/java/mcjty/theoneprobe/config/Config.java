package mcjty.theoneprobe.config;

public class Config {
    public static final Scale tooltipScale = new Scale();

    public static Style getDefaultOverlayStyle() { return new Style(); }

    public static class Scale {
        public double get() { return 1; }
    }

    public static class Style {
        public int getBorderThickness() { return 2; }
        public int getBorderOffset() { return 1; }
        public int getLeftX() { return 0; }
        public int getRightX() { return -1; }
        public int getTopY() { return 0; }
        public int getBottomY() { return -1; }
    }
}
