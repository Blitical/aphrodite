package dev.blitical.aphrodite.layout.modifier;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.CellHandler;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Mask;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The canvas a masked pane draws on: every element **passes while it sits on a hidden cell**.
///
/// - Each layer remembers where it is in a signal, so moving it in or out of a hidden cell updates right away.
/// - `origin` is where this canvas sits in the mask's coordinates. Nested panes get their own origin.
/// - A hidden element's output isn't read, so **it isn't subscribed** while hidden.
/// - Targeted pane handlers skip hidden cells too, so nothing can be clicked through a hidden cell.
final class MaskedCanvas<C> extends ForwardingCanvas<C> {

    private final @NotNull Mask mask;
    private final @NotNull Signal<Position> origin;

    private MaskedCanvas(@NotNull Canvas<C> delegate, @NotNull Mask mask, @NotNull Signal<Position> origin) {
        super(delegate);
        this.mask = mask;
        this.origin = origin;
    }

    /// `pane` masked by `mask`, sitting at `offset` from `parentOrigin` in the mask's coordinates.
    static <C> @NotNull Pane<C> mask(@NotNull Pane<C> pane, @NotNull Mask mask, @NotNull Signal<Position> parentOrigin,
            @NotNull Signal<Position> offset) {
        return new MaskedPane<>(pane, mask, parentOrigin, offset);
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        MutableSignal<Position> at = delegate.signal(Position.of(x, y));
        C pass = delegate.pass();
        Element<C> masked = context -> {
            Signal<C> output = element.render(context);
            return context.computed(() -> isHiddenAbsolute(origin.get().plus(at.get())) ? pass : output.get());
        };
        return new TrackedHandle(delegate.set(x, y, masked, z), at);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        MutableSignal<Position> at = delegate.signal(position);
        return new TrackedHandle(delegate.pane(mask(pane, mask, origin, at), position, area, z), at);
    }

    /// Targeted handlers **ignore hidden cells**, like the elements there. Other events pass straight through.
    @Override
    public <E extends ViewerEvent> void on(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        if (TargetedEvent.class.isAssignableFrom(type)) {
            onVisibleCell(type.asSubclass(TargetedEvent.class), event -> handler.handle(type.cast(event)));
        } else {
            delegate.on(type, handler);
        }
    }

    @Override
    public <E extends TargetedEvent> void onCell(@NotNull Class<E> type, @NotNull CellHandler<? super E> handler) {
        delegate.onCell(type, (event, cell) -> isHidden(cell) ? Propagation.PASS : handler.handle(event, cell));
    }

    private <E extends TargetedEvent> void onVisibleCell(@NotNull Class<E> type,
            @NotNull EventHandler<? super E> handler) {
        delegate.onCell(type, (event, cell) -> isHidden(cell) ? Propagation.PASS : handler.handle(event));
    }

    private boolean isHidden(@NotNull Position cell) {
        return isHiddenAbsolute(origin.peek().plus(cell));
    }

    private boolean isHiddenAbsolute(@NotNull Position cell) {
        return mask.hides(cell.x(), cell.y());
    }

    private record MaskedPane<C>(@NotNull Pane<C> pane, @NotNull Mask mask, @NotNull Signal<Position> parentOrigin,
            @NotNull Signal<Position> offset) implements Pane<C> {

        /// The origin is computed in the placed pane's own scope, so **removing the pane also drops it**.
        @Override
        public void mount(@NotNull Canvas<C> canvas) {
            Signal<Position> origin = canvas.computed(() -> parentOrigin.get().plus(offset.get()));
            pane.mount(new MaskedCanvas<>(canvas, mask, origin));
        }

        @Override
        public @Nullable Area size() {
            return pane.size();
        }
    }

    /// Keeps the layer's position signal in step with the layer.
    private record TrackedHandle(@NotNull LayerHandle handle, @NotNull MutableSignal<Position> at)
            implements LayerHandle {

        @Override
        public void moveTo(int x, int y) {
            at.set(Position.of(x, y));
            handle.moveTo(x, y);
        }

        @Override
        public void z(int z) {
            handle.z(z);
        }

        @Override
        public void visible(boolean visible) {
            handle.visible(visible);
        }

        @Override
        public void visibleWhen(@NotNull Signal<Boolean> visible) {
            handle.visibleWhen(visible);
        }

        @Override
        public void remove() {
            handle.remove();
        }
    }
}
