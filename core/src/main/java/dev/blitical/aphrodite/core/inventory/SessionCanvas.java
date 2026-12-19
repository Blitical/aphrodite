package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.canvas.CanvasContext;
import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.reactive.ForwardingScope;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Scope;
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
    private final @NotNull CanvasSession<ItemCell> screen;

    SessionCanvas(@NotNull InventorySession session, @NotNull CanvasSession<ItemCell> screen) {
        super(screen.canvas());
        this.session = Objects.requireNonNull(session, "session");
        this.screen = Objects.requireNonNull(screen, "screen");
        this.canvas = screen.canvas();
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
    public <E> void onUnhandled(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(fallback, "fallback");
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("Fallbacks can only be set on the viewer's own thread");
        }
        screen.fallback(type, fallback);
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
    public void closable(@NotNull Signal<Boolean> closable) {
        Objects.requireNonNull(closable, "closable");
        ensureOwnerThread("Closability");
        session.closable(closable);
    }

    @Override
    public void closeWhen(@NotNull Signal<Boolean> condition) {
        Objects.requireNonNull(condition, "condition");
        ensureOwnerThread("Closing conditions");
        session.closeWhen(condition);
    }

    @Override
    public int depth() {
        return session.depth();
    }

    @Override
    public void push(@NotNull InventoryScreen screen) {
        session.navigator().push(screen);
    }

    @Override
    public <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type,
            @NotNull Consumer<? super R> onResult) {
        session.navigator().push(screen, type, onResult);
    }

    @Override
    public <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type, @NotNull Scope owner,
            @NotNull Consumer<? super R> onResult, @NotNull Runnable onRefused) {
        session.navigator().push(screen, type, owner, onResult, onRefused);
    }

    @Override
    public @NotNull RenderContext branch() {
        return canvas.branch();
    }

    @Override
    public void back() {
        session.navigator().back();
    }

    @Override
    public void replace(@NotNull InventoryScreen screen) {
        session.navigator().replace(screen);
    }

    @Override
    public void home() {
        session.navigator().home();
    }

    @Override
    public void finish(@NotNull Object result) {
        session.navigator().finish(result);
    }

    @Override
    public void close() {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("A screen can only be closed on the viewer's own thread");
        }
        session.close();
    }

    private void ensureOwnerThread(@NotNull String what) {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException(what + " can only be set on the viewer's own thread");
        }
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
    public @NotNull Canvas<ItemCell> lowerInventory() {
        return session.lowerInventory().canvas();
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
}
