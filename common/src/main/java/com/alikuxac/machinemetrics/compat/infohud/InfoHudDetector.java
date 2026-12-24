package com.alikuxac.machinemetrics.compat.infohud;

import com.alikuxac.machinemetrics.compat.Reflect;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class InfoHudDetector {

    private static Boolean infoHudPresentCache = null;
    private static final Map<String, Optional<Class<?>>> CLASSES = new ConcurrentHashMap<>();

    public record Bounds(int x, int y, int width, int height) {
        private boolean overlaps(int x, int y, int width, int height) {
            return this.width > 0 && this.height > 0 && x < this.x + this.width && x + width > this.x
                    && y < this.y + this.height && y + height > this.y;
        }
    }

    public static int[] applySmartOffset(int x, int y, int width, int height, int screenWidth, int screenHeight) {
        return applySmartOffset(x, y, width, height, screenWidth, screenHeight, false);
    }

    public static int[] applySmartOffset(int x, int y, int width, int height, int screenWidth, int screenHeight, boolean dockAtTop) {
        List<Bounds> overlays = new ArrayList<>();
        Bounds jade = jadeBounds();
        Bounds wthit = wthitBounds();
        Bounds top = probeBounds(screenWidth, screenHeight);
        if (jade != null) overlays.add(jade);
        if (wthit != null) overlays.add(wthit);
        if (top != null) overlays.add(top);
        if (dockAtTop && !overlays.isEmpty() && overlays.stream().noneMatch(
                b -> x < b.x + b.width + 6 && x + width + 6 > b.x)) {
            y = 10;
        }
        return avoidOverlays(x, y, width, height, screenWidth, screenHeight, overlays);
    }

    public static int[] avoidOverlap(int x, int y, int width, int height, int screenWidth, int screenHeight, Bounds overlay) {
        return avoidOverlays(x, y, width, height, screenWidth, screenHeight, overlay != null ? List.of(overlay) : List.of());
    }

    private static int[] avoidOverlays(int x, int y, int width, int height, int screenWidth, int screenHeight, List<Bounds> overlays) {
        if (overlays.stream().noneMatch(b -> b.overlaps(x, y, width, height))) return new int[]{x, y};
        int clampedX = Math.max(0, Math.min(x, screenWidth - width));
        int clampedY = Math.max(0, Math.min(y, screenHeight - height));
        List<Integer> xs = new ArrayList<>(List.of(clampedX));
        List<Integer> ys = new ArrayList<>(List.of(clampedY));
        List<int[]> candidates = new ArrayList<>();
        for (Bounds b : overlays) {
            ys.add(b.y + b.height + 6);
            xs.add(b.x + b.width + 6);
            xs.add(b.x - width - 6);
            ys.add(b.y - height - 6);
            candidates.add(new int[]{clampedX, b.y + b.height + 6});
            candidates.add(new int[]{b.x + b.width + 6, clampedY});
            candidates.add(new int[]{b.x - width - 6, clampedY});
            candidates.add(new int[]{clampedX, b.y - height - 6});
        }
        // Prefer below, then beside; every candidate must clear all active overlays.
        for (int candidateX : xs) {
            for (int candidateY : ys) {
                candidates.add(new int[]{candidateX, candidateY});
            }
        }
        for (int[] candidate : candidates) {
            int candidateX = candidate[0];
            int candidateY = candidate[1];
            if (candidateX < 0 || candidateY < 0 || candidateX + width > screenWidth || candidateY + height > screenHeight) continue;
            if (overlays.stream().noneMatch(b -> b.overlaps(candidateX, candidateY, width, height))) return candidate;
        }
        return new int[]{clampedX, clampedY};
    }

    private static Bounds jadeBounds() {
        String renderer = "snownee.jade.overlay.OverlayRenderer";
        if (!Boolean.TRUE.equals(staticField(renderer, "shown"))) return null;
        return rectangle(Reflect.getField(staticField(renderer, "rect"), "rect"), 1);
    }

    private static Bounds wthitBounds() {
        String renderer = "mcp.mobius.waila.gui.hud.TooltipRenderer";
        Object state = staticField(renderer, "state");
        if (!Boolean.TRUE.equals(call(state, "render"))) return null;
        Object rect = staticField(renderer, "RENDER_RECT");
        if (!(rect instanceof Supplier<?> supplier)) return null;
        return rectangle(supplier.get(), number(call(state, "getScale"), 1));
    }

    private static Bounds probeBounds(int screenWidth, int screenHeight) {
        String renderer = "mcjty.theoneprobe.rendering.OverlayRenderer";
        Object rendered = staticField(renderer, "lastRenderedTime");
        if (!(rendered instanceof Number time) || System.currentTimeMillis() - time.longValue() > 150) return null;
        Object info = call(staticField(renderer, "lastPair"), "getRight");
        Class<?> config = optionalClass("mcjty.theoneprobe.config.Config");
        Object style = config != null ? Reflect.invokeSafe(Reflect.findMethodHandle(config, "getDefaultOverlayStyle"), null) : null;
        if (info == null || style == null) return null;
        double scale = number(call(staticField("mcjty.theoneprobe.config.Config", "tooltipScale"), "get"), 1);
        if (scale <= 0 || !Double.isFinite(scale)) return null;
        int thickness = (int) number(call(style, "getBorderThickness"), 0);
        int margin = thickness > 0 ? (int) number(call(style, "getBorderOffset"), 0) + thickness + 3 : 0;
        int width = (int) number(call(info, "getWidth"), 0) + margin * 2;
        int height = (int) number(call(info, "getHeight"), 0) + margin * 2;
        int left = (int) number(call(style, "getLeftX"), -1);
        int right = (int) number(call(style, "getRightX"), -1);
        int top = (int) number(call(style, "getTopY"), -1);
        int bottom = (int) number(call(style, "getBottomY"), -1);
        double x = left != -1 ? left : right != -1 ? screenWidth * scale - width - right : (screenWidth * scale - width) / 2;
        double y = top != -1 ? top : bottom != -1 ? screenHeight * scale - height - bottom : (screenHeight * scale - height) / 2;
        return new Bounds((int) Math.floor(x / scale), (int) Math.floor(y / scale),
                (int) Math.ceil(width / scale), (int) Math.ceil(height / scale));
    }

    private static Bounds rectangle(Object rect, double scale) {
        if (rect == null || scale <= 0 || !Double.isFinite(scale)) return null;
        if (rect instanceof net.minecraft.client.renderer.Rect2i r) {
            return r.getWidth() > 0 && r.getHeight() > 0 ? new Bounds(r.getX(), r.getY(), r.getWidth(), r.getHeight()) : null;
        }
        if (rect instanceof java.awt.geom.Rectangle2D r) {
            return r.getWidth() > 0 && r.getHeight() > 0
                    ? new Bounds((int) Math.floor(r.getX() * scale), (int) Math.floor(r.getY() * scale),
                    (int) Math.ceil(r.getWidth() * scale), (int) Math.ceil(r.getHeight() * scale)) : null;
        }
        return null;
    }

    private static double number(Object value, double fallback) {
        return value instanceof Number n ? n.doubleValue() : fallback;
    }

    private static Object call(Object target, String method) {
        return target != null ? Reflect.invokeSafe(Reflect.findMethodHandle(target.getClass(), method), target) : null;
    }

    private static Object staticField(String className, String field) {
        Class<?> type = optionalClass(className);
        return type != null ? Reflect.readField(Reflect.findFieldHandle(type, field), null) : null;
    }

    private static Class<?> optionalClass(String name) {
        return CLASSES.computeIfAbsent(name, key -> {
            try {
                return Optional.of(Class.forName(key, false, InfoHudDetector.class.getClassLoader()));
            } catch (LinkageError | ClassNotFoundException ignored) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    public static boolean isInfoHudPresent() {
        if (infoHudPresentCache == null) {
            infoHudPresentCache = checkClassPresence(
                    // Jade entrypoint & APIs
                    "snownee.jade.Jade",
                    "snownee.jade.api.JadePlugin",
                    "snownee.jade.api.IWailaClientRegistration",
                    // Waila / WTHIT (mcp.mobius.waila)
                    "mcp.mobius.waila.api.IBlockAccessor",
                    "mcp.mobius.waila.Waila",
                    "mcp.mobius.waila.api.IWailaPlugin",
                    // The One Probe
                    "mcjty.theoneprobe.TheOneProbe",
                    "mcjty.theoneprobe.api.ITheOneProbe"
            );
        }
        return infoHudPresentCache;
    }

    private static boolean checkClassPresence(String... classNames) {
        for (String className : classNames) {
            try {
                Class.forName(className, false, InfoHudDetector.class.getClassLoader());
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }
}
