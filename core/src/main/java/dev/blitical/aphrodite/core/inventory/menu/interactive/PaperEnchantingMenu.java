package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.core.inventory.menu.MenuBinding;
import dev.blitical.aphrodite.core.inventory.menu.MenuCallbacks;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.inventory.menu.interactive.EnchantingMenu;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.view.EnchantmentView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// - The table recomputes its offers whenever its slots change, even on a cancelled click, and reports that with a
///   [PrepareItemEnchantEvent]. Bound offers are **written into that event**, and put back after every slot the
///   screen writes. Until offers are bound, the table keeps its own.
/// - A click on an offer reaches the server as an [EnchantItemEvent], which is always cancelled.
public final class PaperEnchantingMenu implements EnchantingMenu {

    private static final int OFFERS = 3;

    private final @NotNull MenuContext context;
    private final @NotNull MenuCallbacks<Integer> selectActions;
    private final @NotNull MenuBinding<List<EnchantmentOffer>> offers;
    private @Nullable EnchantmentOffer @Nullable [] shown;

    public PaperEnchantingMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.selectActions = new MenuCallbacks<>(context);
        this.offers = new MenuBinding<>(context, this::show);
        context.afterSlotChange(this::reapply);
        context.on(PrepareItemEnchantEvent.class, this::prepare);
        context.on(EnchantItemEvent.class, event -> {
            event.setCancelled(true);
            selectActions.run(event.whichButton());
        });
    }

    @Override
    public void offers(@NotNull Signal<List<EnchantmentOffer>> offers) {
        context.ensureOwnerThread();
        this.offers.bind(offers);
    }

    @Override
    public void onSelect(@NotNull IntConsumer action) {
        Objects.requireNonNull(action, "action");
        selectActions.add(action::accept);
    }

    private void show(@NotNull InventoryView view, @NotNull List<EnchantmentOffer> current) {
        EnchantmentOffer[] next = new EnchantmentOffer[OFFERS];
        for (int index = 0; index < Math.min(OFFERS, current.size()); index++) {
            next[index] = current.get(index);
        }
        shown = next;
        ((EnchantmentView) view).setOffers(next.clone());
    }

    private void prepare(@NotNull PrepareItemEnchantEvent event) {
        EnchantmentOffer[] current = shown;
        if (current == null) {
            return;
        }
        // Paper cancels it for items that can't be enchanted, which would clear every offer.
        event.setCancelled(false);
        EnchantmentOffer[] offered = event.getOffers();
        System.arraycopy(current, 0, offered, 0, Math.min(current.length, offered.length));
    }

    private void reapply() {
        EnchantmentOffer[] current = shown;
        if (current != null) {
            context.view().peek().ifPresent(view -> ((EnchantmentView) view).setOffers(current.clone()));
        }
    }
}
