package dev.blitical.aphrodite.dialog;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Ready-made elements for **a dialog's body**.
///
/// ```java
/// ui.body(Body.text(Component.text("Rename your pet")));
/// ui.body(Body.text(ui.computed(() -> Component.text("Preview: " + name.get()))));
/// ```
public final class Body {

    private Body() {
    }

    /// An element that always shows `text`.
    public static @NotNull Element<BodyCell> text(@NotNull Component text) {
        return of(BodyCell.text(text));
    }

    /// An element that shows whatever `text` currently holds.
    public static @NotNull Element<BodyCell> text(@NotNull Signal<Component> text) {
        Objects.requireNonNull(text, "text");
        return context -> context.computed(() -> BodyCell.text(text.get()));
    }

    /// An element that always shows **a copy of** `item`.
    public static @NotNull Element<BodyCell> item(@NotNull ItemStack item) {
        return of(BodyCell.item(item));
    }

    /// An element that shows whatever `item` currently holds, and **leaves itself out while it is empty**.
    public static @NotNull Element<BodyCell> item(@NotNull Signal<ItemStack> item) {
        Objects.requireNonNull(item, "item");
        return context -> context.computed(() -> {
            ItemStack shown = item.get();
            return shown.isEmpty() ? BodyCell.pass() : BodyCell.item(shown);
        });
    }

    /// An element that always shows `cell`.
    public static @NotNull Element<BodyCell> of(@NotNull BodyCell cell) {
        Signal<BodyCell> shown = Signal.constant(Objects.requireNonNull(cell, "cell"));
        return context -> shown;
    }
}
