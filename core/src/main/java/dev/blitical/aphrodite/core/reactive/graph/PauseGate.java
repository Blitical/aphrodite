package dev.blitical.aphrodite.core.reactive.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// **Holds back the effects of a scope tree** while it is paused, and runs each of them once when it resumes.
///
/// - Signals and computeds keep working: only effects wait, so nothing is pushed out while paused.
/// - An effect that went stale several times while paused still runs only once.
/// - Owning thread only.
public final class PauseGate {

    private final @NotNull ReactiveDomain domain;
    private boolean paused;
    private @Nullable List<EffectNode> held;

    public PauseGate(@NotNull ReactiveDomain domain) {
        this.domain = Objects.requireNonNull(domain, "domain");
    }

    public boolean isPaused() {
        return paused;
    }

    public void pause() {
        paused = true;
    }

    /// Lets every effect held back run in the domain's next flush.
    public void resume() {
        if (!paused) {
            return;
        }
        paused = false;
        List<EffectNode> waiting = held;
        held = null;
        if (waiting != null) {
            for (EffectNode effect : waiting) {
                domain.schedule(effect);
            }
        }
    }

    /// Holds `effect` back if paused.
    ///
    /// @return whether it was held, so it must not be scheduled now
    boolean hold(@NotNull EffectNode effect) {
        if (!paused) {
            return false;
        }
        List<EffectNode> waiting = held;
        if (waiting == null) {
            waiting = new ArrayList<>();
            held = waiting;
        }
        waiting.add(effect);
        return true;
    }
}
