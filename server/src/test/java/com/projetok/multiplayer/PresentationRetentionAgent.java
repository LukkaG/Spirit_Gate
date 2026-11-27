package com.projetok.multiplayer;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Array;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;

/** Agente exclusivo da sonda: mede objetos da JVM real, sem estimativas de layout. */
public final class PresentationRetentionAgent {
    private static Instrumentation instrumentation;
    private PresentationRetentionAgent() { }

    /** Recebe a instrumentação antes do main; nunca é carregado pelo servidor distribuído. */
    public static void premain(String arguments, Instrumentation value) { instrumentation = value; }

    /** Percorre referências de instância; cada objeto aparece uma vez mesmo com ciclos/aliases. */
    static IdentityHashMap<Object, Long> reachable(Object... roots) throws ReflectiveOperationException {
        if (instrumentation == null) throw new IllegalStateException("Sonda exige -javaagent");
        var measured = new IdentityHashMap<Object, Long>();
        var pending = new ArrayDeque<Object>();
        for (Object root : roots) if (root != null) pending.add(root);
        while (!pending.isEmpty()) {
            Object object = pending.removeLast();
            if (measured.containsKey(object)) continue;
            measured.put(object, instrumentation.getObjectSize(object));
            if (measured.size() > 1_000_000) throw new IllegalStateException("Grafo excedeu limite da sonda");
            Class<?> type = object.getClass();
            if (type.isArray()) {
                if (!type.getComponentType().isPrimitive())
                    for (int i = 0; i < Array.getLength(object); i++) {
                        Object value = Array.get(object, i); if (value != null) pending.add(value);
                    }
            } else {
                for (Class<?> current = type; current != null; current = current.getSuperclass())
                    for (var field : current.getDeclaredFields()) {
                        if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                        if (!field.trySetAccessible()) throw new IllegalAccessException("Campo inacessível: " + field);
                        Object value = field.get(object); if (value != null) pending.add(value);
                    }
            }
        }
        return measured;
    }
}
