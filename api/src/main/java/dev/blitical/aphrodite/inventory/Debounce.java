package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The state behind [Item#debounce(long)]: whether the element has been **still long enough** to accept a click.
///
/// Settling restarts when the element's output changes and when a click is accepted. Blocked clicks don't restart
/// it, so a player clicking steadily still gets through once the element settles.
final class Debounce {

    private final @NotNull Domain domain;
    private final long ticks;
    private final @NotNull Runnable settle = this::settle;
    private @Nullable Timer settling;
    private boolean settled;

    private Debounce(@NotNull Domain domain, long ticks) {
        this.domain = Objects.requireNonNull(domain, "domain");
        this.ticks = ticks;
    }

    static @NotNull Modifier<ItemCell> modifier(long ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("ticks must be at least 1, got " + ticks);
        }
        return element -> context -> {
            Debounce debounce = new Debounce(context.domain(), ticks);
            context.onCleanup(debounce::cancel);
            // Subscribed before the wrapped element renders, so it sees clicks before the element's own handlers.
            context.on(InventoryClick.class, click -> debounce.accept() ? Propagation.PASS : Propagation.CONSUME);

            Signal<ItemCell> output = element.render(context);
            context.effect(() -> {
                output.get();
                debounce.restart();
            });
            return output;
        };
    }

    private boolean accept() {
        if (!settled) {
            return false;
        }
        restart();
        return true;
    }

    private void restart() {
        cancel();
        settled = false;
        settling = domain.executeLater(ticks, settle);
    }

    private void settle() {
        settling = null;
        settled = true;
    }

    private void cancel() {
        Timer running = settling;
        settling = null;
        if (running != null) {
            running.close();
        }
    }
}
