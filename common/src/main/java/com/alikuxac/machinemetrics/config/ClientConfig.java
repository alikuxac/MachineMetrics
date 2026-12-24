package com.alikuxac.machinemetrics.config;

import com.alikuxac.machinemetrics.platform.config.Config;

import java.util.List;

public class ClientConfig {

    public enum HudAnchor {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        CROSSHAIR
    }

    public static final Config.Spec SPEC;

    // HUD General
    public static final Config.Value<Boolean> HUD_ENABLED;
    public static final Config.Value<Boolean> ENABLE_IN_WORLD_BOUNDING_BOX;
    public static final Config.Value<HudAnchor> HUD_ANCHOR;
    public static final Config.Value<Integer> HUD_X_OFFSET;
    public static final Config.Value<Integer> HUD_Y_OFFSET;
    public static final Config.Value<Double> HUD_SCALE;
    public static final Config.Value<Boolean> SMART_INFOHUD_OFFSET;
    public static final Config.Value<Integer> BACKGROUND_OPACITY;

    // HUD Colors
    public static final Config.Value<String> BACKGROUND_COLOR;
    public static final Config.Value<String> BORDER_COLOR;
    public static final Config.Value<String> PINNED_BORDER_COLOR;

    // Granular Element Switches
    public static final Config.Value<Boolean> SHOW_MACHINE_TITLE;
    public static final Config.Value<Boolean> AUTO_HIDE_TITLE_WITH_INFO_MODS;
    public static final Config.Value<Boolean> AUTO_HIDE_REDUNDANT_WITH_INFOHUD;
    public static final Config.Value<Boolean> SHOW_STATUS_BADGE;
    public static final Config.Value<Boolean> SHOW_ITEMS_THROUGHPUT;
    public static final Config.Value<Boolean> SHOW_FLUIDS_THROUGHPUT;
    public static final Config.Value<Boolean> SHOW_CHEMICALS_THROUGHPUT;
    public static final Config.Value<Boolean> SHOW_SPEED;
    public static final Config.Value<Boolean> SHOW_ROTATION_DIRECTION;
    public static final Config.Value<Boolean> SHOW_LOCAL_IMPACT;
    public static final Config.Value<Boolean> SHOW_NETWORK_STRESS;
    public static final Config.Value<Boolean> SHOW_HEADROOM;
    public static final Config.Value<Boolean> SHOW_ENERGY_FE;
    public static final Config.Value<Boolean> SHOW_SIDES;
    public static final Config.Value<Boolean> SHOW_AE2_POWER;
    public static final Config.Value<Boolean> SHOW_AE2_STABILITY;
    public static final Config.Value<Boolean> AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD;
    public static final Config.Value<Boolean> SHOW_AE2_CHANNELS;
    public static final Config.Value<String> AE2_POWER_UNIT;
    public static final Config.Value<Boolean> SHOW_STORAGE_CAPACITY;
    public static final Config.Value<Boolean> SHOW_TIME_TO_FULL;
    public static final Config.Value<Boolean> SHOW_TARGETED_FACE_IO;
    public static final Config.Value<Boolean> SHOW_REDSTONE;

    // Compact Formatting & Thresholds
    public static final Config.Value<Boolean> COMPACT_MODE;
    public static final Config.Value<Boolean> COMPACT_NUMBERS;
    public static final Config.Value<String> COMPACT_TEMPLATE;
    public static final Config.Value<Double> STORAGE_WARNING_THRESHOLD;
    public static final Config.Value<Double> STORAGE_CRITICAL_THRESHOLD;
    public static final Config.Value<Integer> ETA_WARNING_THRESHOLD_SECONDS;
    public static final Config.Value<Integer> ETA_CRITICAL_THRESHOLD_SECONDS;

    // Metric Colors
    public static final Config.Value<String> COLOR_HEADER;
    public static final Config.Value<String> COLOR_ITEMS;
    public static final Config.Value<String> COLOR_FLUIDS;
    public static final Config.Value<String> COLOR_CHEMICALS;
    public static final Config.Value<String> COLOR_KINETIC;
    public static final Config.Value<String> COLOR_ENERGY_POSITIVE;
    public static final Config.Value<String> COLOR_ENERGY_NEGATIVE;
    public static final Config.Value<String> COLOR_ENERGY_NEUTRAL;
    public static final Config.Value<String> COLOR_SIDES;
    public static final Config.Value<String> COLOR_AE2_POWER;
    public static final Config.Value<String> COLOR_AE2_BROWNOUT;
    public static final Config.Value<String> COLOR_STORAGE_NORMAL;
    public static final Config.Value<String> COLOR_STORAGE_WARNING;
    public static final Config.Value<String> COLOR_STORAGE_CRITICAL;
    public static final Config.Value<String> COLOR_ETA_NORMAL;
    public static final Config.Value<String> COLOR_ETA_WARNING;
    public static final Config.Value<String> COLOR_ETA_CRITICAL;

    public static final Config.Value<String> COLOR_STATE_OPTIMAL;
    public static final Config.Value<String> COLOR_STATE_STARVED;
    public static final Config.Value<String> COLOR_STATE_CLOGGED;
    public static final Config.Value<String> COLOR_STATE_OVERLOADED;
    public static final Config.Value<String> COLOR_STATE_IDLE;
    public static final Config.Value<String> COLOR_IO_INPUT;
    public static final Config.Value<String> COLOR_IO_OUTPUT;
    public static final Config.Value<String> COLOR_IO_BIDIRECTIONAL;
    public static final Config.Value<String> COLOR_REDSTONE_ACTIVE;
    public static final Config.Value<String> COLOR_REDSTONE_IDLE;
    public static final Config.Value<String> COLOR_REDSTONE_LOCKED;

    // Inspection Gate & Zoom
    public static final Config.Value<Boolean> REQUIRE_INSPECTION_ITEM;
    public static final Config.Value<List<? extends String>> INSPECTION_ITEM_TAGS;
    public static final Config.Value<Double> SPYGLASS_RAYCAST_DISTANCE;

    static {
        Config.Builder builder = Config.builder();

        builder.comment("HUD").push("hud");

        HUD_ENABLED = builder
                .define("hud_enabled", true);

        HUD_ANCHOR = builder
                .defineEnum("hud_anchor", HudAnchor.TOP_LEFT);

        HUD_X_OFFSET = builder
                .defineInRange("hud_x_offset", 10, -4000, 4000);

        HUD_Y_OFFSET = builder
                .defineInRange("hud_y_offset", 10, -4000, 4000);

        HUD_SCALE = builder
                .defineInRange("hudScale", 1.0, 0.5, 3.0);

        SMART_INFOHUD_OFFSET = builder
                .define("smart_infohud_offset", true);

        BACKGROUND_OPACITY = builder
                .defineInRange("background_opacity", 144, 0, 255);

        BACKGROUND_COLOR = builder
                .define("background_color", "#90000000");

        BORDER_COLOR = builder
                .define("border_color", "#FF00FFCC");

        PINNED_BORDER_COLOR = builder
                .define("pinned_border_color", "#FFFFD700");

        builder.pop();

        builder.comment("Metrics").push("elements");

        SHOW_MACHINE_TITLE = builder
                .define("show_machine_title", true);

        AUTO_HIDE_TITLE_WITH_INFO_MODS = builder
                .define("auto_hide_title_with_info_mods", true);

        AUTO_HIDE_REDUNDANT_WITH_INFOHUD = builder
                .define("auto_hide_redundant_with_info_mods", true);

        SHOW_STATUS_BADGE = builder
                .define("show_status_badge", true);

        SHOW_ITEMS_THROUGHPUT = builder
                .define("show_items_throughput", true);

        SHOW_FLUIDS_THROUGHPUT = builder
                .define("show_fluids_throughput", true);

        SHOW_CHEMICALS_THROUGHPUT = builder
                .define("show_chemicals_throughput", true);

        SHOW_SPEED = builder
                .define("show_speed", true);

        SHOW_ROTATION_DIRECTION = builder
                .define("show_rotation_direction", true);

        SHOW_LOCAL_IMPACT = builder
                .define("show_local_impact", true);

        SHOW_NETWORK_STRESS = builder
                .define("show_network_stress", true);

        SHOW_HEADROOM = builder
                .define("show_headroom", true);

        SHOW_ENERGY_FE = builder
                .define("show_energy_fe", true);

        SHOW_SIDES = builder
                .define("show_sides", true);

        SHOW_AE2_POWER = builder
                .define("show_ae2_power", true);

        SHOW_AE2_STABILITY = builder
                .define("show_ae2_stability", true);

        AUTO_HIDE_AE2_CHANNELS_WITH_INFOHUD = builder
                .define("auto_hide_ae2_channels_with_infohud", true);

        SHOW_AE2_CHANNELS = builder
                .define("show_ae2_channels", true);

        AE2_POWER_UNIT = builder
                .define("ae2_power_unit", "AE");

        SHOW_STORAGE_CAPACITY = builder
                .define("show_storage_capacity", true);

        SHOW_TIME_TO_FULL = builder
                .define("show_time_to_full", true);

        SHOW_TARGETED_FACE_IO = builder
                .define("show_targeted_face_io", true);

        SHOW_REDSTONE = builder
                .define("show_redstone", true);

        builder.pop();

        builder.comment("Formatting").push("formatting");

        COMPACT_MODE = builder
                .define("compact_mode", false);

        COMPACT_NUMBERS = builder
                .define("compact_numbers", true);

        COMPACT_TEMPLATE = builder
                .define("compact_template", "{name} | {summary}");

        STORAGE_WARNING_THRESHOLD = builder
                .defineInRange("storage_warning_threshold", 80.0, 0.0, 100.0);

        STORAGE_CRITICAL_THRESHOLD = builder
                .defineInRange("storage_critical_threshold", 95.0, 0.0, 100.0);

        ETA_WARNING_THRESHOLD_SECONDS = builder
                .defineInRange("eta_warning_threshold_seconds", 60, 1, 3600);

        ETA_CRITICAL_THRESHOLD_SECONDS = builder
                .defineInRange("eta_critical_threshold_seconds", 15, 1, 3600);

        builder.pop();

        builder.comment("Colors").push("colors");

        COLOR_HEADER = builder
                .define("headerColor", "#00FFCC");

        COLOR_ITEMS = builder
                .define("itemsColor", "#FFD54F");

        COLOR_FLUIDS = builder
                .define("fluidsColor", "#4FC3F7");

        COLOR_CHEMICALS = builder
                .define("chemicalsColor", "#AEEA00");

        COLOR_KINETIC = builder
                .define("kineticColor", "#FF9E59");

        COLOR_ENERGY_POSITIVE = builder
                .define("energyPositiveColor", "#69F0AE");

        COLOR_ENERGY_NEGATIVE = builder
                .define("energyNegativeColor", "#FF5252");

        COLOR_ENERGY_NEUTRAL = builder
                .define("energyNeutralColor", "#E040FB");

        COLOR_SIDES = builder
                .define("sidesColor", "#69F0AE");

        COLOR_AE2_POWER = builder
                .define("ae2PowerColor", "#A259FF");

        COLOR_AE2_BROWNOUT = builder
                .define("ae2BrownoutColor", "#FF3333");

        COLOR_STORAGE_NORMAL = builder
                .define("storageNormalColor", "#55FF55");

        COLOR_STORAGE_WARNING = builder
                .define("storageWarningColor", "#FFA726");

        COLOR_STORAGE_CRITICAL = builder
                .define("storageCriticalColor", "#FF5555");

        COLOR_ETA_NORMAL = builder
                .define("etaNormalColor", "#55FF55");

        COLOR_ETA_WARNING = builder
                .define("etaWarningColor", "#FFA726");

        COLOR_ETA_CRITICAL = builder
                .define("etaCriticalColor", "#FF3333");

        COLOR_STATE_OPTIMAL = builder
                .define("stateOptimalColor", "#55FF55");

        COLOR_STATE_STARVED = builder
                .define("stateStarvedColor", "#FFFF55");

        COLOR_STATE_CLOGGED = builder
                .define("stateCloggedColor", "#FF5555");

        COLOR_STATE_OVERLOADED = builder
                .define("stateOverloadedColor", "#FF3333");

        COLOR_STATE_IDLE = builder
                .define("stateIdleColor", "#AAAAAA");

        COLOR_IO_INPUT = builder
                .define("color_io_input", "#4FC3F7");

        COLOR_IO_OUTPUT = builder
                .define("color_io_output", "#FFA726");

        COLOR_IO_BIDIRECTIONAL = builder
                .define("color_io_bidirectional", "#CE93D8");

        COLOR_REDSTONE_ACTIVE = builder
                .define("color_redstone_active", "#FF2222");

        COLOR_REDSTONE_IDLE = builder
                .define("color_redstone_idle", "#882222");

        COLOR_REDSTONE_LOCKED = builder
                .define("color_redstone_locked", "#FFAA00");

        builder.pop();

        builder.comment("Inspection").push("inspection");

        REQUIRE_INSPECTION_ITEM = builder
                .define("requireInspectionItem", false);

        INSPECTION_ITEM_TAGS = builder
                .defineList("inspectionItemTags", List.of("#c:tools/wrench", "minecraft:spyglass"), o -> o instanceof String);

        SPYGLASS_RAYCAST_DISTANCE = builder
                .defineInRange("spyglassRaycastDistance", 32.0, 4.0, 64.0);

        builder.pop();

        builder.comment("Block outline").push("inWorldBoundingBox");

        ENABLE_IN_WORLD_BOUNDING_BOX = builder
                .define("enableInWorldBoundingBox", true);

        builder.pop();

        SPEC = builder.build();
    }

    public static int parseHexColor(Config.Value<String> configValue, int fallbackColor) {
        if (configValue == null || configValue.get() == null) return fallbackColor;
        return parseHexColor(configValue.get(), fallbackColor);
    }

    public static int parseHexColor(String hexStr, int fallbackColor) {
        if (hexStr == null || hexStr.isBlank()) return fallbackColor;
        try {
            String hex = hexStr.trim().replace("#", "").replace("0x", "").replace("0X", "");
            long val = Long.parseLong(hex, 16);
            if (hex.length() <= 6) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (Exception e) {
            return fallbackColor;
        }
    }
}
