package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.Screen;
import dev.blitical.aphrodite.core.canvas.MountContext;
import dev.blitical.aphrodite.core.reactive.ForwardingScope;
import dev.blitical.aphrodite.dialog.BodyCell;
import dev.blitical.aphrodite.dialog.ButtonCell;
import dev.blitical.aphrodite.dialog.DialogCanvas;
import dev.blitical.aphrodite.dialog.DialogInput;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.DeliveryHandler;
import dev.blitical.aphrodite.event.ListenOptions;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The [DialogCanvas] handed to a dialog's setup: the session's root context, plus its parts and navigation.
final class SessionDialogCanvas extends ForwardingScope implements DialogCanvas {

    private final @NotNull DialogSession session;
    private final @NotNull MountContext root;

    SessionDialogCanvas(@NotNull DialogSession session, @NotNull MountContext root) {
        super(root);
        this.session = Objects.requireNonNull(session, "session");
        this.root = Objects.requireNonNull(root, "root");
    }

    @Override
    public void body(@NotNull Element<BodyCell> element) {
        Objects.requireNonNull(element, "element");
        ensureOwnerThread("Body parts");
        session.addBody(element);
    }

    @Override
    public void input(@NotNull DialogInput<?> input) {
        Objects.requireNonNull(input, "input");
        ensureOwnerThread("Fields");
        session.addInput(input);
    }

    @Override
    public void action(@NotNull Element<ButtonCell> button) {
        Objects.requireNonNull(button, "button");
        ensureOwnerThread("Buttons");
        session.addAction(button);
    }

    @Override
    public void exit(@NotNull Element<ButtonCell> button) {
        Objects.requireNonNull(button, "button");
        ensureOwnerThread("The exit button");
        session.exit(button);
    }

    @Override
    public void columns(int columns) {
        ensureOwnerThread("Columns");
        session.columns(columns);
    }

    @Override
    public <E> void onUnhandled(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback) {
        ensureOwnerThread("Fallbacks");
        session.fallback(type, fallback);
    }

    @Override
    public void title(@NotNull Signal<Component> title) {
        Objects.requireNonNull(title, "title");
        ensureOwnerThread("The title");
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
    public void close() {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException("A dialog can only be closed on the viewer's own thread");
        }
        session.close();
    }

    @Override
    public int depth() {
        return session.depth();
    }

    @Override
    public void push(@NotNull Screen screen) {
        session.navigator().push(screen);
    }

    @Override
    public <R> void push(@NotNull Screen screen, @NotNull Class<R> type, @NotNull Consumer<? super R> onResult) {
        session.navigator().push(screen, type, onResult);
    }

    @Override
    public <R> void push(@NotNull Screen screen, @NotNull Class<R> type, @NotNull Scope owner,
            @NotNull Consumer<? super R> onResult, @NotNull Runnable onRefused) {
        session.navigator().push(screen, type, owner, onResult, onRefused);
    }

    @Override
    public void back() {
        session.navigator().back();
    }

    @Override
    public void replace(@NotNull Screen screen) {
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
    public @NotNull Player viewer() {
        return root.viewer();
    }

    @Override
    public <E> void on(@NotNull Class<E> type, @NotNull ListenOptions options,
            @NotNull DeliveryHandler<? super E> handler) {
        root.on(type, options, handler);
    }

    @Override
    public @NotNull RenderContext branch() {
        return root.branch();
    }

    private void ensureOwnerThread(@NotNull String what) {
        if (!domain().isOwnerThread()) {
            throw new IllegalStateException(what + " can only be set on the viewer's own thread");
        }
    }
}
