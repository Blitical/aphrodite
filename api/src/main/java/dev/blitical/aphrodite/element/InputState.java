package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;

/// A value someone is editing that **must outlive the element editing it**, like a search query.
///
/// - Create it in a **parent** scope, for example the screen setup, then hand it to the elements that show or change
///   it.
/// - Pages close when you leave them, so state kept inside a page is lost. State kept here is not.
/// - It is a [MutableSignal], so read it, write it and pass it around like one.
///
/// ```java
/// InputState<String> query = InputState.create(ui, "");
/// ```
public final class InputState<T> implements MutableSignal<T> {

    private final @NotNull MutableSignal<T> value;
    private final @NotNull T initial;

    private InputState(@NotNull MutableSignal<T> value, @NotNull T initial) {
        this.value = value;
        this.initial = initial;
    }

    public static <T> @NotNull InputState<T> create(@NotNull Scope owner, @NotNull T initial) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(initial, "initial");
        return new InputState<>(owner.signal(initial), initial);
    }

    @Override
    public @NotNull T get() {
        return value.get();
    }

    @Override
    public @NotNull T peek() {
        return value.peek();
    }

    @Override
    public void set(@NotNull T next) {
        value.set(next);
    }

    @Override
    public void update(@NotNull UnaryOperator<T> updater) {
        value.update(updater);
    }

    @Override
    public @NotNull Signal<T> readOnly() {
        return value.readOnly();
    }

    public @NotNull T initial() {
        return initial;
    }

    /// Puts the value back to what it was created with.
    public void reset() {
        value.set(initial);
    }

    /// Whether the value differs from the initial one. **Tracked**, like [#get()].
    public boolean isChanged() {
        return !initial.equals(value.get());
    }
}
