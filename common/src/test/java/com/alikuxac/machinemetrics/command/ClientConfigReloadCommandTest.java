package com.alikuxac.machinemetrics.command;

import com.alikuxac.machinemetrics.platform.config.ConfigReload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.mockito.Mockito.*;

public final class ClientConfigReloadCommandTest {
    public static void main(String[] args) throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var source = mock(CommandSourceStack.class);
        when(source.permissions()).thenReturn(net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS);
        List<Component> successes = new ArrayList<>();
        List<Component> failures = new ArrayList<>();
        doAnswer(call -> {
            successes.add(call.<Supplier<Component>>getArgument(0).get());
            return null;
        }).when(source).sendSuccess(any(), eq(false));
        doAnswer(call -> {
            failures.add(call.getArgument(0));
            return null;
        }).when(source).sendFailure(any());
        AtomicInteger clientReloads = new AtomicInteger();
        AtomicBoolean broken = new AtomicBoolean();
        ConfigReload.setHandler(new ConfigReload.Handler() {
            @Override public void reloadClient() {
                if (broken.get()) throw new IllegalStateException("Invalid TOML");
                clientReloads.incrementAndGet();
            }
            @Override public void reloadServer() {
                throw new AssertionError("Client command must never reload server settings");
            }
        });
        try (var minecraft = mockStatic(Minecraft.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(mock(Minecraft.class));
            var dispatcher = new CommandDispatcher<CommandSourceStack>();
            MachineMetricsClientCommands.register(dispatcher);
            for (String root : List.of("mm", "machinemetrics")) {
                check(dispatcher.execute(root + " reload client", source) == 1,
                        "non-OP users must be able to reload their own client config");
            }
            check(clientReloads.get() == 2 && successes.size() == 2 && failures.isEmpty(),
                    "each alias must reload only the client config and report success");
            broken.set(true);
            check(dispatcher.execute("mm reload client", source) == 0,
                    "invalid config must report failure without crashing the command");
            check(clientReloads.get() == 2 && successes.size() == 2 && failures.size() == 1,
                    "failed reload must report an error instead of success");
            for (String command : List.of("mm reload", "mm reload server")) {
                try {
                    dispatcher.execute(command, source);
                    throw new AssertionError("Client dispatcher must leave server reload commands to the server");
                } catch (CommandSyntaxException expected) {
                }
            }
        } finally {
            ConfigReload.setHandler(null);
        }
        System.out.println("Client config reload command checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
