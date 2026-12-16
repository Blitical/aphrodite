package dev.blitical.aphrodite.testkit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.bukkit.Material;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ScenarioInfo {

    /**
     * Unique kebab-case id, used by {@code /testkit <id>}.
     */
    String id();

    String description() default "";

    Material icon() default Material.PAPER;
}
