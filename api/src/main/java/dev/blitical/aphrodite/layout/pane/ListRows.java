package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/// A mounted [ListPane]: rows matched to list items **by key**, built only on the public [Canvas] API.
///
/// On every list change:
///
/// - A key seen before **keeps its row**, with the same element and scope. Its item signal is updated and its layer
///   moved if its cell changed.
/// - Rows whose key disappeared have their scope closed, which removes their layer.
/// - Rows are created untracked, so they **survive the effect running again**.
final class ListRows<T, C> {

    private final @NotNull ListPane<T, C> pane;
    private final @NotNull Canvas<C> canvas;
    private @NotNull HashMap<Object, Row<T>> rows = new HashMap<>();
    private @NotNull HashMap<Object, Row<T>> spare = new HashMap<>();

    ListRows(@NotNull ListPane<T, C> pane, @NotNull Canvas<C> canvas) {
        this.pane = Objects.requireNonNull(pane, "pane");
        this.canvas = Objects.requireNonNull(canvas, "canvas");
    }

    void start() {
        canvas.effect(this::reconcile);
    }

    private void reconcile() {
        List<T> items = pane.items().get();
        canvas.untracked(() -> apply(items));
    }

    private void apply(@NotNull List<T> items) {
        HashMap<Object, Row<T>> next = spare;
        if (!next.isEmpty()) {
            // Mounting a row threw during the previous pass; give its half-moved rows back.
            rows.putAll(next);
            next.clear();
        }

        int capacity = pane.flow().capacity(canvas.area());
        List<T> shown = new ArrayList<>(Math.min(items.size(), capacity));
        List<Object> keys = new ArrayList<>(Math.min(items.size(), capacity));
        Set<Object> seen = new HashSet<>();
        for (int index = 0; index < items.size() && shown.size() < capacity; index++) {
            T item = items.get(index);
            Object key = Objects.requireNonNull(pane.key().apply(item), "A list pane key function returned null");
            if (!seen.add(key)) {
                canvas.domain().report(new IllegalArgumentException("Duplicate list pane key " + key + " was skipped"));
                continue;
            }
            shown.add(item);
            keys.add(key);
        }

        List<Position> cells = pane.flow().layout(canvas.area(), shown.size());
        for (int index = 0; index < shown.size(); index++) {
            Object key = keys.get(index);
            Row<T> row = rows.remove(key);
            if (row == null) {
                row = mountRow(shown.get(index), cells.get(index));
            } else {
                row.update(shown.get(index), cells.get(index));
            }
            next.put(key, row);
        }

        List<Row<T>> removed = List.copyOf(rows.values());
        rows.clear();
        spare = rows;
        rows = next;
        closeAll(removed);
    }

    /// Closes every row even if some cleanups throw, then rethrows the first failure. The maps are already settled,
    /// so a closed row can never be reused.
    private static void closeAll(@NotNull List<? extends Row<?>> removed) {
        RuntimeException failure = null;
        for (Row<?> row : removed) {
            try {
                row.scope.close();
            } catch (RuntimeException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private @NotNull Row<T> mountRow(@NotNull T item, @NotNull Position cell) {
        Scope rowScope = canvas.child();
        try {
            MutableSignal<T> itemSignal = rowScope.signal(item);
            Element<C> element = Objects.requireNonNull(pane.render().apply(itemSignal.readOnly()),
                    "A list pane render function returned null");
            LayerHandle handle = canvas.set(cell.x(), cell.y(), element);
            rowScope.onCleanup(handle::remove);
            return new Row<>(rowScope, itemSignal, handle, cell);
        } catch (RuntimeException exception) {
            // The row never reaches the maps, so nothing else would ever close what it subscribed before failing.
            rowScope.close();
            throw exception;
        }
    }

    private static final class Row<T> {

        private final @NotNull Scope scope;
        private final @NotNull MutableSignal<T> item;
        private final @NotNull LayerHandle handle;
        private @NotNull Position cell;

        private Row(@NotNull Scope scope, @NotNull MutableSignal<T> item, @NotNull LayerHandle handle,
                @NotNull Position cell) {
            this.scope = Objects.requireNonNull(scope, "scope");
            this.item = Objects.requireNonNull(item, "item");
            this.handle = Objects.requireNonNull(handle, "handle");
            this.cell = cell;
        }

        private void update(@NotNull T latest, @NotNull Position latestCell) {
            item.set(latest);
            if (!latestCell.equals(cell)) {
                cell = latestCell;
                handle.moveTo(latestCell);
            }
        }
    }
}
