package dev.blitical.aphrodite.core.reactive.graph;

import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.core.reactive.owner.OwnedList;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A domain's reactive state: the pending effect queue, cross-domain mirrors, channels, relays and root scopes.
///
/// - **Everything here is owning-thread only**, except [#retired].
/// - `retired` makes retirement a once-only handoff between threads.
public abstract class ReactiveDomain implements Domain {

    private static final int MAX_FLUSH_ROUNDS = 100;
    private static final @NotNull Timer REFUSED = () -> {
    };

    private final @NotNull Runnable scheduledFlush = this::runScheduledFlush;
    private final @NotNull OwnedList roots = new OwnedList();
    private final @NotNull OwnedList relays = new OwnedList();
    private final @NotNull AtomicBoolean retired = new AtomicBoolean();
    private final @NotNull Queue<Owned> unadoptedRoots = new ConcurrentLinkedQueue<>();
    private EffectNode @NotNull [] pending = new EffectNode[16];
    private EffectNode @NotNull [] draining = new EffectNode[16];
    private int pendingCount;
    private boolean flushScheduled;
    private boolean flushing;
    private @Nullable IdentityHashMap<SharedSource<?>, MirrorNode<?>> mirrors;
    private @Nullable IdentityHashMap<ReactiveDomain, Channel> incoming;
    private @Nullable List<Channel> outgoing;
    private int runDepth;
    private volatile @Nullable Thread runningThread;
    private boolean disposalDeferred;

    protected ReactiveDomain() {
    }

    public static @NotNull ReactiveDomain of(@NotNull Domain domain) {
        Objects.requireNonNull(domain, "domain");
        if (domain instanceof ReactiveDomain reactiveDomain) {
            return reactiveDomain;
        }
        throw new IllegalArgumentException("Domain " + domain + " was not created by Aphrodite");
    }

    @Override
    public final void execute(@NotNull Runnable task) {
        tryExecute(task);
    }

    @Override
    public final void execute(@NotNull Runnable task, @NotNull Runnable dropped) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(dropped, "dropped");
        if (retired.get() || !submit(task, dropped)) {
            dropped.run();
        }
    }

    /// Like [#execute(Runnable)], but tells you whether the task was accepted.
    ///
    /// Tasks are **refused** once the domain retired, or when its scheduler stops accepting work.
    public final boolean tryExecute(@NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        return !retired.get() && submit(task);
    }

    @Override
    public final @NotNull Timer executeLater(long delayTicks, @NotNull Runnable task) {
        Objects.requireNonNull(task, "task");
        if (delayTicks < 1) {
            throw new IllegalArgumentException("delayTicks must be at least 1, got " + delayTicks);
        }
        if (retired.get()) {
            return REFUSED;
        }
        Timer timer = submitLater(task, delayTicks);
        return timer == null ? REFUSED : timer;
    }

    /// Runs dirty effects until none are left, then posts the cross-domain updates they produced.
    ///
    /// Effects dirtied by other effects run in the next round.
    ///
    /// @throws IllegalStateException if effects keep dirtying each other for more than {@value #MAX_FLUSH_ROUNDS}
    ///         rounds. The effects still dirty at that point are disposed.
    public final void flush() {
        if (!isOwnerThread()) {
            throw new IllegalStateException("A domain can only be flushed on its owning thread");
        }
        if (flushing || retired.get()) {
            return;
        }

        flushing = true;
        enterRun();
        try {
            int rounds = 0;
            while (pendingCount > 0) {
                if (++rounds > MAX_FLUSH_ROUNDS) {
                    throw abandonPending();
                }

                EffectNode[] batch = pending;
                int size = pendingCount;
                pending = draining;
                pendingCount = 0;
                draining = batch;
                for (int index = 0; index < size; index++) {
                    EffectNode effect = batch[index];
                    batch[index] = null;
                    runSafely(effect);
                }
            }
        } finally {
            flushing = false;
            sendOutgoing();
            // Cleanups of effects disposed at the cap may queue healthy effects while no flush can be scheduled.
            if (pendingCount > 0) {
                requestFlush();
            }
            exitRun();
        }
    }

    /// Registers a root scope so retirement disposes it.
    ///
    /// **From another thread**, the root is first recorded in a concurrent queue, then its adoption is queued. So
    /// retirement still disposes it even if that task is dropped.
    public final void registerRoot(@NotNull Owned root) {
        Objects.requireNonNull(root, "root");
        if (isOwnerThread()) {
            adoptRoot(root);
            return;
        }

        unadoptedRoots.add(root);
        boolean queued = !retired.get() && submit(() -> {
            if (unadoptedRoots.remove(root)) {
                adoptRoot(root);
            }
        });
        if (!queued && unadoptedRoots.remove(root)) {
            root.dispose();
        }
    }

    /// Retires this domain and disposes everything in it **on the calling thread**, which should be the owning thread.
    ///
    /// Calling it twice is fine.
    public final void retire() {
        if (beginRetirement()) {
            disposeContents();
        }
    }

    /// Retires this domain **as close to its owning thread as possible**.
    ///
    /// - **On the owning thread:** retires directly.
    /// - **Otherwise:** goes through its scheduler.
    /// - **Scheduler refuses** (for example during plugin shutdown): disposes directly on the calling thread.
    public final void shutdown() {
        if (retired.get()) {
            return;
        }
        if (isOwnerThread() || !submit(this::retire)) {
            retire();
        }
    }

    public final boolean isRetired() {
        return retired.get();
    }

    /// Hands `task` to the owning thread's scheduler.
    ///
    /// @return whether the scheduler accepted the task
    protected abstract boolean submit(@NotNull Runnable task);

    /// Like [#submit(Runnable)], and runs `dropped` if the scheduler **accepted `task` but later drops it**.
    ///
    /// Schedulers that never drop accepted tasks can keep this default.
    ///
    /// @return whether the scheduler accepted the task
    protected boolean submit(@NotNull Runnable task, @NotNull Runnable dropped) {
        return submit(task);
    }

    /// Hands `task` to the owning thread's scheduler, to run after `delayTicks` ticks (at least 1).
    ///
    /// @return a timer that cancels the task, or `null` if the scheduler refused it
    protected abstract @Nullable Timer submitLater(@NotNull Runnable task, long delayTicks);

    /// Reports an exception from an effect or cleanup. It **must not stop** the rest of the flush.
    protected abstract void reportError(@NotNull Throwable error);

    /// Atomically marks this domain retired.
    ///
    /// - **Exactly one caller wins** and becomes responsible for [#disposeContents()].
    /// - From then on, no task is accepted.
    protected final boolean beginRetirement() {
        return retired.compareAndSet(false, true);
    }

    /// Called by the winner of [#beginRetirement()].
    ///
    /// - If this thread is inside a run or flush of this domain, disposal **waits until the outermost one exits**, on
    ///   this same thread.
    /// - So the graph is never torn down under a running effect.
    ///
    /// @return whether disposal was deferred. If not, the caller must dispose or hand the domain off itself.
    protected final boolean deferDisposalWhileRunning() {
        if (runningThread != Thread.currentThread()) {
            return false;
        }
        disposalDeferred = true;
        return true;
    }

    /// Disposes root scopes, relays and mirrors.
    ///
    /// **Must run on one thread that has taken over the domain:** its owning thread, or the thread a retired domain
    /// was handed to.
    protected final void disposeContents() {
        Arrays.fill(pending, 0, pendingCount, null);
        pendingCount = 0;
        outgoing = null;

        disposeSafely(roots);
        for (Owned root = unadoptedRoots.poll(); root != null; root = unadoptedRoots.poll()) {
            root.dispose();
        }
        disposeSafely(relays);

        IdentityHashMap<SharedSource<?>, MirrorNode<?>> remaining = mirrors;
        mirrors = null;
        if (remaining != null) {
            new ArrayList<>(remaining.values()).forEach(MirrorNode::disconnect);
        }
        incoming = null;
    }

    /// Reports an exception thrown by user code that the caller must survive, like a timer task.
    public final void report(@NotNull Throwable error) {
        reportError(error);
    }

    final void schedule(@NotNull EffectNode effect) {
        if (retired.get()) {
            return;
        }
        if (pendingCount == pending.length) {
            pending = Arrays.copyOf(pending, pendingCount * 2);
        }
        pending[pendingCount++] = effect;

        if (!flushing) {
            requestFlush();
        }
    }

    /// Marks the start of user code running in this domain.
    ///
    /// The thread is published only at the outermost level, so **nested runs cost a plain increment**.
    final void enterRun() {
        if (runDepth++ == 0) {
            runningThread = Thread.currentThread();
        }
    }

    final void exitRun() {
        if (--runDepth != 0) {
            return;
        }
        runningThread = null;
        if (disposalDeferred) {
            disposalDeferred = false;
            disposeContents();
        }
    }

    final <T> @NotNull MirrorNode<T> mirrorOf(@NotNull SharedSource<T> source) {
        IdentityHashMap<SharedSource<?>, MirrorNode<?>> map = mirrors;
        if (map == null) {
            map = new IdentityHashMap<>();
            mirrors = map;
        }

        MirrorNode<?> existing = map.get(source);
        if (existing != null) {
            // The map is keyed by the source itself, so its mirror always has the source's type.
            @SuppressWarnings("unchecked")
            MirrorNode<T> typed = (MirrorNode<T>) existing;
            return typed;
        }

        MirrorNode<T> mirror = new MirrorNode<>(this, source);
        if (!retired.get()) {
            map.put(source, mirror);
        }
        return mirror;
    }

    final void forgetMirror(@NotNull SharedSource<?> source, @NotNull MirrorNode<?> mirror) {
        IdentityHashMap<SharedSource<?>, MirrorNode<?>> map = mirrors;
        if (map != null) {
            map.remove(source, mirror);
        }
    }

    final @NotNull Channel channelFrom(@NotNull ReactiveDomain source) {
        IdentityHashMap<ReactiveDomain, Channel> channels = incoming;
        if (channels == null) {
            channels = new IdentityHashMap<>();
            incoming = channels;
        }
        return channels.computeIfAbsent(source, sourceDomain -> new Channel(sourceDomain, this));
    }

    final void releaseChannel(@NotNull Channel channel) {
        IdentityHashMap<ReactiveDomain, Channel> channels = incoming;
        if (channel.release() && channels != null) {
            channels.remove(channel.source(), channel);
        }
    }

    final void queueOutgoing(@NotNull Channel channel) {
        List<Channel> channels = outgoing;
        if (channels == null) {
            channels = new ArrayList<>(2);
            outgoing = channels;
        }
        channels.add(channel);
    }

    final void adoptRelay(@NotNull Owned relay) {
        if (retired.get()) {
            relay.dispose();
        } else {
            relays.add(relay);
        }
    }

    private void adoptRoot(@NotNull Owned root) {
        if (retired.get()) {
            root.dispose();
        } else {
            roots.add(root);
        }
    }

    private void requestFlush() {
        if (!flushScheduled && !retired.get()) {
            flushScheduled = true;
            execute(scheduledFlush);
        }
    }

    private void sendOutgoing() {
        List<Channel> channels = outgoing;
        if (channels == null) {
            return;
        }
        outgoing = null;
        channels.forEach(Channel::send);
    }

    private void runScheduledFlush() {
        flushScheduled = false;
        try {
            flush();
        } catch (IllegalStateException exception) {
            reportError(exception);
        }
    }

    private void runSafely(@NotNull EffectNode effect) {
        if (retired.get()) {
            // Retired mid-flush with disposal deferred: the rest of the batch must not run.
            return;
        }
        try {
            effect.runScheduled();
        } catch (VirtualMachineError error) {
            throw error;
        } catch (Throwable throwable) {
            reportError(throwable);
        }
    }

    private void disposeSafely(@NotNull OwnedList owned) {
        try {
            owned.disposeAll();
        } catch (RuntimeException exception) {
            reportError(exception);
        }
    }

    /// Disposes the effects that are still dirty, so **none is left marked** while its sources moved on.
    private @NotNull IllegalStateException abandonPending() {
        int stuck = pendingCount;
        EffectNode[] abandoned = Arrays.copyOf(pending, stuck);
        Arrays.fill(pending, 0, stuck, null);
        pendingCount = 0;
        for (EffectNode effect : abandoned) {
            try {
                effect.dispose();
            } catch (RuntimeException exception) {
                reportError(exception);
            }
        }
        return new IllegalStateException("Reactive effects did not settle after " + MAX_FLUSH_ROUNDS
                + " flush rounds, so the " + stuck + " effect(s) still dirty were disposed: an effect is most likely "
                + "writing a signal it depends on, directly or through other effects");
    }
}
