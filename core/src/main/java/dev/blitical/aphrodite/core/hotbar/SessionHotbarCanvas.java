package dev.blitical.aphrodite.core.hotbar;

import dev.blitical.aphrodite.core.canvas.CanvasContext;
import dev.blitical.aphrodite.core.reactive.ForwardingScope;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.event.lifecycle.CloseReason;
import dev.blitical.aphrodite.hotbar.HotbarCanvas;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [HotbarCanvas] a hotbar screen's setup gets: its session's canvas, plus the hotbar's own controls.
final class SessionHotbarCanvas extends ForwardingScope implements HotbarCanvas {

    private final @NotNull HotbarSession session;
    private final @NotNull CanvasContext<ItemCell> canvas;

    SessionHotbarCanvas(@NotNull HotbarSession session, @NotNull CanvasContext<ItemCell> canvas) {
        super(canvas);
        this.session = Objects.requireNonNull(session, "session");
        this.canvas = Objects.requireNonNull(canvas, "canvas");
    }

    @Override
    public @NotNull LayerHandle slot(int slot, @NotNull Element<ItemCell> element, int z) {
        if (slot < 0 || slot >= SLOTS) {
            throw new IllegalArgumentException("Slot " + slot + " is outside the hotbar, which has " + SLOTS
                    + " slots");
        }
        return canvas.set(slot, 0, element, z);
    }

    @Override
    public @NotNull Signal<Integer> heldSlot() {
        return session.held().readOnly();
    }

    @Override
    public void close() {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("A hotbar can only be closed on the viewer's own thread");
        }
        session.close(CloseReason.SCREEN);
    }

    @Override
    public int width() {
        return canvas.width();
    }

    @Override
    public int height() {
        return canvas.height();
    }

    @Override
    public @NotNull ItemCell pass() {
        return canvas.pass();
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<ItemCell> element, int z) {
        return canvas.set(x, y, element, z);
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<ItemCell> pane, @NotNull Position position, @NotNull Area area,
            int z) {
        return canvas.pane(pane, position, area, z);
    }

    @Override
    public @NotNull Player viewer() {
        return canvas.viewer();
    }

    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        canvas.on(type, options, handler);
    }

    @Override
    public @NotNull RenderContext branch() {
        return canvas.branch();
    }
}
