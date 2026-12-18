package dev.blitical.aphrodite.core.inventory.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// The actions a screen registered for one menu callback, like picking a trade.
///
/// - An action registered **inside an effect is removed when that effect runs again**, so reruns never stack up
///   copies. Registered in the setup, it lasts as long as the screen.
/// - Viewer's thread only.
public final class MenuCallbacks<T> {

    private final @NotNull MenuContext context;
    private final @NotNull List<Consumer<? super T>> actions = new ArrayList<>();

    public MenuCallbacks(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    /// @throws IllegalStateException if called from another thread
    public void add(@NotNull Consumer<? super T> action) {
        Objects.requireNonNull(action, "action");
        context.ensureOwnerThread();
        // A fresh wrapper, so removal never takes another registration of the same action.
        Consumer<T> entry = action::accept;
        actions.add(entry);
        context.scope().onCleanup(() -> actions.remove(entry));
    }

    public void run(@NotNull T event) {
        for (Consumer<? super T> action : List.copyOf(actions)) {
            action.accept(event);
        }
    }
}
