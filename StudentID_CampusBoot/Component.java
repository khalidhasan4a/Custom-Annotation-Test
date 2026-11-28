import java.lang.annotation.*;

// Marks a class that the container should create and manage.
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Component {
    String value() default "";
}
