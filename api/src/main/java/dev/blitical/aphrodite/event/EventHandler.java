package dev.blitical.aphrodite.event;

import org.jetbrains.annotations.NotNull;

/// Reacts to an event and **says whether it should keep travelling**.
///
/// - Register one with [dev.blitical.aphrodite.element.RenderContext#on(Class, EventHandler)].
/// - **Always return a [Propagation].** Nothing is consumed unless you return [Propagation#CONSUME].
/// - Runs on the viewer's own thread.
///
/// ```java
/// context.on(InventoryClick.class, click -> {
///     clicks.update(count -> count + 1);
///     return Propagation.CONSUME;
/// });
/// ```
@FunctionalInterface
public interface EventHandler<E> {

    @NotNull Propagation handle(@NotNull E event);
}
