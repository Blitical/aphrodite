package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.core.inventory.menu.MenuBinding;
import dev.blitical.aphrodite.core.inventory.menu.MenuCallbacks;
import dev.blitical.aphrodite.core.inventory.menu.MenuContext;
import dev.blitical.aphrodite.inventory.menu.interactive.LecternMenu;
import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.Objects;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.inventory.view.LecternView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// - Taking the book is **always cancelled**, so the book never leaves the screen.
/// - Paper only reports page turns made with the arrows, and the game clamps pages to the book afterwards. So the
///   shown page is **read back once per tick** instead, which also catches a new book starting at its first page.
public final class PaperLecternMenu implements LecternMenu {

    private final @NotNull MenuContext context;
    private final @NotNull MenuCallbacks<PlayerTakeLecternBookEvent> takeActions;
    private final @NotNull MenuBinding<Integer> shownPage;
    private @Nullable MutableSignal<Integer> page;

    public PaperLecternMenu(@NotNull MenuContext context) {
        this.context = Objects.requireNonNull(context, "context");
        this.takeActions = new MenuCallbacks<>(context);
        this.shownPage = new MenuBinding<>(context, (view, turned) ->
                ((LecternView) view).setPage(Math.max(0, turned)));
        context.on(PlayerTakeLecternBookEvent.class, event -> {
            event.setCancelled(true);
            takeActions.run(event);
        });
        context.scope().interval(1, this::readPage);
    }

    @Override
    public void page(@NotNull MutableSignal<Integer> page) {
        Objects.requireNonNull(page, "page");
        context.ensureOwnerThread();
        this.page = page;
        shownPage.bind(page);
    }

    @Override
    public void onTakeBook(@NotNull Runnable action) {
        Objects.requireNonNull(action, "action");
        takeActions.add(event -> action.run());
    }

    private void readPage() {
        MutableSignal<Integer> bound = page;
        if (bound != null) {
            context.view().peek().ifPresent(view -> bound.set(((LecternView) view).getPage()));
        }
    }
}
