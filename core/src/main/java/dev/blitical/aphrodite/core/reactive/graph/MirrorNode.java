package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.core.reactive.owner.Owned;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The **local copy** of a node owned by another domain.
///
/// How it stays up to date:
///
/// - Observers subscribe to the mirror like to any local node.
/// - When the first subscription is committed, a **relay** effect is registered in the source domain.
/// - The relay re-reads the source after every change and ships the value, with the source's version, through the
///   [Channel].
/// - The mirror applies any newer version **without re-testing equality**: the source already accepted the change.
///
/// Before the first value arrives:
///
/// - The mirror is **pending**, and reading it throws [PendingValue].
/// - If the source domain retires or refuses the relay first, the mirror **fails for good** with an
///   [IllegalStateException] instead of waiting forever.
///
/// **Known limitation:** the first read of a newly mirrored source takes its latest published value, while a mirror of
/// another source from the same domain may still wait for an in-flight channel batch. For a moment the two can pair a
/// newer value with an older one. The next batch corrects it.
final class MirrorNode<T> extends ReactiveNode {

    private final @NotNull SharedSource<T> source;

    // Target domain state.
    private @Nullable T value;
    private @Nullable RuntimeException failure;
    private boolean versionKnown;
    private int appliedVersion;
    private @Nullable Channel channel;
    private boolean detached;

    // Source domain state, handed over through the source domain's executor.
    private boolean sent;
    private int sentVersion;
    private @Nullable Channel relayChannel;
    private @Nullable Relay relay;
    private boolean relayStopped;

    MirrorNode(@NotNull ReactiveDomain domain, @NotNull SharedSource<T> source) {
        super(domain);
        this.source = Objects.requireNonNull(source, "source");

        SharedSource.Published<T> snapshot = source.published();
        if (snapshot == null) {
            failure = PendingValue.INSTANCE;
        } else {
            value = snapshot.value();
            versionKnown = true;
            appliedVersion = snapshot.version();
            sent = true;
            sentVersion = snapshot.version();
        }
    }

    @NotNull T readBy(@NotNull ObserverNode observer) {
        observer.track(this);
        RuntimeException error = failure;
        if (error != null) {
            throw error;
        }
        T current = value;
        if (current == null) {
            throw PendingValue.INSTANCE;
        }
        return current;
    }

    void accept(@Nullable T next, @Nullable RuntimeException error, int sourceVersion) {
        if (detached || versionKnown && sourceVersion - appliedVersion <= 0) {
            return;
        }

        versionKnown = true;
        appliedVersion = sourceVersion;
        failure = error;
        if (error == null) {
            value = Objects.requireNonNull(next, "relayed value");
        }
        changed();
    }

    /// Cuts the mirror off from its source. **Target thread only.**
    void disconnect() {
        detached = true;
        Channel connected = channel;
        if (connected == null) {
            return;
        }
        channel = null;
        domain.releaseChannel(connected);
        connected.source().execute(this::stopRelay);
    }

    @Override
    void onObserved() {
        if (detached || channel != null) {
            return;
        }
        Channel connected = domain.channelFrom(source.sourceDomain());
        connected.retain();
        channel = connected;
        if (!connected.source().tryExecute(() -> startRelay(connected))) {
            sourceUnavailable();
        }
    }

    @Override
    void onUnobserved() {
        domain.forgetMirror(source, this);
        disconnect();
    }

    @Override
    protected void release() {
    }

    /// Ends a pending wait that can never be satisfied now. **Target thread only.**
    private void sourceUnavailable() {
        if (detached || failure != PendingValue.INSTANCE) {
            return;
        }
        failure = new IllegalStateException("The source domain retired before delivering a value");
        changed();
    }

    private void changed() {
        version++;
        for (int index = 0; index < observerCount; index++) {
            observers[index].mark(ObserverNode.DIRTY);
        }
    }

    private void startRelay(@NotNull Channel connected) {
        ReactiveDomain sourceDomain = connected.source();
        if (relayStopped) {
            return;
        }
        if (sourceDomain.isRetired()) {
            domain.execute(this::sourceUnavailable);
            return;
        }

        relayChannel = connected;
        Relay handle = new Relay(new EffectNode(sourceDomain, this::relay, null, null), sourceDomain);
        relay = handle;
        sourceDomain.adoptRelay(handle);
        handle.effect.startDeferred();
    }

    private void relay() {
        T current = null;
        RuntimeException error = null;
        try {
            current = source.get();
        } catch (RuntimeException exception) {
            error = exception;
        }

        int sourceVersion = source.version();
        Channel connected = relayChannel;
        if (connected == null || sent && sourceVersion == sentVersion) {
            return;
        }
        sent = true;
        sentVersion = sourceVersion;
        connected.enqueue(this, current, error, sourceVersion);
    }

    private void stopRelay() {
        relayStopped = true;
        Relay handle = relay;
        relay = null;
        if (handle != null) {
            handle.dispose();
        }
    }

    /// Registers the relay with its source domain.
    ///
    /// When the source retires, it disposes the relay **and wakes** a mirror still waiting for its first value.
    private final class Relay extends Owned {

        private final @NotNull EffectNode effect;
        private final @NotNull ReactiveDomain sourceDomain;

        private Relay(@NotNull EffectNode effect, @NotNull ReactiveDomain sourceDomain) {
            this.effect = effect;
            this.sourceDomain = sourceDomain;
        }

        @Override
        protected void release() {
            effect.dispose();
            if (sourceDomain.isRetired()) {
                domain.execute(MirrorNode.this::sourceUnavailable);
            }
        }
    }
}
