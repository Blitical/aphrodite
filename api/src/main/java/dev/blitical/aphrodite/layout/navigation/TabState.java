package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// **Which tab is selected**, shared by a [dev.blitical.aphrodite.layout.navigation.TabPane] and its tab buttons.
///
/// Create it in the screen setup, so it survives switching tabs. Owning thread only.
///
/// ```java
/// TabState<Tab> tabs = TabState.of(ui, Tab.GENERAL);
/// ui.pane(TabPane.of(tabs, Map.of(Tab.GENERAL, generalPane, Tab.STATS, statsPane)).keepAlive(), ...);
/// ui.slot(0, NavButtons.tab(tabs, Tab.GENERAL, generalIcon));
/// ```
public final class TabState<K> {

    private final @NotNull MutableSignal<K> selected;

    private TabState(@NotNull Scope scope, @NotNull K initial) {
        Objects.requireNonNull(scope, "scope");
        this.selected = scope.signal(Objects.requireNonNull(initial, "initial"));
    }

    public static <K> @NotNull TabState<K> of(@NotNull Scope scope, @NotNull K initial) {
        return new TabState<>(scope, initial);
    }

    public @NotNull Signal<K> selected() {
        return selected.readOnly();
    }

    public void select(@NotNull K tab) {
        selected.set(Objects.requireNonNull(tab, "tab"));
    }

    /// Whether `tab` is the selected one. **Reactive**: read inside a computed or effect, it is tracked.
    public boolean isSelected(@NotNull K tab) {
        return selected.get().equals(Objects.requireNonNull(tab, "tab"));
    }
}
