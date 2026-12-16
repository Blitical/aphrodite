package dev.blitical.aphrodite.testkit.registry;

import dev.blitical.aphrodite.testkit.AphroditeTestKitPlugin;
import org.jetbrains.annotations.NotNull;

/// The packages scanned for scenarios, in menu order.
///
/// **Your own work comes first**, before the shared defaults.
public enum ScenarioSource {
    LOCAL("local"),
    DEFAULT("defaults");

    private final @NotNull String packageName;

    ScenarioSource(@NotNull String subpackage) {
        this.packageName = AphroditeTestKitPlugin.class.getPackageName() + '.' + subpackage;
    }

    public @NotNull String packageName() {
        return packageName;
    }
}
