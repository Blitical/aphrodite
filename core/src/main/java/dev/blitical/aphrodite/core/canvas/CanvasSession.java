package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.event.Fallbacks;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.layout.GroupLayer;
import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One viewer's canvas, independent of how it is displayed: **compositing, routing and fallbacks**.
///
/// - Every cell has a composite computed over the root canvas. Its equality cut-off means a cell only notifies its
///   readers when the visible content really changed.
/// - [#dispatch(Dispatch, int)] delivers aimed events, like clicks. [#broadcast(Dispatch)] delivers the rest.
public final class CanvasSession<C> {

    private final @NotNull ReactiveDomain domain;
    private final @NotNull MountEnvironment<C> environment;
    private final @NotNull CanvasContext<C> canvas;
    private final @NotNull Fallbacks fallbacks = new Fallbacks();
    private final @NotNull List<Signal<C>> cells;

    public CanvasSession(@NotNull Scope scope, @NotNull Player viewer, @NotNull Transparency<C> transparency,
            @NotNull EventInterest interest, int width, int height) {
        Objects.requireNonNull(scope, "scope");
        this.domain = ReactiveDomain.of(scope.domain());
        this.environment = new MountEnvironment<>(viewer, transparency, new HandlerChain(), interest);
        this.canvas = CanvasContext.create(scope, environment, width, height);
        scope.onCleanup(fallbacks::releaseAll);
        this.cells = new ArrayList<>(width * height);

        GroupLayer<C> root = canvas.group();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int cellX = x;
                int cellY = y;
                cells.add(scope.computed(() -> root.read(cellX, cellY)));
            }
        }
    }

    public @NotNull CanvasContext<C> canvas() {
        return canvas;
    }

    public @NotNull Fallbacks fallbacks() {
        return fallbacks;
    }

    /// Sets the fallback of `type`, listening through its bridge like a handler would. Owning thread only.
    public <E> void fallback(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(fallback, "fallback");
        EventInterest.Lease lease = environment.interest().listen(type, ListenOptions.DEFAULT);
        fallbacks.set(type, lease, fallback);
    }

    public int size() {
        return cells.size();
    }

    /// The composited content of cell `index`, counting row by row.
    public @NotNull Signal<C> cell(int index) {
        return cells.get(index);
    }

    /// The element layer visible at cell `index`, or `null` if the cell shows nothing. **Untracked.**
    public @Nullable Object ownerAt(int index) {
        int width = canvas.width();
        return canvas.group().ownerAt(index % width, index / width);
    }

    /// Delivers an **aimed** event to the layers at `cell`, topmost first, ending at the canvas's own handlers. With no
    /// cell (`-1`), only the canvas's own handlers see it.
    ///
    /// - Runs the fallback if nobody consumed it, then **flushes** so its effects show right away.
    /// - Handlers run untracked: an effect that publishes an event doesn't subscribe to what its handlers read.
    /// - Owning thread only.
    ///
    /// @return whether a handler consumed the event
    public boolean dispatch(@NotNull Dispatch dispatch, int cell) {
        Objects.requireNonNull(dispatch, "dispatch");
        return deliver(dispatch, () -> {
            if (cell < 0 || cell >= cells.size()) {
                return canvas.handlers().dispatch(dispatch, null);
            }
            int width = canvas.width();
            return canvas.group().route(cell % width, cell / width, dispatch);
        });
    }

    /// Delivers an event aimed at **the whole screen** to its subscribers in order, until one consumes it. Otherwise
    /// works like [#dispatch(Dispatch, int)].
    ///
    /// @return whether a handler consumed the event
    public boolean broadcast(@NotNull Dispatch dispatch) {
        Objects.requireNonNull(dispatch, "dispatch");
        return deliver(dispatch, () -> environment.broadcast().dispatch(dispatch, null));
    }

    private boolean deliver(@NotNull Dispatch dispatch, @NotNull Supplier<Propagation> route) {
        Propagation result = Tracker.untracked(() -> {
            Propagation routed = route.get();
            if (routed == Propagation.PASS) {
                fallbacks.handle(dispatch);
            }
            return routed;
        });
        domain.flush();
        return result == Propagation.CONSUME;
    }
}
