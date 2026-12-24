package com.alikuxac.machinemetrics.telemetry;

public record RecipeData(int progress, int maxProgress, boolean active, StallReason stallReason) {
    public enum StallReason { NONE, OUTPUT_FULL, LOW_POWER, MISSING_INPUT }

    public RecipeData {
        maxProgress = Math.max(0, maxProgress);
        progress = Math.max(0, Math.min(progress, maxProgress));
        if (stallReason == null) stallReason = StallReason.NONE;
    }

    public boolean hasProgress() {
        return maxProgress > 0;
    }

    public boolean isStalled() {
        return stallReason != StallReason.NONE;
    }

    public TelemetryData.BottleneckState bottleneckState() {
        return switch (stallReason) {
            case OUTPUT_FULL -> TelemetryData.BottleneckState.CLOGGED;
            case LOW_POWER, MISSING_INPUT -> TelemetryData.BottleneckState.STARVED;
            case NONE -> active ? TelemetryData.BottleneckState.OPTIMAL : TelemetryData.BottleneckState.IDLE;
        };
    }
}
