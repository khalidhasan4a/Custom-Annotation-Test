import java.lang.annotation.*;

// An int field must lie between min and max (both inclusive).
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Range {
    int min();
    int max();
    String message() default "Value out of range";
}
