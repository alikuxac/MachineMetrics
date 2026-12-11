package com.alikuxac.machinemetrics.telemetry;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class TelemetryRuntimeTest {
    public static void main(String[] args) throws ReflectiveOperationException {
        Map<UUID, Long> clients = timestamps("ACTIVE_CLIENTS");
        Map<UUID, Long> requests = timestamps("LAST_REQUEST_TIME");
        Map<UUID, Long> savedClients = new HashMap<>(clients);
        Map<UUID, Long> savedRequests = new HashMap<>(requests);
        int savedInterval = TelemetryRuntime.getMinRequestIntervalTicks();
        try {
            clients.clear();
            requests.clear();
            TelemetryRuntime.setMinRequestIntervalTicks(200);
            long now = 123_456L; // Outside the old first-20-ms-of-each-second cleanup window.
            UUID stale = UUID.randomUUID();
            UUID recent = UUID.randomUUID();
            UUID throttled = UUID.randomUUID();
            clients.put(stale, now - 5001L);
            clients.put(recent, now - 5000L);
            requests.put(stale, now - 10_001L);
            requests.put(throttled, now - 6000L);

            var prune = TelemetryRuntime.class.getDeclaredMethod("prune", long.class);
            prune.setAccessible(true);
            prune.invoke(null, now);

            check(clients.size() == 1 && clients.containsKey(recent),
                    "stale clients must expire outside the old cleanup window, preserving the timeout boundary");
            check(!requests.containsKey(stale), "expired request timestamps must be cleaned up");
            check(!TelemetryRuntime.allowInterval(throttled, now),
                    "client expiry must not forget a request still within the configured interval");
            check(TelemetryRuntime.allowInterval(throttled, now + 4000L),
                    "cleanup and rejected requests must not extend the configured interval");
            System.out.println("Telemetry runtime regression checks passed");
        } finally {
            clients.clear();
            clients.putAll(savedClients);
            requests.clear();
            requests.putAll(savedRequests);
            TelemetryRuntime.setMinRequestIntervalTicks(savedInterval);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Long> timestamps(String name) throws ReflectiveOperationException {
        Field field = TelemetryRuntime.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<UUID, Long>) field.get(null);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
