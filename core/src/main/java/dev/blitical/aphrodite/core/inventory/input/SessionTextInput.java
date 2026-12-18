package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.inventory.input.ChatPrompt;
import dev.blitical.aphrodite.inventory.input.SignPrompt;
import dev.blitical.aphrodite.inventory.input.TextInput;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.time.Timer;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [TextInput] of one screen. **One question at a time**; the screen pauses while it is open.
///
/// - The answer, the timeout, the caller settling the future, like through `orTimeout`, and the screen ending all
///   race to settle a question. [PendingInputs#claim] lets exactly one of them win.
/// - **An answer that won still counts when the screen ends right after**: the future gets it, but the screen stays
///   gone.
/// - Everything settles on the viewer's own thread.
public final class SessionTextInput implements TextInput {

    private static final @NotNull PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    /// What [Asking#outcome] holds once the question ended without an answer that won.
    private static final @NotNull Object ENDED = new Object();

    private final @NotNull InputHost host;
    private final @NotNull PendingInputs pending;
    private final @NotNull Set<CompletableFuture<?>> requested = new HashSet<>();
    private @Nullable Asking current;
    private volatile boolean ended;

    public SessionTextInput(@NotNull InputHost host, @NotNull PendingInputs pending) {
        this.host = Objects.requireNonNull(host, "host");
        this.pending = Objects.requireNonNull(pending, "pending");
        host.scope().onCleanup(this::endAll);
    }

    @Override
    public @NotNull CompletableFuture<List<String>> sign(@NotNull SignPrompt prompt) {
        Objects.requireNonNull(prompt, "prompt");
        ensureOwnerThread();
        CompletableFuture<List<String>> future = new CompletableFuture<>();
        request(future, () -> openSign(prompt, future));
        return future;
    }

    @Override
    public @NotNull CompletableFuture<String> chat(@NotNull ChatPrompt prompt) {
        Objects.requireNonNull(prompt, "prompt");
        ensureOwnerThread();
        CompletableFuture<String> future = new CompletableFuture<>();
        request(future, () -> openChat(prompt, future));
        return future;
    }

    /// Opens the question once the screen may change windows. Until then the screen ending still cancels `future`.
    private void request(@NotNull CompletableFuture<?> future, @NotNull Runnable open) {
        requested.add(future);
        host.ask(() -> {
            if (requested.remove(future) && !future.isDone()) {
                open.run();
            }
        }, () -> {
            requested.remove(future);
            future.cancel(false);
        });
    }

    private void openSign(@NotNull SignPrompt prompt, @NotNull CompletableFuture<List<String>> future) {
        if (current != null || !host.pauseForInput()) {
            future.cancel(false);
            return;
        }
        Player viewer = host.viewer();
        int spot = pending.nextSignSpot(viewerId());
        FakeSign sign = FakeSign.place(viewer, prompt, spot);
        Object token = new Object();
        AtomicReference<Object> outcome = new AtomicReference<>();
        Waiting.Sign question = new Waiting.Sign(sign.world().getUID(), sign.position(), spot,
                lines -> won(token, outcome, () -> future.complete(lines.stream().map(PLAIN::serialize).toList())));
        Timer timeout = host.scope().timeout(prompt.timeoutTicks(), () -> expire(token, question));
        start(new Asking(token, question, future, outcome, () -> {
            timeout.close();
            sign.restore(viewer, pending.host());
        }));
        sign.open(viewer);
    }

    private void openChat(@NotNull ChatPrompt prompt, @NotNull CompletableFuture<String> future) {
        if (current != null || !host.pauseForInput()) {
            future.cancel(false);
            return;
        }
        Object token = new Object();
        AtomicReference<Object> outcome = new AtomicReference<>();
        Waiting.Chat question = new Waiting.Chat(message -> {
            String text = PLAIN.serialize(message);
            String cancelWord = prompt.cancelWord();
            boolean cancelled = cancelWord != null && text.strip().equalsIgnoreCase(cancelWord);
            won(token, outcome, () -> {
                if (cancelled) {
                    future.cancel(false);
                } else {
                    future.complete(text);
                }
            });
        });
        Timer timeout = host.scope().timeout(prompt.timeoutTicks(), () -> expire(token, question));
        start(new Asking(token, question, future, outcome, timeout::close));
        host.viewer().sendMessage(prompt.message());
    }

    private void start(@NotNull Asking asking) {
        current = asking;
        pending.start(viewerId(), asking.question());
        // The caller settling the future, like by cancelling it or through a timeout added to it, takes the question
        // back too. When Aphrodite settled it, the question is already claimed, so this does nothing.
        asking.future().whenComplete((result, error) -> {
            if (!ended) {
                onOwner(() -> {
                    if (pending.claim(viewerId(), asking.question())) {
                        finish(asking.token());
                    }
                });
            }
        });
    }

    /// Records the claimed answer of question `token`, then settles it on the viewer's thread. If the screen ended
    /// first, the answer still settles the future.
    private void won(@NotNull Object token, @NotNull AtomicReference<Object> outcome, @NotNull Runnable settle) {
        if (outcome.compareAndExchange(null, settle) == ENDED) {
            onOwner(settle);
            return;
        }
        onOwner(() -> {
            if (finish(token) != null) {
                settle.run();
            }
        });
    }

    private void expire(@NotNull Object token, @NotNull Waiting question) {
        if (pending.claim(viewerId(), question)) {
            Asking expired = finish(token);
            if (expired != null) {
                expired.future().cancel(false);
            }
        }
    }

    /// Ends the question `token` stands for and shows the screen again, so the future's callbacks see it showing.
    ///
    /// @return the question, or null if it was settled already
    private @Nullable Asking finish(@NotNull Object token) {
        Asking asking = current;
        if (asking == null || asking.token() != token) {
            return null;
        }
        end(asking);
        host.resumeAfterInput();
        return asking;
    }

    /// @return whether ending claimed the question. If not, an answer claimed it and is on its way.
    private boolean end(@NotNull Asking asking) {
        current = null;
        boolean claimed = pending.claim(viewerId(), asking.question());
        if (asking.question() instanceof Waiting.Sign sign) {
            pending.retire(viewerId(), sign);
        }
        try {
            asking.cleanup().run();
        } catch (RuntimeException exception) {
            host.scope().domain().report(exception);
        }
        return claimed;
    }

    /// Cancels everything still open, because the screen ended.
    private void endAll() {
        ended = true;
        for (CompletableFuture<?> future : List.copyOf(requested)) {
            future.cancel(false);
        }
        requested.clear();
        Asking asking = current;
        if (asking == null) {
            return;
        }
        boolean claimed = end(asking);
        Object won = asking.outcome().getAndSet(ENDED);
        if (won instanceof Runnable settle) {
            settle.run();
        } else if (claimed) {
            asking.future().cancel(false);
        }
    }

    private void onOwner(@NotNull Runnable task) {
        Domain domain = host.scope().domain();
        if (domain.isOwnerThread()) {
            task.run();
        } else {
            domain.execute(task);
        }
    }

    private @NotNull UUID viewerId() {
        return host.viewer().getUniqueId();
    }

    private void ensureOwnerThread() {
        if (!host.scope().domain().isOwnerThread()) {
            throw new IllegalStateException("Text can only be asked for on the viewer's own thread");
        }
    }

    /// The open question. `token` tells its answer apart from the answers of earlier questions. `outcome` holds how
    /// the claimed answer settles the future, or [#ENDED].
    private record Asking(@NotNull Object token, @NotNull Waiting question, @NotNull CompletableFuture<?> future,
            @NotNull AtomicReference<Object> outcome, @NotNull Runnable cleanup) {

        private Asking {
            Objects.requireNonNull(token, "token");
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(question, "question");
            Objects.requireNonNull(future, "future");
            Objects.requireNonNull(cleanup, "cleanup");
        }
    }
}
