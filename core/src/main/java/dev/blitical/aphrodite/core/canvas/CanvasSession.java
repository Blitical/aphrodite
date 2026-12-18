package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.Fallbacks;
import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.layout.GroupLayer;
import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One viewer's canvas, independent of how it is displayed: **compositing, routing and fallbacks**.
///
/// - Every cell has a composite computed over the root canvas. Its equality cut-off means a cell only notifies its
///   readers when the visible content really changed.
/// - [#dispatch(Object, int)] is the single entry for clicks, custom targeted events and broadcasts.
public final class CanvasSession<C> {

    private final @NotNull ReactiveDomain domain;
    private final @NotNull MountEnvironment<C> environment;
    private final @NotNull CanvasContext<C> canvas;
    private final @NotNull Fallbacks fallbacks = new Fallbacks();
    private final @NotNull List<Signal<C>> cells;

    public CanvasSession(@NotNull Scope scope, @NotNull Player viewer, @NotNull Transparency<C> transparency,
            int width, int height) {
        Objects.requireNonNull(scope, "scope");
        this.domain = ReactiveDomain.of(scope.domain());
        this.environment = new MountEnvironment<>(viewer, transparency, new HandlerChain());
        this.canvas = CanvasContext.create(scope, environment, width, height);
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

    /// Delivers `event`, runs the fallback if nobody consumed it, then **flushes** so its effects show right away.
    ///
    /// - **Targeted events** walk the layers at `cell`, topmost first, and end at the canvas's own handlers. With no
    ///   cell (`-1`), only the canvas's own handlers see them.
    /// - **Other events** go to the broadcast subscribers in order, **until one consumes it**.
    /// - Handlers run untracked: an effect that publishes an event doesn't subscribe to what its handlers read.
    /// - Owning thread only.
    ///
    /// @return whether a handler consumed the event
    public boolean dispatch(@NotNull Object event, int cell) {
        Objects.requireNonNull(event, "event");
        // Untracked, so an effect that publishes an event never subscribes to what its handlers read.
        Propagation result = Tracker.untracked(() -> deliver(event, cell));
        domain.flush();
        return result == Propagation.CONSUME;
    }

    private @NotNull Propagation deliver(@NotNull Object event, int cell) {
        Propagation result;
        if (event instanceof TargetedEvent) {
            int width = canvas.width();
            result = cell >= 0 && cell < cells.size()
                    ? canvas.group().route(cell % width, cell / width, event)
                    : canvas.handlers().dispatch(event);
        } else {
            result = environment.broadcast().dispatch(event);
        }

        if (result == Propagation.PASS) {
            fallbacks.handle(event);
        }
        return result;
    }
}
