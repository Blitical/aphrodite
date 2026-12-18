package dev.blitical.aphrodite.layout;

import dev.blitical.aphrodite.reactive.Signal;
import org.jetbrains.annotations.NotNull;

/// Changes a placed element or pane **after it was placed**.
///
/// - Returned by [Canvas#set(int, int, dev.blitical.aphrodite.element.Element)] and
///   [Canvas#pane(Pane, Position, Area, int)].
/// - **Any thread.** Changes from other threads are queued onto the canvas's thread.
/// - Once the layer is gone (removed, or its canvas closed), changes are ignored.
public interface LayerHandle {

    /// Moves the layer so its top-left corner is at `x, y`.
    void moveTo(int x, int y);

    default void moveTo(@NotNull Position position) {
        moveTo(position.x(), position.y());
    }

    /// Moves the layer above or below others. Higher `z` is drawn on top.
    void z(int z);

    void visible(boolean visible);

    /// Shows the layer only while `visible` is `true`.
    ///
    /// ```java
    /// handle.visibleWhen(context.computed(() -> page.get() > 0));
    /// ```
    void visibleWhen(@NotNull Signal<Boolean> visible);

    /// Takes the layer off its canvas and **closes everything it created**. Removing twice is fine.
    void remove();
}
