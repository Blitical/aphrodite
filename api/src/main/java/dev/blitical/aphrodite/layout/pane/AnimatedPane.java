package dev.blitical.aphrodite.layout.pane;

import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

/// A pane that **shows its frames one after another**, switching every `ticksPerFrame` ticks.
///
/// - Each frame is a whole pane. Only the shown frame exists, like a page of [Pages].
/// - It **loops** by default. [#once()] stops on the last frame instead.
/// - [#playing(Signal)] pauses and resumes it. Paused, it keeps showing the current frame.
///
/// ```java
/// MutableSignal<Boolean> playing = ui.signal(true);
/// ui.pane(AnimatedPane.of(5, frameOne, frameTwo, frameThree).playing(playing), Position.ORIGIN, Area.of(9, 1));
/// ```
///
/// @param frames        the frames, in order
/// @param ticksPerFrame how long each frame shows
/// @param loop          whether to start over after the last frame
/// @param playing       whether the animation is moving
public record AnimatedPane<C>(@NotNull List<Pane<C>> frames, long ticksPerFrame, boolean loop,
        @NotNull Signal<Boolean> playing) implements Pane<C> {

    private static final @NotNull Signal<Boolean> ALWAYS = Signal.constant(true);

    /// @throws IllegalArgumentException if there are no frames or `ticksPerFrame` is less than 1
    public AnimatedPane {
        frames = List.copyOf(frames);
        Objects.requireNonNull(playing, "playing");
        if (frames.isEmpty()) {
            throw new IllegalArgumentException("An animation needs at least one frame");
        }
        if (ticksPerFrame < 1) {
            throw new IllegalArgumentException("ticksPerFrame must be at least 1, got " + ticksPerFrame);
        }
    }

    /// @throws IllegalArgumentException if there are no frames or `ticksPerFrame` is less than 1
    @SafeVarargs
    public static <C> @NotNull AnimatedPane<C> of(long ticksPerFrame, @NotNull Pane<C> @NotNull ... frames) {
        return new AnimatedPane<>(Arrays.asList(frames), ticksPerFrame, true, ALWAYS);
    }

    /// @throws IllegalArgumentException if there are no frames or `ticksPerFrame` is less than 1
    public static <C> @NotNull AnimatedPane<C> of(long ticksPerFrame, @NotNull List<? extends Pane<C>> frames) {
        return new AnimatedPane<>(List.copyOf(frames), ticksPerFrame, true, ALWAYS);
    }

    /// This animation, **stopping on the last frame** instead of looping.
    public @NotNull AnimatedPane<C> once() {
        return new AnimatedPane<>(frames, ticksPerFrame, false, playing);
    }

    /// This animation, moving only while `moving` is `true`.
    public @NotNull AnimatedPane<C> playing(@NotNull Signal<Boolean> moving) {
        return new AnimatedPane<>(frames, ticksPerFrame, loop, moving);
    }

    @Override
    public void mount(@NotNull Canvas<C> canvas) {
        MutableSignal<Integer> frame = canvas.signal(0);
        int last = frames.size() - 1;
        canvas.effect(() -> {
            if (playing.get() && last > 0) {
                // Created inside the effect, so pausing cancels it. A one-shot animation stops it on its last frame.
                canvas.interval(ticksPerFrame, timer -> {
                    int shown = frame.peek();
                    if (!loop && shown >= last) {
                        timer.close();
                        return;
                    }
                    frame.set(shown < last ? shown + 1 : 0);
                });
            }
        });
        SwitchPane.of(frame, (index, _) -> frames.get(index)).mount(canvas);
    }
}
