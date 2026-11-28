# CampusBoot

A tiny Spring Boot-like framework built with custom annotations and Java Reflection. No external libraries.

## Features

| Annotation | Applies to | Purpose |
|---|---|---|
| `@Component` | Class | Marks a class to be created and managed by the container |
| `@Value` | Field | Injects a config value (`String` or `int`) |
| `@Range` | Field | Checks that an `int` field is between `min` and `max` |
| `@Route` | Method | Maps a URL path to a method |

## Project Files

| File | Description |
|---|---|
| `Component.java`, `Value.java`, `Range.java`, `Route.java` | Custom annotations |
| `Container.java` | Creates beans and injects config values |
| `Validator.java` | Validates `@Range` fields |
| `Router.java` | Invokes the method that matches a path, or returns 404 |
| `GradeController.java`, `ReportPrinter.java`, `Student.java` | Sample classes |
| `Main.java` | Entry point |
| `answers.txt` | Answers to the reflection questions |

## How to Run

Requires Java 11 or later.

```bash
javac *.java
java Main
```

## Output

```
[Container] Registered: gradeController (GradeController)
[Container] Skipped: ReportPrinter (no @Component)
[Container] Injected: app.name -> GradeController.appName
[Container] Injected: app.passMark -> GradeController.passMark
--- Validation ---
VIOLATION: score - Score must be between 0 and 100 (actual: 120)
OK
VIOLATION: semester - Value out of range (actual: 15)
--- Routing ---
[Router] /hello -> Welcome to CampusBoot
[Router] /status -> Pass mark is 40
[Router] /unknown -> 404 Not Found: /unknown
```

## Note

The starter code uses `@Route("/hello")`, but the specification names the element `path`. This project follows the specification, so `GradeController` uses `@Route(path = "/hello")`.

## Source Code

### Component.java

```java
import java.lang.annotation.*;

// Marks a class that the container should create and manage.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Component {
    String value() default "";
}
```

### Value.java

```java
import java.lang.annotation.*;

// Injects the config entry with this key into a field.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Value {
    String value();
}
```

### Range.java

```java
import java.lang.annotation.*;

// An int field must lie between min and max (both inclusive).
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Range {
    int min();
    int max();
    String message() default "Value out of range";
}
```

### Route.java

```java
import java.lang.annotation.*;

// Maps a URL path to a method.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Route {
    String path();
}
```

### Container.java

```java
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
```

### Validator.java

```java
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public class Validator {
    public static List<String> validate(Object obj) {
        List<String> errors = new ArrayList<>();
        for (Field field : obj.getClass().getDeclaredFields()) {
            Range range = field.getAnnotation(Range.class);
            if (range == null || field.getType() != int.class) {
                continue;
            }
            field.setAccessible(true);
            try {
                int actual = field.getInt(obj);
                if (actual < range.min() || actual > range.max()) {
                    errors.add(field.getName() + " - " + range.message() + " (actual: " + actual + ")");
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot read field: " + field.getName(), e);
            }
        }
        return errors;
    }
}
```

### Router.java

```java
import java.lang.reflect.Method;

public class Router {
    public static String dispatch(Container c, String path) {
        for (Object bean : c.getBeans()) {
            for (Method method : bean.getClass().getDeclaredMethods()) {
                Route route = method.getAnnotation(Route.class);
                if (route == null || !route.path().equals(path)) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    return (String) method.invoke(bean);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Cannot invoke route: " + path, e);
                }
            }
        }
        return "404 Not Found: " + path;
    }
}
```

### GradeController.java

```java
// GradeController.java
@Component("gradeController")
public class GradeController {
    @Value("app.name")     private String appName;
    @Value("app.passMark") private int passMark;

    @Route(path = "/hello")
    public String hello() { return "Welcome to " + appName; }

    @Route(path = "/status")
    public String status() { return "Pass mark is " + passMark; }
}
```

### ReportPrinter.java

```java
// ReportPrinter.java   (intentionally has NO annotation)
public class ReportPrinter { }
```

### Student.java

```java
// Student.java
public class Student {
    @Range(min = 0, max = 100, message = "Score must be between 0 and 100")
    private int score;

    @Range(min = 1, max = 12)
    private int semester;

    public Student(int score, int semester) { this.score = score; this.semester = semester; }
}
```

### Main.java

```java
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Main.java
public class Main {
    public static void main(String[] args) {
        Map<String,String> config = new HashMap<>();
        config.put("app.name", "CampusBoot");
        config.put("app.passMark", "40");

        Container container = new Container();
        container.scan(GradeController.class, ReportPrinter.class);
        container.injectValues(config);

        System.out.println("--- Validation ---");
        for (Student s : List.of(new Student(120, 5), new Student(85, 5), new Student(70, 15))) {
            List<String> errors = Validator.validate(s);
            if (errors.isEmpty()) System.out.println("OK");
            else errors.forEach(e -> System.out.println("VIOLATION: " + e));
        }

        System.out.println("--- Routing ---");
        for (String p : new String[]{"/hello", "/status", "/unknown"})
            System.out.println("[Router] " + p + " -> " + Router.dispatch(container, p));
    }
}
```

Output SS :
<img width="1139" height="580" alt="b2eda553-5242-48e8-b0fe-9585ed3c04d8" src="https://github.com/user-attachments/assets/aea8298b-430b-4c78-9f5d-8a3f4c428fa4" />
