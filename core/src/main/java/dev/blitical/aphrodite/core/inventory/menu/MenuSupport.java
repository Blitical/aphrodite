package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.MenuControls;
import java.util.Objects;
import java.util.function.Function;
import org.bukkit.inventory.MenuType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// How Aphrodite opens one [dev.blitical.aphrodite.inventory.menu.MenuKind].
///
/// @param type the Paper window type
/// @param resultSlot the slot the window fills by itself, which the screen overrides, or -1
/// @param controls creates the window's controls, or null if it has none
public record MenuSupport(@NotNull MenuType.Typed<?, ?> type, int resultSlot,
        @Nullable Function<MenuContext, MenuControls> controls) {

    public static final int NO_RESULT = -1;

    public MenuSupport {
        Objects.requireNonNull(type, "type");
    }

    static @NotNull MenuSupport plain(@NotNull MenuType.Typed<?, ?> type) {
        return new MenuSupport(type, NO_RESULT, null);
    }

    static @NotNull MenuSupport withResult(@NotNull MenuType.Typed<?, ?> type, int resultSlot) {
        return new MenuSupport(type, resultSlot, null);
    }

    static @NotNull MenuSupport controlled(@NotNull MenuType.Typed<?, ?> type, int resultSlot,
            @NotNull Function<MenuContext, MenuControls> controls) {
        return new MenuSupport(type, resultSlot, Objects.requireNonNull(controls, "controls"));
    }

    /// The controls for a new screen, or null if this window has none.
    public @Nullable MenuControls createControls(@NotNull MenuContext context) {
        return controls == null ? null : controls.apply(context);
    }
}
