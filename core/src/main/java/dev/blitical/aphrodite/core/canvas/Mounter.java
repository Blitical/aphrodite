package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.HandlerChain;
import dev.blitical.aphrodite.core.layout.ElementLayer;
import dev.blitical.aphrodite.core.layout.Layer;
import dev.blitical.aphrodite.core.reactive.graph.Tracker;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// Turns element and pane descriptions into layers.
///
/// - Mounting is **always untracked**, so a mount inside an effect never subscribes that effect to what the element
///   reads while rendering.
/// - The given scope becomes the mounted thing's own scope. Closing it unmounts.
/// - **Every pane is mounted the same way:** it gets its own canvas and fills it through [Pane#mount], built-in or
///   not.
public final class Mounter {

    private Mounter() {
    }

    public static <C> @NotNull ElementLayer<C> element(@NotNull Element<C> element, @NotNull Scope scope,
            @NotNull MountEnvironment<C> environment, @NotNull LayerActivity activity) {
        Objects.requireNonNull(element, "element");
        return Tracker.untracked(() -> {
            HandlerChain handlers = new HandlerChain();
            Signal<C> output = element.render(new MountContext(scope, environment, handlers, activity));
            Objects.requireNonNull(output, "Element.render returned null");
            return new ElementLayer<>(output, handlers, environment.transparency());
        });
    }

    public static <C> @NotNull Layer<C> pane(@NotNull Pane<C> pane, @NotNull Scope scope,
            @NotNull MountEnvironment<C> environment, int width, int height, @NotNull LayerActivity activity) {
        Objects.requireNonNull(pane, "pane");
        return Tracker.untracked(() -> {
            CanvasContext<C> canvas = CanvasContext.create(scope, environment, width, height, activity);
            pane.mount(canvas);
            return canvas.group();
        });
    }
}
