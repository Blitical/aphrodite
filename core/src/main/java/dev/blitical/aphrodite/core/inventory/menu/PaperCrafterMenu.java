package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.CrafterMenu;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.inventory.view.CrafterView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A crafter changes its own state where no event can stop it: it recomputes its result whenever any slot of the
/// window changes, even in the player's inventory, and toggles a slot's cross when an empty slot is clicked.
///
/// So **once per tick** the rendered result and the bound crosses are put back if the crafter changed them.
final class PaperCrafterMenu implements CrafterMenu {

    private static final int SLOTS = 9;

    private final @NotNull MenuContext context;
    private final @Nullable Boolean @NotNull [] wanted = new Boolean[SLOTS];
    private final @NotNull List<MenuBinding<Boolean>> crosses = new ArrayList<>(SLOTS);

    PaperCrafterMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        for (int slot = 0; slot < SLOTS; slot++) {
            int crossed = slot;
            crosses.add(new MenuBinding<>(context, (view, off) -> {
                wanted[crossed] = off;
                ((CrafterView) view).setSlotDisabled(crossed, off);
            }));
        }
        context.scope().interval(1, this::restore);
    }

    @Override
    public void disabled(int slot, @NotNull Signal<Boolean> disabled) {
        Objects.requireNonNull(disabled, "disabled");
        if (slot < 0 || slot >= SLOTS) {
            throw new IllegalArgumentException("A crafter has slots 0 to 8, got " + slot);
        }
        context.ensureOwnerThread();
        crosses.get(slot).bind(disabled);
    }

    private void restore() {
        context.restoreResult();
        context.view().peek().ifPresent(view -> {
            CrafterView crafter = (CrafterView) view;
            for (int slot = 0; slot < SLOTS; slot++) {
                Boolean off = wanted[slot];
                if (off != null && crafter.isSlotDisabled(slot) != off) {
                    crafter.setSlotDisabled(slot, off);
                }
            }
        });
    }
}
