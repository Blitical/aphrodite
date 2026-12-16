package dev.blitical.aphrodite.reactive;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// The state of a value that **loads in the background**, from [Scope#resource(java.util.function.Supplier)].
///
/// Switch on it to show the right thing:
///
/// ```java
/// switch (profile.get()) {
///     case Resource.Loading<Profile> loading -> showSpinner();
///     case Resource.Ready<Profile>(Profile loaded) -> showProfile(loaded);
///     case Resource.Failed<Profile>(Throwable error) -> showError(error);
/// }
/// ```
public sealed interface Resource<T> permits Resource.Loading, Resource.Ready, Resource.Failed {

    static <T> @NotNull Resource<T> loading() {
        return new Loading<>();
    }

    /// Still loading.
    record Loading<T>() implements Resource<T> {
    }

    /// Loaded successfully.
    record Ready<T>(@NotNull T value) implements Resource<T> {

        public Ready {
            Objects.requireNonNull(value, "value");
        }
    }

    /// Loading failed. `error` says why.
    record Failed<T>(@NotNull Throwable error) implements Resource<T> {

        public Failed {
            Objects.requireNonNull(error, "error");
        }
    }
}
