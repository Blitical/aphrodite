package dev.blitical.aphrodite.event;

import org.jetbrains.annotations.NotNull;

/// An [EventHandler] that also gets **how the event arrived**: its target, whether it came late, and the live slot it
/// reached.
///
/// ```java
/// context.on(BundleScroll.class, (scroll, delivery) -> {
///     offset.update(at -> at + scroll.steps());
///     delivery.slot().ifPresent(LiveSlot::refresh);
///     return Propagation.CONSUME;
/// });
/// ```
@FunctionalInterface
public interface DeliveryHandler<E> {

    @NotNull Propagation handle(@NotNull E event, @NotNull Delivery delivery);
}
