package mcjty.theoneprobe.rendering;

public class OverlayRenderer {
    public static long lastRenderedTime = -1;
    public static Pair lastPair = new Pair();

    public static class Pair {
        public ProbeInfo getRight() { return new ProbeInfo(); }
    }

    public static class ProbeInfo {
        public int getWidth() { return 138; }
        public int getHeight() { return 38; }
    }
}
