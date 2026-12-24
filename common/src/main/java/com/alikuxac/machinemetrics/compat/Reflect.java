package com.alikuxac.machinemetrics.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class Reflect {

    private static final Map<Class<?>, Map<String, Optional<MethodHandle>>> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Map<String, Optional<VarHandle>>> FIELD_CACHE = new ConcurrentHashMap<>();

    private Reflect() {
    }

    public static MethodHandle findMethodHandle(Class<?> clazz, String... names) {
        return findMethodHandleTyped(clazz, new Class<?>[0], names);
    }

    public static MethodHandle findMethodHandleTyped(Class<?> clazz, Class<?>[] parameterTypes, String... names) {
        if (clazz == null || parameterTypes == null || names == null || names.length == 0) {
            return null;
        }
        String key = methodKey(parameterTypes, names);
        Optional<MethodHandle> handle = METHOD_CACHE.computeIfAbsent(clazz, c -> new ConcurrentHashMap<>())
                .computeIfAbsent(key, ignored -> Optional.ofNullable(resolveMethod(clazz, parameterTypes, names)));
        return handle.orElse(null);
    }

    public static MethodHandle findMethodMatching(Class<?> clazz, int parameterCount, int parameterIndex,
            Class<?> parameterType, String... names) {
        if (clazz == null || parameterType == null || names == null || names.length == 0
                || parameterIndex < 0 || parameterIndex >= parameterCount) {
            return null;
        }
        String key = "match:" + parameterCount + ':' + parameterIndex + ':' + parameterType.getName() + ':' + cacheKey(names);
        Optional<MethodHandle> handle = METHOD_CACHE.computeIfAbsent(clazz, c -> new ConcurrentHashMap<>())
                .computeIfAbsent(key, ignored -> Optional.ofNullable(
                        resolveMatchingMethod(clazz, parameterCount, parameterIndex, parameterType, names)));
        return handle.orElse(null);
    }

    public static VarHandle findFieldHandle(Class<?> clazz, String... names) {
        if (clazz == null || names == null || names.length == 0) {
            return null;
        }
        String key = cacheKey(names);
        Optional<VarHandle> handle = FIELD_CACHE.computeIfAbsent(clazz, c -> new ConcurrentHashMap<>())
                .computeIfAbsent(key, ignored -> Optional.ofNullable(resolveField(clazz, names)));
        return handle.orElse(null);
    }

    public static Float invokeFloat(MethodHandle method, Object target, Object... args) {
        Object result = invokeSafe(method, target, args);
        return result instanceof Number number ? number.floatValue() : null;
    }

    public static Long invokeLong(MethodHandle method, Object target, Object... args) {
        Object result = invokeSafe(method, target, args);
        return result instanceof Number number ? number.longValue() : null;
    }

    public static Integer invokeInt(MethodHandle method, Object target, Object... args) {
        Object result = invokeSafe(method, target, args);
        return result instanceof Number number ? number.intValue() : null;
    }

    public static Object invokeSafe(MethodHandle method, Object target, Object... args) {
        if (method == null || args == null) {
            return null;
        }
        int arity = method.type().parameterCount();
        List<Object> invocationArgs = new ArrayList<>(args.length + 1);
        if (target != null && arity == args.length + 1) {
            invocationArgs.add(target);
        } else if (arity != args.length) {
            return null;
        }
        for (Object arg : args) {
            invocationArgs.add(arg);
        }
        try {
            return method.invokeWithArguments(invocationArgs);
        } catch (Throwable failure) {
            CompatRegistry.reportAdapterFailure(failure);
            return null;
        }
    }

    public static Object getField(Object target, String... names) {
        if (target == null) {
            return null;
        }
        return readField(findFieldHandle(target.getClass(), names), target);
    }

    public static Object readField(VarHandle field, Object target) {
        if (field == null) {
            return null;
        }
        try {
            if (field.coordinateTypes().isEmpty()) {
                return field.get();
            }
            return target != null ? field.get(target) : null;
        } catch (Throwable failure) {
            CompatRegistry.reportAdapterFailure(failure);
            return null;
        }
    }

    public static Float getFloatField(Object target, String... names) {
        return getNumberField(target, Float.class, names);
    }

    public static Long getLongField(Object target, String... names) {
        return getNumberField(target, Long.class, names);
    }

    public static Integer getIntField(Object target, String... names) {
        return getNumberField(target, Integer.class, names);
    }

    public static boolean getBooleanField(Object target, boolean fallback, String... names) {
        Object value = getField(target, names);
        return value instanceof Boolean bool ? bool : fallback;
    }

    private static <N extends Number> N getNumberField(Object target, Class<N> type, String... names) {
        Object value = getField(target, names);
        if (!(value instanceof Number number)) {
            return null;
        }
        if (type == Float.class) {
            return type.cast(number.floatValue());
        }
        if (type == Long.class) {
            return type.cast(number.longValue());
        }
        if (type == Integer.class) {
            return type.cast(number.intValue());
        }
        return null;
    }

    private static MethodHandle resolveMethod(Class<?> clazz, Class<?>[] parameterTypes, String... names) {
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            for (String name : names) {
                try {
                    Method method = current.getDeclaredMethod(name, parameterTypes);
                    return MethodHandles.privateLookupIn(current, MethodHandles.lookup()).unreflect(method);
                } catch (Throwable ignored) {
                }
            }
        }
        for (String name : names) {
            try {
                Method method = clazz.getMethod(name, parameterTypes);
                return MethodHandles.privateLookupIn(method.getDeclaringClass(), MethodHandles.lookup()).unreflect(method);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static MethodHandle resolveMatchingMethod(Class<?> clazz, int parameterCount, int parameterIndex,
            Class<?> parameterType, String... names) {
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            for (String name : names) {
                for (Method method : current.getDeclaredMethods()) {
                    Class<?>[] parameters = method.getParameterTypes();
                    if (!method.getName().equals(name) || parameters.length != parameterCount
                            || parameters[parameterIndex] != parameterType) {
                        continue;
                    }
                    try {
                        return MethodHandles.privateLookupIn(current, MethodHandles.lookup()).unreflect(method);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return null;
    }

    private static VarHandle resolveField(Class<?> clazz, String... names) {
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            for (String name : names) {
                try {
                    Field field = current.getDeclaredField(name);
                    MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(current, MethodHandles.lookup());
                    if (Modifier.isStatic(field.getModifiers())) {
                        return lookup.findStaticVarHandle(current, name, field.getType());
                    }
                    return lookup.findVarHandle(current, name, field.getType());
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static String methodKey(Class<?>[] parameterTypes, String... names) {
        StringBuilder key = new StringBuilder("typed:");
        for (Class<?> parameterType : parameterTypes) {
            key.append(parameterType != null ? parameterType.getName() : "null").append('\u0001');
        }
        return key.append('\u0000').append(cacheKey(names)).toString();
    }

    private static String cacheKey(String... names) {
        return String.join("\u0000", names);
    }
}
