package dev.blitical.aphrodite.core.layout;

import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.NotNull;

/// Where a child layer sits in a [GroupLayer], and the handle to change it.
///
/// Every real change bumps the group's layout version, which **rebuilds its coverage**. Setting what is already set
/// rebuilds nothing. Fields are owning-thread only;
/// changes from other threads are queued.
public final class Placement<C> implements LayerHandle {

    private static final @NotNull Signal<Boolean> SHOWN = Signal.constant(true);
    private static final @NotNull Signal<Boolean> HIDDEN = Signal.constant(false);

    final @NotNull GroupLayer<C> group;
    final @NotNull Layer<C> layer;
    private final @NotNull Scope layerScope;
    final int width;
    final int height;
    final int order;
    int x;
    int y;
    int z;
    @NotNull Signal<Boolean> visible = SHOWN;
    boolean removed;

    Placement(@NotNull GroupLayer<C> group, @NotNull Layer<C> layer, @NotNull Scope layerScope, int x, int y,
            int width, int height, int z, int order) {
        this.group = Objects.requireNonNull(group, "group");
        this.layer = Objects.requireNonNull(layer, "layer");
        this.layerScope = Objects.requireNonNull(layerScope, "layerScope");
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.z = z;
        this.order = order;
    }

    @Override
    public void moveTo(int x, int y) {
        change(() -> {
            boolean moved = this.x != x || this.y != y;
            this.x = x;
            this.y = y;
            return moved;
        });
    }

    @Override
    public void z(int z) {
        change(() -> {
            boolean changed = this.z != z;
            this.z = z;
            return changed;
        });
    }

    /// Whether the layer is shown right now. **Untracked.**
    public boolean isVisible() {
        return visible.peek();
    }

    @Override
    public void visible(boolean visible) {
        visibleWhen(visible ? SHOWN : HIDDEN);
    }

    @Override
    public void visibleWhen(@NotNull Signal<Boolean> visible) {
        Objects.requireNonNull(visible, "visible");
        change(() -> {
            boolean changed = this.visible != visible;
            this.visible = visible;
            return changed;
        });
    }

    /// Closes the layer's scope, which takes it off the group and closes everything it created.
    @Override
    public void remove() {
        layerScope.close();
    }

    /// Applies `change`, and rebuilds the group's coverage **only if it really changed something**.
    private void change(@NotNull BooleanSupplier change) {
        Domain domain = group.domain();
        Runnable apply = () -> {
            if (!removed && change.getAsBoolean()) {
                group.layoutChanged();
            }
        };
        if (domain.isOwnerThread()) {
            apply.run();
        } else {
            domain.execute(apply);
        }
    }
}
