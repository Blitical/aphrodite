package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A node whose value **other domains can read** through a [MirrorNode].
interface SharedSource<T> extends Signal<T> {

    @NotNull ReactiveDomain sourceDomain();

    /// The last value published to other threads, with its version, or `null` if there isn't one yet.
    @Nullable Published<T> published();

    /// The current version. **Owning thread only.**
    int version();

    record Published<T>(@NotNull T value, int version) {

        public Published {
            Objects.requireNonNull(value, "value");
        }
    }
}
