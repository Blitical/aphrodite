package dev.blitical.aphrodite.core.reactive.graph;

import java.util.Arrays;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A node that reads other nodes: a **computed** or an **effect**.
///
/// **Propagation** is push-pull with three colours:
///
/// - **Push:** a write marks direct observers [#DIRTY] and everything further down [#CHECK].
/// - **Pull:** nothing recomputes until a node is read. A `CHECK` node refreshes its computed sources in read order and
///   only re-runs if one of them actually changed.
/// - This gives **equality cut-off** (an equal result stops the update) and **glitch-freedom** (a node never runs
///   before all its sources are current).
///
/// **Dependency tracking** happens again on every run:
///
/// - While a run reads the same sources in the same order as last time, tracking is a pointer comparison and
///   **allocates nothing**.
/// - At the first difference, the remaining reads go into a scratch buffer, which is reconciled with the old sources
///   when the run ends.
public abstract class ObserverNode extends ReactiveNode {

    static final int CLEAN = 0;
    static final int CHECK = 1;
    static final int DIRTY = 2;

    private static final ReactiveNode @NotNull [] NO_SOURCES = new ReactiveNode[0];

    int state = DIRTY;
    boolean disposed;

    private ReactiveNode @NotNull [] sources = NO_SOURCES;
    private int sourceCount;
    private int matched;
    private ReactiveNode @Nullable [] added;
    private int @Nullable [] addedVersions;
    private int addedCount;

    ObserverNode(@NotNull ReactiveDomain domain) {
        super(domain);
    }

    abstract void run();

    /// Called when this node stops being clean.
    abstract void onStale();

    final void mark(int newState) {
        int oldState = state;
        if (oldState >= newState) {
            return;
        }

        state = newState;
        if (oldState == CLEAN) {
            onStale();
        }
    }

    final void updateIfNecessary() {
        if (state == CHECK) {
            try {
                for (int index = 0; index < sourceCount; index++) {
                    sources[index].refreshIfStale();
                    if (state == DIRTY) {
                        break;
                    }
                }
            } catch (RuntimeException cycle) {
                // A source closed a cycle; re-running reads it again, which surfaces the error through this node.
                state = DIRTY;
            }
        }

        if (state == DIRTY) {
            run();
        } else {
            state = CLEAN;
        }
    }

    final void track(@NotNull ReactiveNode source) {
        if (addedCount == 0 && matched < sourceCount && sources[matched] == source) {
            matched++;
            return;
        }
        trackChanged(source);
    }

    final @Nullable ObserverNode startTracking(@NotNull Tracker tracker) {
        matched = 0;
        addedCount = 0;
        return tracker.swap(this);
    }

    final void stopTracking(@NotNull Tracker tracker, @Nullable ObserverNode previous) {
        tracker.swap(previous);
        finishTracking();
    }

    final void unlinkSources() {
        for (int index = 0; index < sourceCount; index++) {
            ReactiveNode source = sources[index];
            sources[index] = null;
            source.removeObserver(this);
        }
        sourceCount = 0;
    }

    private void trackChanged(@NotNull ReactiveNode source) {
        if (contains(sources, 0, matched, source) || contains(added, 0, addedCount, source)) {
            return;
        }

        ReactiveNode[] buffer = added;
        int[] versions = addedVersions;
        if (buffer == null || versions == null) {
            buffer = new ReactiveNode[4];
            versions = new int[4];
        } else if (addedCount == buffer.length) {
            buffer = Arrays.copyOf(buffer, addedCount * 2);
            versions = Arrays.copyOf(versions, addedCount * 2);
        }
        added = buffer;
        addedVersions = versions;

        buffer[addedCount] = source;
        versions[addedCount] = source.version;
        addedCount++;
        source.provisionalReaders++;
    }

    private void finishTracking() {
        int keep = matched;
        int newCount = addedCount;
        matched = 0;
        addedCount = 0;
        if (disposed) {
            discardAdded(newCount);
            return;
        }

        ReactiveNode[] buffer = added;
        int[] versions = addedVersions;
        if (newCount == 0 || buffer == null || versions == null) {
            for (int index = keep; index < sourceCount; index++) {
                ReactiveNode source = sources[index];
                sources[index] = null;
                source.removeObserver(this);
            }
            sourceCount = Math.min(sourceCount, keep);
            return;
        }

        int pendingMark = reconcile(keep, buffer, versions, newCount);
        int total = keep + newCount;
        if (total > sources.length) {
            sources = Arrays.copyOf(sources, Math.max(total, sources.length * 2));
        }
        System.arraycopy(buffer, 0, sources, keep, newCount);
        Arrays.fill(sources, total, Math.max(total, sourceCount), null);
        sourceCount = total;
        clearAdded(newCount);

        if (pendingMark != CLEAN) {
            mark(pendingMark);
        }
    }

    /// Swaps old subscriptions for new ones at the end of a run.
    ///
    /// - Old sources that weren't read again are unsubscribed, and new ones are subscribed.
    /// - **A newly subscribed source that changed after it was read**, or that is itself stale, must mark this node: it
    ///   couldn't notify a node that wasn't subscribed yet.
    private int reconcile(int keep, ReactiveNode @NotNull [] buffer, int @NotNull [] versions, int newCount) {
        for (int index = keep; index < sourceCount; index++) {
            ReactiveNode old = sources[index];
            if (!contains(buffer, 0, newCount, old)) {
                old.removeObserver(this);
            }
        }

        int pendingMark = CLEAN;
        for (int index = 0; index < newCount; index++) {
            ReactiveNode source = buffer[index];
            source.provisionalReaders--;
            if (contains(sources, keep, sourceCount, source)) {
                continue;
            }

            source.addObserver(this);
            if (source.version != versions[index]) {
                pendingMark = DIRTY;
            } else if (source.isStale()) {
                pendingMark = Math.max(pendingMark, CHECK);
            }
        }
        return pendingMark;
    }

    /// Drops the sources a disposed run read but never subscribed to.
    ///
    /// This lets provisional nodes, like a freshly created mirror, release themselves.
    private void discardAdded(int count) {
        ReactiveNode[] buffer = added;
        if (buffer == null) {
            return;
        }
        for (int index = 0; index < count; index++) {
            ReactiveNode source = buffer[index];
            buffer[index] = null;
            source.provisionalReaders--;
            if (source.observerCount == 0 && source.provisionalReaders == 0) {
                source.onUnobserved();
            }
        }
    }

    private void clearAdded(int count) {
        ReactiveNode[] buffer = added;
        if (buffer != null) {
            Arrays.fill(buffer, 0, count, null);
        }
    }

    private static boolean contains(ReactiveNode @Nullable [] nodes, int from, int to, @NotNull ReactiveNode node) {
        if (nodes == null) {
            return false;
        }
        for (int index = from; index < to; index++) {
            if (nodes[index] == node) {
                return true;
            }
        }
        return false;
    }
}
