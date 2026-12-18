package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.StonecutterMenu;
import io.papermc.paper.event.player.PlayerStonecutterRecipeSelectEvent;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;

final class PaperStonecutterMenu implements StonecutterMenu {

    private final @NotNull MenuContext context;

    PaperStonecutterMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public void onSelect(@NotNull Consumer<? super StonecuttingRecipe> action) {
        Objects.requireNonNull(action, "action");
        context.ensureOwnerThread();
        context.on(PlayerStonecutterRecipeSelectEvent.class, event -> action.accept(event.getStonecuttingRecipe()));
    }
}
