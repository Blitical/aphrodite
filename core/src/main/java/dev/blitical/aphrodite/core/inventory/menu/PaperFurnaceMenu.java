package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.FurnaceMenu;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.bukkit.inventory.view.FurnaceView;
import org.jetbrains.annotations.NotNull;

final class PaperFurnaceMenu implements FurnaceMenu {

    private static final int STEPS = 1000;

    private final @NotNull MenuContext context;
    private final @NotNull MenuBinding<Double> cooking;
    private final @NotNull MenuBinding<Double> burning;

    PaperFurnaceMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.cooking = new MenuBinding<>(context, (view, progress) ->
                ((FurnaceView) view).setCookTime(Progress.steps(progress, STEPS), STEPS));
        this.burning = new MenuBinding<>(context, (view, fuel) ->
                ((FurnaceView) view).setBurnTime(Progress.steps(fuel, STEPS), STEPS));
    }

    @Override
    public void cooking(@NotNull Signal<Double> progress) {
        context.ensureOwnerThread();
        cooking.bind(progress);
    }

    @Override
    public void burning(@NotNull Signal<Double> fuel) {
        context.ensureOwnerThread();
        burning.bind(fuel);
    }
}
