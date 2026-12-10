package net.minecraftforge.fml;

import net.minecraftforge.fml.config.IConfigEvent;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.util.function.Supplier;

// JavaExec has no game module layer in which Forge can discover its bindings provider.
public final class Bindings {
    public static Supplier<IConfigEvent.ConfigConfig> getConfigConfiguration() {
        return () -> new IConfigEvent.ConfigConfig(ModConfigEvent.Loading::new,
                ModConfigEvent.Reloading::new, ModConfigEvent.Unloading::new);
    }
}
