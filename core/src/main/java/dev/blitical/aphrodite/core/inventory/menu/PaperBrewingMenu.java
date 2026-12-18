package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.BrewingMenu;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.view.BrewingStandView;
import org.jetbrains.annotations.NotNull;

/// The client draws the brewing arrow as `1 - ticksLeft / 400`, and hides it at 0 ticks left.
final class PaperBrewingMenu implements BrewingMenu {

    private static final int BREW_TICKS = 400;
    private static final int FUEL_STEPS = 20;

    private final @NotNull MenuContext context;
    private final @NotNull MenuBinding<Double> brewing;
    private final @NotNull MenuBinding<Double> fuel;

    PaperBrewingMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.brewing = new MenuBinding<>(context, PaperBrewingMenu::showBrewing);
        this.fuel = new MenuBinding<>(context, (view, level) ->
                ((BrewingStandView) view).setFuelLevel(Progress.steps(level, FUEL_STEPS)));
    }

    @Override
    public void brewing(@NotNull Signal<Double> progress) {
        context.ensureOwnerThread();
        brewing.bind(progress);
    }

    @Override
    public void fuel(@NotNull Signal<Double> fuel) {
        context.ensureOwnerThread();
        this.fuel.bind(fuel);
    }

    private static void showBrewing(@NotNull InventoryView view, double progress) {
        int filled = Progress.steps(progress, BREW_TICKS);
        int ticksLeft = filled == 0 ? 0 : Math.max(1, BREW_TICKS - filled);
        BrewingStandView brewingStand = (BrewingStandView) view;
        brewingStand.setRecipeBrewTime(BREW_TICKS);
        brewingStand.setBrewingTicks(ticksLeft);
    }
}
