package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.core.inventory.menu.MenuBinding;
import dev.blitical.aphrodite.core.inventory.menu.MenuCallbacks;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.inventory.menu.interactive.BeaconChoice;
import dev.blitical.aphrodite.inventory.menu.interactive.BeaconMenu;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.view.BeaconView;
import org.jetbrains.annotations.NotNull;

/// - The pyramid levels are the window's `LEVELS` property, which unlocks the client's buttons.
/// - "Done" reaches the server as a [PlayerChangeBeaconEffectEvent], which is always cancelled, so the payment stays.
public final class PaperBeaconMenu implements BeaconMenu {

    private static final int MAX_LEVELS = 4;

    private final @NotNull MenuContext context;
    private final @NotNull MenuCallbacks<BeaconChoice> confirmActions;
    private final @NotNull MenuBinding<Integer> levels;
    private final @NotNull MenuBinding<BeaconChoice> selected;

    public PaperBeaconMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.confirmActions = new MenuCallbacks<>(context);
        this.levels = new MenuBinding<>(context, PaperBeaconMenu::showLevels);
        this.selected = new MenuBinding<>(context, PaperBeaconMenu::select);
        context.on(PlayerChangeBeaconEffectEvent.class, event -> {
            event.setCancelled(true);
            confirmActions.run(new BeaconChoice(event.getPrimary(), event.getSecondary()));
        });
    }

    @Override
    public void levels(@NotNull Signal<Integer> levels) {
        context.ensureOwnerThread();
        this.levels.bind(levels);
    }

    @Override
    public void selected(@NotNull Signal<BeaconChoice> choice) {
        context.ensureOwnerThread();
        selected.bind(choice);
    }

    @Override
    public void onConfirm(@NotNull Consumer<? super BeaconChoice> action) {
        Objects.requireNonNull(action, "action");
        confirmActions.add(action::accept);
    }

    @SuppressWarnings("removal") // BeaconView has no replacement for the levels property yet.
    private static void showLevels(@NotNull InventoryView view, int levels) {
        view.setProperty(InventoryView.Property.LEVELS, Math.clamp(levels, 0, MAX_LEVELS));
    }

    private static void select(@NotNull InventoryView view, @NotNull BeaconChoice choice) {
        BeaconView beacon = (BeaconView) view;
        beacon.setPrimaryEffect(choice.primaryEffect());
        beacon.setSecondaryEffect(choice.secondaryEffect());
    }
}
