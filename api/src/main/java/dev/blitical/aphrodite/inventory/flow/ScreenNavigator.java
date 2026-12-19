package dev.blitical.aphrodite.inventory.flow;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/// Moves between screens **without losing where the player came from**.
///
/// - [#push(InventoryScreen)] opens a screen on top, and **pauses** this one instead of closing it.
/// - [#back()] closes the top screen and brings the one below back, exactly as it was.
/// - If the player closes the top screen themselves, **every screen below closes too**, top first.
/// - Inside an event handler of the screen, like a click handler, it all happens on the next tick, like closing.
/// - Owning thread only.
///
/// ```java
/// ui.slot(13, Item.of(settingsIcon).with(Item.onClick(click -> ui.push(SETTINGS))));
/// ui.push(CONFIRM, Boolean.class, confirmed -> { if (confirmed) buy(); });
/// // In CONFIRM:
/// ui.slot(11, Item.of(yes).with(Item.onClick(click -> ui.finish(true))));
/// ```
public interface ScreenNavigator {

    /// Where elements find the navigator of the screen they are in, with [#of(Scope)].
    @NotNull ContextKey<ScreenNavigator> KEY = ContextKey.of("aphrodite:screen-navigator", ScreenNavigator.class);

    /// The most screens one player can have stacked.
    int MAX_DEPTH = 16;

    /// The navigator of the screen `scope` belongs to, like an element's render context.
    ///
    /// @throws java.util.NoSuchElementException if `scope` isn't part of an inventory screen
    static @NotNull ScreenNavigator of(@NotNull Scope scope) {
        return scope.use(KEY);
    }

    /// How many screens are below this one: 0 for a screen opened on its own.
    int depth();

    default boolean canGoBack() {
        return depth() > 0;
    }

    /// Opens `screen` on top, pausing this one.
    ///
    /// @throws IllegalStateException if [#MAX_DEPTH] screens are stacked already, or if called from another thread
    void push(@NotNull InventoryScreen screen);

    /// Like [#push(InventoryScreen)], and runs `onResult` on this screen when `screen` calls [#finish(Object)] with
    /// a `type`.
    ///
    /// A result of another type is reported as an error and dropped.
    ///
    /// @throws IllegalStateException if [#MAX_DEPTH] screens are stacked already, or if called from another thread
    <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type, @NotNull Consumer<? super R> onResult);

    /// Like [#push(InventoryScreen, Class, Consumer)], **tied to `owner`**, and tells you when the push fails.
    ///
    /// - **`owner` closed before the push got its turn?** Nothing opens.
    /// - **`owner` closed before the result came?** The result is dropped.
    /// - `onRefused` runs if `screen` couldn't be pushed: this screen was busy navigating, or another plugin refused
    ///   the window. It doesn't run once `owner` closed.
    ///
    /// @throws IllegalStateException if [#MAX_DEPTH] screens are stacked already, or if called from another thread
    <R> void push(@NotNull InventoryScreen screen, @NotNull Class<R> type, @NotNull Scope owner,
            @NotNull Consumer<? super R> onResult, @NotNull Runnable onRefused);

    /// Closes this screen and brings back the one below. Without one, it just closes.
    ///
    /// @throws IllegalStateException if called from another thread
    void back();

    /// Opens `screen` **in place of** this one: the screen below stays below, and gets `screen`'s result.
    ///
    /// @throws IllegalStateException if called from another thread
    void replace(@NotNull InventoryScreen screen);

    /// Closes every screen above the first one and brings that one back.
    ///
    /// @throws IllegalStateException if called from another thread
    void home();

    /// Hands `result` to the screen below, then goes [back](#back()).
    ///
    /// @throws IllegalStateException if called from another thread
    void finish(@NotNull Object result);
}
