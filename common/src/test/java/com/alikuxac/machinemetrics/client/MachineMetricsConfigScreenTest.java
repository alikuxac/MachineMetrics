package com.alikuxac.machinemetrics.client;

import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import net.minecraft.SharedConstants;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.Mockito.*;

public final class MachineMetricsConfigScreenTest {
    public static void main(String[] args) throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        AtomicInteger saves = new AtomicInteger();
        var spec = mock(Config.Spec.class);
        doAnswer(call -> { saves.incrementAndGet(); return null; }).when(spec).save();
        Config.setFactory(() -> mock(Config.Builder.class, call -> {
            if (call.getMethod().getName().startsWith("define")) {
                return new Config.Value<Object>() {
                    private Object value = call.getArgument(1);
                    public Object get() { return value; }
                    public void set(Object value) { this.value = value; }
                };
            }
            if (call.getMethod().getName().equals("build")) return spec;
            return call.getMock();
        }));
        var minecraft = mock(Minecraft.class);
        com.alikuxac.machinemetrics.TestBootstrap.installClient(minecraft);
        when(minecraft.getLastInputType()).thenReturn(InputType.KEYBOARD_TAB);
        var screen = new MachineMetricsConfigScreen(mock(Screen.class));
        initialize(screen, minecraft, 640, 360);
        check(!button(screen, "machinemetrics.config.category.display").active,
                "Display must be the initially selected category");
        button(screen, "machinemetrics.config.compact_mode").onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
        check(ClientConfig.COMPACT_MODE.get(), "Display toggle must update the compact mode setting");
        Button resourcesTab = button(screen, "machinemetrics.config.category.resources");
        screen.setFocused(resourcesTab);
        resourcesTab.onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
        check(screen.getFocused() == null || screen.children().contains(screen.getFocused()),
                "switching categories must not leave keyboard focus on a removed control");
        button(screen, "machinemetrics.metrics.items").onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
        check(!ClientConfig.SHOW_ITEMS_THROUGHPUT.get(), "Resources toggle must update the items setting");
        button(screen, "machinemetrics.config.category.machines").onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
        check(buttons(screen).stream().noneMatch(b -> b.getMessage().getString().startsWith("machinemetrics.metrics.speed")),
                "unsupported Create controls must be hidden");
        check(ClientConfig.COMPACT_MODE.get() && !ClientConfig.SHOW_ITEMS_THROUGHPUT.get(),
                "switching tabs must preserve changes in other categories");
        check(saves.get() == 0, "tab navigation must not save or close the screen");

        for (int[] size : List.of(new int[]{320, 240}, new int[]{640, 360}, new int[]{854, 480})) {
            initialize(screen, minecraft, size[0], size[1]);
            check(!button(screen, "machinemetrics.config.category.machines").active,
                    "resizing must retain the selected category");
            for (String category : List.of("display", "resources", "machines")) {
                button(screen, "machinemetrics.config.category." + category).onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
                var controls = buttons(screen);
                check(controls.size() == (category.equals("machines") ? 8 : category.equals("resources") ? 10 : 11),
                        "show only the selected category's settings, three tabs and two footer controls");
                for (Button control : controls) {
                    check(control.getX() >= 0 && control.getRight() <= size[0]
                                    && control.getY() >= 0 && control.getBottom() <= size[1],
                            "all settings and navigation must fit the GUI viewport");
                    check(control.getWidth() <= 420, "wide displays must keep controls at a readable width");
                    for (Button other : controls) if (other != control) {
                        check(control.getRight() <= other.getX() || other.getRight() <= control.getX()
                                        || control.getBottom() <= other.getY() || other.getBottom() <= control.getY(),
                                "category, setting and footer buttons must never overlap");
                    }
                }
            }
        }
        screen.onClose();
        check(saves.get() == 1, "closing must persist changes from every category");
        System.out.println("Grouped config screen checks passed");
    }

    private static void initialize(Screen screen, Minecraft minecraft, int width, int height) throws Exception {
        var field = Screen.class.getDeclaredField("minecraft");
        field.setAccessible(true);
        field.set(screen, minecraft);
        screen.width = width;
        screen.height = height;
        var init = screen.getClass().getDeclaredMethod("init");
        init.setAccessible(true);
        init.invoke(screen);
    }

    private static List<Button> buttons(Screen screen) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }

    private static Button button(Screen screen, String key) {
        String label = Component.translatable(key).getString();
        return buttons(screen).stream().filter(button -> button.getMessage().getString().equals(label)
                        || button.getMessage().getString().startsWith(label + ": "))
                .findFirst().orElseThrow(() -> new AssertionError("Missing control: " + key));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
