package dev.blitical.aphrodite.core.reactive.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Carries mirror updates from **one source domain to one target domain**.
///
/// - Relays add changes to it during the source's flush.
/// - The whole batch is posted **once**, when that flush ends.
final class Channel {

    private final @NotNull ReactiveDomain source;
    private final @NotNull ReactiveDomain target;

    // Target thread only.
    private int connectedMirrors;

    // Source thread only.
    private @Nullable List<Delivery<?>> outbox;

    Channel(@NotNull ReactiveDomain source, @NotNull ReactiveDomain target) {
        this.source = Objects.requireNonNull(source, "source");
        this.target = Objects.requireNonNull(target, "target");
    }

    @NotNull ReactiveDomain source() {
        return source;
    }

    void retain() {
        connectedMirrors++;
    }

    boolean release() {
        return --connectedMirrors == 0;
    }

    <T> void enqueue(@NotNull MirrorNode<T> mirror, @Nullable T value, @Nullable RuntimeException failure,
                     int version) {
        List<Delivery<?>> batch = outbox;
        if (batch == null) {
            batch = new ArrayList<>();
            outbox = batch;
            source.queueOutgoing(this);
        }
        batch.add(new Delivery<>(mirror, value, failure, version));
    }

    void send() {
        List<Delivery<?>> batch = outbox;
        outbox = null;
        if (batch != null) {
            target.execute(() -> batch.forEach(Delivery::apply));
        }
    }

    private record Delivery<T>(@NotNull MirrorNode<T> mirror, @Nullable T value, @Nullable RuntimeException failure,
                               int version) {

        void apply() {
            mirror.accept(value, failure, version);
        }
    }
}
