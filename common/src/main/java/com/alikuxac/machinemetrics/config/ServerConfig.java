package com.alikuxac.machinemetrics.config;

import com.alikuxac.machinemetrics.platform.config.Config;

public class ServerConfig {

    public static final Config.Spec SPEC;

    public static final Config.Value<Boolean> ALLOW_ITEMS;
    public static final Config.Value<Boolean> ALLOW_FLUIDS;
    public static final Config.Value<Boolean> ALLOW_ENERGY;
    public static final Config.Value<Boolean> ALLOW_KINETIC;
    public static final Config.Value<Boolean> ALLOW_CHEMICALS;
    public static final Config.Value<Boolean> ALLOW_SIDE_METRICS;
    public static final Config.Value<Boolean> ALLOW_AE2;
    public static final Config.Value<Boolean> ALLOW_REDSTONE;

    public static final Config.Value<Boolean> DEBUG_LOGGING;

    public static final Config.Value<Double> STORAGE_SYNC_DEADBAND_PERCENT;
    public static final Config.Value<Double> MAX_REQUEST_RANGE;
    public static final Config.Value<Integer> MAX_REQUESTS_PER_SECOND;
    public static final Config.Value<Double> MAX_PINNED_DISTANCE;
    public static final Config.Value<Integer> MAX_PINNED_TARGETS;
    public static final Config.Value<Boolean> ALLOW_PINNED_IN_UNLOADED_CHUNKS;

    static {
        Config.Builder builder = Config.builder();

        builder.comment("Telemetry permissions")
                .push("features");

        ALLOW_ITEMS = builder
                .define("allow_items_telemetry", true);

        ALLOW_FLUIDS = builder
                .define("allow_fluids_telemetry", true);

        ALLOW_ENERGY = builder
                .define("allow_energy_telemetry", true);

        ALLOW_KINETIC = builder
                .define("allow_kinetic_telemetry", true);

        ALLOW_CHEMICALS = builder
                .define("allow_chemicals_telemetry", true);

        ALLOW_SIDE_METRICS = builder
                .define("allow_side_metrics_telemetry", true);

        ALLOW_AE2 = builder
                .define("allow_ae2_telemetry", true);

        ALLOW_REDSTONE = builder
                .define("allow_redstone_telemetry", true);

        builder.pop();

        builder.comment("Debug").push("debug");

        DEBUG_LOGGING = builder
                .define("enableDebugLogging", false);

        builder.pop();

        builder.comment("Synchronization").push("sync");

        STORAGE_SYNC_DEADBAND_PERCENT = builder
                .defineInRange("storage_sync_deadband_percent", 1.0, 0.0, 100.0);

        MAX_REQUEST_RANGE = builder
                .defineInRange("max_request_range", 12.0, 1.0, 64.0);

        MAX_REQUESTS_PER_SECOND = builder
                .defineInRange("max_requests_per_second", 20, 0, 200);

        MAX_PINNED_TARGETS = builder
                .defineInRange("max_pinned_targets", 4, 1, 4);

        MAX_PINNED_DISTANCE = builder
                .defineInRange("max_pinned_distance", 12.0, 1.0, 64.0);

        ALLOW_PINNED_IN_UNLOADED_CHUNKS = builder
                .define("allow_pinned_in_unloaded_chunks", false);

        builder.pop();
        SPEC = builder.build();
    }
}
