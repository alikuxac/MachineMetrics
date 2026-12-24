package com.alikuxac.machinemetrics.telemetry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Watchlist<K, V> {
    public static final int MAX_TARGETS = 4;
    private final Map<K, V> targets = new LinkedHashMap<>();
    private int limit;

    public Watchlist(int limit) {
        setLimit(limit);
    }

    public boolean put(K key, V value) {
        if (!targets.containsKey(key) && targets.size() >= limit) return false;
        targets.put(key, value);
        return true;
    }

    public boolean contains(K key) {
        return targets.containsKey(key);
    }

    public void remove(K key) {
        targets.remove(key);
    }

    public List<V> values() {
        return List.copyOf(targets.values());
    }

    public int limit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = Math.max(1, Math.min(MAX_TARGETS, limit));
        var iterator = targets.keySet().iterator();
        int index = 0;
        while (iterator.hasNext()) {
            iterator.next();
            if (++index > this.limit) iterator.remove();
        }
    }

    public void clear() {
        targets.clear();
    }
}
