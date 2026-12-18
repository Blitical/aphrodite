package dev.blitical.aphrodite.element;

import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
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
        Branches<O, T> branches = new Branches<>(context, loading, ready, failed);
        context.effect(() -> branches.select(resource.get()));
        return context.computed(() -> branches.shown.get().get());
    }

    /// The element shown for each state of the resource, **each in a branch of its own**.
    ///
    /// - Loading shows right away, even while the resource waits for a value from another domain.
    /// - A branch renders untracked, so a signal it reads while rendering never rebuilds it.
    /// - Switching closes the old branch after the new one shows.
    private static final class Branches<O, T> {

        private final @NotNull RenderContext context;
        private final @NotNull Element<O> loading;
        private final @NotNull Function<? super T, ? extends Element<O>> ready;
        private final @NotNull Function<? super Throwable, ? extends Element<O>> failed;
        private final @NotNull MutableSignal<Signal<O>> shown;
        private @NotNull Resource<T> state = Resource.loading();
        private @NotNull Scope branch;

        Branches(@NotNull RenderContext context, @NotNull Element<O> loading,
                @NotNull Function<? super T, ? extends Element<O>> ready,
                @NotNull Function<? super Throwable, ? extends Element<O>> failed) {
            this.context = Objects.requireNonNull(context, "context");
            this.loading = Objects.requireNonNull(loading, "loading");
            this.ready = Objects.requireNonNull(ready, "ready");
            this.failed = Objects.requireNonNull(failed, "failed");
            this.branch = context.child();
            this.shown = context.signal(render(loading, branch), (old, next) -> old == next);
        }

        void select(@NotNull Resource<T> next) {
            if (next.equals(state)) {
                return;
            }
            state = next;
            context.untracked(() -> {
                Scope previous = branch;
                branch = context.child();
                shown.set(render(elementFor(next), branch));
                previous.close();
            });
        }

        private @NotNull Element<O> elementFor(@NotNull Resource<T> next) {
            return switch (next) {
                case Resource.Loading<T> _ -> loading;
                case Resource.Ready<T>(T loaded) -> Objects.requireNonNull(ready.apply(loaded),
                        "The ready function returned null");
                case Resource.Failed<T>(Throwable error) -> Objects.requireNonNull(failed.apply(error),
                        "The failed function returned null");
            };
        }

        private @NotNull Signal<O> render(@NotNull Element<O> element, @NotNull Scope scope) {
            return Objects.requireNonNull(element.render(new BranchContext(context, scope)),
                    "An element rendered null");
        }
    }
}
