package dev.blitical.aphrodite.core.inventory.input;

import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/// The questions players are answering right now, **at most one per player**. Any thread.
///
/// The game's sign and chat events find the question here. **An answer is hidden** from the game and other players.
public final class PendingInputs {

    private final @NotNull Map<UUID, Waiting> waiting = new ConcurrentHashMap<>();

    void start(@NotNull UUID player, @NotNull Waiting question) {
        waiting.put(Objects.requireNonNull(player, "player"), Objects.requireNonNull(question, "question"));
    }

    void end(@NotNull UUID player, @NotNull Waiting question) {
        waiting.remove(player, question);
    }

    /// Takes the sign answer, if the player was asked with that sign.
    public void handleSign(@NotNull UncheckedSignChangeEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        if (waiting.get(player) instanceof Waiting.Sign sign && sign.isAt(event.getEditedBlockPosition())
                && waiting.remove(player, sign)) {
            event.setCancelled(true);
            sign.answer().accept(event.lines());
        }
    }

    /// Takes the chat answer, if the player was asked in chat.
    public void handleChat(@NotNull AsyncChatEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        if (waiting.get(player) instanceof Waiting.Chat chat && waiting.remove(player, chat)) {
            event.setCancelled(true);
            chat.answer().accept(event.message());
        }
    }
}
