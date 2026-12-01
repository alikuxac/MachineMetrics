package com.alikuxac.machinemetrics.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;

public final class ReflectTest {
    public static void main(String[] args) throws Throwable {
        Subject subject = new Subject();
        MethodHandle read = Reflect.findMethodHandle(Subject.class, "read");
        check(read != null, "the method lookup must resolve a private method");
        check(read == Reflect.findMethodHandle(Subject.class, "read"), "method handles must be cached");
        check(((Integer) Reflect.invokeSafe(read, subject)) == 7, "the method handle must invoke the resolved method");

        VarHandle value = Reflect.findFieldHandle(Subject.class, "value");
        check(value != null, "the field lookup must resolve a private field");
        check(value == Reflect.findFieldHandle(Subject.class, "value"), "field handles must be cached");
        check(((Integer) Reflect.readField(value, subject)) == 7, "the field handle must read the resolved field");
        value.set(subject, 11);
        check(((Integer) Reflect.readField(value, subject)) == 11, "the field handle must write the resolved field");

        VarHandle staticValue = Reflect.findFieldHandle(Subject.class, "staticValue");
        check(staticValue != null, "the field lookup must resolve a private static field");
        check("initial".equals(Reflect.readField(staticValue, null)), "static field handles must read without a receiver");
        staticValue.set("updated");
        check("updated".equals(Reflect.readField(staticValue, null)), "static field handles must write without a receiver");
        System.out.println("Reflect regression checks passed");
    }

    private static final class Subject {
        private static String staticValue = "initial";
        private int value = 7;

        private int read() {
            return value;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
