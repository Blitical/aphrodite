package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.core.inventory.menu.MenuCallbacks;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.inventory.menu.interactive.MerchantMenu;
import dev.blitical.aphrodite.inventory.menu.interactive.Trade;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntConsumer;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.TradeSelectEvent;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;
import org.jetbrains.annotations.NotNull;

/// - Picking a trade is **always cancelled**: otherwise the game moves the player's own items into the cost slots.
/// - The client sends the picked index as it likes, so **an index outside the shown trades is ignored**.
public final class PaperMerchantMenu implements MerchantMenu {

    private final @NotNull MenuContext context;
    private final @NotNull Merchant merchant = Bukkit.createMerchant();
    private final @NotNull MenuCallbacks<Integer> selectActions;
    private final @NotNull MutableSignal<Optional<Signal<List<Trade>>>> trades;
    private int shownTrades;

    public PaperMerchantMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.selectActions = new MenuCallbacks<>(context);
        this.trades = context.scope().signal(Optional.empty());
        context.useMerchant(merchant);
        context.on(TradeSelectEvent.class, event -> {
            event.setCancelled(true);
            int index = event.getIndex();
            if (index >= 0 && index < shownTrades) {
                selectActions.run(index);
            }
        });
        context.scope().effect(() -> trades.get().ifPresent(bound -> show(bound.get())));
    }

    @Override
    public void trades(@NotNull Signal<List<Trade>> trades) {
        Objects.requireNonNull(trades, "trades");
        context.ensureOwnerThread();
        this.trades.set(Optional.of(trades));
    }

    @Override
    public void onSelect(@NotNull IntConsumer action) {
        Objects.requireNonNull(action, "action");
        selectActions.add(action::accept);
    }

    private void show(@NotNull List<Trade> current) {
        merchant.setRecipes(current.stream().map(PaperMerchantMenu::recipe).toList());
        shownTrades = current.size();
        context.reopen();
    }

    private static @NotNull MerchantRecipe recipe(@NotNull Trade trade) {
        MerchantRecipe recipe = new MerchantRecipe(trade.result(), 0, trade.outOfStock() ? 0 : Integer.MAX_VALUE,
                false);
        recipe.addIngredient(trade.cost());
        trade.secondCost().ifPresent(recipe::addIngredient);
        return recipe;
    }
}
