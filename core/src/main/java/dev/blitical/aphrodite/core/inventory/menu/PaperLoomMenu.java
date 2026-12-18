package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.LoomMenu;
import io.papermc.paper.event.player.PlayerLoomPatternSelectEvent;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.block.banner.PatternType;
import org.jetbrains.annotations.NotNull;

final class PaperLoomMenu implements LoomMenu {

    private final @NotNull MenuContext context;

    PaperLoomMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public void onSelect(@NotNull Consumer<? super PatternType> action) {
        Objects.requireNonNull(action, "action");
        context.ensureOwnerThread();
        context.on(PlayerLoomPatternSelectEvent.class, event -> action.accept(event.getPatternType()));
    }
}
