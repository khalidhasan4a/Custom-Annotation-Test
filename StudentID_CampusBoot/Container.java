import java.lang.reflect.Field;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class Container {
    // LinkedHashMap keeps beans in registration order.
    private final Map<String, Object> beans = new LinkedHashMap<>();

    public void scan(Class<?>... classes) {
        for (Class<?> clazz : classes) {
            Component component = clazz.getAnnotation(Component.class);
            if (component == null) {
                System.out.println("[Container] Skipped: " + clazz.getSimpleName() + " (no @Component)");
                continue;
            }
            String name = component.value().isEmpty()
                    ? lowerFirst(clazz.getSimpleName())
                    : component.value();
            try {
                Object bean = clazz.getDeclaredConstructor().newInstance();
                beans.put(name, bean);
                System.out.println("[Container] Registered: " + name + " (" + clazz.getSimpleName() + ")");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot create bean: " + clazz.getName(), e);
            }
        }
    }

    public void injectValues(Map<String, String> config) {
        for (Object bean : beans.values()) {
            Class<?> clazz = bean.getClass();
            for (Field field : clazz.getDeclaredFields()) {
                Value annotation = field.getAnnotation(Value.class);
                if (annotation == null) {
                    continue;
                }
                String key = annotation.value();
                String raw = config.get(key);
                if (raw == null) {
                    continue; // no config entry: leave the field unchanged
                }
                field.setAccessible(true); // allows writing to private fields
                try {
                    if (field.getType() == int.class) {
                        field.setInt(bean, Integer.parseInt(raw.trim()));
                    } else if (field.getType() == String.class) {
                        field.set(bean, raw);
                    } else {
                        throw new IllegalStateException("Unsupported @Value type: " + field.getType());
                    }
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("Cannot inject field: " + field.getName(), e);
                }
                System.out.println("[Container] Injected: " + key + " -> "
                        + clazz.getSimpleName() + "." + field.getName());
            }
        }
    }

    public Object getBean(String name) {
        return beans.get(name);
    }

    // Used by Router to search every bean.
    public Collection<Object> getBeans() {
        return beans.values();
    }

    private static String lowerFirst(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
