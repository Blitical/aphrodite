package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.canvas.CanvasContext;
import dev.blitical.aphrodite.core.event.Fallbacks;
import dev.blitical.aphrodite.core.reactive.ForwardingScope;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.CellHandler;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [InventoryCanvas] handed to a screen's setup: the session's root canvas, plus slots and fallbacks.
final class SessionCanvas extends ForwardingScope implements InventoryCanvas {

    private final @NotNull InventorySession session;
    private final @NotNull CanvasContext<ItemCell> canvas;
    private final @NotNull Fallbacks fallbacks;

    SessionCanvas(@NotNull InventorySession session, @NotNull CanvasContext<ItemCell> canvas,
            @NotNull Fallbacks fallbacks) {
        super(canvas);
        this.session = Objects.requireNonNull(session, "session");
        this.canvas = canvas;
        this.fallbacks = Objects.requireNonNull(fallbacks, "fallbacks");
    }

    @Override
    public @NotNull MenuKind<?> kind() {
        return session.kind();
    }

    @Override
    @SuppressWarnings("unchecked") // The session's controls were created for its own kind, which is `kind`.
    public <M extends MenuControls> @NotNull M controls(@NotNull MenuKind<M> kind) {
        Objects.requireNonNull(kind, "kind");
        MenuControls controls = session.controls();
        if (kind != session.kind() || controls == null) {
            throw new IllegalArgumentException("This screen is a " + session.kind().name() + ", not a "
                    + kind.name());
        }
        return (M) controls;
    }

    @Override
    public @NotNull LayerHandle slot(int index, @NotNull Element<ItemCell> element) {
        return slot(index, element, 0);
    }

    @Override
    public @NotNull LayerHandle slot(int index, @NotNull Element<ItemCell> element, int z) {
        MenuKind<?> kind = kind();
        if (index < 0 || index >= kind.size()) {
            throw new IllegalArgumentException("Slot " + index + " is outside this " + kind.name() + ", which has "
                    + kind.size() + " slots");
        }
        return canvas.set(index % kind.columns(), index / kind.columns(), element, z);
    }

    @Override
    public <E extends ViewerEvent> void onUnhandled(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(fallback, "fallback");
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("Fallbacks can only be set on the viewer's own thread");
        }
        fallbacks.set(type, fallback);
    }

    @Override
    public void title(@NotNull Signal<Component> title) {
        Objects.requireNonNull(title, "title");
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("The title can only be set on the viewer's own thread");
        }
        session.title(title);
    }

    @Override
    public void close() {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("A screen can only be closed on the viewer's own thread");
        }
        session.close();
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
    public <E extends TargetedEvent> void onCell(@NotNull Class<E> type, @NotNull CellHandler<? super E> handler) {
        canvas.onCell(type, handler);
    }

    @Override
    public @NotNull Player viewer() {
        return canvas.viewer();
    }

    @Override
    public <E extends ViewerEvent> void on(@NotNull Class<E> type, @NotNull EventHandler<? super E> handler) {
        canvas.on(type, handler);
    }
}
