package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.core.inventory.menu.MenuBinding;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.inventory.menu.interactive.AnvilMenu;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.view.AnvilView;
import org.jetbrains.annotations.NotNull;

/// - Each keystroke makes the anvil recompute its result, which fires a [PrepareAnvilEvent]. That is where the typed
///   text is read, and where **the level cost is put back**, because the anvil computes its own.
/// - For items that can't hold enchantments, the anvil overwrites the cost again *after* the event, so the cost is
///   also put back one tick later.
/// - A new window, like after a title change, starts with a fresh text field, so the text is read again from it.
public final class PaperAnvilMenu implements AnvilMenu {

    private final @NotNull MenuContext context;
    private final @NotNull MutableSignal<String> text;
    private final @NotNull MenuBinding<Integer> costBinding;
    private int cost;
    private boolean reapplying;

    public PaperAnvilMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.text = context.scope().signal("");
        this.costBinding = new MenuBinding<>(context, (view, levels) -> {
            cost = Math.max(0, levels);
            ((AnvilView) view).setRepairCost(cost);
        });
        context.on(PrepareAnvilEvent.class, event -> {
            readText(event.getView());
            event.getView().setRepairCost(cost);
            if (!reapplying) {
                reapplying = true;
                context.scope().timeout(1, this::reapply);
            }
        });
        context.scope().effect(() -> context.view().get().ifPresent(view -> readText((AnvilView) view)));
    }

    @Override
    public @NotNull Signal<String> text() {
        return text;
    }

    @Override
    public void cost(@NotNull Signal<Integer> levels) {
        context.ensureOwnerThread();
        costBinding.bind(levels);
    }

    private void readText(@NotNull AnvilView view) {
        String typed = view.getRenameText();
        text.set(typed == null ? "" : typed);
    }

    private void reapply() {
        reapplying = false;
        context.view().peek().ifPresent(view -> ((AnvilView) view).setRepairCost(cost));
    }
}
