package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.inventory.LiveSlot;
import java.util.Objects;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One slot of a screen's window, as events see it.
record WindowSlot(@NotNull MenuWindow window, int index) implements LiveSlot {

    WindowSlot {
        Objects.requireNonNull(window, "window");
    }

    @Override
    public @Nullable ItemStack item() {
        return window.held(index);
    }

    @Override
    public void refresh() {
        window.refresh(index);
    }
}
