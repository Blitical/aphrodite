package dev.blitical.aphrodite.core.reactive;

import dev.blitical.aphrodite.core.reactive.graph.ReactiveDomain;
import dev.blitical.aphrodite.core.reactive.graph.SignalNode;
import dev.blitical.aphrodite.core.reactive.owner.Owned;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.reactive.time.FlashPattern;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [Flash] behind [ReactiveScope#flash(FlashPattern)]: a small on/off state machine driven by domain timers.
///
/// Its timers are scheduled straight on the domain instead of through scope timers, so **showing a value from inside
/// an effect** doesn't tie the flash to that effect's current run.
///
/// The [#remaining()] countdown only ticks once someone asked for it, so flashes nobody counts down cost no
/// per-tick work.
final class FlashSignal<T> extends Owned implements Flash<T> {

    private final @NotNull ReactiveDomain domain;
    private final @NotNull FlashPattern pattern;
    private final @NotNull SignalNode<Optional<T>> state;
    private final @NotNull Runnable turnOn = this::turnOn;
    private final @NotNull Runnable turnOff = this::turnOff;
    private final @NotNull Runnable countDown = this::countDown;
    private final @NotNull SignalNode<Long> remaining;
    private final @NotNull List<Runnable> finishListeners = new ArrayList<>();
    private @Nullable T value;
    private @Nullable Timer phase;
    private @Nullable Timer ticker;
    private long phaseLeft;
    private volatile boolean counting;
    private int onPhases;
    private volatile boolean running;
    private boolean released;

    FlashSignal(@NotNull ReactiveDomain domain, @NotNull FlashPattern pattern) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.pattern = Objects.requireNonNull(pattern, "pattern");
        this.state = new SignalNode<>(domain, Optional.empty(), Objects::equals);
        this.remaining = new SignalNode<>(domain, 0L, Objects::equals);
    }

    @Override
    public @NotNull Optional<T> get() {
        return state.get();
    }

    @Override
    public @NotNull Optional<T> peek() {
        return state.peek();
    }

    @Override
    public void show(@NotNull T shown) {
        Objects.requireNonNull(shown, "shown");
        if (domain.isOwnerThread()) {
            start(shown);
        } else {
            domain.execute(() -> start(shown));
        }
    }

    @Override
    public void stop() {
        if (domain.isOwnerThread()) {
            halt();
        } else {
            domain.execute(this::halt);
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public @NotNull Signal<Long> remaining() {
        if (!counting) {
            counting = true;
            if (domain.isOwnerThread()) {
                startCounting();
            } else {
                domain.execute(this::startCounting);
            }
        }
        return remaining.readOnly();
    }

    @Override
    public void onFinish(@NotNull Runnable action) {
        Objects.requireNonNull(action, "action");
        if (domain.isOwnerThread()) {
            addFinishListener(action);
        } else {
            domain.execute(() -> addFinishListener(action));
        }
    }

    /// Stops the flash and **forgets what it showed**, so a flash kept after its scope closed reads as empty.
    @Override
    protected void release() {
        released = true;
        halt();
        finishListeners.clear();
    }

    private void addFinishListener(@NotNull Runnable action) {
        if (!released) {
            finishListeners.add(action);
        }
    }

    private void start(@NotNull T shown) {
        if (released || running && !pattern.retrigger()) {
            return;
        }
        cancelPhase();
        value = shown;
        onPhases = 0;
        running = true;
        if (pattern.startsOff() && pattern.offTicks() > 0) {
            state.set(Optional.empty());
            beginPhase(pattern.offTicks(), turnOn);
        } else {
            turnOn();
        }
    }

    private void turnOn() {
        T shown = value;
        if (released || !running || shown == null) {
            return;
        }
        state.set(Optional.of(shown));
        beginPhase(pattern.onTicks(), turnOff);
    }

    private void turnOff() {
        phase = null;
        if (released || !running) {
            return;
        }
        onPhases++;
        if (pattern.times() != FlashPattern.FOREVER && onPhases >= pattern.times()) {
            halt();
            finish();
        } else if (pattern.offTicks() > 0) {
            state.set(Optional.empty());
            beginPhase(pattern.offTicks(), turnOn);
        } else {
            turnOn();
        }
    }

    private void halt() {
        cancelPhase();
        running = false;
        value = null;
        state.set(Optional.empty());
        phaseLeft = 0;
        remaining.set(0L);
    }

    private void finish() {
        for (Runnable listener : List.copyOf(finishListeners)) {
            try {
                listener.run();
            } catch (VirtualMachineError error) {
                throw error;
            } catch (Throwable throwable) {
                domain.report(throwable);
            }
        }
    }

    private void beginPhase(long ticks, @NotNull Runnable next) {
        phase = domain.executeLater(ticks, next);
        phaseLeft = ticks;
        if (counting) {
            remaining.set(ticks);
            restartTicker();
        }
    }

    private void startCounting() {
        if (!released && running && ticker == null) {
            remaining.set(phaseLeft);
            restartTicker();
        }
    }

    private void restartTicker() {
        cancelTicker();
        ticker = domain.executeLater(1, countDown);
    }

    private void countDown() {
        ticker = null;
        if (released || !running || phaseLeft <= 1) {
            return;
        }
        phaseLeft--;
        remaining.set(phaseLeft);
        ticker = domain.executeLater(1, countDown);
    }

    private void cancelPhase() {
        Timer scheduled = phase;
        phase = null;
        if (scheduled != null) {
            scheduled.close();
        }
        cancelTicker();
    }

    private void cancelTicker() {
        Timer scheduled = ticker;
        ticker = null;
        if (scheduled != null) {
            scheduled.close();
        }
    }
}
