package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/// Elements that show **something else while a value loads**.
///
/// - The shown element is a **real element**: it can have its own state, timers and click handlers.
/// - Switching from loading to ready closes the loading element and everything it created.
/// - Inventory screens use [dev.blitical.aphrodite.inventory.Item#await(Signal, Element, Function, Function)].
public final class Await {

    private Await() {
    }

    /// Shows `loading` until `resource` is ready, then the element `ready` makes for the value, or the one `failed`
    /// makes for the error.
    ///
    /// When `resource` loads again, for example because its loader read a signal that changed, `loading` shows again.
    public static <O, T> @NotNull Element<O> of(@NotNull Signal<Resource<T>> resource, @NotNull Element<O> loading,
            @NotNull Function<? super T, ? extends Element<O>> ready,
            @NotNull Function<? super Throwable, ? extends Element<O>> failed) {
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(loading, "loading");
        Objects.requireNonNull(ready, "ready");
        Objects.requireNonNull(failed, "failed");
        return context -> show(context, resource, loading, ready, failed);
    }

    /// Like [#of(Signal, Element, Function, Function)], loading with `loader` **once per appearance** of the
    /// element, see [dev.blitical.aphrodite.reactive.Scope#resource(Supplier)].
    public static <O, T> @NotNull Element<O> load(@NotNull Supplier<CompletableFuture<T>> loader,
            @NotNull Element<O> loading, @NotNull Function<? super T, ? extends Element<O>> ready,
            @NotNull Function<? super Throwable, ? extends Element<O>> failed) {
        Objects.requireNonNull(loader, "loader");
        Objects.requireNonNull(loading, "loading");
        Objects.requireNonNull(ready, "ready");
        Objects.requireNonNull(failed, "failed");
        return context -> show(context, context.resource(loader), loading, ready, failed);
    }

    private static <O, T> @NotNull Signal<O> show(@NotNull RenderContext context,
            @NotNull Signal<Resource<T>> resource, @NotNull Element<O> loading,
            @NotNull Function<? super T, ? extends Element<O>> ready,
            @NotNull Function<? super Throwable, ? extends Element<O>> failed) {
        MutableSignal<Optional<Signal<O>>> shown = context.signal(Optional.empty(), (old, next) -> old == next);
        // Rendered inside the effect, so the next state closes the element shown before it.
        context.effect(() -> {
            Element<O> element = switch (resource.get()) {
                case Resource.Loading<T> _ -> loading;
                case Resource.Ready<T>(T loaded) -> Objects.requireNonNull(ready.apply(loaded),
                        "The ready function returned null");
                case Resource.Failed<T>(Throwable error) -> Objects.requireNonNull(failed.apply(error),
                        "The failed function returned null");
            };
            shown.set(Optional.of(Objects.requireNonNull(element.render(context), "An element rendered null")));
        });
        return context.computed(() -> shown.get().orElseThrow().get());
    }
}
