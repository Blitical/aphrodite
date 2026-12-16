package dev.blitical.aphrodite.testkit;

import org.jetbrains.annotations.NotNull;

/**
 * Something a contributor can trigger in-game with {@code /testkit <id>}. Implementations need a public no-argument
 * constructor and {@link ScenarioInfo}, and are discovered from the {@code defaults} and {@code local} packages.
 * {@link #run} is called on the player's own thread, so it is Folia-safe to touch the player there.
 */
@FunctionalInterface
public interface Scenario {

    void run(@NotNull ScenarioContext context);
}
