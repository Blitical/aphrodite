package dev.blitical.aphrodite.testkit;

import org.jetbrains.annotations.NotNull;

/// Something you can trigger in-game with `/testkit <id>`.
///
/// - Needs a **public no-argument constructor** and a [ScenarioInfo] annotation.
/// - Found automatically in the `defaults` and `local` packages.
/// - [#run(ScenarioContext)] is called on **the player's own thread**, so touching the player there is Folia-safe.
@FunctionalInterface
public interface Scenario {

    void run(@NotNull ScenarioContext context);
}
