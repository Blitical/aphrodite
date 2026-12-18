package dev.blitical.aphrodite.core.inventory.input;

import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The questions players are answering right now, **at most one per player**. Any thread.
///
/// - The game's sign and chat events find the question here, and **claim it**, so a timeout racing the answer
///   can't drop it.
/// - An answer is hidden from the game and other players.
/// - **A late reply to a sign that already went away is swallowed**, instead of answering the next one: each player's
///   signs take turns over a few spots, and recent spots stay reserved.
public final class PendingInputs {

    private final @NotNull Plugin host;
    private final @NotNull Map<UUID, Waiting> waiting = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, SignSpots> spots = new ConcurrentHashMap<>();

    public PendingInputs(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
    }

    @NotNull Plugin host() {
        return host;
    }

    void start(@NotNull UUID player, @NotNull Waiting question) {
        waiting.put(Objects.requireNonNull(player, "player"), Objects.requireNonNull(question, "question"));
    }

    /// Claims `question` so nothing else answers it. **Only one claim wins**: the answer, the timeout or the end.
    ///
    /// @return whether this call claimed it
    boolean claim(@NotNull UUID player, @NotNull Waiting question) {
        return waiting.remove(player, question);
    }

    /// Which spot the next sign of `player` goes to, never one of their recent ones.
    int nextSignSpot(@NotNull UUID player) {
        return spots.computeIfAbsent(player, ignored -> new SignSpots()).next();
    }

    /// Keeps `sign`'s spot reserved, so a reply to it that arrives late is swallowed.
    void retire(@NotNull UUID player, @NotNull Waiting.Sign sign) {
        spots.computeIfAbsent(player, ignored -> new SignSpots()).retire(sign);
    }

    /// Forgets everything about `player`, who left.
    public void forget(@NotNull UUID player) {
        waiting.remove(player);
        spots.remove(player);
    }

    /// Takes the sign answer, if the player was asked with that sign.
    public void handleSign(@NotNull UncheckedSignChangeEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        UUID world = event.getPlayer().getWorld().getUID();
        if (waiting.get(player) instanceof Waiting.Sign sign
                && sign.isAt(world, event.getEditedBlockPosition(), event.getSide())
                && waiting.remove(player, sign)) {
            event.setCancelled(true);
            sign.answer().accept(event.lines());
            return;
        }
        SignSpots recent = spots.get(player);
        if (recent != null && recent.wasAt(world, event)) {
            event.setCancelled(true);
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

    /// One player's recent signs. As many stay reserved as there are spots, so a new sign never takes a reserved one.
    private static final class SignSpots {

        private final Waiting.@Nullable Sign @NotNull [] retired = new Waiting.Sign[FakeSign.SPOTS];
        private int next;

        synchronized int next() {
            int spot = next;
            next = (next + 1) % FakeSign.SPOTS;
            return spot;
        }

        synchronized void retire(Waiting.@NotNull Sign sign) {
            retired[sign.spot()] = sign;
        }

        synchronized boolean wasAt(@NotNull UUID world, @NotNull UncheckedSignChangeEvent event) {
            for (Waiting.Sign sign : retired) {
                if (sign != null && sign.isAt(world, event.getEditedBlockPosition(), event.getSide())) {
                    return true;
                }
            }
            return false;
        }
    }
}
