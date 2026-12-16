package dev.blitical.aphrodite;

import dev.blitical.aphrodite.reactive.Reactive;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The **main entry point** of Aphrodite.
///
/// - Get it with [AphroditeProvider#get()].
/// - Everything else starts here, like the [Reactive] engine.
public interface Aphrodite {

    @NotNull String version();

    /// The plugin Aphrodite runs inside.
    ///
    /// - **Installed:** the Aphrodite plugin itself.
    /// - **Shaded:** your plugin, the one that started the runtime.
    @NotNull Plugin host();

    /// The reactive engine, where signals, effects and scopes come from.
    @NotNull Reactive reactive();
}
