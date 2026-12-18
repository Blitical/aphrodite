package dev.blitical.aphrodite.core.inventory.input;

import dev.blitical.aphrodite.inventory.input.ChatPrompt;
import dev.blitical.aphrodite.inventory.input.SignPrompt;
import dev.blitical.aphrodite.inventory.input.TextInput;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.time.Timer;
import io.papermc.paper.math.Position;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The [TextInput] of one screen. **One question at a time**; the screen pauses while it is open.
public final class SessionTextInput implements TextInput {

    private static final @NotNull PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final @NotNull InputHost host;
    private final @NotNull PendingInputs pending;
    private @Nullable Asking current;

    public SessionTextInput(@NotNull InputHost host, @NotNull PendingInputs pending) {
        this.host = Objects.requireNonNull(host, "host");
        this.pending = Objects.requireNonNull(pending, "pending");
        host.scope().onCleanup(() -> {
            Asking asking = current;
            if (asking != null) {
                end(asking);
                asking.future().cancel(false);
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<List<String>> sign(@NotNull SignPrompt prompt) {
        Objects.requireNonNull(prompt, "prompt");
        ensureOwnerThread();
        CompletableFuture<List<String>> future = new CompletableFuture<>();
        host.ask(() -> openSign(prompt, future), () -> future.cancel(false));
        return future;
    }

    @Override
    public @NotNull CompletableFuture<String> chat(@NotNull ChatPrompt prompt) {
        Objects.requireNonNull(prompt, "prompt");
        ensureOwnerThread();
        CompletableFuture<String> future = new CompletableFuture<>();
        host.ask(() -> openChat(prompt, future), () -> future.cancel(false));
        return future;
    }

    private void openSign(@NotNull SignPrompt prompt, @NotNull CompletableFuture<List<String>> future) {
        if (current != null || !host.pauseForInput()) {
            future.cancel(false);
            return;
        }
        Player viewer = host.viewer();
        Location at = FakeSign.place(viewer, prompt);
        Object token = new Object();
        Waiting.Sign question = new Waiting.Sign(Position.block(at), lines -> answer(() -> {
            if (finish(token)) {
                future.complete(lines.stream().map(PLAIN::serialize).toList());
            }
        }));
        start(new Asking(token, question, future, () -> FakeSign.restore(viewer, at)));
        viewer.openVirtualSign(Position.block(at), Side.FRONT);
    }

    private void openChat(@NotNull ChatPrompt prompt, @NotNull CompletableFuture<String> future) {
        if (current != null || !host.pauseForInput()) {
            future.cancel(false);
            return;
        }
        Object token = new Object();
        Waiting.Chat question = new Waiting.Chat(message -> answer(() -> {
            if (!finish(token)) {
                return;
            }
            String text = PLAIN.serialize(message);
            String cancelWord = prompt.cancelWord();
            if (cancelWord != null && text.strip().equalsIgnoreCase(cancelWord)) {
                future.cancel(false);
            } else {
                future.complete(text);
            }
        }));
        Timer timeout = host.scope().timeout(prompt.timeoutTicks(), () -> {
            if (finish(token)) {
                future.cancel(false);
            }
        });
        start(new Asking(token, question, future, timeout::close));
        host.viewer().sendMessage(prompt.message());
    }

    private void start(@NotNull Asking asking) {
        current = asking;
        pending.start(host.viewer().getUniqueId(), asking.question());
    }

    /// Ends the question `token` stands for and shows the screen again, so the future's callbacks see it showing.
    ///
    /// @return whether that question was still open
    private boolean finish(@NotNull Object token) {
        Asking asking = current;
        if (asking == null || asking.token() != token) {
            return false;
        }
        end(asking);
        host.resumeAfterInput();
        return true;
    }

    private void end(@NotNull Asking asking) {
        current = null;
        pending.end(host.viewer().getUniqueId(), asking.question());
        asking.cleanup().run();
    }

    private void answer(@NotNull Runnable task) {
        Domain domain = host.scope().domain();
        if (domain.isOwnerThread()) {
            task.run();
        } else {
            domain.execute(task);
        }
    }

    private void ensureOwnerThread() {
        if (!host.scope().domain().isOwnerThread()) {
            throw new IllegalStateException("Text can only be asked for on the viewer's own thread");
        }
    }

    /// The open question. `token` tells its answer apart from the answers of earlier questions.
    private record Asking(@NotNull Object token, @NotNull Waiting question, @NotNull CompletableFuture<?> future,
            @NotNull Runnable cleanup) {
    }
}
