package dev.blitical.aphrodite.testkit.registry;

import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class ScenarioDiscovery {

    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private final @NotNull Path pluginJar;
    private final @NotNull ClassLoader classLoader;
    private final @NotNull Logger logger;

    public ScenarioDiscovery(@NotNull Path pluginJar, @NotNull ClassLoader classLoader, @NotNull Logger logger) {
        this.pluginJar = Objects.requireNonNull(pluginJar, "pluginJar");
        this.classLoader = Objects.requireNonNull(classLoader, "classLoader");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public @NotNull List<RegisteredScenario> discover() {
        try (JarFile jar = new JarFile(pluginJar.toFile())) {
            List<String> classNames = jar.stream()
                .map(JarEntry::getName)
                .filter(name -> name.endsWith(".class") && !name.endsWith("package-info.class"))
                .map(name -> name.substring(0, name.length() - ".class".length()).replace('/', '.'))
                .toList();

            List<RegisteredScenario> scenarios = new ArrayList<>();
            for (ScenarioSource source : ScenarioSource.values()) {
                String packagePrefix = source.packageName() + '.';
                for (String className : classNames) {
                    if (!className.startsWith(packagePrefix)) {
                        continue;
                    }

                    RegisteredScenario scenario = load(className, source);
                    if (scenario != null) {
                        scenarios.add(scenario);
                    }
                }
            }
            return scenarios;
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not scan " + pluginJar + " for scenarios", exception);
        }
    }

    private @Nullable RegisteredScenario load(@NotNull String className, @NotNull ScenarioSource source) {
        try {
            Class<?> type = Class.forName(className, false, classLoader);
            if (!Scenario.class.isAssignableFrom(type) || type.isInterface()
                || Modifier.isAbstract(type.getModifiers())) {
                return null;
            }

            ScenarioInfo info = type.getAnnotation(ScenarioInfo.class);
            if (info == null) {
                logger.warning(className + " implements Scenario but has no @ScenarioInfo; skipping it");
                return null;
            }
            if (!ID_PATTERN.matcher(info.id()).matches()) {
                logger.warning(className + " has invalid scenario id '" + info.id() + "'; use kebab-case");
                return null;
            }

            Scenario scenario = type.asSubclass(Scenario.class).getDeclaredConstructor().newInstance();
            return new RegisteredScenario(info.id(), info.description(), info.icon(), source, scenario);
        } catch (ReflectiveOperationException | LinkageError exception) {
            logger.log(Level.WARNING, "Could not load scenario " + className, exception);
            return null;
        }
    }
}
