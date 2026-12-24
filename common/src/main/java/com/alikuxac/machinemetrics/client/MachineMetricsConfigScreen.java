package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class MachineMetricsConfigScreen extends Screen {

    private static final String ON_KEY = "machinemetrics.hud.value.on";
    private static final String OFF_KEY = "machinemetrics.hud.value.off";

    private final Screen parent;
    private Category selectedCategory = Category.DISPLAY;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    private enum Category {
        DISPLAY("display"), RESOURCES("resources"), MACHINES("machines");

        private final String key;

        Category(String name) {
            key = "machinemetrics.config.category." + name;
        }
    }

    public MachineMetricsConfigScreen(Screen parent) {
        super(Component.translatable("machinemetrics.screen.config"));
        this.parent = parent;
    }

    private List<ToggleSetting> settings() {
        List<ToggleSetting> settings = switch (selectedCategory) {
            case DISPLAY -> List.of(
                new ToggleSetting("machinemetrics.hud.detailed_title", ClientConfig.HUD_ENABLED),
                new ToggleSetting("machinemetrics.config.show_machine_title", ClientConfig.SHOW_MACHINE_TITLE),
                new ToggleSetting("machinemetrics.config.show_status_badge", ClientConfig.SHOW_STATUS_BADGE),
                new ToggleSetting("machinemetrics.config.compact_mode", ClientConfig.COMPACT_MODE),
                new ToggleSetting("machinemetrics.config.compact_numbers", ClientConfig.COMPACT_NUMBERS),
                new ToggleSetting("machinemetrics.config.smart_infohud_offset", ClientConfig.SMART_INFOHUD_OFFSET));
            case RESOURCES -> List.of(
                new ToggleSetting("machinemetrics.metrics.items", ClientConfig.SHOW_ITEMS_THROUGHPUT),
                new ToggleSetting("machinemetrics.metrics.fluids", ClientConfig.SHOW_FLUIDS_THROUGHPUT),
                new ToggleSetting("machinemetrics.metrics.chemicals", ClientConfig.SHOW_CHEMICALS_THROUGHPUT),
                new ToggleSetting("machinemetrics.metrics.energy", ClientConfig.SHOW_ENERGY_FE),
                new ToggleSetting("machinemetrics.hud.storage.capacity", ClientConfig.SHOW_STORAGE_CAPACITY),
                new ToggleSetting("machinemetrics.config.show_time_to_full", ClientConfig.SHOW_TIME_TO_FULL));
            case MACHINES -> List.of(
                new ToggleSetting("machinemetrics.metrics.speed", ClientConfig.SHOW_SPEED),
                new ToggleSetting("machinemetrics.metrics.network", ClientConfig.SHOW_NETWORK_STRESS),
                new ToggleSetting("machinemetrics.config.show_targeted_face_io", ClientConfig.SHOW_TARGETED_FACE_IO),
                new ToggleSetting("machinemetrics.metrics.redstone", ClientConfig.SHOW_REDSTONE),
                new ToggleSetting("machinemetrics.metrics.ae_power", ClientConfig.SHOW_AE2_POWER));
        };
        return settings.stream().filter(setting -> switch (setting.labelKey()) {
            case "machinemetrics.metrics.chemicals", "machinemetrics.metrics.speed", "machinemetrics.metrics.network" -> false;
            default -> true;
        }).toList();
    }

    @Override
    protected void init() {
        clearFocus();
        clearWidgets();
        int gap = 8;
        panelWidth = Math.min(440, width - 24);
        panelHeight = Math.min(280, height - 16);
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        int left = panelLeft + 12;
        int buttonWidth = panelWidth - 24;
        int tabWidth = (buttonWidth - gap * 2) / 3;
        for (Category category : Category.values()) {
            Button tab = addRenderableWidget(Button.builder(Component.translatable(category.key), button -> {
                selectedCategory = category;
                init();
                setInitialFocus();
            }).bounds(left + category.ordinal() * (tabWidth + gap), panelTop + 34, tabWidth, 20).build());
            tab.active = category != selectedCategory;
        }

        int footerY = panelTop + panelHeight - 30;
        int top = panelTop + 64;
        int rowSpacing = Math.min(26, Math.max(20, (footerY - top - 8) / 6));
        int buttonHeight = Math.min(20, rowSpacing - 2);
        List<ToggleSetting> settings = settings();
        for (int index = 0; index < settings.size(); index++) {
            ToggleSetting setting = settings.get(index);
            addRenderableWidget(Button.builder(setting.getMessage(), button -> {
                setting.value.set(!setting.value.get());
                button.setMessage(setting.getMessage());
            }).bounds(left, top + index * rowSpacing, buttonWidth, buttonHeight).build());
        }

        int doneWidth = 64;
        int layoutWidth = buttonWidth - doneWidth - gap;
        addRenderableWidget(Button.builder(Component.translatable("machinemetrics.config.open_position_editor"), button -> {
            if (minecraft != null) {
                minecraft.setScreen(new HudPositionScreen(this));
            }
        }).bounds(left, footerY, layoutWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(left + layoutWidth + gap, footerY, doneWidth, 20)
                .build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xE0181818);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, panelTop + 12, 0xFFFFFF);
        int tabWidth = (panelWidth - 40) / 3;
        int tabLeft = panelLeft + 12 + selectedCategory.ordinal() * (tabWidth + 8);
        graphics.fill(tabLeft, panelTop + 56, tabLeft + tabWidth, panelTop + 58, 0xFF00FFCC);
    }

    @Override
    public void onClose() {
        persistConfig();
        if (minecraft != null && parent != null) {
            minecraft.setScreen(parent);
        } else {
            super.onClose();
        }
    }

    @Override
    public void removed() {
        super.removed();
        persistConfig();
    }

    private static void persistConfig() {
        if (ClientConfig.SPEC != null) {
            try {
                ClientConfig.SPEC.save();
            } catch (Throwable ignored) {
            }
        }
    }

    private record ToggleSetting(String labelKey, Config.Value<Boolean> value) {
        private Component getMessage() {
            boolean enabled = value.get();
            Component state = Component.translatable(enabled ? ON_KEY : OFF_KEY);
            return Component.translatable(labelKey).append(": ").append(state);
        }
    }
}
