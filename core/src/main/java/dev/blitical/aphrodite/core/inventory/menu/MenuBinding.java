package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;

/// One piece of window state that a screen binds to a signal, like a furnace's cooking arrow.
///
/// - **Binding again replaces the previous signal**, so calling a control twice, or inside an effect, never leaves two
///   signals fighting over the same state.
/// - Until the first binding the window keeps its own state.
/// - The state is pushed again into every new window, for example after a title change.
/// - Viewer's thread only.
public final class MenuBinding<T> {

    private final @NotNull MutableSignal<Optional<Signal<? extends T>>> source;

    /// @param apply pushes the current value into the window
    public MenuBinding(@NotNull MenuContext context, @NotNull BiConsumer<? super InventoryView, ? super T> apply) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(apply, "apply");
        this.source = context.scope().signal(Optional.empty());
        context.scope().effect(() -> source.get().ifPresent(bound -> {
            T current = bound.get();
            context.view().get().ifPresent(view -> apply.accept(view, current));
        }));
    }

    public void bind(@NotNull Signal<? extends T> signal) {
        source.set(Optional.of(Objects.requireNonNull(signal, "signal")));
    }
}
