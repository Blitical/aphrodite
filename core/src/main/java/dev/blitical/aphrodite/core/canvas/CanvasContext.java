package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.layout.GroupLayer;
import dev.blitical.aphrodite.core.layout.Layer;
import dev.blitical.aphrodite.core.layout.Placement;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.LayerHandle;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.Objects;
import java.util.function.BiFunction;
import org.jetbrains.annotations.NotNull;

/// A [Canvas] backed by a [GroupLayer]: the screen root, or a placed [Pane].
///
/// Each placed element or pane gets **its own child scope**. Closing it (with the canvas, with the effect run that
/// placed it, or through [LayerHandle#remove()]) also removes the layer.
public final class CanvasContext<C> extends MountContext implements Canvas<C> {

    private final @NotNull MountEnvironment<C> environment;
    private final @NotNull GroupLayer<C> group;

    private CanvasContext(@NotNull Scope scope, @NotNull MountEnvironment<C> environment,
            @NotNull HandlerChain handlers, @NotNull GroupLayer<C> group, @NotNull LayerActivity activity) {
        super(scope, environment, handlers, activity);
        this.environment = Objects.requireNonNull(environment, "environment");
        this.group = Objects.requireNonNull(group, "group");
    }

    public static <C> @NotNull CanvasContext<C> create(@NotNull Scope scope, @NotNull MountEnvironment<C> environment,
            int width, int height) {
        return create(scope, environment, width, height, LayerActivity.ROOT);
    }

    static <C> @NotNull CanvasContext<C> create(@NotNull Scope scope, @NotNull MountEnvironment<C> environment,
            int width, int height, @NotNull LayerActivity activity) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(environment, "environment");
        HandlerChain handlers = new HandlerChain();
        GroupLayer<C> group = new GroupLayer<>(scope, width, height, environment.transparency(), handlers);
        return new CanvasContext<>(scope, environment, handlers, group, activity);
    }

    public @NotNull GroupLayer<C> group() {
        return group;
    }

    @Override
    public int width() {
        return group.width();
    }

    @Override
    public int height() {
        return group.height();
    }

    @Override
    public @NotNull C pass() {
        return environment.transparency().pass();
    }

    @Override
    public @NotNull LayerHandle set(int x, int y, @NotNull Element<C> element, int z) {
        Objects.requireNonNull(element, "element");
        requireOwnerThread();
        if (x < 0 || y < 0 || x >= width() || y >= height()) {
            throw new IllegalArgumentException(
                    "Cell " + x + ", " + y + " is outside this " + width() + " by " + height() + " canvas");
        }
        return place(x, y, 1, 1, z, (layerScope, activity) -> Mounter.element(element, layerScope, environment,
                activity));
    }

    @Override
    public @NotNull LayerHandle pane(@NotNull Pane<C> pane, @NotNull Position position, @NotNull Area area, int z) {
        Objects.requireNonNull(pane, "pane");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(area, "area");
        requireOwnerThread();
        return place(position.x(), position.y(), area.width(), area.height(), z,
                (layerScope, activity) -> Mounter.pane(pane, layerScope, environment, area.width(), area.height(),
                        activity));
    }

    private @NotNull LayerHandle place(int x, int y, int width, int height, int z,
            @NotNull BiFunction<Scope, LayerActivity, Layer<C>> mount) {
        Scope layerScope = child();
        LayerActivity layerActivity = activity().child();
        try {
            Placement<C> placed = group.add(mount.apply(layerScope, layerActivity), layerScope, x, y, width, height, z);
            layerActivity.placed(placed);
            return placed;
        } catch (RuntimeException exception) {
            layerScope.close();
            throw exception;
        }
    }
}
