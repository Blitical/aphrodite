package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A pane that shows **one of several panes**, chosen by a key signal. Good for tabs and on/off states.
///
/// - **Only the shown pane exists.** Switching closes the old pane and everything in it, then creates the new one.
/// - State that must survive a switch belongs in a parent scope.
/// - A key without a pane shows nothing, so the layers below show through.
///
/// ```java
/// MutableSignal<Tab> tab = ui.signal(Tab.GENERAL);
/// ui.pane(SwitchPane.match(tab, Map.of(
///         Tab.GENERAL, generalPane,
///         Tab.STATS, statsPane)), Position.of(0, 1), Area.of(9, 4));
/// ```
///
/// @param key chooses the pane
/// @param source creates the pane for a key, each time it is shown
public record SwitchPane<K, C>(@NotNull Signal<K> key, @NotNull Source<K, C> source) implements Pane<C> {

    public SwitchPane {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(source, "source");
    }

    public static <K, C> @NotNull SwitchPane<K, C> of(@NotNull Signal<K> key, @NotNull Source<K, C> source) {
        return new SwitchPane<>(key, source);
    }

    /// Shows the pane `panes` holds for the current key.
    public static <K, C> @NotNull SwitchPane<K, C> match(@NotNull Signal<K> key,
            @NotNull Map<K, ? extends Pane<C>> panes) {
        Map<K, ? extends Pane<C>> copied = Map.copyOf(panes);
        return new SwitchPane<>(key, (current, context) -> copied.get(current));
    }

    /// Shows `whenTrue` while `condition` is `true`, otherwise `whenFalse`.
    public static <C> @NotNull SwitchPane<Boolean, C> when(@NotNull Signal<Boolean> condition,
            @NotNull Pane<C> whenTrue, @NotNull Pane<C> whenFalse) {
        Objects.requireNonNull(whenTrue, "whenTrue");
        Objects.requireNonNull(whenFalse, "whenFalse");
        return new SwitchPane<>(condition, (shown, context) -> shown ? whenTrue : whenFalse);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        canvas.effect(() -> {
            K current = key.get();
            // Placed inside the effect, so the effect's next run removes this pane before creating the next one.
            canvas.pane(view -> {
                Pane<C> shown = source.pane(current, view);
                if (shown != null) {
                    shown.mount(view);
                }
            });
        });
    }

    /// Creates the pane for a key.
    @FunctionalInterface
    public interface Source<K, C> {

        /// The pane for `key`, created in the shown pane's own `context`, or `null` to show nothing.
        @Nullable Pane<C> pane(@NotNull K key, @NotNull RenderContext context);
    }
}
