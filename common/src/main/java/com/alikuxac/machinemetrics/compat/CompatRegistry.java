package com.alikuxac.machinemetrics.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class CompatRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(CompatRegistry.class);

    public static final String NAMESPACE_AE2 = "appeng";
    public static final String NAMESPACE_MEKANISM = "mekanism";
    public static final String NAMESPACE_MEKANISM_GENERATORS = "mekanismgenerators";
    public static final String NAMESPACE_ORITECH = "oritech";
    public static final String NAMESPACE_CREATE = "create";
    public static final String NAMESPACE_THERMAL = "thermal";
    public static final String NAMESPACE_GTCEU = "gtceu";
    public static final String NAMESPACE_GREGTECH = "gregtech";
    public static final String NAMESPACE_FUNCTIONAL_STORAGE = "functionalstorage";
    public static final String NAMESPACE_STORAGE_DRAWERS = "storagedrawers";
    public static final String NAMESPACE_SOPHISTICATED_STORAGE = "sophisticatedstorage";
    public static final String NAMESPACE_SOPHISTICATED_CORE = "sophisticatedcore";

    private static final String UNKNOWN = "";

    private static final Map<Block, String> NAMESPACE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Block, String> PATH_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> FAILED_ADAPTERS = new ConcurrentHashMap<>();
    private static final ThreadLocal<AdapterCall> ACTIVE_ADAPTER = new ThreadLocal<>();

    private CompatRegistry() {
    }

    public static String namespaceOf(Level level, BlockPos pos) {
        BlockState state = blockStateOf(level, pos);
        if (state == null) {
            return UNKNOWN;
        }
        return namespaceOf(state.getBlock());
    }

    public static String namespaceOf(Block block) {
        if (block == null) {
            return UNKNOWN;
        }
        return NAMESPACE_CACHE.computeIfAbsent(block, b -> {
            try {
                Identifier key = BuiltInRegistries.BLOCK.getKey(b);
                return key != null ? key.getNamespace() : UNKNOWN;
            } catch (Throwable ignored) {
                return UNKNOWN;
            }
        });
    }

    public static String pathOf(Level level, BlockPos pos) {
        BlockState state = blockStateOf(level, pos);
        if (state == null) {
            return UNKNOWN;
        }
        return pathOf(state.getBlock());
    }

    public static String pathOf(Block block) {
        if (block == null) {
            return UNKNOWN;
        }
        return PATH_CACHE.computeIfAbsent(block, b -> {
            try {
                Identifier key = BuiltInRegistries.BLOCK.getKey(b);
                return key != null ? key.getPath() : UNKNOWN;
            } catch (Throwable ignored) {
                return UNKNOWN;
            }
        });
    }

    public static String friendlyNameOf(Level level, BlockPos pos) {
        BlockState state = blockStateOf(level, pos);
        if (state == null) {
            return "unknown";
        }
        try {
            Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return key != null ? key.toString() : "unknown";
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    public static boolean isAe2Block(Level level, BlockPos pos) {
        return NAMESPACE_AE2.equals(namespaceOf(level, pos));
    }

    public static boolean isMekanismBlock(Level level, BlockPos pos) {
        return isMekanismNamespace(namespaceOf(level, pos));
    }

    public static boolean isMekanismNamespace(String namespace) {
        return NAMESPACE_MEKANISM.equals(namespace) || NAMESPACE_MEKANISM_GENERATORS.equals(namespace);
    }

    public static boolean isCreateBlock(Level level, BlockPos pos) {
        return NAMESPACE_CREATE.equals(namespaceOf(level, pos));
    }

    public static boolean isFluidTankBlock(Level level, BlockPos pos) {
        String path = pathOf(level, pos).toLowerCase(java.util.Locale.ROOT);
        return path.contains("tank")
                || path.contains("fluid")
                || path.contains("vat")
                || path.contains("drum")
                || path.contains("reservoir");
    }

    public static boolean isDrawerBlock(Level level, BlockPos pos) {
        String ns = namespaceOf(level, pos);
        boolean isDrawerNs = NAMESPACE_FUNCTIONAL_STORAGE.equals(ns) || NAMESPACE_STORAGE_DRAWERS.equals(ns);
        return isDrawerNs && !isFluidTankBlock(level, pos);
    }

    public static boolean isSophisticatedStorageBlock(Level level, BlockPos pos) {
        return NAMESPACE_SOPHISTICATED_STORAGE.equals(namespaceOf(level, pos));
    }

    public static boolean blockIsInNamespace(Level level, BlockPos pos, String namespace) {
        if (namespace == null) {
            return false;
        }
        return namespace.equals(namespaceOf(level, pos));
    }

    public static boolean blockPathContains(Level level, BlockPos pos, String fragment) {
        if (fragment == null || fragment.isEmpty()) {
            return false;
        }
        return pathOf(level, pos).toLowerCase(java.util.Locale.ROOT).contains(fragment.toLowerCase(java.util.Locale.ROOT));
    }

    public static <T> T runAdapter(String adapterId, Supplier<T> adapterCall, T fallback) {
        if (adapterId == null || adapterId.isEmpty() || adapterCall == null) {
            return fallback;
        }
        if (!isAdapterSupported(adapterId)) {
            return fallback;
        }
        if (FAILED_ADAPTERS.containsKey(adapterId)) {
            return fallback;
        }

        AdapterCall previous = ACTIVE_ADAPTER.get();
        AdapterCall current = new AdapterCall(previous);
        ACTIVE_ADAPTER.set(current);
        try {
            T result = adapterCall.get();
            if (current.failure != null) {
                disableAdapter(adapterId, current.failure);
                return fallback;
            }
            return result;
        } catch (Throwable failure) {
            disableAdapter(adapterId, failure);
            return fallback;
        } finally {
            if (previous == null) {
                ACTIVE_ADAPTER.remove();
            } else {
                ACTIVE_ADAPTER.set(previous);
            }
        }
    }

    /** Adapters whose upstream APIs have not been ported to this Minecraft line. */
    public static boolean isAdapterSupported(String adapterId) {
        return adapterId != null
                && !adapterId.startsWith("create.")
                && !adapterId.startsWith("mekanism.")
                && !adapterId.startsWith("thermal")
                && !adapterId.startsWith("gtceu")
                && !adapterId.startsWith("machine.recipe.");
    }

    static void reportAdapterFailure(Throwable failure) {
        for (AdapterCall current = ACTIVE_ADAPTER.get(); current != null; current = current.parent) {
            if (current.failure == null) {
                current.failure = failure;
            }
        }
    }

    private static void disableAdapter(String adapterId, Throwable failure) {
        if (FAILED_ADAPTERS.putIfAbsent(adapterId, Boolean.TRUE) == null) {
            LOGGER.warn("Disabling compatibility adapter '{}' for this session after a failure", adapterId, failure);
        }
    }

    private static final class AdapterCall {
        private final AdapterCall parent;
        private Throwable failure;

        private AdapterCall(AdapterCall parent) {
            this.parent = parent;
        }
    }

    public static boolean isModLoaded(String modId) {
        if (modId == null || modId.isEmpty()) {
            return false;
        }
        for (String className : new String[]{"net.neoforged.fml.ModList", "net.minecraftforge.fml.ModList"}) {
            try {
                Class<?> modListClass = Class.forName(className);
                Object modList = modListClass.getMethod("get").invoke(null);
                return (Boolean) modListClass.getMethod("isLoaded", String.class).invoke(modList, modId);
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static BlockState blockStateOf(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        try {
            if (!level.isLoaded(pos)) {
                return null;
            }
            return level.getBlockState(pos);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
