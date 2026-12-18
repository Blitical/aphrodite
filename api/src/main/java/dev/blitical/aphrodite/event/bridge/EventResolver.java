package dev.blitical.aphrodite.event.bridge;

import dev.blitical.aphrodite.event.Target;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Works out **whose screen an event is for**, and where in it.
///
/// - Register one with [dev.blitical.aphrodite.event.Events#resolve(Class, EventResolver)].
/// - The **most specific** registered type wins. Yours win over the built-in ones, which cover
///   [dev.blitical.aphrodite.event.ViewerEvent]s, [dev.blitical.aphrodite.event.TargetedEvent]s, and Bukkit's player,
///   inventory and entity events.
/// - It runs on the thread the event fired on, so **only read the event**.
///
/// ```java
/// events.resolve(BundleSelect.class, (select, sink) -> sink.target(select.viewer(), Target.slot(select.slot())));
/// ```
@FunctionalInterface
public interface EventResolver<E> {

    void resolve(@NotNull E event, @NotNull Sink sink);

    /// Sends `viewer`'s screen events of `E` as a whole, ignoring events whose entity isn't a player.
    static <E> @NotNull EventResolver<E> screen(@NotNull Function<? super E, ? extends @Nullable Entity> viewer) {
        Objects.requireNonNull(viewer, "viewer");
        return (event, sink) -> {
            if (viewer.apply(event) instanceof Player player) {
                sink.screen(player);
            }
        };
    }

    /// Aims events of `E` at a raw slot of `viewer`'s open view. Negative slots go to the whole screen.
    static <E> @NotNull EventResolver<E> slot(@NotNull Function<? super E, ? extends @Nullable Entity> viewer,
            @NotNull ToIntFunction<? super E> rawSlot) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(rawSlot, "rawSlot");
        return (event, sink) -> {
            if (viewer.apply(event) instanceof Player player) {
                int slot = rawSlot.applyAsInt(event);
                if (slot < 0) {
                    sink.screen(player);
                } else {
                    sink.target(player, Target.slot(slot));
                }
            }
        };
    }

    /// Where an event goes. An event may go to several screens.
    interface Sink {

        /// To every listener in `viewer`'s screen.
        void screen(@NotNull Player viewer);

        /// To the element at `target` in `viewer`'s screen, exactly like a click.
        void target(@NotNull Player viewer, @NotNull Target target);
    }
}
