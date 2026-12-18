package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.reveal.Reveal;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The canvas a revealing pane draws on: every element **stays covered until its wave shows**.
///
/// - Works like [MaskedCanvas], with a mask that shrinks over time. Nested panes get their own origin.
/// - Covered elements pass, so **they never hear targeted events**. The placeholder is a layer of its own on top,
///   without handlers.
/// - Guarded events are swallowed **at the pane's edge**, after every layer inside passed, so holes and covered cells
///   can't be clicked through. While blocking, drawn elements swallow them before their own handlers too.
final class RevealCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Progress<C> progress;
    private final @NotNull Signal<Position> origin;

    private RevealCanvas(@NotNull Canvas<C> delegate, @NotNull Progress<C> progress,
            @NotNull Signal<Position> origin) {
        super(delegate);
        this.progress = Objects.requireNonNull(progress, "progress");
        this.origin = Objects.requireNonNull(origin, "origin");
    }

    static <C> @NotNull Pane<C> reveal(@NotNull Pane<C> pane, @NotNull Reveal<C> reveal) {
        Objects.requireNonNull(pane, "pane");
        Objects.requireNonNull(reveal, "reveal");
        return new RevealPane<>(pane, reveal);
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        Objects.requireNonNull(element, "element");
        MutableSignal<Position> at = delegate.signal(Position.of(x, y));
        C pass = delegate.pass();
        Element<C> revealed = context -> {
            Class<?> guarded = progress.reveal().guarded();
            if (guarded != null && progress.reveal().blocksUntilDone()) {
                block(context, guarded);
            }
            Signal<C> output = element.render(context);
            // Only flips once, so the element's output isn't read again on every wave.
            Signal<Boolean> covered = context.computed(() -> progress.covers(origin.get().plus(at.get())));
            return context.computed(() -> covered.get() ? pass : output.get());
        };
        return new TrackedHandle(delegate.set(x, y, revealed, z), at);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        MutableSignal<Position> at = delegate.signal(position);
        return new TrackedHandle(delegate.pane(new NestedPane<>(pane, progress, origin, at), position, area, z), at);
    }

    /// Events aimed at a cell **ignore covered cells**, like the elements there.
    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        Objects.requireNonNull(handler, "handler");
        delegate.on(type, options, (event, delivery) -> delivery.cell().filter(this::isCovered).isPresent()
                ? Propagation.PASS
                : handler.handle(event, delivery));
    }

    private <E> void block(@NotNull RenderContext context, @NotNull Class<E> type) {
        context.on(type, event -> progress.isFinished() ? Propagation.PASS : Propagation.CONSUME);
    }

    private boolean isCovered(@NotNull Position cell) {
        return progress.coversNow(origin.peek().plus(cell));
    }

    /// The animation one placed pane shares with all its nested panes.
    private record Progress<C>(@NotNull Reveal<C> reveal, @NotNull Area area, int waves,
            @NotNull MutableSignal<Integer> shown) {

        private Progress {
            Objects.requireNonNull(reveal, "reveal");
            Objects.requireNonNull(area, "area");
            Objects.requireNonNull(shown, "shown");
        }

        boolean covers(@NotNull Position cell) {
            return isCovered(cell, shown.get());
        }

        boolean coversNow(@NotNull Position cell) {
            return isCovered(cell, shown.peek());
        }

        boolean isFinished() {
            return shown.peek() >= waves;
        }

        private boolean isCovered(@NotNull Position cell, int shownWaves) {
            return shownWaves < waves && reveal.order().wave(cell.x(), cell.y(), area) >= shownWaves;
        }
    }

    private record RevealPane<C>(@NotNull Pane<C> pane, @NotNull Reveal<C> reveal) implements Pane<C> {

        private RevealPane {
            Objects.requireNonNull(pane, "pane");
            Objects.requireNonNull(reveal, "reveal");
        }

        @Override
        public void mount(@NotNull Canvas<C> canvas) {
            Area area = canvas.area();
            int waves = countWaves(area);
            MutableSignal<Integer> shown = canvas.signal(0);
            if (waves > 0) {
                canvas.interval(reveal.ticksPerWave(), timer -> {
                    int next = shown.peek() + 1;
                    shown.set(next);
                    if (next >= waves) {
                        timer.close();
                    }
                });
            }
            Progress<C> progress = new Progress<>(reveal, area, waves, shown);
            Class<?> guarded = reveal.guarded();
            if (guarded != null) {
                guardEdge(canvas, guarded, progress);
            }
            pane.mount(new RevealCanvas<>(canvas, progress, Signal.constant(Position.ORIGIN)));
            C placeholder = reveal.placeholder();
            if (placeholder != null) {
                coverWith(canvas, placeholder, progress);
            }
        }

        /// Swallows guarded events on covered cells, or on every cell while blocking, once the layers inside passed.
        private static <C, E> void guardEdge(@NotNull Canvas<C> canvas, @NotNull Class<E> type,
                @NotNull Progress<C> progress) {
            canvas.onCell(type, (event, cell) -> {
                boolean swallowed = progress.reveal().blocksUntilDone()
                        ? !progress.isFinished()
                        : progress.coversNow(cell);
                return swallowed ? Propagation.CONSUME : Propagation.PASS;
            });
        }

        /// Draws `placeholder` over every covered cell, as a layer of its own that hears nothing.
        private static <C> void coverWith(@NotNull Canvas<C> canvas, @NotNull C placeholder,
                @NotNull Progress<C> progress) {
            C pass = canvas.pass();
            for (int y = 0; y < canvas.height(); y++) {
                for (int x = 0; x < canvas.width(); x++) {
                    Position cell = Position.of(x, y);
                    canvas.set(x, y, context -> {
                        Signal<Boolean> covered = context.computed(() -> progress.covers(cell));
                        return context.computed(() -> covered.get() ? placeholder : pass);
                    }, Integer.MAX_VALUE);
                }
            }
        }

        @Override
        public @Nullable Area size() {
            return pane.size();
        }

        private int countWaves(@NotNull Area area) {
            int last = -1;
            for (int y = 0; y < area.height(); y++) {
                for (int x = 0; x < area.width(); x++) {
                    int wave = reveal.order().wave(x, y, area);
                    if (wave < 0) {
                        throw new IllegalStateException("A reveal order returned the negative wave " + wave);
                    }
                    last = Math.max(last, wave);
                }
            }
            return last + 1;
        }
    }

    /// The origin is computed in the placed pane's own scope, so **removing the pane also drops it**.
    private record NestedPane<C>(@NotNull Pane<C> pane, @NotNull Progress<C> progress,
            @NotNull Signal<Position> parentOrigin, @NotNull Signal<Position> offset) implements Pane<C> {

        private NestedPane {
            Objects.requireNonNull(pane, "pane");
            Objects.requireNonNull(progress, "progress");
            Objects.requireNonNull(parentOrigin, "parentOrigin");
            Objects.requireNonNull(offset, "offset");
        }

        @Override
        public void mount(@NotNull Canvas<C> canvas) {
            Signal<Position> origin = canvas.computed(() -> parentOrigin.get().plus(offset.get()));
            pane.mount(new RevealCanvas<>(canvas, progress, origin));
        }

        @Override
        public @Nullable Area size() {
            return pane.size();
        }
    }
}
