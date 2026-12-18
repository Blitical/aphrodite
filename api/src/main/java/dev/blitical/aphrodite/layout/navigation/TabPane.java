package dev.blitical.aphrodite.layout.navigation;

import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.pane.SwitchPane;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Shows **the pane of the selected tab**, picked by a [TabState].
///
/// - **By default switching closes the old tab**, like a [SwitchPane], so a tab starts fresh each time.
/// - **[#keepAlive()]** keeps every tab once it was shown: hidden tabs keep their state and their signals keep
///   running, so a tab looks the same when the player comes back.
///
/// ```java
/// TabState<Tab> tabs = TabState.of(ui, Tab.GENERAL);
/// ui.pane(TabPane.of(tabs, Map.of(Tab.GENERAL, generalPane, Tab.STATS, statsPane)).keepAlive(),
///         Position.of(0, 1), Area.of(9, 5));
/// ```
///
/// @param tabs which tab is selected
/// @param panes the pane of each tab, or `null` for tabs that show nothing
/// @param keepsAlive whether hidden tabs are kept
public record TabPane<K, C>(@NotNull TabState<K> tabs, @NotNull Function<? super K, ? extends @Nullable Pane<C>> panes,
        boolean keepsAlive) implements Pane<C> {

    public TabPane {
        Objects.requireNonNull(tabs, "tabs");
        Objects.requireNonNull(panes, "panes");
    }

    public static <K, C> @NotNull TabPane<K, C> of(@NotNull TabState<K> tabs,
            @NotNull Map<K, ? extends Pane<C>> panes) {
        Map<K, ? extends Pane<C>> copied = Map.copyOf(panes);
        return new TabPane<>(tabs, copied::get, false);
    }

    /// Tabs whose pane `panes` creates, the first time a tab shows with [#keepAlive()], or each time without.
    public static <K, C> @NotNull TabPane<K, C> from(@NotNull TabState<K> tabs,
            @NotNull Function<? super K, ? extends @Nullable Pane<C>> panes) {
        return new TabPane<>(tabs, panes, false);
    }

    /// These tabs, keeping each tab alive once it was shown.
    public @NotNull TabPane<K, C> keepAlive() {
        return new TabPane<>(tabs, panes, true);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        if (!keepsAlive) {
            SwitchPane.<K, C>of(tabs.selected(), (tab, context) -> panes.apply(tab)).mount(canvas);
            return;
        }

        Map<K, LayerHandle> shown = new HashMap<>();
        canvas.effect(() -> {
            K tab = tabs.selected().get();
            if (shown.containsKey(tab)) {
                return;
            }
            Pane<C> pane = panes.apply(tab);
            if (pane == null) {
                return;
            }
            canvas.untracked(() -> {
                LayerHandle layer = canvas.pane(pane);
                layer.visibleWhen(canvas.computed(() -> tabs.isSelected(tab)));
                shown.put(tab, layer);
            });
        });
    }
}
