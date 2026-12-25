package mt.gametest.client;

import java.lang.reflect.Field;

final class Internals {

    private Internals() {}

    static Object read(Class<?> type, Object owner, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(type.getSimpleName() + " has no field " + name, exception);
        }
    }
}
