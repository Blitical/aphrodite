package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.event.Events;
import dev.blitical.aphrodite.event.ViewerEvent;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Reactive;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// Delivers published events to the viewer's open screen, **on the viewer's own thread**.
public final class PaperEvents implements Events {

    private final @NotNull Reactive reactive;
    private final @NotNull SessionIndex index;

    public PaperEvents(@NotNull Reactive reactive, @NotNull PaperScreens screens) {
        this.reactive = Objects.requireNonNull(reactive, "reactive");
        this.index = Objects.requireNonNull(screens, "screens").index();
    }

    @Override
    public void publish(@NotNull ViewerEvent event) {
        Objects.requireNonNull(event, "event");
        Player viewer = Objects.requireNonNull(event.viewer(), "The event's viewer was null");
        Domain domain = reactive.domain(viewer);
        if (domain.isOwnerThread()) {
            deliver(viewer, event);
        } else {
            domain.execute(() -> deliver(viewer, event));
        }
    }

    private void deliver(@NotNull Player viewer, @NotNull ViewerEvent event) {
        if (index.find(viewer) instanceof InventorySession session) {
            session.publish(event);
        }
    }
}
