package com.alikuxac.machinemetrics;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/** Standalone regression executables do not run inside the FML launcher. */
public final class TestBootstrap {
    private static MockedStatic<FMLEnvironment> environment;
    private static MockedStatic<FMLLoader> loaderAccess;

    public static void init() {
        if (environment != null) return;
        environment = Mockito.mockStatic(FMLEnvironment.class);
        environment.when(FMLEnvironment::getDist).thenReturn(Dist.CLIENT);
        environment.when(FMLEnvironment::isProduction).thenReturn(false);
        FMLLoader loader = Mockito.mock(FMLLoader.class);
        Mockito.when(loader.getLoadingModList()).thenReturn(Mockito.mock(LoadingModList.class));
        loaderAccess = Mockito.mockStatic(FMLLoader.class);
        loaderAccess.when(FMLLoader::getCurrent).thenReturn(loader);
    }

    public static void installClient(net.minecraft.client.Minecraft client) {
        try {
            var font = net.minecraft.client.Minecraft.class.getDeclaredField("font");
            font.setAccessible(true);
            font.set(client, Mockito.mock(net.minecraft.client.gui.Font.class));
            var instance = net.minecraft.client.Minecraft.class.getDeclaredField("instance");
            instance.setAccessible(true);
            instance.set(null, client);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    /** Minimal defaults for plain stackable fixture items, without loading world registries. */
    public static void bindStackableItems(Item... items) {
        var components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build();
        for (Item item : items) {
            item.builtInRegistryHolder().bindComponents(components);
        }
    }

    private TestBootstrap() {}
}
