package dev.blitical.aphrodite;

import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.inventory.Screens;
import dev.blitical.aphrodite.reactive.Reactive;
import dev.blitical.aphrodite.reactive.Scope;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The **main entry point** of Aphrodite.
///
/// - Get it with [AphroditeProvider#get()].
/// - Everything else starts here, like the [Reactive] engine and [Events].
public interface Aphrodite {

    @NotNull String version();

    /// The plugin Aphrodite runs inside.
    ///
    /// - **Installed:** the Aphrodite plugin itself.
    /// - **Shaded:** your plugin, the one that started the runtime.
    @NotNull Plugin host();

    /// The reactive engine, where signals, effects and scopes come from.
    @NotNull Reactive reactive();

    /// A scope for **state every viewer shares**, like a server-wide auction list. See [Reactive#shared()].
    default @NotNull Scope shared() {
        return reactive().shared();
    }

    /// Where your own events enter Aphrodite screens.
    @NotNull Events events();

    @NotNull Screens screens();
}
