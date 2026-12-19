package dev.blitical.aphrodite;

import dev.blitical.aphrodite.dialog.Dialogs;
import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.hotbar.Hotbars;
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

    /// Where screens drawn on the player's hotbar open.
    @NotNull Hotbars hotbars();

    /// Where dialog screens open.
    @NotNull Dialogs dialogs();

    /// Whether [PacketEvents](https://modrinth.com/plugin/packetevents) is installed, enabled and recent enough for
    /// the features that need it.
    boolean hasPacketEvents();

    /// Fails unless [#hasPacketEvents()]. Features that only work with PacketEvents call this first.
    ///
    /// - The failure is also **logged as severe**, with a stack trace, so a missing PacketEvents is easy to spot.
    /// - **Shaded:** add `packetevents` to your plugin's `softdepend`, so it is enabled before you use it.
    ///
    /// @throws IllegalStateException if PacketEvents is missing, disabled or too old
    void requirePacketEvents();
}
