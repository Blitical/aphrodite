package dev.blitical.aphrodite.core.flow;

import dev.blitical.aphrodite.Screen;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Opens **any kind of screen on a stack**, so an inventory screen can push a dialog and the other way round.
///
/// Each kind of screen registers how it opens. Kinds that draw over something instead of showing on their own, like
/// hotbars, never register, so they can't be stacked.
public final class ScreenStarters {

    private final @NotNull Map<Class<?>, Starter<?>> starters = new ConcurrentHashMap<>();

    /// Opens screens of `type` with `starter` from now on.
    public <S extends Screen> void register(@NotNull Class<S> type, @NotNull Starter<? super S> starter) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(starter, "starter");
        starters.put(type, starter);
    }

    /// Builds `screen`'s session for `viewer`, runs its setup and shows it. **Viewer's thread only.**
    ///
    /// @param parent     the screen below it, or null
    /// @param resultSink takes what it finishes with, or null
    /// @param displaced  the screen it shows over, which pauses instead of ending, or null
    /// @param announce   whether `displaced` hears that it paused
    /// @return whether it shows
    /// @throws IllegalArgumentException if screens like `screen` can't be stacked
    public boolean start(@NotNull Screen screen, @NotNull Player viewer, @Nullable StackedScreen parent,
            @Nullable Consumer<Object> resultSink, @Nullable StackedScreen displaced, boolean announce) {
        return starterOf(screen).start(screen, viewer, parent, resultSink, displaced, announce);
    }

    /// Fails right away if screens like `screen` can't be stacked, before anything changes.
    ///
    /// @throws IllegalArgumentException if they can't
    public void requireStackable(@NotNull Screen screen) {
        starterOf(screen);
    }

    @SuppressWarnings("unchecked")
    private @NotNull Starter<Screen> starterOf(@NotNull Screen screen) {
        Objects.requireNonNull(screen, "screen");
        Starter<?> starter = starters.get(screen.getClass());
        if (starter == null) {
            throw new IllegalArgumentException(screen.getClass().getSimpleName() + "s can't be stacked");
        }
        // Registered under its own class, so it takes this screen.
        return (Starter<Screen>) starter;
    }

    /// How one kind of screen opens on a stack. See [#start].
    @FunctionalInterface
    public interface Starter<S extends Screen> {

        boolean start(@NotNull S screen, @NotNull Player viewer, @Nullable StackedScreen parent,
                @Nullable Consumer<Object> resultSink, @Nullable StackedScreen displaced, boolean announce);
    }
}
