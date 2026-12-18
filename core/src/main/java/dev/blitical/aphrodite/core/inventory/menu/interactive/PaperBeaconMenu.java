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
import org.jetbrains.annotations.Nullable;

/// - The pyramid levels are the window's `LEVELS` property, which unlocks the client's buttons.
/// - "Done" reaches the server as a [PlayerChangeBeaconEffectEvent], which is always cancelled, so the payment stays.
/// - **The server kicks players who confirm effects their levels don't allow.** So when the levels drop, picked effects
///   that are no longer allowed are cleared first, and the levels only drop a second later, once the client knows.
public final class PaperBeaconMenu implements BeaconMenu {

    private static final int LEVEL_DROP_DELAY_TICKS = 20;

    private final @NotNull MenuContext context;
    private final @NotNull MenuCallbacks<BeaconChoice> confirmActions;
    private final @NotNull MenuBinding<Integer> levels;
    private final @NotNull MenuBinding<BeaconChoice> selected;
    private int wantedLevels = BeaconLevels.MAX;
    private @Nullable BeaconChoice wantedChoice;

    public PaperBeaconMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.confirmActions = new MenuCallbacks<>(context);
        this.levels = new MenuBinding<>(context, this::showLevels);
        this.selected = new MenuBinding<>(context, this::select);
        context.on(PlayerChangeBeaconEffectEvent.class, this::confirm);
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

    private void confirm(@NotNull PlayerChangeBeaconEffectEvent event) {
        event.setCancelled(true);
        BeaconChoice choice = new BeaconChoice(event.getPrimary(), event.getSecondary());
        InventoryView view = context.view().peek().orElse(null);
        int allowed = view == null ? wantedLevels : Math.min(wantedLevels, ((BeaconView) view).getTier());
        if (BeaconLevels.allows(allowed, choice)) {
            confirmActions.run(choice);
        }
    }

    /// Runs inside the binding's effect, so a pending drop is cancelled when the levels change again.
    private void showLevels(@NotNull InventoryView view, int levels) {
        BeaconView beacon = (BeaconView) view;
        int shown = Math.clamp(levels, 0, BeaconLevels.MAX);
        wantedLevels = shown;
        if (shown >= beacon.getTier()) {
            setLevels(view, shown);
            if (wantedChoice != null) {
                apply(beacon, wantedChoice);
            }
            return;
        }

        BeaconChoice current = wantedChoice != null ? wantedChoice
                : new BeaconChoice(beacon.getPrimaryEffect(), beacon.getSecondaryEffect());
        apply(beacon, current);
        context.scope().timeout(LEVEL_DROP_DELAY_TICKS, () -> {
            if (context.view().peek().orElse(null) == view) {
                setLevels(view, shown);
            }
        });
    }

    private void select(@NotNull InventoryView view, @NotNull BeaconChoice choice) {
        wantedChoice = choice;
        apply((BeaconView) view, choice);
    }

    private void apply(@NotNull BeaconView beacon, @NotNull BeaconChoice choice) {
        BeaconChoice allowed = BeaconLevels.allowedPart(wantedLevels, choice);
        beacon.setPrimaryEffect(allowed.primaryEffect());
        beacon.setSecondaryEffect(allowed.secondaryEffect());
    }

    @SuppressWarnings("removal") // BeaconView has no replacement for the levels property yet.
    private static void setLevels(@NotNull InventoryView view, int levels) {
        view.setProperty(InventoryView.Property.LEVELS, levels);
    }
}
