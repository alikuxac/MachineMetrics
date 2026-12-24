package com.alikuxac.machinemetrics.telemetry;

import java.util.List;

public final class WatchlistTest {
    public static void main(String[] args) {
        Watchlist<String, String> pins = new Watchlist<>(4);
        for (String key : List.of("a", "b", "c", "d")) {
            check(pins.put(key, key), "four distinct machines must fit");
        }
        check(!pins.put("e", "e"), "a fifth machine must not evict an existing pin");
        check(pins.put("a", "updated"), "updating an existing machine at capacity must work");
        check(pins.values().equals(List.of("updated", "b", "c", "d")), "pins must retain insertion order");
        pins.remove("b");
        check(pins.put("e", "e"), "removing one machine must free exactly one slot");
        check(pins.values().equals(List.of("updated", "c", "d", "e")), "removing one pin must preserve the others");
        pins.setLimit(2);
        check(pins.values().equals(List.of("updated", "c")), "a lower server limit must retain the oldest pins");
        check(!pins.put("f", "f"), "the new server limit must apply to subsequent pins");
        pins.clear();
        check(pins.values().isEmpty(), "clearing must remove every pin");
        System.out.println("Watchlist regression checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
