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
/// Works like [MaskedCanvas], with a mask that shrinks over time. Nested panes get their own origin.
final class RevealCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Progress<C> progress;
    private final @NotNull Signal<Position> origin;

    private RevealCanvas(@NotNull Canvas<C> delegate, @NotNull Progress<C> progress,
            @NotNull Signal<Position> origin) {
        super(delegate);
        this.progress = progress;
        this.origin = origin;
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
        C placeholder = progress.reveal().placeholder();
        C covered = placeholder == null ? delegate.pass() : placeholder;
        Element<C> revealed = context -> {
            Class<?> guarded = progress.reveal().guarded();
            if (guarded != null) {
                guard(context, guarded, at);
            }
            Signal<C> output = element.render(context);
            return context.computed(() -> progress.covers(origin.get().plus(at.get())) ? covered : output.get());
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

    private <E> void guard(@NotNull RenderContext context, @NotNull Class<E> type,
            @NotNull Signal<Position> at) {
        context.on(type, event -> blocks(at.peek()) ? Propagation.CONSUME : Propagation.PASS);
    }

    private boolean blocks(@NotNull Position cell) {
        return progress.reveal().blocksUntilDone() ? !progress.isFinished() : isCovered(cell);
    }

    private boolean isCovered(@NotNull Position cell) {
        return progress.coversNow(origin.peek().plus(cell));
    }

    /// The animation one placed pane shares with all its nested panes.
    private record Progress<C>(@NotNull Reveal<C> reveal, @NotNull Area area, int waves,
            @NotNull MutableSignal<Integer> shown) {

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
            pane.mount(new RevealCanvas<>(canvas, progress, Signal.constant(Position.ORIGIN)));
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
