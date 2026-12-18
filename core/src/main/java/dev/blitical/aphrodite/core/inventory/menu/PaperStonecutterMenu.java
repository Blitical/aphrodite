package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.core.packet.PacketHooks;
import dev.blitical.aphrodite.inventory.menu.MenuSlots;
import dev.blitical.aphrodite.inventory.menu.StonecutterMenu;
import dev.blitical.aphrodite.reactive.Domain;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.event.player.PlayerStonecutterRecipeSelectEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// - Options are sent as a recipe list **for the input item's type**, because the client only lists recipes whose
///   input matches. A new input type gets the list again.
/// - The client only rebuilds its list when it sees the input item's type change, so after new options or a new
///   input type the input is **briefly emptied and put back**.
/// - Button clicks are taken from the network and never reach the server, which would pick a real recipe instead.
/// - Only the first [PacketHooks#MAX_STONECUTTER_OPTIONS] options are shown, because the client can't pick more.
final class PaperStonecutterMenu implements StonecutterMenu {

    private final @NotNull MenuContext context;
    private final @NotNull MenuCallbacks<Integer> pickActions;
    private @Nullable MenuBinding<List<ItemStack>> options;
    private @Nullable List<ItemStack> shown;
    private @Nullable Material shownInput;

    PaperStonecutterMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.pickActions = new MenuCallbacks<>(context);
    }

    @Override
    public void onSelect(@NotNull Consumer<? super StonecuttingRecipe> action) {
        Objects.requireNonNull(action, "action");
        context.ensureOwnerThread();
        context.on(PlayerStonecutterRecipeSelectEvent.class, event -> action.accept(event.getStonecuttingRecipe()));
    }

    @Override
    public void options(@NotNull Signal<List<ItemStack>> options) {
        Objects.requireNonNull(options, "options");
        context.ensureOwnerThread();
        PacketHooks packets = context.packets();
        MenuBinding<List<ItemStack>> binding = this.options;
        if (binding == null) {
            binding = new MenuBinding<>(context, (view, current) -> show(packets, view, current));
            this.options = binding;
            listen(packets);
        }
        binding.bind(options);
    }

    @Override
    public void onPick(@NotNull IntConsumer action) {
        Objects.requireNonNull(action, "action");
        pickActions.add(action::accept);
    }

    private void listen(@NotNull PacketHooks packets) {
        Player viewer = context.viewer();
        Domain domain = context.scope().domain();
        PacketHooks.Hook buttons = packets.onMenuButton(viewer, button -> domain.execute(() -> pick(button)));
        context.afterSlotChange(() -> inputChanged(packets));
        context.scope().onCleanup(() -> {
            buttons.close();
            packets.restoreStonecutterRecipes(viewer);
        });
    }

    private void pick(int button) {
        List<ItemStack> current = shown;
        InventoryView view = context.view().peek().orElse(null);
        if (context.scope().isClosed() || current == null || view == null || button < 0 || button >= current.size()) {
            return;
        }
        if (context.viewer().getOpenInventory().getTopInventory().equals(view.getTopInventory())) {
            pickActions.run(button);
        }
    }

    private void show(@NotNull PacketHooks packets, @NotNull InventoryView view, @NotNull List<ItemStack> current) {
        shown = List.copyOf(current.subList(0, Math.min(current.size(), PacketHooks.MAX_STONECUTTER_OPTIONS)));
        shownInput = null;
        resend(packets, view);
    }

    /// The player puts a new input type in on their own screen first, so the client lists the old options for it
    /// until it is rebuilt.
    private void inputChanged(@NotNull PacketHooks packets) {
        InventoryView view = context.view().peek().orElse(null);
        if (shown == null || view == null) {
            return;
        }
        if (typeOf(view.getTopInventory().getItem(MenuSlots.Stonecutter.INPUT)) != shownInput) {
            resend(packets, view);
        }
    }

    private void resend(@NotNull PacketHooks packets, @NotNull InventoryView view) {
        List<ItemStack> current = shown;
        Inventory top = view.getTopInventory();
        ItemStack input = top.getItem(MenuSlots.Stonecutter.INPUT);
        Material type = typeOf(input);
        shownInput = type;
        if (current == null || type == null || input == null) {
            return;
        }

        Player viewer = context.viewer();
        if (packets.showStonecutterOptions(viewer, type, current)
                && viewer.getOpenInventory().getTopInventory().equals(top)) {
            top.setItem(MenuSlots.Stonecutter.INPUT, null);
            viewer.updateInventory();
            top.setItem(MenuSlots.Stonecutter.INPUT, input);
            viewer.updateInventory();
            context.restoreResult();
        }
    }

    private static @Nullable Material typeOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.getType();
    }
}
