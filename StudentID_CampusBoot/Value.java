import java.lang.annotation.*;

// Injects the config entry with this key into a field.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Value {
    String value();
}
